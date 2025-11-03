package com.netflix.claim.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.cloud.spring.pubsub.integration.AckMode;
import com.google.cloud.spring.pubsub.integration.inbound.PubSubInboundChannelAdapter;
import com.google.cloud.spring.pubsub.support.converter.JacksonPubSubMessageConverter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.integration.channel.DirectChannel;
import org.springframework.messaging.MessageChannel;

/**
 * Configuration for Google Cloud Pub/Sub integration.
 * Sets up message converter, channels, and subscriber adapters.
 */
@Slf4j
@Configuration
public class PubSubConfig {
    
    @Value("${pubsub.topic.subscription}")
    private String subscriptionName;

    /**
     * Jackson ObjectMapper for JSON serialization/deserialization.
     */
    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        return mapper;
    }

    /**
     * Pub/Sub message converter using Jackson for JSON handling.
     */
    @Bean
    public JacksonPubSubMessageConverter jacksonPubSubMessageConverter(ObjectMapper objectMapper) {
        return new JacksonPubSubMessageConverter(objectMapper);
    }

    /**
     * Input channel for receiving messages from Pub/Sub subscription.
     */
    @Bean
    public MessageChannel claimPollInputChannel() {
        return new DirectChannel();
    }

    /**
     * Inbound channel adapter for consuming messages from Pub/Sub subscription.
     * Configured for MANUAL ack mode to handle custom ack/nack logic based on processing result.
     */
    @Bean
    public PubSubInboundChannelAdapter claimPollInboundAdapter(
            PubSubTemplate pubSubTemplate,
            MessageChannel claimPollInputChannel) {
        
        PubSubInboundChannelAdapter adapter = 
                new PubSubInboundChannelAdapter(pubSubTemplate, subscriptionName);
        
        adapter.setOutputChannel(claimPollInputChannel);
        adapter.setAckMode(AckMode.MANUAL); // Manual ack for custom ack/nack control
        adapter.setPayloadType(String.class);
        
        log.info("Configured Pub/Sub inbound adapter for subscription: {}", subscriptionName);
        
        return adapter;
    }
}
