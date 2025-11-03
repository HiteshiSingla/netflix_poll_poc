package com.netflix.claim.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import com.google.cloud.spring.pubsub.support.GcpPubSubHeaders;
import com.netflix.claim.model.ClaimRequest;
import com.netflix.claim.model.ClaimResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * Component responsible for handling incoming Pub/Sub messages.
 * Processes each message individually.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageHandler {

    private final NetflixApiService netflixApiService;
    private final ObjectMapper objectMapper;
    private int count = 0;
    
    @Value("${pubsub.processing.enable-intentional-failure:false}")
    private boolean enableIntentionalFailure;
    
    @Value("${pubsub.processing.intentional-failure-rate:0.5}")
    private double intentionalFailureRate;

    /**
     * Service activator that processes incoming messages.
     * Processes each message individually and acks/nacks accordingly.
     */
    @ServiceActivator(inputChannel = "claimPollInputChannel")
    public void handleMessage(Message<String> message) {
        Instant startTime = Instant.now();
        BasicAcknowledgeablePubsubMessage originalMessage = null;
        
        try {
            String payload = message.getPayload();
            ClaimRequest request = objectMapper.readValue(payload, ClaimRequest.class);
            
            originalMessage = message.getHeaders().get(GcpPubSubHeaders.ORIGINAL_MESSAGE, 
                    BasicAcknowledgeablePubsubMessage.class);
            
            String messageId = originalMessage != null ? 
                    originalMessage.getPubsubMessage().getMessageId() : "unknown";
            int deliveryAttempt = getDeliveryAttempt(originalMessage);
            
            log.info("► Processing claim: claimId={}, messageId={}, userId={}, attempt={}",
                    request.getClaimId(), messageId, request.getUserId(), deliveryAttempt);
            
            ClaimResponse response;
            
            // Check if we should simulate intentional failure
            if (enableIntentionalFailure && Math.random() < intentionalFailureRate) {
                log.warn("⚠ INTENTIONAL FAILURE TRIGGERED for claimId={}, attempt={}", 
                        request.getClaimId(), deliveryAttempt);
                response = netflixApiService.simulateFailure(
                        request.getClaimId(), deliveryAttempt);
            } else {
                // Normal API call
                response = netflixApiService.pollClaimStatus(
                        request.getClaimId(), deliveryAttempt);
            }
            
            Duration processingTime = Duration.between(startTime, Instant.now());
            
            // Handle response based on status
            boolean shouldRetry = handleClaimResponse(request, response, deliveryAttempt);
            
            if (shouldRetry) {
                // NACK message to trigger retry
                log.warn("✗ NACK: claimId={}, status={}, attempt={} - Will retry", 
                        request.getClaimId(), response.getStatus(), deliveryAttempt);
                if (originalMessage != null) {
                    originalMessage.nack();
                }
            } else {
                // ACK message - processing complete
                log.info("✓ ACK: claimId={}, status={}, attempt={}, time={}ms", 
                        request.getClaimId(), response.getStatus(), 
                        deliveryAttempt, processingTime.toMillis());
                if (originalMessage != null) {
                    originalMessage.ack();
                }
            }
            
        } catch (Exception e) {
            log.error("✗ Exception processing message: error={}", e.getMessage(), e);
            
            // NACK on exception to retry
            if (originalMessage != null) {
                originalMessage.nack();
            }
        }
    }

    /**
     * Handles the claim response from Netflix API.
     * Determines if message should be retried (NACK) or acknowledged (ACK).
     *
     * @param request The claim request
     * @param response The API response
     * @param deliveryAttempt Current delivery attempt number
     * @return true if message should be retried (NACK), false if complete (ACK)
     */
    private boolean handleClaimResponse(ClaimRequest request, ClaimResponse response, int deliveryAttempt) {
        switch (response.getStatus()) {
            case CLAIMED:
                log.info("  → Claim ALREADY CLAIMED: claimId={}, no further action needed", 
                        request.getClaimId());
                return false; // ACK - claim is done
                
            case NOT_CLAIMED:
                log.info("  → Claim NOT YET CLAIMED: claimId={}, marking as complete", 
                        request.getClaimId());
                return false; // ACK - ready for processing
                
            case PROCESSING:
                log.info("  → Claim CURRENTLY PROCESSING: claimId={}, will retry later", 
                        request.getClaimId());
                return true; // NACK - retry later
                
            case ERROR:
                log.warn("  → API ERROR: claimId={}, attempt={}, will retry", 
                        request.getClaimId(), deliveryAttempt);
                return true; // NACK - retry on error
                
            case NOT_FOUND:
                log.error("  → Claim NOT FOUND: claimId={}, sending to DLQ", 
                        request.getClaimId());
                return false; // ACK - no point retrying
                
            default:
                log.warn("  → Unknown status: claimId={}, status={}, will retry", 
                        request.getClaimId(), response.getStatus());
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

    public void processTest(Message<String> message){
        try {
            count++;
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            String formattedTime = LocalDateTime.now().format(formatter);
            System.out.println("Time: " + formattedTime);
            String payload = message.getPayload();
            ClaimRequest request = objectMapper.readValue(payload, ClaimRequest.class);
            String  claimId = request.getClaimId();
            System.out.println("Processing test for claimId=" + claimId);
            if (count == 3) {
                Objects.requireNonNull(message.getHeaders().get(GcpPubSubHeaders.ORIGINAL_MESSAGE,
                        BasicAcknowledgeablePubsubMessage.class)).ack();
            }
        } catch (Exception e) {
            System.out.println("Exception in processTest: " + e.getMessage());
        }
    }
}
