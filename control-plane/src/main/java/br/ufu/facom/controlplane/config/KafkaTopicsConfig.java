package br.ufu.facom.controlplane.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicsConfig {

    @Bean
    public NewTopic inferenceRequestedTopic(
            @Value("${app.kafka.topics.inference-requested}") String topicName
    ) {
        return TopicBuilder.name(topicName).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic inferenceCompletedTopic(
            @Value("${app.kafka.topics.inference-completed}") String topicName
    ) {
        return TopicBuilder.name(topicName).partitions(3).replicas(1).build();
    }

    @Bean
    public NewTopic inferenceFailedTopic(
            @Value("${app.kafka.topics.inference-failed}") String topicName
    ) {
        return TopicBuilder.name(topicName).partitions(3).replicas(1).build();
    }
}