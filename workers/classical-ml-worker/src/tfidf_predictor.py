from pathlib import Path
from typing import Any
import joblib
import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.pipeline import Pipeline

from src.lexicon_predictor import PredictionOutput


class TfidfModelRegistry:
    """Lazy loader and inference adapter for serialized Scikit-Learn / XGBoost TF-IDF pipelines."""

    def __init__(self, artifacts_dir: Path, top_k_terms: int = 8) -> None:
        self._artifacts_dir = artifacts_dir
        self._top_k_terms = top_k_terms
        self._cache: dict[str, tuple[Pipeline, list[str] | None]] = {}

    def predict(self, model_key: str, text: str) -> PredictionOutput:
        pipeline, label_map = self._load(model_key)

        raw_pred = pipeline.predict([text])[0]
        predicted_label = self._resolve_label(raw_pred, label_map)
        confidence = self._extract_confidence(pipeline, text)
        top_terms, non_zero_count = self._extract_tfidf_attributions(pipeline, text)

        return PredictionOutput(
            predicted_label=predicted_label,
            confidence_score=confidence,
            feature_attributions={
                "top_tfidf_terms": top_terms,
                "non_zero_term_count": non_zero_count,
                "artifact": f"{model_key}.joblib",
            },
        )

    def _load(self, model_key: str) -> tuple[Pipeline, list[str] | None]:
        if model_key in self._cache:
            return self._cache[model_key]

        artifact_path = self._artifacts_dir / f"{model_key}.joblib"
        if not artifact_path.exists():
            raise FileNotFoundError(f"Model artifact not found: {artifact_path}")

        loaded = joblib.load(artifact_path)
        if isinstance(loaded, dict) and "pipeline" in loaded:
            entry = (loaded["pipeline"], loaded.get("classes"))
        elif isinstance(loaded, Pipeline):
            entry = (loaded, None)
        else:
            raise ValueError(f"Unsupported joblib artifact format in {artifact_path}")

        self._cache[model_key] = entry
        return entry

    @staticmethod
    def _resolve_label(raw_pred: Any, label_map: list[str] | None) -> str:
        if label_map is not None and isinstance(raw_pred, (int, np.integer)):
            return str(label_map[int(raw_pred)]).upper()
        return str(raw_pred).upper()

    @staticmethod
    def _extract_confidence(pipeline: Pipeline, text: str) -> float | None:
        if hasattr(pipeline, "predict_proba"):
            probs = pipeline.predict_proba([text])[0]
            return round(float(np.max(probs)), 4)

        if hasattr(pipeline, "decision_function"):
            scores = np.asarray(pipeline.decision_function([text]), dtype=float)
            row = scores[0] if scores.ndim > 1 else scores
            shifted = row - np.max(row)
            exp_scores = np.exp(shifted)
            probs = exp_scores / np.sum(exp_scores)
            return round(float(np.max(probs)), 4)

        return None

    def _extract_tfidf_attributions(self, pipeline: Pipeline, text: str) -> tuple[dict[str, float], int]:
        vectorizer = next(
            (step for step in pipeline.named_steps.values() if isinstance(step, TfidfVectorizer)),
            None,
        )
        if vectorizer is None:
            return {}, 0

        matrix = vectorizer.transform([text])
        if matrix.nnz == 0:
            return {}, 0

        feature_names = vectorizer.get_feature_names_out()
        indices = matrix.indices
        weights = matrix.data

        ranked = sorted(
            zip(indices, weights),
            key=lambda item: float(item[1]),
            reverse=True,
        )
        top_terms = {
            str(feature_names[idx]): round(float(weight), 4)
            for idx, weight in ranked[: self._top_k_terms]
        }
        return top_terms, int(matrix.nnz)