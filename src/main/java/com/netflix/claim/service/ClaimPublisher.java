package com.netflix.claim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.netflix.claim.model.ClaimRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.concurrent.ListenableFuture;
import org.springframework.util.concurrent.ListenableFutureCallback;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Service for publishing claim requests to Google Pub/Sub.
 * Publishers send messages synchronously, one at a time.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimPublisher {

    private final PubSubTemplate pubSubTemplate;
    private final ObjectMapper objectMapper;
    
    @Value("${pubsub.topic.name}")
    private String topicName;

    /**
     * Publishes a claim request to Pub/Sub topic synchronously.
     * 
     * @param claimId The claim ID to poll
     * @param userId The user ID associated with the claim
     * @param metadata Additional metadata
     * @return CompletableFuture with the published message ID
     */
//    public CompletableFuture<String> publishClaimRequest(String claimId, String userId, String metadata) {
//        try {
//            ClaimRequest request = ClaimRequest.builder()
//                    .claimId(claimId)
//                    .userId(userId)
//                    .timestamp(Instant.now())
//                    .metadata(metadata)
//                    .priority("MEDIUM")
//                    .build();
//
//            String jsonPayload = objectMapper.writeValueAsString(request);
//
//            log.info("Publishing claim request to topic '{}': claimId={}, userId={}",
//                    topicName, claimId, userId);
//
//            return pubSubTemplate.publish(topicName, jsonPayload)
//                    .thenApply(messageId -> {
//                        log.info("Successfully published claim request: claimId={}, messageId={}",
//                                claimId, messageId);
//                        return messageId;
//                    })
//                    .exceptionally(throwable -> {
//                        log.error("Failed to publish claim request: claimId={}, error={}",
//                                claimId, throwable.getMessage());
//                        throw new RuntimeException("Failed to publish message", throwable);
//                    });
//
//        } catch (Exception e) {
//            log.error("Error creating claim request: claimId={}, error={}", claimId, e.getMessage());
//            return CompletableFuture.failedFuture(e);
//        }
//    }

    public CompletableFuture<String> publishClaimRequest(String claimId, String userId, String metadata) {
        try {
            ClaimRequest request = ClaimRequest.builder()
                    .claimId(claimId)
                    .userId(userId)
                    .timestamp(Instant.now())
                    .metadata(metadata)
                    .priority("MEDIUM")
                    .build();

            String jsonPayload = objectMapper.writeValueAsString(request);

            log.info("Publishing claim request to topic '{}': claimId={}, userId={}",
                    topicName, claimId, userId);

            ListenableFuture<String> listenableFuture = pubSubTemplate.publish(topicName, jsonPayload);
            CompletableFuture<String> completableFuture = new CompletableFuture<>();

            listenableFuture.addCallback(new ListenableFutureCallback<>() {
                @Override
                public void onSuccess(String messageId) {
                    log.info("Successfully published claim request: claimId={}, messageId={}", claimId, messageId);
                    completableFuture.complete(messageId);
                }

                @Override
                public void onFailure(Throwable ex) {
                    log.error("Failed to publish claim request: claimId={}, error={}", claimId, ex.getMessage());
                    completableFuture.completeExceptionally(ex);
                }
            });

            return completableFuture;

        } catch (Exception e) {
            log.error("Error creating claim request: claimId={}, error={}", claimId, e.getMessage());
            return CompletableFuture.failedFuture(e);
        }
    }


    /**
     * Publishes a claim request with a generated claim ID.
     * 
     * @param userId The user ID
     * @param metadata Additional metadata
     * @return CompletableFuture with the published message ID
     */
    public CompletableFuture<String> publishClaimRequest(String userId, String metadata) {
        String claimId = "CLAIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return publishClaimRequest(claimId, userId, metadata);
    }
}
