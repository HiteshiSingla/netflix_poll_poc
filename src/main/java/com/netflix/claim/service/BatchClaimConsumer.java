package com.netflix.claim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import com.google.cloud.spring.pubsub.support.GcpPubSubHeaders;
import com.netflix.claim.model.ClaimRequest;
import com.netflix.claim.model.ClaimResponse;
import com.netflix.claim.model.ClaimStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Service;

import javax.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/**
 * Service for batch processing of claim polling messages.
 * Accumulates messages into batches and processes them together for efficiency.
 * 
 * Consumer reads messages in BATCH mode from Pub/Sub subscription.
 * This improves throughput when polling multiple claims from Netflix API.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BatchClaimConsumer {

    private final NetflixApiService netflixApiService;
    private final ObjectMapper objectMapper;
    
    @Value("${pubsub.processing.batch-size:50}")
    private int batchSize;
    
    @Value("${pubsub.processing.batch-timeout-ms:5000}")
    private long batchTimeoutMs;
    
    @Value("${pubsub.processing.enable-intentional-failure:false}")
    private boolean enableIntentionalFailure;
    
    @Value("${pubsub.processing.intentional-failure-rate:0.5}")
    private double intentionalFailureRate;
    
    private final List<BatchItem> currentBatch = new ArrayList<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private final Object batchLock = new Object();
    private ScheduledFuture<?> batchTimeoutTask;

    /**
     * Adds a message to the current batch for processing.
     * Automatically processes batch when size limit is reached or timeout occurs.
     *
     * @param message The Spring message containing claim request and Pub/Sub metadata
     */
    public void addMessageToBatch(Message<String> message) {
        try {
            String payload = message.getPayload();
            ClaimRequest request = objectMapper.readValue(payload, ClaimRequest.class);
            
            BasicAcknowledgeablePubsubMessage originalMessage = 
                    message.getHeaders().get(GcpPubSubHeaders.ORIGINAL_MESSAGE, BasicAcknowledgeablePubsubMessage.class);
            
            String messageId = originalMessage != null ? 
                    originalMessage.getPubsubMessage().getMessageId() : "unknown";
            int deliveryAttempt = getDeliveryAttempt(originalMessage);
            
            log.debug("Adding message to batch: messageId={}, claimId={}, attempt={}", 
                    messageId, request.getClaimId(), deliveryAttempt);
            
            synchronized (batchLock) {
                currentBatch.add(new BatchItem(request, message, originalMessage, messageId, deliveryAttempt));
                
                // Cancel existing timeout task
                if (batchTimeoutTask != null && !batchTimeoutTask.isDone()) {
                    batchTimeoutTask.cancel(false);
                }
                
                // Process batch if size limit reached
                if (currentBatch.size() >= batchSize) {
                    log.info("Batch size limit reached ({} messages), processing batch now", currentBatch.size());
                    processBatch();
                } else {
                    // Schedule timeout for batch processing
                    batchTimeoutTask = scheduler.schedule(
                        () -> {
                            synchronized (batchLock) {
                                if (!currentBatch.isEmpty()) {
                                    log.info("Batch timeout reached ({}ms), processing {} messages", 
                                            batchTimeoutMs, currentBatch.size());
                                    processBatch();
                                }
                            }
                        },
                        batchTimeoutMs,
                        TimeUnit.MILLISECONDS
                    );
                }
            }
        } catch (Exception e) {
            log.error("Error adding message to batch: {}", e.getMessage(), e);
            // Nack the message if we can't even parse it
            BasicAcknowledgeablePubsubMessage originalMessage = 
                    message.getHeaders().get(GcpPubSubHeaders.ORIGINAL_MESSAGE, BasicAcknowledgeablePubsubMessage.class);
            if (originalMessage != null) {
                originalMessage.nack();
            }
        }
    }

    /**
     * Processes the accumulated batch of claim requests.
     * Must be called within synchronized(batchLock) block.
     */
    private void processBatch() {
        if (currentBatch.isEmpty()) {
            return;
        }
        
        List<BatchItem> batchToProcess = new ArrayList<>(currentBatch);
        currentBatch.clear();
        
        Instant batchStartTime = Instant.now();
        
        log.info("╔════════════════════════════════════════════════════════════════╗");
        log.info("║  BATCH PROCESSING STARTED                                      ║");
        log.info("║  Batch size: {} messages                                       ║", 
                String.format("%-47s", batchToProcess.size()));
        log.info("║  Timestamp: {}                              ║", 
                String.format("%-47s", batchStartTime));
        log.info("╚════════════════════════════════════════════════════════════════╝");
        
        // Process messages in parallel using thread pool
        ExecutorService executor = Executors.newFixedThreadPool(
                Math.min(batchToProcess.size(), 10));
        List<Future<ProcessingResult>> futures = new ArrayList<>();
        
        for (BatchItem item : batchToProcess) {
            Future<ProcessingResult> future = executor.submit(() -> processIndividualClaim(item));
            futures.add(future);
        }
        
        // Wait for all messages to complete and collect results
        int successCount = 0;
        int failureCount = 0;
        int claimedCount = 0;
        int notClaimedCount = 0;
        int processingCount = 0;
        int errorCount = 0;
        
        for (Future<ProcessingResult> future : futures) {
            try {
                ProcessingResult result = future.get();
                if (result.success) {
                    successCount++;
                    switch (result.response.getStatus()) {
                        case CLAIMED:
                            claimedCount++;
                            break;
                        case NOT_CLAIMED:
                            notClaimedCount++;
                            break;
                        case PROCESSING:
                            processingCount++;
                            break;
                        case ERROR:
                            errorCount++;
                            break;
                    }
                } else {
                    failureCount++;
                }
            } catch (Exception e) {
                log.error("Error processing message in batch: {}", e.getMessage());
                failureCount++;
            }
        }
        
        executor.shutdown();
        
        Duration batchDuration = Duration.between(batchStartTime, Instant.now());
        
        log.info("╔════════════════════════════════════════════════════════════════╗");
        log.info("║  BATCH PROCESSING COMPLETED                                    ║");
        log.info("╠════════════════════════════════════════════════════════════════╣");
        log.info("║  Total messages:     {}                                        ║", 
                String.format("%-45s", batchToProcess.size()));
        log.info("║  Successful (ACK):   {}                                        ║", 
                String.format("%-45s", successCount));
        log.info("║  Failed (NACK):      {}                                        ║", 
                String.format("%-45s", failureCount));
        log.info("║  Processing time:    {}ms                                      ║", 
                String.format("%-45s", batchDuration.toMillis()));
        log.info("╠════════════════════════════════════════════════════════════════╣");
        log.info("║  CLAIM STATUS BREAKDOWN:                                       ║");
        log.info("║    CLAIMED:          {}                                        ║", 
                String.format("%-45s", claimedCount));
        log.info("║    NOT_CLAIMED:      {}                                        ║", 
                String.format("%-45s", notClaimedCount));
        log.info("║    PROCESSING:       {}                                        ║", 
                String.format("%-45s", processingCount));
        log.info("║    ERROR:            {}                                        ║", 
                String.format("%-45s", errorCount));
        log.info("╚════════════════════════════════════════════════════════════════╝");
    }

    /**
     * Processes an individual claim within a batch.
     * Polls Netflix API for claim status and handles response accordingly.
     *
     * @param item The batch item containing claim request data
     * @return ProcessingResult indicating success/failure
     */
    private ProcessingResult processIndividualClaim(BatchItem item) {
        Instant startTime = Instant.now();
        
        try {
            log.info("► Processing claim: claimId={}, messageId={}, userId={}, attempt={}", 
                    item.request.getClaimId(), item.messageId, 
                    item.request.getUserId(), item.deliveryAttempt);
            
            ClaimResponse response;
            
            // Check if we should simulate intentional failure
            if (enableIntentionalFailure && Math.random() < intentionalFailureRate) {
                log.warn("⚠ INTENTIONAL FAILURE TRIGGERED for claimId={}, attempt={}", 
                        item.request.getClaimId(), item.deliveryAttempt);
                response = netflixApiService.simulateFailure(
                        item.request.getClaimId(), item.deliveryAttempt);
            } else {
                // Normal API call
                response = netflixApiService.pollClaimStatus(
                        item.request.getClaimId(), item.deliveryAttempt);
            }
            
            Duration processingTime = Duration.between(startTime, Instant.now());
            
            // Handle response based on status
            boolean shouldRetry = handleClaimResponse(item, response, processingTime);
            
            if (shouldRetry) {
                // NACK message to trigger retry
                log.warn("✗ NACK: claimId={}, status={}, attempt={} - Will retry", 
                        item.request.getClaimId(), response.getStatus(), item.deliveryAttempt);
                if (item.originalMessage != null) {
                    item.originalMessage.nack();
                }
                return new ProcessingResult(false, response);
            } else {
                // ACK message - processing complete
                log.info("✓ ACK: claimId={}, status={}, attempt={}, time={}ms", 
                        item.request.getClaimId(), response.getStatus(), 
                        item.deliveryAttempt, processingTime.toMillis());
                if (item.originalMessage != null) {
                    item.originalMessage.ack();
                }
                return new ProcessingResult(true, response);
            }
            
        } catch (Exception e) {
            log.error("✗ Exception processing claim: claimId={}, attempt={}, error={}", 
                    item.request.getClaimId(), item.deliveryAttempt, e.getMessage(), e);
            
            // NACK on exception to retry
            if (item.originalMessage != null) {
                item.originalMessage.nack();
            }
            
            return new ProcessingResult(false, null);
        }
    }

    /**
     * Handles the claim response from Netflix API.
     * Determines if message should be retried (NACK) or acknowledged (ACK).
     *
     * @param item The batch item
     * @param response The API response
     * @param processingTime Time taken to process
     * @return true if message should be retried (NACK), false if complete (ACK)
     */
    private boolean handleClaimResponse(BatchItem item, ClaimResponse response, Duration processingTime) {
        switch (response.getStatus()) {
            case CLAIMED:
                log.info("  → Claim ALREADY CLAIMED: claimId={}, no further action needed", 
                        item.request.getClaimId());
                return false; // ACK - claim is done
                
            case NOT_CLAIMED:
                log.info("  → Claim NOT YET CLAIMED: claimId={}, marking as complete", 
                        item.request.getClaimId());
                // In real scenario, you might trigger actual claim processing here
                return false; // ACK - ready for processing
                
            case PROCESSING:
                log.info("  → Claim CURRENTLY PROCESSING: claimId={}, will retry later", 
                        item.request.getClaimId());
                return true; // NACK - retry later
                
            case ERROR:
                log.warn("  → API ERROR: claimId={}, attempt={}, will retry", 
                        item.request.getClaimId(), item.deliveryAttempt);
                return true; // NACK - retry on error
                
            case NOT_FOUND:
                log.error("  → Claim NOT FOUND: claimId={}, sending to DLQ", 
                        item.request.getClaimId());
                return false; // ACK - no point retrying
                
            default:
                log.warn("  → Unknown status: claimId={}, status={}, will retry", 
                        item.request.getClaimId(), response.getStatus());
                return true; // NACK - retry on unknown status
        }
    }

    /**
     * Extracts the delivery attempt count from Pub/Sub message.
     */
    private int getDeliveryAttempt(BasicAcknowledgeablePubsubMessage message) {
        if (message != null && message.getPubsubMessage().getAttributesMap() != null) {
            String deliveryAttempt = message.getPubsubMessage().getAttributesMap()
                    .get("googclient_deliveryattempt");
            if (deliveryAttempt != null) {
                try {
                    return Integer.parseInt(deliveryAttempt);
                } catch (NumberFormatException e) {
                    log.warn("Failed to parse delivery attempt: {}", deliveryAttempt);
                }
            }
        }
        return 1;
    }

    /**
     * Forces processing of any pending messages in the current batch.
     */
    public void flush() {
        synchronized (batchLock) {
            if (!currentBatch.isEmpty()) {
                log.info("Flushing batch with {} pending messages", currentBatch.size());
                processBatch();
            }
        }
    }

    /**
     * Shutdown hook to process remaining messages gracefully.
     */
    @PreDestroy
    public void shutdown() {
        log.info("Shutting down BatchClaimConsumer");
        flush();
        scheduler.shutdown();
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Internal class to hold batch item data.
     */
    private static class BatchItem {
        final ClaimRequest request;
        final Message<String> message;
        final BasicAcknowledgeablePubsubMessage originalMessage;
        final String messageId;
        final int deliveryAttempt;

        BatchItem(ClaimRequest request, Message<String> message,
                  BasicAcknowledgeablePubsubMessage originalMessage,
                  String messageId, int deliveryAttempt) {
            this.request = request;
            this.message = message;
            this.originalMessage = originalMessage;
            this.messageId = messageId;
            this.deliveryAttempt = deliveryAttempt;
        }
    }

    /**
     * Internal class to hold processing result data.
     */
    private static class ProcessingResult {
        final boolean success;
        final ClaimResponse response;

        ProcessingResult(boolean success, ClaimResponse response) {
            this.success = success;
            this.response = response;
        }
    }
}
