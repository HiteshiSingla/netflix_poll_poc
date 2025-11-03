# Setup Guide - Netflix Claim Poll POC

Complete step-by-step setup guide for the Netflix Claim Poll POC project.

## Prerequisites Checklist

- [ ] Java 11 JDK installed
- [ ] Maven 3.6+ installed
- [ ] Google Cloud Platform account with billing enabled
- [ ] gcloud CLI installed
- [ ] gcloud authenticated to your GCP project

## Step 1: Verify Java Installation

```bash
java -version
# Should show: java version "11.x.x"

mvn -version
# Should show: Apache Maven 3.6.x or higher
```

## Step 2: Install and Configure gcloud CLI

### Install gcloud (if not already installed)

**macOS:**
```bash
curl https://sdk.cloud.google.com | bash
exec -l $SHELL
```

**Linux:**
```bash
curl https://sdk.cloud.google.com | bash
exec -l $SHELL
```

**Windows:**
Download installer from: https://cloud.google.com/sdk/docs/install

### Initialize gcloud

```bash
gcloud init
```

Follow prompts to:
1. Login to your Google account
2. Select or create a GCP project
3. Configure default region (e.g., `us-central1`)

### Set Application Default Credentials

```bash
gcloud auth application-default login
```

This creates credentials that Spring Boot will automatically use.

## Step 3: Set Up GCP Project

### Set Project ID Environment Variable

```bash
# Replace with your actual GCP project ID
export GCP_PROJECT_ID="your-project-id-here"

# Set as default project
gcloud config set project ${GCP_PROJECT_ID}

# Verify
gcloud config get-value project
```

### Enable Required APIs

```bash
# Enable Pub/Sub API
gcloud services enable pubsub.googleapis.com --project=${GCP_PROJECT_ID}

# Verify API is enabled
gcloud services list --enabled --project=${GCP_PROJECT_ID} | grep pubsub
```

## Step 4: Create Pub/Sub Resources

### Create Main Topic

```bash
gcloud pubsub topics create netflix-claim-poll \
  --project=${GCP_PROJECT_ID}

# Verify
gcloud pubsub topics describe netflix-claim-poll \
  --project=${GCP_PROJECT_ID}
```

### Create Dead Letter Topic

```bash
gcloud pubsub topics create netflix-claim-poll-dl \
  --project=${GCP_PROJECT_ID}

# Verify
gcloud pubsub topics describe netflix-claim-poll-dl \
  --project=${GCP_PROJECT_ID}
```

### Create Subscription with Retry Configuration

This is the critical step - configure your exact retry policy:

```bash
gcloud pubsub subscriptions create netflix-claim-poll-sub \
  --topic=netflix-claim-poll \
  --ack-deadline=120 \
  --min-retry-delay=2m \
  --max-retry-delay=3m \
  --max-delivery-attempts=5 \
  --dead-letter-topic=netflix-claim-poll-dl \
  --expiration-period=10m \
  --project=${GCP_PROJECT_ID}
```

**Configuration Breakdown:**
- `--ack-deadline=120`: 2 minutes to process message before retry
- `--min-retry-delay=2m`: Wait at least 2 minutes before first retry
- `--max-retry-delay=3m`: Maximum wait time between retries
- `--max-delivery-attempts=5`: Try up to 5 times before sending to DLQ
- `--dead-letter-topic`: Where failed messages go after 5 attempts
- `--expiration-period=10m`: Delete undelivered messages after 10 minutes

### Verify Subscription Configuration

```bash
gcloud pubsub subscriptions describe netflix-claim-poll-sub \
  --project=${GCP_PROJECT_ID}
```

Expected output should show:
```yaml
ackDeadlineSeconds: 120
deadLetterPolicy:
  deadLetterTopic: projects/your-project/topics/netflix-claim-poll-dl
  maxDeliveryAttempts: 5
expirationPolicy:
  ttl: 600s
retryPolicy:
  minimumBackoff: 120s
  maximumBackoff: 180s
```

### Create DLQ Subscription (for monitoring)

```bash
gcloud pubsub subscriptions create netflix-claim-poll-dl-sub \
  --topic=netflix-claim-poll-dl \
  --ack-deadline=60 \
  --project=${GCP_PROJECT_ID}
```

## Step 5: Grant IAM Permissions

### Check Current IAM Permissions

```bash
gcloud projects get-iam-policy ${GCP_PROJECT_ID} \
  --flatten="bindings[].members" \
  --format="table(bindings.role)" \
  --filter="bindings.members:$(gcloud config get-value account)"
```

### Grant Pub/Sub Permissions (if needed)

```bash
# Get your user email
USER_EMAIL=$(gcloud config get-value account)

# Grant Publisher role
gcloud projects add-iam-policy-binding ${GCP_PROJECT_ID} \
  --member="user:${USER_EMAIL}" \
  --role="roles/pubsub.publisher"

# Grant Subscriber role
gcloud projects add-iam-policy-binding ${GCP_PROJECT_ID} \
  --member="user:${USER_EMAIL}" \
  --role="roles/pubsub.subscriber"

# Grant Viewer role (to view metrics)
gcloud projects add-iam-policy-binding ${GCP_PROJECT_ID} \
  --member="user:${USER_EMAIL}" \
  --role="roles/pubsub.viewer"
```

## Step 6: Clone and Configure Application

### Clone/Navigate to Project

```bash
cd /path/to/netflix-claim-poll-poc
```

### Configure Application Properties

Option 1: **Edit application.yml** (for permanent changes)

```bash
nano src/main/resources/application.yml
```

Update:
```yaml
spring:
  cloud:
    gcp:
      project-id: your-actual-project-id  # Replace this
```

Option 2: **Use Environment Variables** (recommended for testing)

```bash
export GCP_PROJECT_ID="your-project-id"
export ENABLE_INTENTIONAL_FAILURE=true
export INTENTIONAL_FAILURE_RATE=0.5
export BATCH_SIZE=50
export BATCH_TIMEOUT_MS=5000
```

### Create .env file (optional)

```bash
cat > .env << EOF
GCP_PROJECT_ID=your-project-id
ENABLE_INTENTIONAL_FAILURE=true
INTENTIONAL_FAILURE_RATE=0.5
BATCH_SIZE=50
BATCH_TIMEOUT_MS=5000
EOF

# Load environment variables
source .env
```

## Step 7: Build the Project

### Clean and Build

```bash
mvn clean install
```

Expected output:
```
[INFO] BUILD SUCCESS
[INFO] Total time:  XX.XXX s
```

### Verify JAR Created

```bash
ls -lh target/claim-poll-poc-1.0.0.jar
```

## Step 8: Run the Application

### Option 1: Run with Maven

```bash
mvn spring-boot:run
```

### Option 2: Run JAR Directly

```bash
java -jar target/claim-poll-poc-1.0.0.jar
```

### Option 3: Run with Custom Configuration

```bash
java -jar target/claim-poll-poc-1.0.0.jar \
  --spring.cloud.gcp.project-id=your-project-id \
  --pubsub.processing.enable-intentional-failure=true \
  --pubsub.processing.intentional-failure-rate=0.7
```

### Verify Application Started

Look for:
```
╔══════════════════════════════════════════════════════════════════╗
║                                                                  ║
║        Netflix Claim Poll POC with Google Pub/Sub                ║
║                                                                  ║
║  Testing: Intentional Failures & Retry Mechanism                ║
║                                                                  ║
╚══════════════════════════════════════════════════════════════════╝

Application started successfully!
Publisher API: POST http://localhost:8080/api/claims/publish
```

## Step 9: Test the Setup

### Test 1: Health Check

```bash
curl http://localhost:8080/api/claims/health
```

Expected response:
```json
{
  "status": "UP",
  "service": "netflix-claim-poll-poc",
  "description": "Netflix Claim Polling with Pub/Sub Batch Processing"
}
```

### Test 2: Publish Single Message

```bash
curl -X POST http://localhost:8080/api/claims/publish \
  -H "Content-Type: application/json" \
  -d '{
    "claimId": "TEST-001",
    "userId": "USER-TEST",
    "metadata": "Setup verification"
  }'
```

Expected response:
```json
{
  "status": "success",
  "claimId": "TEST-001",
  "messageId": "1234567890",
  "message": "Claim poll request published successfully"
}
```

### Test 3: Check Logs

In the application console, you should see:
```
API: Received request to publish claim poll: claimId=TEST-001, userId=USER-TEST
Publishing claim request to topic 'netflix-claim-poll': claimId=TEST-001, userId=USER-TEST
Successfully published claim request: claimId=TEST-001, messageId=1234567890

Received message from subscription, adding to batch
Adding message to batch: messageId=1234567890, claimId=TEST-001, attempt=1
```

### Test 4: Verify Message Processing

Wait a few seconds and check for batch processing logs:
```
╔════════════════════════════════════════════════════════════════╗
║  BATCH PROCESSING STARTED                                      ║
║  Batch size: 1 messages                                        ║
╚════════════════════════════════════════════════════════════════╝
```

## Step 10: Monitor in GCP Console

### View Topics

```bash
# List topics
gcloud pubsub topics list --project=${GCP_PROJECT_ID}

# View topic details
gcloud pubsub topics describe netflix-claim-poll --project=${GCP_PROJECT_ID}
```

### View Subscriptions

```bash
# List subscriptions
gcloud pubsub subscriptions list --project=${GCP_PROJECT_ID}

# View subscription details
gcloud pubsub subscriptions describe netflix-claim-poll-sub \
  --project=${GCP_PROJECT_ID}
```

### View Metrics in Console

1. Open Google Cloud Console: https://console.cloud.google.com
2. Navigate to Pub/Sub > Subscriptions
3. Click on `netflix-claim-poll-sub`
4. View metrics tab for:
   - Message throughput
   - Unacknowledged messages
   - Delivery attempts
   - Dead letter queue messages

## Troubleshooting

### Issue: "Permission denied" errors

**Solution:**
```bash
# Re-authenticate
gcloud auth application-default login

# Verify credentials
gcloud auth list

# Grant necessary permissions
gcloud projects add-iam-policy-binding ${GCP_PROJECT_ID} \
  --member="user:$(gcloud config get-value account)" \
  --role="roles/pubsub.editor"
```

### Issue: "Topic not found" errors

**Solution:**
```bash
# Verify topic exists
gcloud pubsub topics list --project=${GCP_PROJECT_ID}

# Create if missing
gcloud pubsub topics create netflix-claim-poll --project=${GCP_PROJECT_ID}
```

### Issue: Messages not being consumed

**Solution:**
```bash
# Check subscription exists
gcloud pubsub subscriptions describe netflix-claim-poll-sub \
  --project=${GCP_PROJECT_ID}

# Check for backlog
gcloud pubsub subscriptions pull netflix-claim-poll-sub \
  --limit=1 --project=${GCP_PROJECT_ID}

# Verify application is running and connected
curl http://localhost:8080/actuator/health
```

### Issue: Application won't start

**Solution:**
```bash
# Check Java version
java -version  # Must be Java 11

# Clean and rebuild
mvn clean install -U

# Check for port conflicts
lsof -i :8080

# Run with debug logging
mvn spring-boot:run -Dlogging.level.root=DEBUG
```

## Next Steps

Once setup is complete:

1. ✅ **Run Basic Tests**: See README.md "Testing Scenarios"
2. ✅ **Test Retry Mechanism**: Enable intentional failures
3. ✅ **Monitor Metrics**: Watch GCP Console dashboards
4. ✅ **Test DLQ**: Verify failed messages reach dead letter queue
5. ✅ **Load Testing**: Try publishing 100+ messages

## Quick Reference Commands

```bash
# Start application
mvn spring-boot:run

# Publish test message
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=10&userId=TEST"

# Check subscription metrics
gcloud pubsub subscriptions describe netflix-claim-poll-sub --project=${GCP_PROJECT_ID}

# Pull DLQ messages
gcloud pubsub subscriptions pull netflix-claim-poll-dl-sub --limit=5 --auto-ack --project=${GCP_PROJECT_ID}

# View logs
tail -f logs/application.log

# Stop application
Ctrl+C
```

## Support

If you encounter issues:
1. Check the Troubleshooting section above
2. Review application logs for error messages
3. Verify GCP Console for Pub/Sub metrics
4. Check README.md for detailed documentation

---

**Setup Complete!** 🎉 You're ready to test Netflix claim polling with Pub/Sub retries.
