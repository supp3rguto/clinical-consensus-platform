import json
from pathlib import Path
import joblib
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.pipeline import Pipeline
from sklearn.svm import LinearSVC

from src.lexicon_predictor import LexiconPredictor
from src.tfidf_predictor import TfidfModelRegistry
from src.worker import ClassicalInferenceProcessor


def _write_lexicon(path: Path) -> None:
    data = {
        "version": "test-v1",
        "severity_order": ["ATTEMPT", "BEHAVIOR", "IDEATION", "INDICATOR"],
        "categories": {
            "ATTEMPT": ["tentei suicidio"],
            "BEHAVIOR": ["me corto"],
            "IDEATION": ["sumir de tudo"],
            "INDICATOR": ["depressao"],
        },
    }
    path.write_text(json.dumps(data), encoding="utf-8")


def _write_sample_svm(artifacts_dir: Path) -> None:
    pipeline = Pipeline(
        [
            ("tfidf", TfidfVectorizer(strip_accents="unicode", lowercase=True)),
            ("clf", LinearSVC(random_state=42)),
        ]
    )
    texts = [
        "depressao e terapia ajudam",
        "vontade de sumir de tudo",
        "me corto escondido",
        "tentei suicidio ano passado",
    ]
    labels = [0, 1, 2, 3]
    pipeline.fit(texts, labels)
    joblib.dump(
        {"pipeline": pipeline, "classes": ["INDICATOR", "IDEATION", "BEHAVIOR", "ATTEMPT"]},
        artifacts_dir / "tfidf-svm.joblib",
    )


def test_lexicon_accent_insensitive_and_severity_precedence(tmp_path: Path) -> None:
    lexicon_path = tmp_path / "lexicon.json"
    _write_lexicon(lexicon_path)

    predictor = LexiconPredictor(lexicon_path)
    out = predictor.predict("Tenho depressão há anos e já tentei suicídio antes.")

    assert out.predicted_label == "ATTEMPT"
    assert out.feature_attributions["fallback_default"] is False
    assert "tentei suicidio" in out.feature_attributions["matched_terms"]
    assert "depressao" in out.feature_attributions["matched_terms"]


def test_lexicon_fallback_when_no_term_matches(tmp_path: Path) -> None:
    lexicon_path = tmp_path / "lexicon.json"
    _write_lexicon(lexicon_path)

    predictor = LexiconPredictor(lexicon_path)
    out = predictor.predict("O video foi muito informativo, obrigado por compartilhar.")

    assert out.predicted_label == "INDICATOR"
    assert out.feature_attributions["fallback_default"] is True
    assert out.feature_attributions["term_count"] == 0


def test_processor_filters_llm_models_and_handles_missing_artifact(tmp_path: Path) -> None:
    lexicon_path = tmp_path / "lexicon.json"
    _write_lexicon(lexicon_path)
    _write_sample_svm(tmp_path)

    published: list[tuple[str, str, dict]] = []

    processor = ClassicalInferenceProcessor(
        tfidf_registry=TfidfModelRegistry(tmp_path),
        lexicon_predictor=LexiconPredictor(lexicon_path),
        completed_topic="inference.completed",
        failed_topic="inference.failed",
        publish_fn=lambda topic, key, payload: published.append((topic, key, payload)),
    )

    count = processor.process_event(
        {
            "jobId": "11111111-1111-1111-1111-111111111111",
            "commentId": 42,
            "textContent": "Vontade de sumir de tudo com depressao",
            "pipelineVersion": "v2",
            "targetModels": ["gpt-4o-mini", "lexicon-ptbr", "tfidf-svm", "tfidf-xgboost"],
        }
    )

    assert count == 3
    topics_by_model = {payload["modelKey"]: topic for topic, _, payload in published}
    assert "gpt-4o-mini" not in topics_by_model
    assert topics_by_model["lexicon-ptbr"] == "inference.completed"
    assert topics_by_model["tfidf-svm"] == "inference.completed"
    assert topics_by_model["tfidf-xgboost"] == "inference.failed"

    svm_payload = next(p for _, _, p in published if p["modelKey"] == "tfidf-svm")
    assert "top_tfidf_terms" in svm_payload["featureAttributions"]
    assert len(svm_payload["featureAttributions"]["top_tfidf_terms"]) > 0

    xgb_payload = next(p for _, _, p in published if p["modelKey"] == "tfidf-xgboost")
    assert xgb_payload["errorCode"] == "ARTIFACT_NOT_FOUND"