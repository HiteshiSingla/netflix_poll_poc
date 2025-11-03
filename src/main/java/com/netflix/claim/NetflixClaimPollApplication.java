package com.netflix.claim;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Netflix Claim Poll POC Application.
 * 
 * This application demonstrates:
 * 1. Publishing claim poll requests to Google Pub/Sub (synchronously, one at a time)
 * 2. Consuming messages in BATCH mode for efficient processing
 * 3. Polling Netflix API for claim status
 * 4. Handling intentional failures to test retry mechanism
 * 5. Automatic retries with exponential backoff
 * 6. Dead Letter Queue for failed messages after max attempts
 * 
 * Topic: netflix-claim-poll
 * Subscription: netflix-claim-poll-sub
 * DLQ Topic: netflix-claim-poll-dl
 * 
 * Retry Configuration (set on subscription):
 * - Ack Deadline: 2 minutes
 * - Min Retry Delay: 2 minutes
 * - Max Retry Delay: 3 minutes
 * - Max Delivery Attempts: 5
 * - Message Expiration: 10 minutes
 */
@Slf4j
@SpringBootApplication
public class NetflixClaimPollApplication {

    public static void main(String[] args) {
        log.info("╔══════════════════════════════════════════════════════════════════╗");
        log.info("║                                                                  ║");
        log.info("║        Netflix Claim Poll POC with Google Pub/Sub                ║");
        log.info("║                                                                  ║");
        log.info("║  Testing: Intentional Failures & Retry Mechanism                ║");
        log.info("║                                                                  ║");
        log.info("╚══════════════════════════════════════════════════════════════════╝");
        
        SpringApplication.run(NetflixClaimPollApplication.class, args);
        
        log.info("Application started successfully!");
        log.info("Publisher API: POST http://localhost:8080/api/claims/publish");
        log.info("Batch API: POST http://localhost:8080/api/claims/publish/batch?count=10");
        log.info("Health: GET http://localhost:8080/api/claims/health");
    }
}
