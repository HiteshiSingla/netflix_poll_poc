package com.netflix.claim.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Request payload for claim polling messages.
 * This represents a claim ID that needs to be polled from Netflix API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClaimRequest {
    
    /**
     * Unique claim ID to poll status for
     */
    private String claimId;
    
    /**
     * User ID associated with the claim
     */
    private String userId;
    
    /**
     * Timestamp when the claim request was created
     */
    private Instant timestamp;
    
    /**
     * Additional metadata (e.g., source system, request ID)
     */
    private String metadata;
    
    /**
     * Priority level (HIGH, MEDIUM, LOW)
     */
    private String priority;
}
