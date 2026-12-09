from dataclasses import dataclass
import os
from pathlib import Path


@dataclass(frozen=True)
class WorkerConfig:
    bootstrap_servers: str
    group_id: str
    requested_topic: str
    completed_topic: str
    failed_topic: str
    artifacts_dir: Path
    lexicon_path: Path

    @classmethod
    def from_env(cls) -> "WorkerConfig":
        base_dir = Path(__file__).resolve().parent.parent
        artifacts_dir = Path(os.getenv("ARTIFACTS_DIR", str(base_dir / "artifacts")))
        lexicon_path = Path(os.getenv("LEXICON_PATH", str(artifacts_dir / "lexicon_ptbr.json")))
        return cls(
            bootstrap_servers=os.getenv("KAFKA_BOOTSTRAP_SERVERS", "localhost:29092"),
            group_id=os.getenv("KAFKA_GROUP_ID", "classical-ml-workers"),
            requested_topic=os.getenv("TOPIC_INFERENCE_REQUESTED", "inference.requested"),
            completed_topic=os.getenv("TOPIC_INFERENCE_COMPLETED", "inference.completed"),
            failed_topic=os.getenv("TOPIC_INFERENCE_FAILED", "inference.failed"),
            artifacts_dir=artifacts_dir,
            lexicon_path=lexicon_path,
        )