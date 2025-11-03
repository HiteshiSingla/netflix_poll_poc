package com.netflix.claim.model;

/**
 * Enum representing the claim status returned by Netflix API.
 */
public enum ClaimStatus {
    /**
     * Claim has been successfully processed and claimed
     */
    CLAIMED,
    
    /**
     * Claim is not yet claimed/processed
     */
    NOT_CLAIMED,
    
    /**
     * Claim is currently being processed
     */
    PROCESSING,
    
    /**
     * Error occurred while checking claim status
     */
    ERROR,
    
    /**
     * Claim not found
     */
    NOT_FOUND
}
