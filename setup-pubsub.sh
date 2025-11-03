#!/bin/bash

# Netflix Claim Poll POC - Pub/Sub Setup Script
# This script creates all necessary Google Pub/Sub resources

set -e

echo "╔══════════════════════════════════════════════════════════════════╗"
echo "║                                                                  ║"
echo "║     Netflix Claim Poll POC - Pub/Sub Setup                      ║"
echo "║                                                                  ║"
echo "╚══════════════════════════════════════════════════════════════════╝"
echo ""

# Check if GCP_PROJECT_ID is set
if [ -z "$GCP_PROJECT_ID" ]; then
    echo "❌ Error: GCP_PROJECT_ID environment variable not set"
    echo ""
    echo "Please set it with:"
    echo "  export GCP_PROJECT_ID='your-project-id'"
    echo ""
    exit 1
fi

echo "✓ Using GCP Project: $GCP_PROJECT_ID"
echo ""

# Set default project
echo "Setting default project..."
gcloud config set project $GCP_PROJECT_ID

# Enable Pub/Sub API
echo ""
echo "Enabling Pub/Sub API..."
gcloud services enable pubsub.googleapis.com --project=$GCP_PROJECT_ID

# Create main topic
echo ""
echo "Creating main topic: netflix-claim-poll..."
if gcloud pubsub topics describe netflix-claim-poll --project=$GCP_PROJECT_ID &>/dev/null; then
    echo "  ⚠ Topic already exists, skipping"
else
    gcloud pubsub topics create netflix-claim-poll --project=$GCP_PROJECT_ID
    echo "  ✓ Topic created"
fi

# Create dead letter topic
echo ""
echo "Creating dead letter topic: netflix-claim-poll-dl..."
if gcloud pubsub topics describe netflix-claim-poll-dl --project=$GCP_PROJECT_ID &>/dev/null; then
    echo "  ⚠ Topic already exists, skipping"
else
    gcloud pubsub topics create netflix-claim-poll-dl --project=$GCP_PROJECT_ID
    echo "  ✓ Topic created"
fi

# Create main subscription with retry configuration
echo ""
echo "Creating subscription: netflix-claim-poll-sub..."
if gcloud pubsub subscriptions describe netflix-claim-poll-sub --project=$GCP_PROJECT_ID &>/dev/null; then
    echo "  ⚠ Subscription already exists, updating configuration..."
    gcloud pubsub subscriptions update netflix-claim-poll-sub \
        --ack-deadline=120 \
        --min-retry-delay=2m \
        --max-retry-delay=3m \
        --max-delivery-attempts=5 \
        --dead-letter-topic=netflix-claim-poll-dl \
        --expiration-period=10m \
        --project=$GCP_PROJECT_ID
    echo "  ✓ Subscription updated"
else
    gcloud pubsub subscriptions create netflix-claim-poll-sub \
        --topic=netflix-claim-poll \
        --ack-deadline=120 \
        --min-retry-delay=2m \
        --max-retry-delay=3m \
        --max-delivery-attempts=5 \
        --dead-letter-topic=netflix-claim-poll-dl \
        --expiration-period=10m \
        --project=$GCP_PROJECT_ID
    echo "  ✓ Subscription created"
fi

# Create DLQ subscription
echo ""
echo "Creating DLQ subscription: netflix-claim-poll-dl-sub..."
if gcloud pubsub subscriptions describe netflix-claim-poll-dl-sub --project=$GCP_PROJECT_ID &>/dev/null; then
    echo "  ⚠ Subscription already exists, skipping"
else
    gcloud pubsub subscriptions create netflix-claim-poll-dl-sub \
        --topic=netflix-claim-poll-dl \
        --ack-deadline=60 \
        --project=$GCP_PROJECT_ID
    echo "  ✓ Subscription created"
fi

# Verify setup
echo ""
echo "╔══════════════════════════════════════════════════════════════════╗"
echo "║                                                                  ║"
echo "║     Setup Complete! Verifying Resources...                      ║"
echo "║                                                                  ║"
echo "╚══════════════════════════════════════════════════════════════════╝"
echo ""

echo "Topics:"
gcloud pubsub topics list --project=$GCP_PROJECT_ID | grep netflix-claim-poll

echo ""
echo "Subscriptions:"
gcloud pubsub subscriptions list --project=$GCP_PROJECT_ID | grep netflix-claim-poll

echo ""
echo "Subscription Configuration:"
gcloud pubsub subscriptions describe netflix-claim-poll-sub \
    --project=$GCP_PROJECT_ID \
    --format="yaml(name,topic,ackDeadlineSeconds,retryPolicy,deadLetterPolicy,expirationPolicy)"

echo ""
echo "╔══════════════════════════════════════════════════════════════════╗"
echo "║                                                                  ║"
echo "║     ✅ All Pub/Sub resources created successfully!              ║"
echo "║                                                                  ║"
echo "║     Next steps:                                                  ║"
echo "║     1. Authenticate: gcloud auth application-default login      ║"
echo "║     2. Build: mvn clean package                                 ║"
echo "║     3. Run: mvn spring-boot:run                                 ║"
echo "║                                                                  ║"
echo "╚══════════════════════════════════════════════════════════════════╝"
echo ""
