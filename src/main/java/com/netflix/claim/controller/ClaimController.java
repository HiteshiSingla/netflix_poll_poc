package com.netflix.claim.controller;

import com.netflix.claim.service.ClaimPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * REST API Controller for publishing claim poll requests.
 * 
 * PUBLISHER API: Publishes messages SYNCHRONOUSLY, one at a time.
 * CONSUMER: Reads messages in BATCH mode from Pub/Sub subscription.
 */
@Slf4j
@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
public class ClaimController {

    private final ClaimPublisher claimPublisher;

    /**
     * Publish a single claim poll request.
     * Message is published synchronously and immediately.
     * 
     * POST /api/claims/publish
     * Body: {"claimId": "CLAIM-123", "userId": "USER-456"}
     *
     * @param request The claim request
     * @return Response with message ID
     */
    @PostMapping("/publish")
    public CompletableFuture<ResponseEntity<Map<String, Object>>> publishClaim(@RequestBody ClaimPublishRequest request) {
        
        log.info("API: Received request to publish claim poll: claimId={}, userId={}", 
                request.getClaimId(), request.getUserId());
        
        String claimId = request.getClaimId() != null ? request.getClaimId() : 
                "CLAIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        
        return claimPublisher.publishClaimRequest(claimId, request.getUserId(), request.getMetadata())
                .thenApply(messageId -> {
                    Map<String, Object> response = new HashMap<>();
                    response.put("status", "success");
                    response.put("claimId", claimId);
                    response.put("messageId", messageId);
                    response.put("message", "Claim poll request published successfully");
                    return ResponseEntity.ok(response);
                })
                .exceptionally(throwable -> {
                    log.error("Failed to publish claim request", throwable);
                    Map<String, Object> response = new HashMap<>();
                    response.put("status", "error");
                    response.put("message", throwable.getMessage());
                    return ResponseEntity.internalServerError().body(response);
                });
    }

    /**
     * Publish multiple claim poll requests.
     * Each message is published synchronously, one after another.
     * 
     * POST /api/claims/publish/batch?count=10&userId=USER-123
     *
     * @param count Number of claims to publish
     * @param userId User ID for all claims
     * @return Response with count of published messages
     */
    @PostMapping("/publish/batch")
    public ResponseEntity<Map<String, Object>> publishBatchClaims(
            @RequestParam(defaultValue = "10") int count,
            @RequestParam(defaultValue = "USER-DEFAULT") String userId) {
        
        log.info("API: Received request to publish {} claim poll requests for userId={}", count, userId);
        
        int successCount = 0;
        int failCount = 0;
        
        for (int i = 1; i <= count; i++) {
            try {
                String claimId = "CLAIM-BATCH-" + String.format("%04d", i);
                claimPublisher.publishClaimRequest(claimId, userId, "Batch request " + i).get();
                successCount++;
                
                if (i % 10 == 0) {
                    log.info("Published {} / {} claims", i, count);
                }
            } catch (Exception e) {
                log.error("Failed to publish claim {}/{}: {}", i, count, e.getMessage());
                failCount++;
            }
        }
        
        Map<String, Object> response = new HashMap<>();
        response.put("status", "completed");
        response.put("totalRequested", count);
        response.put("successCount", successCount);
        response.put("failCount", failCount);
        response.put("message", String.format("Published %d/%d claim poll requests", successCount, count));
        
        log.info("Batch publish completed: {} success, {} failed", successCount, failCount);
        
        return ResponseEntity.ok(response);
    }

    /**
     * Health check endpoint.
     * 
     * GET /api/claims/health
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "netflix-claim-poll-poc");
        response.put("description", "Netflix Claim Polling with Pub/Sub Batch Processing");
        return ResponseEntity.ok(response);
    }

    /**
     * Get service information.
     * 
     * GET /api/claims/info
     */
    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> info() {
        Map<String, Object> response = new HashMap<>();
        response.put("service", "Netflix Claim Poll POC");
        response.put("version", "1.0.0");
        response.put("description", "Testing intentional failures with Pub/Sub retries");
        
        Map<String, String> features = new HashMap<>();
        features.put("publisher", "Synchronous, one message at a time");
        features.put("consumer", "Batch mode - accumulates messages for processing");
        features.put("retry", "Automatic retries via Pub/Sub subscription policy");
        features.put("dead-letter", "Messages sent to DLQ after max attempts");
        response.put("features", features);
        
        return ResponseEntity.ok(response);
    }

    /**
     * Request body for publishing claims.
     */
    public static class ClaimPublishRequest {
        private String claimId;
        private String userId;
        private String metadata;

        public ClaimPublishRequest() {}

        public String getClaimId() {
            return claimId;
        }

        public void setClaimId(String claimId) {
            this.claimId = claimId;
        }

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
            this.userId = userId;
        }

        public String getMetadata() {
            return metadata;
        }

        public void setMetadata(String metadata) {
            this.metadata = metadata;
        }
    }
}
