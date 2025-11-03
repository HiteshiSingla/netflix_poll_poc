# Architecture & Explanation

Complete explanation of the Netflix Claim Poll POC architecture, business logic, and retry mechanism.

## 🎯 Business Use Case

### Problem Statement
You need to poll Netflix API to check the claim status for various claim IDs. The process involves:

1. **Receiving claim requests** from users/systems
2. **Polling Netflix API** to check if claims are processed
3. **Handling various states**: CLAIMED, NOT_CLAIMED, PROCESSING, ERROR
4. **Retrying failed requests** automatically
5. **Managing failed claims** after max retry attempts

### Why Pub/Sub with Batch Processing?

**Publisher Side (Synchronous)**:
- Claims come in one at a time from different sources
- Each claim needs immediate confirmation of submission
- REST API provides synchronous acknowledgment

**Consumer Side (Batch)**:
- Polling Netflix API for individual claims is inefficient
- Batch processing reduces API overhead
- Better throughput when processing multiple claims
- Easier to handle transient failures with retries

---

## 🏗️ Architecture Components

### 1. REST API Layer (Publisher)

**Location**: `ClaimController.java`

**Responsibility**: Accept claim poll requests via HTTP

**Key Features**:
- Synchronous publishing to ensure caller knows message was accepted
- Single claim endpoint: `/api/claims/publish`
- Batch claim endpoint: `/api/claims/publish/batch`
- Each message published individually (not batched on publish side)

**Example Flow**:
```
Client → POST /api/claims/publish → ClaimPublisher → Pub/Sub Topic → Response
```

**Code Snippet**:
```java
@PostMapping("/publish")
public CompletableFuture<ResponseEntity<Map<String, Object>>> publishClaim(
        @RequestBody ClaimPublishRequest request) {
    return claimPublisher.publishClaimRequest(
        request.getClaimId(), 
        request.getUserId(), 
        request.getMetadata()
    );
}
```

---

### 2. Pub/Sub Publisher Service

**Location**: `ClaimPublisher.java`

**Responsibility**: Publish claim requests to Google Pub/Sub topic

**Key Features**:
- Uses `PubSubTemplate` from Spring Cloud GCP
- Converts Java objects to JSON
- Returns CompletableFuture for async confirmation
- Each publish is independent and synchronous

**Message Format**:
```json
{
  "claimId": "CLAIM-12345",
  "userId": "USER-67890",
  "timestamp": "2024-01-15T10:30:00Z",
  "metadata": "Additional info",
  "priority": "MEDIUM"
}
```

---

### 3. Google Cloud Pub/Sub

**Topic**: `netflix-claim-poll`

**Subscription**: `netflix-claim-poll-sub`

**Configuration**:
```yaml
Ack Deadline: 120 seconds (2 minutes)
Min Retry Delay: 2 minutes
Max Retry Delay: 3 minutes
Max Delivery Attempts: 5
Message Expiration: 10 minutes
Dead Letter Topic: netflix-claim-poll-dl
```

**Retry Behavior**:
- Attempt 1: Immediate (0 seconds)
- Attempt 2: After 2 minutes (min delay)
- Attempt 3: After ~2.4 minutes (exponential backoff)
- Attempt 4: After ~2.8 minutes
- Attempt 5: After 3 minutes (max delay)
- After 5th failure → Dead Letter Queue

**Why These Settings?**:
- **2m ack deadline**: Enough time for batch processing
- **2m min retry**: Gives Netflix API time to process claims
- **3m max retry**: Prevents excessive delays
- **5 attempts**: Balances persistence with resource usage
- **10m expiration**: Claims older than this are likely stale

---

### 4. Batch Consumer Service

**Location**: `BatchClaimConsumer.java`

**Responsibility**: Accumulate and process messages in batches

**How Batching Works**:

```
Messages arrive → Accumulator → Batch full OR timeout → Process batch
                                                            ↓
                                    ┌───────────────────────┴────────────────────────┐
                                    │                                                 │
                              Thread Pool                                      Thread Pool
                                Message 1 → Netflix API → ACK/NACK          Message 2 → ...
```

**Batch Triggers**:
1. **Size trigger**: When batch reaches 50 messages (configurable)
2. **Time trigger**: After 5 seconds (configurable)

**Parallel Processing**:
- Each message in batch processed in parallel
- Thread pool sized based on batch size (max 10 threads)
- Efficient use of CPU and network resources

**Code Flow**:
```java
public void addMessageToBatch(Message<String> message) {
    synchronized (batchLock) {
        currentBatch.add(message);
        
        if (currentBatch.size() >= batchSize) {
            processBatch(); // Size trigger
        } else {
            scheduleBatchTimeout(); // Time trigger
        }
    }
}
```

---

### 5. Netflix API Service (Mock)

**Location**: `NetflixApiService.java`

**Responsibility**: Simulate Netflix API calls

**Response Distribution** (configurable):
- 40% → CLAIMED (already processed)
- 20% → PROCESSING (still being processed)
- 30% → ERROR (API failure/timeout)
- 10% → NOT_CLAIMED (ready for processing)

**Real Implementation**:
```java
// In production, this would be:
@Service
public class NetflixApiService {
    
    private final RestTemplate restTemplate;
    
    public ClaimResponse pollClaimStatus(String claimId, int attempt) {
        String url = "https://netflix.api.com/v1/claims/" + claimId;
        
        try {
            NetflixApiResponse response = restTemplate.getForObject(
                url, 
                NetflixApiResponse.class
            );
            
            return ClaimResponse.builder()
                .claimId(claimId)
                .status(response.getStatus())
                .message(response.getMessage())
                .build();
                
        } catch (Exception e) {
            return ClaimResponse.builder()
                .claimId(claimId)
                .status(ClaimStatus.ERROR)
                .message(e.getMessage())
                .build();
        }
    }
}
```

---

### 6. Message Processing Logic

**Location**: `BatchClaimConsumer.processIndividualClaim()`

**Decision Tree**:

```
Receive Message
    │
    ├─> Intentional Failure Enabled?
    │   ├─> Yes → Random failure? → ERROR → NACK (retry)
    │   └─> No → Continue
    │
    ├─> Poll Netflix API
    │
    ├─> Status = CLAIMED?
    │   └─> Yes → ACK (done, no action needed)
    │
    ├─> Status = NOT_CLAIMED?
    │   └─> Yes → ACK (ready to process claim)
    │
    ├─> Status = PROCESSING?
    │   └─> Yes → NACK (retry later)
    │
    ├─> Status = ERROR?
    │   └─> Yes → NACK (retry on failure)
    │
    └─> Status = NOT_FOUND?
        └─> Yes → ACK (invalid claim, no retry)
```

**Code Implementation**:
```java
private boolean handleClaimResponse(ClaimResponse response) {
    switch (response.getStatus()) {
        case CLAIMED:
            log.info("Claim already processed");
            return false; // ACK
            
        case NOT_CLAIMED:
            log.info("Claim ready for processing");
            // In production: trigger claim processing
            return false; // ACK
            
        case PROCESSING:
            log.info("Claim still processing, retry later");
            return true; // NACK - retry
            
        case ERROR:
            log.warn("API error, will retry");
            return true; // NACK - retry
            
        case NOT_FOUND:
            log.error("Claim not found, no retry");
            return false; // ACK - don't retry
    }
}
```

---

### 7. ACK/NACK Mechanism

**Manual Acknowledgment Mode**:
```java
// In PubSubConfig.java
adapter.setAckMode(AckMode.MANUAL);
```

**Why Manual?**:
- Full control over when to acknowledge messages
- Can decide based on business logic (status)
- Prevent message loss on failures
- Enable selective retry behavior

**ACK (Acknowledge)**:
```java
originalMessage.ack(); // Message processed successfully
// Message removed from subscription
// Will not be redelivered
```

**NACK (Negative Acknowledge)**:
```java
originalMessage.nack(); // Message processing failed
// Message returns to subscription
// Will be redelivered after retry delay
// Delivery attempt counter incremented
```

---

## 🔄 Complete Message Flow

### Scenario 1: Successful Processing (No Retries)

```
1. API Request
   POST /api/claims/publish {"claimId": "C-123", "userId": "U-456"}
   
2. Publisher
   ClaimPublisher → PubSubTemplate.publish() → Pub/Sub Topic
   Response: {"messageId": "msg-789"}
   
3. Subscription
   Message pulled by subscriber
   Delivery Attempt = 1
   
4. Batch Consumer
   Message added to batch
   Batch timeout triggers (5s)
   
5. Netflix API Call
   NetflixApiService.pollClaimStatus("C-123", 1)
   Response: CLAIMED
   
6. Acknowledgment
   Message.ack() → Message removed from subscription
   
7. Log Output
   ✓ ACK: claimId=C-123, status=CLAIMED, attempt=1, time=245ms
```

---

### Scenario 2: Processing with Retries (Transient Failure)

```
1. API Request (same as above)

2-4. Same as Scenario 1

5. Netflix API Call (Attempt 1)
   NetflixApiService.pollClaimStatus("C-123", 1)
   Response: PROCESSING
   
6. NACK
   Message.nack() → Message stays in subscription
   
7. Wait 2 minutes (min retry delay)

8. Redelivery (Attempt 2)
   Message pulled again
   Delivery Attempt = 2
   
9. Netflix API Call (Attempt 2)
   NetflixApiService.pollClaimStatus("C-123", 2)
   Response: CLAIMED
   
10. ACK
    Message.ack() → Message removed
    
11. Log Output
    Attempt 1: ✗ NACK: claimId=C-123, status=PROCESSING, attempt=1
    Attempt 2: ✓ ACK: claimId=C-123, status=CLAIMED, attempt=2
```

---

### Scenario 3: Permanent Failure → Dead Letter Queue

```
1-4. Same as above

5-6. Attempt 1 → ERROR → NACK (wait 2m)

7-8. Attempt 2 → ERROR → NACK (wait ~2.4m)

9-10. Attempt 3 → ERROR → NACK (wait ~2.8m)

11-12. Attempt 4 → ERROR → NACK (wait 3m)

13-14. Attempt 5 → ERROR → NACK

15. Max Attempts Reached
    Message sent to Dead Letter Topic: netflix-claim-poll-dl
    
16. DLQ Subscription
    Message available in netflix-claim-poll-dl-sub
    Can be manually inspected/processed
    
17. Total Time
    ~12-15 minutes (2m + 2.4m + 2.8m + 3m + 3m + processing)
```

---

## 🎛️ Configuration Tuning

### For Fast Testing (Quick Feedback)

```yaml
pubsub:
  processing:
    batch-size: 5              # Small batches
    batch-timeout-ms: 2000     # 2 second timeout
    enable-intentional-failure: true
    intentional-failure-rate: 0.5  # 50% fail
```

**GCP Subscription**:
```bash
--ack-deadline=30
--min-retry-delay=30s
--max-retry-delay=1m
--max-delivery-attempts=3
```

**Result**: See retries within 2-3 minutes

---

### For Production (Reliable Processing)

```yaml
pubsub:
  processing:
    batch-size: 100            # Larger batches
    batch-timeout-ms: 10000    # 10 second timeout
    enable-intentional-failure: false
    intentional-failure-rate: 0.0
```

**GCP Subscription**:
```bash
--ack-deadline=120
--min-retry-delay=5m
--max-retry-delay=30m
--max-delivery-attempts=10
```

**Result**: Efficient batching, reasonable retry intervals

---

## 📊 Monitoring & Observability

### Application Logs

**Batch Processing Summary**:
```
╔════════════════════════════════════════════════════════════════╗
║  BATCH PROCESSING COMPLETED                                    ║
╠════════════════════════════════════════════════════════════════╣
║  Total messages:     50                                        ║
║  Successful (ACK):   35                                        ║
║  Failed (NACK):      15                                        ║
║  Processing time:    3842ms                                    ║
╠════════════════════════════════════════════════════════════════╣
║  CLAIM STATUS BREAKDOWN:                                       ║
║    CLAIMED:          20                                        ║
║    NOT_CLAIMED:      5                                         ║
║    PROCESSING:       10                                        ║
║    ERROR:            15                                        ║
╚════════════════════════════════════════════════════════════════╝
```

### GCP Console Metrics

**Subscription Metrics**:
- Unacknowledged messages count
- Oldest unacknowledged message age
- Delivery attempts distribution (histogram)
- ACK/NACK rate
- Dead letter queue message count

**Topic Metrics**:
- Publish request count
- Publish latency
- Message size distribution

---

## 🧪 Testing Strategy

### 1. Unit Testing
- Test individual components (NetflixApiService, BatchClaimConsumer)
- Mock Pub/Sub interactions
- Verify ACK/NACK logic

### 2. Integration Testing
- Test with actual Pub/Sub (dev environment)
- Verify end-to-end flow
- Test retry behavior

### 3. Load Testing
- Publish 1000+ messages
- Monitor batch processing efficiency
- Check for memory leaks

### 4. Chaos Testing
- Intentional failures enabled
- High failure rates (70-90%)
- Verify retry mechanism and DLQ behavior

---

## 🚀 Production Readiness Checklist

- [ ] Replace mock Netflix API with real HTTP client
- [ ] Add proper error handling and logging
- [ ] Implement circuit breaker for Netflix API
- [ ] Add metrics (Prometheus/Micrometer)
- [ ] Set up monitoring dashboards (Grafana)
- [ ] Configure alerting (high DLQ count, processing delays)
- [ ] Add database persistence for claim status
- [ ] Implement idempotency handling
- [ ] Add authentication/authorization
- [ ] Configure proper retry intervals for production
- [ ] Set up horizontal scaling (multiple consumer instances)
- [ ] Add graceful shutdown handling
- [ ] Implement health checks for dependencies
- [ ] Add distributed tracing (Cloud Trace/Jaeger)

---

## 💡 Key Takeaways

1. **Separation of Concerns**: Publisher (sync) vs Consumer (batch) serves different needs
2. **Manual ACK Control**: Essential for business logic-driven retry decisions
3. **Batch Processing**: Improves throughput and resource utilization
4. **Retry Configuration**: Balance between persistence and resource usage
5. **Dead Letter Queue**: Prevents infinite loops and enables manual intervention
6. **Monitoring**: Critical for production observability
7. **Testing**: Intentional failures validate retry behavior before production

---

## 📚 Further Reading

- [Google Pub/Sub Best Practices](https://cloud.google.com/pubsub/docs/best-practices)
- [Spring Cloud GCP Pub/Sub Documentation](https://cloud.spring.io/spring-cloud-static/spring-cloud-gcp/current/reference/html/#cloud-pubsub)
- [Retry Patterns in Microservices](https://docs.microsoft.com/en-us/azure/architecture/patterns/retry)
- [Circuit Breaker Pattern](https://martinfowler.com/bliki/CircuitBreaker.html)

---

**Document Version**: 1.0  
**Last Updated**: 2024-01-15  
**Author**: Netflix Claim Poll POC Team
