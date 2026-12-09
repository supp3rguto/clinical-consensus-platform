package br.ufu.facom.controlplane.messaging;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class InferenceEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String inferenceRequestedTopic;

    public InferenceEventProducer(
            KafkaTemplate<String, Object> kafkaTemplate,
            @Value("${app.kafka.topics.inference-requested}") String inferenceRequestedTopic
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.inferenceRequestedTopic = inferenceRequestedTopic;
    }

    public void publishRequest(InferenceRequestedEvent event) {
        kafkaTemplate.send(inferenceRequestedTopic, String.valueOf(event.commentId()), event);
    }
}