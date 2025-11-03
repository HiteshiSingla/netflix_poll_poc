package com.netflix.claim.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Response from Netflix API when polling claim status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClaimResponse {
    
    /**
     * Claim ID that was polled
     */
    private String claimId;
    
    /**
     * Current status of the claim
     */
    private ClaimStatus status;
    
    /**
     * Detailed status message
     */
    private String message;
    
    /**
     * Timestamp when the status was retrieved
     */
    private Instant checkedAt;
    
    /**
     * Processing time in milliseconds
     */
    private long processingTimeMs;
    
    /**
     * Number of delivery attempts
     */
    private int deliveryAttempt;
}
