package com.netflix.claim.service;

import com.netflix.claim.model.ClaimResponse;
import com.netflix.claim.model.ClaimStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Random;

/**
 * Service to simulate Netflix API calls for claim status polling.
 * In production, this would make actual HTTP calls to Netflix API.
 */
@Slf4j
@Service
public class NetflixApiService {

    private final Random random = new Random();
    
    @Value("${netflix.api.failure-rate:0.3}")
    private double failureRate;
    
    @Value("${netflix.api.processing-rate:0.2}")
    private double processingRate;
    
    @Value("${netflix.api.claimed-rate:0.4}")
    private double claimedRate;

    /**
     * Polls Netflix API for claim status.
     * 
     * This simulates various scenarios:
     * - CLAIMED: Claim successfully processed (40% by default)
     * - NOT_CLAIMED: Claim not yet processed (10% by default)
     * - PROCESSING: Claim currently being processed (20% by default)
     * - ERROR: API error or timeout (30% by default)
     * 
     * @param claimId The claim ID to check
     * @param deliveryAttempt Current delivery attempt number
     * @return ClaimResponse with status and metadata
     */
    public ClaimResponse pollClaimStatus(String claimId, int deliveryAttempt) {
        long startTime = System.currentTimeMillis();
        
        log.info("Polling Netflix API for claimId: {}, attempt: {}", claimId, deliveryAttempt);
        
        try {
            // Simulate API latency (50-300ms)
            int latency = 50 + random.nextInt(250);
            Thread.sleep(latency);
            
            // Determine status based on configured probabilities
            double rand = random.nextDouble();
            ClaimStatus status;
            String message;
            
            if (rand < failureRate) {
                // Simulate API failure/error
                status = ClaimStatus.ERROR;
                message = "Netflix API error: Timeout or service unavailable";
                log.warn("Netflix API returned ERROR for claimId: {}", claimId);
            } else if (rand < failureRate + processingRate) {
                // Claim is still processing
                status = ClaimStatus.PROCESSING;
                message = "Claim is currently being processed";
                log.info("Netflix API returned PROCESSING for claimId: {}", claimId);
            } else if (rand < failureRate + processingRate + claimedRate) {
                // Claim successfully processed
                status = ClaimStatus.CLAIMED;
                message = "Claim has been successfully processed";
                log.info("Netflix API returned CLAIMED for claimId: {}", claimId);
            } else {
                // Claim not yet claimed
                status = ClaimStatus.NOT_CLAIMED;
                message = "Claim not yet processed";
                log.info("Netflix API returned NOT_CLAIMED for claimId: {}", claimId);
            }
            
            long processingTime = System.currentTimeMillis() - startTime;
            
            return ClaimResponse.builder()
                    .claimId(claimId)
                    .status(status)
                    .message(message)
                    .checkedAt(Instant.now())
                    .processingTimeMs(processingTime)
                    .deliveryAttempt(deliveryAttempt)
                    .build();
                    
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Thread interrupted while calling Netflix API for claimId: {}", claimId);
            
            return ClaimResponse.builder()
                    .claimId(claimId)
                    .status(ClaimStatus.ERROR)
                    .message("API call interrupted")
                    .checkedAt(Instant.now())
                    .processingTimeMs(System.currentTimeMillis() - startTime)
                    .deliveryAttempt(deliveryAttempt)
                    .build();
        }
    }
    
    /**
     * Simulates intentional failure for testing retry mechanism.
     * 
     * @param claimId The claim ID
     * @param deliveryAttempt Current delivery attempt
     * @return ClaimResponse with ERROR status
     */
    public ClaimResponse simulateFailure(String claimId, int deliveryAttempt) {
        log.warn("INTENTIONAL FAILURE: Simulating Netflix API failure for claimId: {}, attempt: {}", 
                claimId, deliveryAttempt);
        
        return ClaimResponse.builder()
                .claimId(claimId)
                .status(ClaimStatus.ERROR)
                .message("Intentional failure for testing retry mechanism")
                .checkedAt(Instant.now())
                .processingTimeMs(0)
                .deliveryAttempt(deliveryAttempt)
                .build();
    }
}
