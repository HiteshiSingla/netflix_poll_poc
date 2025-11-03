# Netflix Claim Poll POC with Google Pub/Sub

A comprehensive proof-of-concept for testing **intentional failures** and **retry mechanisms** using Google Cloud Pub/Sub with batch processing.

## 🎯 Project Overview

This application demonstrates:
- ✅ **Synchronous Publishing**: Publish claim poll requests one at a time via REST API
- ✅ **Batch Consumption**: Consumer reads and processes messages in batches for efficiency
- ✅ **Netflix API Polling**: Simulates polling Netflix API for claim status
- ✅ **Intentional Failures**: Configurable failure rate to test retry behavior
- ✅ **Automatic Retries**: Pub/Sub handles retries with exponential backoff
- ✅ **Dead Letter Queue**: Failed messages after max attempts go to DLQ
- ✅ **Delivery Attempt Tracking**: Monitor retry attempts for each message

## 🏗️ Architecture

```
┌─────────────┐         ┌──────────────────┐         ┌─────────────────┐
│   REST API  │ ──────> │  Pub/Sub Topic   │ ──────> │   Subscription  │
│  (Publish)  │  Sync   │ netflix-claim-   │  Batch  │  (Consumer)     │
│             │  1-by-1 │      poll        │  Mode   │                 │
└─────────────┘         └──────────────────┘         └─────────────────┘
                                                              │
                                                              ├─> Batch Processor
                                                              │   (50 msgs/batch)
                                                              │
                                                              ├─> Netflix API
                                                              │   (Claim Status)
                                                              │
                                                              ├─> ACK (Success)
                                                              │
                                                              └─> NACK (Retry)
                                                                   │
                                                                   ├─> Retry 1 (2m)
                                                                   ├─> Retry 2 (2m)
                                                                   ├─> Retry 3 (2.5m)
                                                                   ├─> Retry 4 (3m)
                                                                   └─> DLQ (After 5 attempts)
```

## 📋 Prerequisites

1. **Java 11** installed
2. **Maven 3.6+** installed
3. **Google Cloud Platform** account
4. **gcloud CLI** installed and authenticated
5. **Google Pub/Sub** topic and subscription created

## 🚀 Quick Start

### 1. Create Pub/Sub Resources

Your topic configuration is already specified. Create the resources using:

```bash
# Set your project ID
export GCP_PROJECT_ID="your-project-id"

# Create main topic
gcloud pubsub topics create netflix-claim-poll \
  --project=${GCP_PROJECT_ID}

# Create dead letter topic
gcloud pubsub topics create netflix-claim-poll-dl \
  --project=${GCP_PROJECT_ID}

# Create subscription with retry configuration
gcloud pubsub subscriptions create netflix-claim-poll-sub \
  --topic=netflix-claim-poll \
  --ack-deadline=120 \
  --min-retry-delay=2m \
  --max-retry-delay=3m \
  --max-delivery-attempts=5 \
  --dead-letter-topic=netflix-claim-poll-dl \
  --expiration-period=10m \
  --project=${GCP_PROJECT_ID}

# Create DLQ subscription (to monitor failed messages)
gcloud pubsub subscriptions create netflix-claim-poll-dl-sub \
  --topic=netflix-claim-poll-dl \
  --project=${GCP_PROJECT_ID}
```

### 2. Configure Application

Edit `src/main/resources/application.yml` or set environment variables:

```bash
export GCP_PROJECT_ID="your-project-id"
export ENABLE_INTENTIONAL_FAILURE=true
export INTENTIONAL_FAILURE_RATE=0.5  # 50% failure rate
export BATCH_SIZE=50
export BATCH_TIMEOUT_MS=5000
```

### 3. Authenticate with GCP

```bash
gcloud auth application-default login
```

### 4. Build and Run

```bash
# Build the project
mvn clean package

# Run the application
mvn spring-boot:run

# Or run the JAR
java -jar target/claim-poll-poc-1.0.0.jar
```

## 📡 API Endpoints

### Health Check
```bash
curl http://localhost:8080/api/claims/health
```

### Publish Single Claim
```bash
curl -X POST http://localhost:8080/api/claims/publish \
  -H "Content-Type: application/json" \
  -d '{
    "claimId": "CLAIM-12345",
    "userId": "USER-67890",
    "metadata": "Test claim"
  }'
```

### Publish Batch of Claims
```bash
# Publish 10 claims
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=10&userId=USER-123"

# Publish 100 claims
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=100&userId=USER-456"
```

### Get Service Info
```bash
curl http://localhost:8080/api/claims/info
```

## 🧪 Testing Scenarios

### Scenario 1: Test Normal Processing
```bash
# Disable intentional failures
export ENABLE_INTENTIONAL_FAILURE=false
mvn spring-boot:run

# Publish messages
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=20&userId=TEST-USER"
```

**Expected**: Messages processed successfully, ACKed immediately

### Scenario 2: Test Retry Mechanism (50% Failure)
```bash
# Enable 50% intentional failure rate
export ENABLE_INTENTIONAL_FAILURE=true
export INTENTIONAL_FAILURE_RATE=0.5
mvn spring-boot:run

# Publish messages
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=20&userId=TEST-USER"
```

**Expected**:
- ~50% messages fail and get NACKed
- Failed messages retry after 2 minutes (min retry delay)
- Retry attempts visible in logs with `deliveryAttempt` count
- After 5 failed attempts, messages go to DLQ

### Scenario 3: Test High Failure Rate (90% Failure)
```bash
# Enable 90% intentional failure rate
export ENABLE_INTENTIONAL_FAILURE=true
export INTENTIONAL_FAILURE_RATE=0.9
mvn spring-boot:run

# Publish messages
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=50&userId=TEST-USER"
```

**Expected**:
- Most messages fail repeatedly
- Multiple retry attempts visible
- Many messages eventually reach DLQ

### Scenario 4: Test Batch Processing
```bash
# Small batch size for faster testing
export BATCH_SIZE=10
export BATCH_TIMEOUT_MS=3000
mvn spring-boot:run

# Publish messages slowly
for i in {1..25}; do
  curl -X POST http://localhost:8080/api/claims/publish \
    -H "Content-Type: application/json" \
    -d "{\"claimId\":\"CLAIM-$i\",\"userId\":\"USER-TEST\"}"
  sleep 0.5
done
```

**Expected**:
- Messages accumulate into batches of 10
- Batch processes when size limit reached OR timeout (3s) expires
- Efficient parallel processing within each batch

## 📊 Monitoring

### View Application Logs
```bash
# Watch for batch processing
tail -f logs/application.log | grep "BATCH PROCESSING"

# Watch for retries
tail -f logs/application.log | grep "deliveryAttempt"

# Watch for failures
tail -f logs/application.log | grep "NACK"
```

### Check Subscription Metrics (GCP Console)
1. Go to Pub/Sub > Subscriptions
2. Select `netflix-claim-poll-sub`
3. View metrics:
   - Unacknowledged messages
   - Oldest unacknowledged message age
   - Delivery attempts distribution
   - Dead letter queue messages

### Pull DLQ Messages
```bash
# See what messages ended up in DLQ
gcloud pubsub subscriptions pull netflix-claim-poll-dl-sub \
  --limit=10 \
  --auto-ack \
  --project=${GCP_PROJECT_ID}
```

## ⚙️ Configuration

### Application Properties

| Property | Default | Description |
|----------|---------|-------------|
| `pubsub.topic.name` | `netflix-claim-poll` | Main topic name |
| `pubsub.topic.subscription` | `netflix-claim-poll-sub` | Subscription name |
| `pubsub.processing.batch-size` | `50` | Max messages per batch |
| `pubsub.processing.batch-timeout-ms` | `5000` | Batch timeout (ms) |
| `pubsub.processing.enable-intentional-failure` | `true` | Enable test failures |
| `pubsub.processing.intentional-failure-rate` | `0.5` | Failure rate (0.0-1.0) |
| `netflix.api.failure-rate` | `0.3` | API error rate |
| `netflix.api.claimed-rate` | `0.4` | Claim success rate |
| `netflix.api.processing-rate` | `0.2` | Claim processing rate |

### Pub/Sub Subscription Configuration

Your existing configuration:
- **Ack Deadline**: 2 minutes (120 seconds)
- **Min Retry Delay**: 2 minutes
- **Max Retry Delay**: 3 minutes
- **Max Delivery Attempts**: 5
- **Message Expiration**: 10 minutes
- **Dead Letter Topic**: `netflix-claim-poll-dl`

## 🔍 Understanding the Flow

### 1. Publishing (Synchronous)
```
API Request → Publisher Service → Pub/Sub Topic → Confirmation
```
- Each message published individually via REST API
- Synchronous operation - waits for publish confirmation
- Message contains claim ID, user ID, timestamp, metadata

### 2. Batch Consumption
```
Subscription → Batch Accumulator → Batch Processor → Netflix API → ACK/NACK
```
- Consumer accumulates messages into batches (default: 50 messages)
- Batch processes when size limit OR timeout reached
- Parallel processing within batch for efficiency

### 3. Claim Status Handling

| Status | Action | Retry? |
|--------|--------|--------|
| `CLAIMED` | ACK - Claim already processed | No |
| `NOT_CLAIMED` | ACK - Ready for processing | No |
| `PROCESSING` | NACK - Still being processed | Yes |
| `ERROR` | NACK - API error | Yes |
| `NOT_FOUND` | ACK - Invalid claim | No |

### 4. Retry Behavior

```
Attempt 1: Immediate processing
   ↓ (NACK)
Attempt 2: Wait 2 minutes (min retry delay)
   ↓ (NACK)
Attempt 3: Wait ~2.4 minutes (exponential backoff)
   ↓ (NACK)
Attempt 4: Wait ~2.8 minutes
   ↓ (NACK)
Attempt 5: Wait 3 minutes (max retry delay)
   ↓ (NACK)
Dead Letter Queue: Message permanently failed
```

## 📝 Log Output Examples

### Successful Processing
```
✓ ACK: claimId=CLAIM-12345, status=CLAIMED, attempt=1, time=245ms
```

### Failed Processing with Retry
```
⚠ INTENTIONAL FAILURE TRIGGERED for claimId=CLAIM-67890, attempt=1
✗ NACK: claimId=CLAIM-67890, status=ERROR, attempt=1 - Will retry
```

### Batch Summary
```
╔════════════════════════════════════════════════════════════════╗
║  BATCH PROCESSING COMPLETED                                    ║
╠════════════════════════════════════════════════════════════════╣
║  Total messages:     50                                        ║
║  Successful (ACK):   25                                        ║
║  Failed (NACK):      25                                        ║
║  Processing time:    3842ms                                    ║
╠════════════════════════════════════════════════════════════════╣
║  CLAIM STATUS BREAKDOWN:                                       ║
║    CLAIMED:          10                                        ║
║    NOT_CLAIMED:      5                                         ║
║    PROCESSING:       10                                        ║
║    ERROR:            25                                        ║
╚════════════════════════════════════════════════════════════════╝
```

## 🎓 Key Learnings

1. **Publisher is Synchronous**: Messages published one at a time via API ensures controlled message flow
2. **Consumer is Batch**: Accumulating messages improves throughput and API efficiency
3. **Manual ACK Control**: Allows precise control over when messages are acknowledged or retried
4. **Intentional Failures**: Essential for testing retry behavior before production
5. **Delivery Attempts**: Track retry count to understand retry patterns
6. **Dead Letter Queue**: Prevents infinite retry loops and captures permanently failed messages

## 🔧 Troubleshooting

### Messages not being consumed
```bash
# Check subscription exists
gcloud pubsub subscriptions describe netflix-claim-poll-sub

# Check for undelivered messages
gcloud pubsub subscriptions pull netflix-claim-poll-sub --limit=1
```

### Authentication errors
```bash
# Re-authenticate
gcloud auth application-default login

# Verify credentials
gcloud auth application-default print-access-token
```

### DLQ not receiving messages
```bash
# Verify DLQ configuration on subscription
gcloud pubsub subscriptions describe netflix-claim-poll-sub \
  --format="value(deadLetterPolicy)"
```

## 📚 Next Steps

1. **Integrate with Real Netflix API**: Replace mock service with actual HTTP client
2. **Add Monitoring**: Implement Prometheus metrics and Grafana dashboards
3. **Database Integration**: Store claim status results in database
4. **Alerting**: Set up alerts for high failure rates or DLQ buildup
5. **Load Testing**: Test with thousands of concurrent messages
6. **Circuit Breaker**: Add resilience patterns for API failures

## 📄 License

This is a POC project for testing and learning purposes.

## 👤 Author

Created for testing Google Pub/Sub retry mechanisms with Netflix claim polling use case.
