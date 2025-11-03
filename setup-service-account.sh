#!/bin/bash

# Service Account Setup for Netflix Claim Poll POC
# This creates a service account that your entire team can use

set -e

PROJECT_ID="${GCP_PROJECT_ID:-prj-wynk-pre-xstrm-svc-01}"
SA_NAME="netflix-claim-poll-sa"
SA_EMAIL="${SA_NAME}@${PROJECT_ID}.iam.gserviceaccount.com"
KEY_FILE="netflix-claim-poll-key.json"

echo "╔════════════════════════════════════════════════════════════╗"
echo "║  Setting up Service Account for Team                      ║"
echo "╚════════════════════════════════════════════════════════════╝"
echo ""
echo "Project ID: ${PROJECT_ID}"
echo "Service Account: ${SA_EMAIL}"
echo ""

# Step 1: Create Service Account
echo "→ Creating service account..."
gcloud iam service-accounts create ${SA_NAME} \
  --display-name="Netflix Claim Poll Application" \
  --description="Service account for Netflix claim polling application" \
  --project=${PROJECT_ID} || echo "Service account already exists, continuing..."

# Step 2: Grant Pub/Sub Permissions
echo "→ Granting Pub/Sub Publisher role..."
gcloud projects add-iam-policy-binding ${PROJECT_ID} \
  --member="serviceAccount:${SA_EMAIL}" \
  --role="roles/pubsub.publisher" \
  --condition=None

echo "→ Granting Pub/Sub Subscriber role..."
gcloud projects add-iam-policy-binding ${PROJECT_ID} \
  --member="serviceAccount:${SA_EMAIL}" \
  --role="roles/pubsub.subscriber" \
  --condition=None

echo "→ Granting Pub/Sub Viewer role..."
gcloud projects add-iam-policy-binding ${PROJECT_ID} \
  --member="serviceAccount:${SA_EMAIL}" \
  --role="roles/pubsub.viewer" \
  --condition=None

# Step 3: Create and Download Key
echo "→ Creating service account key..."
gcloud iam service-accounts keys create ${KEY_FILE} \
  --iam-account=${SA_EMAIL} \
  --project=${PROJECT_ID}

echo ""
echo "✅ Service Account Setup Complete!"
echo ""
echo "╔════════════════════════════════════════════════════════════╗"
echo "║  IMPORTANT: Share with Your Team                          ║"
echo "╚════════════════════════════════════════════════════════════╝"
echo ""
echo "1. Key file created: ${KEY_FILE}"
echo "   → Store this in a secure location (e.g., team password manager)"
echo "   → DO NOT commit to git!"
echo ""
echo "2. Team members should set environment variable:"
echo "   export GOOGLE_APPLICATION_CREDENTIALS=\"/path/to/${KEY_FILE}\""
echo ""
echo "3. Add to .gitignore (if not already):"
echo "   echo '${KEY_FILE}' >> .gitignore"
echo ""
echo "4. To use in application, add to application.yml:"
echo "   spring:"
echo "     cloud:"
echo "       gcp:"
echo "         credentials:"
echo "           location: file:\${GOOGLE_APPLICATION_CREDENTIALS}"
echo ""
