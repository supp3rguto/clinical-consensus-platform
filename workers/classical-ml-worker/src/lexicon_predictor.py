from dataclasses import dataclass
import json
from pathlib import Path
import re
import unicodedata


DEFAULT_SEVERITY_ORDER = ["ATTEMPT", "BEHAVIOR", "IDEATION", "INDICATOR"]


def normalize_ptbr(text: str) -> str:
    decomposed = unicodedata.normalize("NFKD", text.lower())
    without_accents = "".join(ch for ch in decomposed if not unicodedata.combining(ch))
    return re.sub(r"\s+", " ", without_accents).strip()


@dataclass(frozen=True)
class PredictionOutput:
    predicted_label: str
    confidence_score: float | None
    feature_attributions: dict


class LexiconPredictor:
    def __init__(self, lexicon_path: Path) -> None:
        self._lexicon_path = lexicon_path
        self._loaded = False
        self._version = "unknown"
        self._severity_order: list[str] = list(DEFAULT_SEVERITY_ORDER)
        self._compiled_patterns: dict[str, list[tuple[str, re.Pattern[str]]]] = {}

    def _ensure_loaded(self) -> None:
        if self._loaded:
            return
        if not self._lexicon_path.exists():
            raise FileNotFoundError(f"Lexicon file not found: {self._lexicon_path}")

        raw = json.loads(self._lexicon_path.read_text(encoding="utf-8"))
        self._version = raw.get("version", "lexicon-v1")
        self._severity_order = raw.get("severity_order", DEFAULT_SEVERITY_ORDER)
        categories = raw.get("categories", {})

        compiled: dict[str, list[tuple[str, re.Pattern[str]]]] = {}
        for label, terms in categories.items():
            patterns: list[tuple[str, re.Pattern[str]]] = []
            for term in terms:
                norm_term = normalize_ptbr(term)
                if not norm_term:
                    continue
                regex = re.compile(rf"(?<!\w){re.escape(norm_term)}(?!\w)")
                patterns.append((term, regex))
            compiled[label] = patterns

        self._compiled_patterns = compiled
        self._loaded = True

    def predict(self, text: str) -> PredictionOutput:
        self._ensure_loaded()
        normalized = normalize_ptbr(text)

        matched_by_class: dict[str, list[str]] = {}
        all_matches: list[str] = []

        for label in self._severity_order:
            hits = [
                original_term
                for original_term, pattern in self._compiled_patterns.get(label, [])
                if pattern.search(normalized)
            ]
            if hits:
                matched_by_class[label] = hits
                all_matches.extend(hits)

        if not matched_by_class:
            return PredictionOutput(
                predicted_label="INDICATOR",
                confidence_score=0.25,
                feature_attributions={
                    "lexicon_version": self._version,
                    "matched_terms": [],
                    "matched_by_class": {},
                    "term_count": 0,
                    "fallback_default": True,
                },
            )

        selected_label = next(label for label in self._severity_order if label in matched_by_class)
        hit_count = len(matched_by_class[selected_label])
        confidence = round(min(0.95, 0.55 + 0.15 * hit_count), 4)

        return PredictionOutput(
            predicted_label=selected_label,
            confidence_score=confidence,
            feature_attributions={
                "lexicon_version": self._version,
                "matched_terms": all_matches,
                "matched_by_class": matched_by_class,
                "term_count": len(all_matches),
                "fallback_default": False,
            },
        )