# Quick Start Guide

Get up and running with the Netflix Claim Poll POC in 5 minutes.

## Prerequisites

- Java 11 installed
- Maven installed
- Google Cloud account
- gcloud CLI installed

## Step 1: Set Your Project ID (30 seconds)

```bash
export GCP_PROJECT_ID="your-actual-project-id"
```

## Step 2: Authenticate (1 minute)

```bash
gcloud auth application-default login
```

Follow browser prompts to authenticate.

## Step 3: Create Pub/Sub Resources (2 minutes)

```bash
./setup-pubsub.sh
```

This creates:
- Topic: `netflix-claim-poll`
- Subscription: `netflix-claim-poll-sub` (with retry config)
- Dead Letter Topic: `netflix-claim-poll-dl`
- DLQ Subscription: `netflix-claim-poll-dl-sub`

## Step 4: Build & Run (1 minute)

```bash
# Build
mvn clean package -DskipTests

# Run
mvn spring-boot:run
```

Wait for:
```
╔══════════════════════════════════════════════════════════════════╗
║        Netflix Claim Poll POC with Google Pub/Sub                ║
║  Testing: Intentional Failures & Retry Mechanism                ║
╚══════════════════════════════════════════════════════════════════╝

Application started successfully!
```

## Step 5: Test It! (30 seconds)

Open a new terminal and run:

```bash
# Quick health check
curl http://localhost:8080/api/claims/health

# Publish 10 test claims
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=10&userId=QUICKSTART"
```

Watch the application logs for message processing!

## What's Happening?

1. **Messages published** to Pub/Sub topic one at a time
2. **Consumer processes** each message individually
3. **Netflix API polled** for each claim (simulated)
4. **Messages ACKed** (success) or **NACKed** (retry)
5. **Failed messages retry** automatically after 2 minutes
6. **Multiple consumers** can run in parallel for scaling

## See Retries in Action

```bash
# Enable 50% failure rate (already default)
export ENABLE_INTENTIONAL_FAILURE=true
export INTENTIONAL_FAILURE_RATE=0.5

# Restart application
mvn spring-boot:run

# Publish messages
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=20&userId=RETRY-TEST"

# Watch logs for:
# - Attempt 1: Immediate processing
# - Attempt 2: After ~2 minutes
# - Attempt 3-5: Increasing delays
```

## Monitor Retries

```bash
# Check subscription status
gcloud pubsub subscriptions describe netflix-claim-poll-sub --project=$GCP_PROJECT_ID

# Check for messages in Dead Letter Queue (after 5 failed attempts)
gcloud pubsub subscriptions pull netflix-claim-poll-dl-sub --limit=5 --project=$GCP_PROJECT_ID
```

## Interactive Testing

Use the test script:

```bash
./test-api.sh
```

This provides a menu-driven interface to test all APIs.

## Next Steps

- 📖 Read [README.md](README.md) for detailed documentation
- 🏗️ Read [ARCHITECTURE-EXPLANATION.md](ARCHITECTURE-EXPLANATION.md) for architecture details
- 🧪 Read [API-TESTING-GUIDE.md](API-TESTING-GUIDE.md) for testing scenarios
- ⚙️ Read [SETUP-GUIDE.md](SETUP-GUIDE.md) for troubleshooting

## Quick Commands Reference

```bash
# Start application
mvn spring-boot:run

# Publish single claim
curl -X POST http://localhost:8080/api/claims/publish \
  -H "Content-Type: application/json" \
  -d '{"userId":"USER-123","metadata":"Test"}'

# Publish batch
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=50&userId=USER-456"

# Health check
curl http://localhost:8080/api/claims/health

# Service info
curl http://localhost:8080/api/claims/info

# Check DLQ
gcloud pubsub subscriptions pull netflix-claim-poll-dl-sub \
  --limit=5 --project=$GCP_PROJECT_ID

# View subscription config
gcloud pubsub subscriptions describe netflix-claim-poll-sub \
  --project=$GCP_PROJECT_ID
```

## Troubleshooting

**Application won't start?**
```bash
# Check Java version
java -version  # Should be 11

# Clean rebuild
mvn clean install -U
```

**Can't connect to GCP?**
```bash
# Re-authenticate
gcloud auth application-default login

# Verify project
gcloud config get-value project
```

**No messages processing?**
```bash
# Verify subscription exists
gcloud pubsub subscriptions describe netflix-claim-poll-sub --project=$GCP_PROJECT_ID

# Check application logs
tail -f logs/application.log
```

---

**You're all set!** 🎉 Start publishing claims and watch the magic happen.
