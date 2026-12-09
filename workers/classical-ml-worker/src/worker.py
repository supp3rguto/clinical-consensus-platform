from datetime import datetime, timezone
import json
import logging
import signal
import time
from typing import Any, Callable
from confluent_kafka import Consumer, KafkaError, Producer

from src.config import WorkerConfig
from src.lexicon_predictor import LexiconPredictor, PredictionOutput
from src.tfidf_predictor import TfidfModelRegistry

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s - %(message)s",
)
logger = logging.getLogger("classical-ml-worker")

CLASSICAL_ML_MODELS = {"tfidf-xgboost", "tfidf-random-forest", "tfidf-svm"}
LEXICON_MODELS = {"lexicon-ptbr"}
OWNED_MODELS = CLASSICAL_ML_MODELS | LEXICON_MODELS


def utc_now_iso() -> str:
    return datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")


class ClassicalInferenceProcessor:
    def __init__(
        self,
        tfidf_registry: TfidfModelRegistry,
        lexicon_predictor: LexiconPredictor,
        completed_topic: str,
        failed_topic: str,
        publish_fn: Callable[[str, str, dict[str, Any]], None],
    ) -> None:
        self._tfidf_registry = tfidf_registry
        self._lexicon_predictor = lexicon_predictor
        self._completed_topic = completed_topic
        self._failed_topic = failed_topic
        self._publish_fn = publish_fn

    def process_event(self, event: dict[str, Any]) -> int:
        job_id = event.get("jobId")
        comment_id = event.get("commentId")
        text_content = event.get("textContent", "")
        pipeline_version = event.get("pipelineVersion")
        target_models = event.get("targetModels") or []

        matching_models = [m for m in target_models if m in OWNED_MODELS]
        if not matching_models:
            return 0

        key = str(comment_id)
        for model_key in matching_models:
            start = time.perf_counter()
            try:
                output = self._run_model(model_key, text_content)
                latency_ms = max(1, int((time.perf_counter() - start) * 1000))
                payload = {
                    "jobId": job_id,
                    "commentId": comment_id,
                    "modelKey": model_key,
                    "pipelineVersion": pipeline_version,
                    "predictedLabel": output.predicted_label,
                    "confidenceScore": output.confidence_score,
                    "reasoning": None,
                    "featureAttributions": output.feature_attributions,
                    "latencyMs": latency_ms,
                    "completedAt": utc_now_iso(),
                }
                self._publish_fn(self._completed_topic, key, payload)
                logger.info(
                    "Published completed prediction commentId=%s model=%s label=%s latencyMs=%d",
                    comment_id,
                    model_key,
                    output.predicted_label,
                    latency_ms,
                )
            except FileNotFoundError as exc:
                latency_ms = max(1, int((time.perf_counter() - start) * 1000))
                self._publish_failure(
                    key, job_id, comment_id, model_key, pipeline_version,
                    latency_ms, "ARTIFACT_NOT_FOUND", str(exc)
                )
            except Exception as exc:
                latency_ms = max(1, int((time.perf_counter() - start) * 1000))
                logger.exception("Inference error for commentId=%s model=%s", comment_id, model_key)
                self._publish_failure(
                    key, job_id, comment_id, model_key, pipeline_version,
                    latency_ms, "CLASSICAL_INFERENCE_ERROR", str(exc)
                )

        return len(matching_models)

    def _run_model(self, model_key: str, text_content: str) -> PredictionOutput:
        if model_key in LEXICON_MODELS:
            return self._lexicon_predictor.predict(text_content)
        return self._tfidf_registry.predict(model_key, text_content)

    def _publish_failure(
        self,
        key: str,
        job_id: Any,
        comment_id: Any,
        model_key: str,
        pipeline_version: Any,
        latency_ms: int,
        error_code: str,
        error_message: str,
    ) -> None:
        payload = {
            "jobId": job_id,
            "commentId": comment_id,
            "modelKey": model_key,
            "pipelineVersion": pipeline_version,
            "executionStatus": "ERROR",
            "latencyMs": latency_ms,
            "errorCode": error_code,
            "errorMessage": error_message,
            "failedAt": utc_now_iso(),
        }
        self._publish_fn(self._failed_topic, key, payload)
        logger.warning(
            "Published failed prediction commentId=%s model=%s code=%s",
            comment_id,
            model_key,
            error_code,
        )


def run() -> None:
    config = WorkerConfig.from_env()
    consumer = Consumer(
        {
            "bootstrap.servers": config.bootstrap_servers,
            "group.id": config.group_id,
            "auto.offset.reset": "earliest",
            "enable.auto.commit": False,
        }
    )
    producer = Producer({"bootstrap.servers": config.bootstrap_servers})

    def publish(topic: str, key: str, payload: dict[str, Any]) -> None:
        producer.produce(
            topic=topic,
            key=key.encode("utf-8"),
            value=json.dumps(payload, ensure_ascii=False).encode("utf-8"),
        )

    processor = ClassicalInferenceProcessor(
        tfidf_registry=TfidfModelRegistry(config.artifacts_dir),
        lexicon_predictor=LexiconPredictor(config.lexicon_path),
        completed_topic=config.completed_topic,
        failed_topic=config.failed_topic,
        publish_fn=publish,
    )

    running = True

    def handle_shutdown(signum: int, _frame: Any) -> None:
        nonlocal running
        logger.info("Received signal %d; shutting down classical-ml-worker", signum)
        running = False

    signal.signal(signal.SIGINT, handle_shutdown)
    signal.signal(signal.SIGTERM, handle_shutdown)

    consumer.subscribe([config.requested_topic])
    logger.info(
        "classical-ml-worker subscribed to %s on %s (group=%s)",
        config.requested_topic,
        config.bootstrap_servers,
        config.group_id,
    )

    try:
        while running:
            msg = consumer.poll(timeout=1.0)
            if msg is None:
                continue
            if msg.error():
                if msg.error().code() != KafkaError._PARTITION_EOF:
                    logger.error("Kafka consumer error: %s", msg.error())
                continue

            try:
                event = json.loads(msg.value().decode("utf-8"))
            except (UnicodeDecodeError, json.JSONDecodeError) as exc:
                logger.error("Discarding malformed Kafka payload: %s", exc)
                consumer.commit(message=msg, asynchronous=False)
                continue

            published_count = processor.process_event(event)
            if published_count > 0:
                producer.flush(timeout=5.0)
            consumer.commit(message=msg, asynchronous=False)
    finally:
        producer.flush(timeout=5.0)
        consumer.close()
        logger.info("classical-ml-worker stopped")


if __name__ == "__main__":
    run()