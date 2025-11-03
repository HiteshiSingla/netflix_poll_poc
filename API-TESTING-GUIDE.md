# API Testing Guide

Comprehensive guide for testing the Netflix Claim Poll POC APIs.

## Base URL

```
http://localhost:8080
```

## API Endpoints

### 1. Health Check

**Endpoint:** `GET /api/claims/health`

**Purpose:** Verify application is running

**cURL:**
```bash
curl http://localhost:8080/api/claims/health
```

**Response:**
```json
{
  "status": "UP",
  "service": "netflix-claim-poll-poc",
  "description": "Netflix Claim Polling with Pub/Sub Individual Message Processing"
}
```

---

### 2. Service Information

**Endpoint:** `GET /api/claims/info`

**Purpose:** Get service details and features

**cURL:**
```bash
curl http://localhost:8080/api/claims/info
```

**Response:**
```json
{
  "service": "Netflix Claim Poll POC",
  "version": "1.0.0",
  "description": "Testing intentional failures with Pub/Sub retries",
  "features": {
    "publisher": "Synchronous, one message at a time",
    "consumer": "Individual message processing - processes each message independently",
    "scaling": "Supports multiple consumer instances for horizontal scaling",
    "retry": "Automatic retries via Pub/Sub subscription policy",
    "dead-letter": "Messages sent to DLQ after max attempts"
  }
}
```

---

### 3. Publish Single Claim

**Endpoint:** `POST /api/claims/publish`

**Purpose:** Publish a single claim poll request

**Headers:**
- `Content-Type: application/json`

**Request Body:**
```json
{
  "claimId": "CLAIM-12345",
  "userId": "USER-67890",
  "metadata": "Optional metadata"
}
```

**cURL:**
```bash
curl -X POST http://localhost:8080/api/claims/publish \
  -H "Content-Type: application/json" \
  -d '{
    "claimId": "CLAIM-12345",
    "userId": "USER-67890",
    "metadata": "Test claim from API"
  }'
```

**Response:**
```json
{
  "status": "success",
  "claimId": "CLAIM-12345",
  "messageId": "1234567890",
  "message": "Claim poll request published successfully"
}
```

**Auto-generated Claim ID:**
```bash
# If you don't provide claimId, one will be generated
curl -X POST http://localhost:8080/api/claims/publish \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "USER-67890",
    "metadata": "Auto-generated claim ID"
  }'
```

---

### 4. Publish Batch Claims

**Endpoint:** `POST /api/claims/publish/batch`

**Purpose:** Publish multiple claim poll requests at once

**Query Parameters:**
- `count` (optional, default: 10): Number of claims to publish
- `userId` (optional, default: USER-DEFAULT): User ID for all claims

**cURL - Publish 10 claims:**
```bash
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=10&userId=USER-TEST"
```

**cURL - Publish 50 claims:**
```bash
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=50&userId=USER-BATCH-50"
```

**cURL - Publish 100 claims:**
```bash
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=100&userId=USER-BATCH-100"
```

**Response:**
```json
{
  "status": "completed",
  "totalRequested": 50,
  "successCount": 50,
  "failCount": 0,
  "message": "Published 50/50 claim poll requests"
}
```

---

## Testing Scenarios

### Scenario 1: Basic Functionality Test

**Objective:** Verify application works correctly

```bash
# 1. Check health
curl http://localhost:8080/api/claims/health

# 2. Publish single message
curl -X POST http://localhost:8080/api/claims/publish \
  -H "Content-Type: application/json" \
  -d '{"userId":"TEST-001","metadata":"Basic test"}'

# 3. Check logs for processing
```

**Expected:**
- Health check returns UP
- Message published successfully
- Consumer logs show message processed
- Message ACKed (if successful) or NACKed (if failed)

---

### Scenario 2: Multiple Consumer Test (Horizontal Scaling)

**Objective:** Verify message distribution across multiple consumers

```bash
# Start first consumer
mvn spring-boot:run

# In another terminal, start second consumer on different port
SERVER_PORT=8081 mvn spring-boot:run

# Publish messages
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=30&userId=SCALING-TEST"
```

**Expected:**
- Messages distributed across both consumer instances
- Check logs on both terminals to see distribution
- Each consumer processes approximately half the messages
- Total throughput increases with multiple consumers

---

### Scenario 3: Retry Mechanism Test

**Objective:** Test intentional failures and retries

**Step 1: Enable intentional failures (50% rate)**
```bash
# Set in environment or restart with:
export ENABLE_INTENTIONAL_FAILURE=true
export INTENTIONAL_FAILURE_RATE=0.5
```

**Step 2: Publish messages**
```bash
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=20&userId=RETRY-TEST"
```

**Expected:**
- ~50% messages succeed (ACK) on first attempt
- ~50% messages fail (NACK) and retry
- Check logs for delivery attempt numbers (1, 2, 3, etc.)
- Failed messages retry after 2 minutes (min retry delay)

**Step 3: Monitor retries**
```bash
# Watch logs for retry attempts
tail -f logs/application.log | grep "attempt="

# Expected log entries:
# attempt=1 (immediate)
# attempt=2 (after 2 minutes)
# attempt=3 (after ~2.4 minutes)
# attempt=4 (after ~2.8 minutes)
# attempt=5 (after 3 minutes)
```

---

### Scenario 4: High Failure Rate Test

**Objective:** Test system behavior under high failure rate

**Step 1: Set high failure rate**
```bash
export ENABLE_INTENTIONAL_FAILURE=true
export INTENTIONAL_FAILURE_RATE=0.9
```

**Step 2: Publish messages**
```bash
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=30&userId=HIGH-FAIL-TEST"
```

**Expected:**
- 90% of messages fail and retry
- Multiple retry attempts visible in logs
- After 5 failed attempts, messages go to Dead Letter Queue
- Check DLQ after ~15 minutes (2m + 2m + 2.5m + 3m + 3m ≈ 12.5m + processing)

**Step 3: Check DLQ**
```bash
gcloud pubsub subscriptions pull netflix-claim-poll-dl-sub \
  --limit=10 \
  --auto-ack \
  --project=${GCP_PROJECT_ID}
```

---

### Scenario 5: Load Testing

**Objective:** Test system performance under load

**Test 1: Sequential Publishing**
```bash
# Publish 100 messages sequentially
time curl -X POST "http://localhost:8080/api/claims/publish/batch?count=100&userId=LOAD-TEST-SEQ"
```

**Test 2: Parallel Publishing**
```bash
# Publish 5 batches of 20 in parallel
for i in {1..5}; do
  curl -X POST "http://localhost:8080/api/claims/publish/batch?count=20&userId=LOAD-TEST-$i" &
done
wait
```

**Test 3: Continuous Publishing**
```bash
# Publish continuously for 5 minutes
END_TIME=$(($(date +%s) + 300))
COUNT=0
while [ $(date +%s) -lt $END_TIME ]; do
  curl -X POST http://localhost:8080/api/claims/publish \
    -H "Content-Type: application/json" \
    -d "{\"userId\":\"CONTINUOUS-$COUNT\"}" > /dev/null 2>&1
  ((COUNT++))
  sleep 0.1
done
echo "Published $COUNT messages"
```

**Expected:**
- All messages published successfully
- Batch processing handles messages efficiently
- No memory leaks or performance degradation
- Monitor CPU and memory usage

---

### Scenario 6: Netflix API Status Distribution

**Objective:** Test different Netflix API response scenarios

**Configuration:**
```yaml
# In application.yml:
netflix:
  api:
    claimed-rate: 0.4      # 40% already claimed
    processing-rate: 0.2   # 20% currently processing
    failure-rate: 0.3      # 30% API error
    # Remaining 10% = NOT_CLAIMED
```

**Test:**
```bash
# Disable intentional failures to see natural API responses
export ENABLE_INTENTIONAL_FAILURE=false

# Publish messages
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=50&userId=API-TEST"
```

**Expected Distribution (approximate):**
- 20 messages: CLAIMED (ACK)
- 5 messages: NOT_CLAIMED (ACK)
- 10 messages: PROCESSING (NACK, will retry)
- 15 messages: ERROR (NACK, will retry)

**Check batch summary logs:**
```
CLAIM STATUS BREAKDOWN:
  CLAIMED:          ~20
  NOT_CLAIMED:      ~5
  PROCESSING:       ~10
  ERROR:            ~15
```

---

## Advanced Testing with Postman

### Import Collection

Create a Postman collection with these requests:

**1. Health Check**
- Method: GET
- URL: `http://localhost:8080/api/claims/health`

**2. Publish Single Claim**
- Method: POST
- URL: `http://localhost:8080/api/claims/publish`
- Headers: `Content-Type: application/json`
- Body:
```json
{
  "claimId": "{{$randomUUID}}",
  "userId": "{{$randomEmail}}",
  "metadata": "Postman test"
}
```

**3. Publish Batch**
- Method: POST
- URL: `http://localhost:8080/api/claims/publish/batch?count=20&userId=POSTMAN-USER`

### Postman Collection Runner

Use Collection Runner to:
1. Run 100 iterations of "Publish Single Claim"
2. Delay 100ms between requests
3. Export results for analysis

---

## Monitoring API Performance

### Using Apache Bench (ab)

```bash
# Test health endpoint
ab -n 1000 -c 10 http://localhost:8080/api/claims/health

# Test publish endpoint (requires POST data)
echo '{"userId":"AB-TEST"}' > request.json
ab -n 100 -c 5 -p request.json -T application/json \
  http://localhost:8080/api/claims/publish
```

### Using Artillery

```yaml
# artillery.yml
config:
  target: "http://localhost:8080"
  phases:
    - duration: 60
      arrivalRate: 5
scenarios:
  - name: "Publish claims"
    flow:
      - post:
          url: "/api/claims/publish"
          json:
            userId: "ARTILLERY-TEST"
            metadata: "Load test"
```

```bash
artillery run artillery.yml
```

---

## Validation Checklist

After running tests, verify:

- [ ] All health checks return 200 OK
- [ ] Messages successfully published to Pub/Sub
- [ ] Consumer processes messages in batches
- [ ] Intentional failures trigger NACKs
- [ ] Retry attempts increment correctly (1→2→3→4→5)
- [ ] Failed messages reach DLQ after max attempts
- [ ] Batch processing completes within expected time
- [ ] No exceptions in application logs (except intentional failures)
- [ ] GCP Console shows message flow metrics
- [ ] Dead Letter Queue receives failed messages

---

## Common Issues

### Issue: 401 Unauthorized

**Cause:** GCP authentication not configured

**Solution:**
```bash
gcloud auth application-default login
```

### Issue: 404 Topic not found

**Cause:** Pub/Sub topic doesn't exist

**Solution:**
```bash
gcloud pubsub topics create netflix-claim-poll --project=${GCP_PROJECT_ID}
```

### Issue: Messages not being consumed

**Cause:** Subscription not created or misconfigured

**Solution:**
```bash
gcloud pubsub subscriptions describe netflix-claim-poll-sub --project=${GCP_PROJECT_ID}
```

### Issue: Connection refused

**Cause:** Application not running

**Solution:**
```bash
mvn spring-boot:run
```

---

## Log Analysis

### Find successful messages
```bash
grep "✓ ACK" logs/application.log | wc -l
```

### Find failed messages
```bash
grep "✗ NACK" logs/application.log | wc -l
```

### Find retry attempts
```bash
grep "attempt=2" logs/application.log
grep "attempt=3" logs/application.log
grep "attempt=4" logs/application.log
grep "attempt=5" logs/application.log
```

### Find intentional failures
```bash
grep "INTENTIONAL FAILURE" logs/application.log | wc -l
```

### Count batch processing events
```bash
grep "BATCH PROCESSING COMPLETED" logs/application.log | wc -l
```

---

## Quick Test Script

```bash
#!/bin/bash
# quick-test.sh

echo "=== Netflix Claim Poll POC - Quick Test ==="

echo "1. Health Check..."
curl -s http://localhost:8080/api/claims/health | jq

echo -e "\n2. Publishing 5 messages..."
curl -s -X POST "http://localhost:8080/api/claims/publish/batch?count=5&userId=QUICK-TEST" | jq

echo -e "\n3. Wait 10 seconds for processing..."
sleep 10

echo -e "\n4. Check DLQ (should be empty if no failures)..."
gcloud pubsub subscriptions pull netflix-claim-poll-dl-sub \
  --limit=5 \
  --project=${GCP_PROJECT_ID} 2>/dev/null || echo "No messages in DLQ"

echo -e "\n=== Test Complete ==="
```

Make executable and run:
```bash
chmod +x quick-test.sh
./quick-test.sh
```

---

## Summary

This guide covers:
✅ All API endpoints with examples
✅ Multiple testing scenarios (basic, batch, retry, load)
✅ Expected behaviors and outcomes
✅ Monitoring and validation techniques
✅ Troubleshooting common issues
✅ Performance testing approaches

**Next Steps:**
1. Run through basic scenarios
2. Test retry mechanism with intentional failures
3. Monitor batch processing behavior
4. Verify DLQ functionality
5. Conduct load testing

Happy Testing! 🚀
