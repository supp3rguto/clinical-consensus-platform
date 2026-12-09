import argparse
import csv
from pathlib import Path
import joblib
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.ensemble import RandomForestClassifier
from sklearn.pipeline import Pipeline
from sklearn.svm import LinearSVC
from xgboost import XGBClassifier

CANONICAL_LABELS = ["INDICATOR", "IDEATION", "BEHAVIOR", "ATTEMPT"]

BOOTSTRAP_SAMPLES: list[tuple[str, str]] = [
    ("Passei por depressao mas faco terapia e estou melhorando aos poucos", "INDICATOR"),
    ("Sinto ansiedade forte nas crises mas minha familia me apoia muito", "INDICATOR"),
    ("Tristeza profunda e sensacao de vazio nos ultimos meses", "INDICATOR"),
    ("Relato de superacao da depressao com acompanhamento medico", "INDICATOR"),
    ("Tenho pensado em sumir de tudo porque nao aguento mais viver assim", "IDEATION"),
    ("Vontade de sumir e desistir de viver todos os dias", "IDEATION"),
    ("Pensamentos suicidas recorrentes quando fico sozinho a noite", "IDEATION"),
    ("Nao quero mais viver, ja pensei varias vezes em desaparecer", "IDEATION"),
    ("Voltei a me cortar esta semana e escrevi uma carta de despedida", "BEHAVIOR"),
    ("Me machuco escondido e comecei a juntar remedios no quarto", "BEHAVIOR"),
    ("Automutilacao frequente e planejamento de como fazer isso", "BEHAVIOR"),
    ("Deixei uma carta de despedida pronta para minha familia", "BEHAVIOR"),
    ("Ano passado tentei me matar com overdose e fiquei internado", "ATTEMPT"),
    ("Sobrevivi a tentativa de suicidio ha dois meses no hospital", "ATTEMPT"),
    ("Ja tentei tirar minha vida antes e fui socorrido a tempo", "ATTEMPT"),
    ("Tentei acabar com tudo tomando varios comprimidos", "ATTEMPT"),
]


def load_dataset(csv_path: Path | None) -> tuple[list[str], list[int]]:
    label_to_idx = {label: idx for idx, label in enumerate(CANONICAL_LABELS)}

    if csv_path is None:
        texts = [t for t, _ in BOOTSTRAP_SAMPLES]
        labels = [label_to_idx[lbl] for _, lbl in BOOTSTRAP_SAMPLES]
        return texts, labels

    texts: list[str] = []
    labels: list[int] = []
    with csv_path.open("r", encoding="utf-8") as handle:
        reader = csv.DictReader(handle)
        for row in reader:
            raw_label = row["label"].strip().upper()
            if raw_label not in label_to_idx:
                continue
            texts.append(row["text"].strip())
            labels.append(label_to_idx[raw_label])
    if not texts:
        raise ValueError(f"No valid rows found in {csv_path}")
    return texts, labels


def build_models() -> dict[str, Pipeline]:
    return {
        "tfidf-xgboost": Pipeline(
            [
                ("tfidf", TfidfVectorizer(ngram_range=(1, 2), strip_accents="unicode", lowercase=True)),
                (
                    "classifier",
                    XGBClassifier(
                        n_estimators=50,
                        max_depth=4,
                        learning_rate=0.1,
                        objective="multi:softprob",
                        num_class=len(CANONICAL_LABELS),
                        eval_metric="mlogloss",
                        random_state=42,
                    ),
                ),
            ]
        ),
        "tfidf-random-forest": Pipeline(
            [
                ("tfidf", TfidfVectorizer(ngram_range=(1, 2), strip_accents="unicode", lowercase=True)),
                ("classifier", RandomForestClassifier(n_estimators=100, random_state=42)),
            ]
        ),
        "tfidf-svm": Pipeline(
            [
                ("tfidf", TfidfVectorizer(ngram_range=(1, 2), strip_accents="unicode", lowercase=True)),
                ("classifier", LinearSVC(random_state=42)),
            ]
        ),
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Train and export TF-IDF classical ML artifacts")
    parser.add_argument("--dataset", type=Path, default=None, help="Optional CSV with 'text' and 'label' columns")
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=Path(__file__).resolve().parent.parent / "artifacts",
        help="Target directory for .joblib artifacts",
    )
    args = parser.parse_args()

    texts, labels = load_dataset(args.dataset)
    args.output_dir.mkdir(parents=True, exist_ok=True)

    for model_key, pipeline in build_models().items():
        pipeline.fit(texts, labels)
        target_path = args.output_dir / f"{model_key}.joblib"
        joblib.dump({"pipeline": pipeline, "classes": CANONICAL_LABELS}, target_path)
        print(f"Saved {target_path} ({len(texts)} samples)")


if __name__ == "__main__":
    main()