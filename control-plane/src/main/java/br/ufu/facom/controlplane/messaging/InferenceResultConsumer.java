package br.ufu.facom.controlplane.messaging;

import br.ufu.facom.controlplane.service.InferenceResultService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class InferenceResultConsumer {

    private static final Logger log = LoggerFactory.getLogger(InferenceResultConsumer.class);

    private final ObjectMapper objectMapper;
    private final InferenceResultService resultService;

    public InferenceResultConsumer(ObjectMapper objectMapper, InferenceResultService resultService) {
        this.objectMapper = objectMapper;
        this.resultService = resultService;
    }

    @KafkaListener(topics = "${app.kafka.topics.inference-completed}")
    public void onInferenceCompleted(String payload) {
        try {
            InferenceCompletedEvent event = objectMapper.readValue(payload, InferenceCompletedEvent.class);
            resultService.handleCompleted(event);
        } catch (JsonProcessingException ex) {
            log.error("Discarding malformed inference.completed payload: {}", payload, ex);
        }
    }

    @KafkaListener(topics = "${app.kafka.topics.inference-failed}")
    public void onInferenceFailed(String payload) {
        try {
            InferenceFailedEvent event = objectMapper.readValue(payload, InferenceFailedEvent.class);
            resultService.handleFailed(event);
        } catch (JsonProcessingException ex) {
            log.error("Discarding malformed inference.failed payload: {}", payload, ex);
        }
    }
}