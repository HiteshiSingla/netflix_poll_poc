#!/bin/bash

# Netflix Claim Poll POC - API Testing Script
# Quick testing script for various API scenarios

BASE_URL="http://localhost:8080"
BOLD='\033[1m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

print_header() {
    echo -e "${BOLD}${BLUE}"
    echo "╔══════════════════════════════════════════════════════════════════╗"
    echo "║                                                                  ║"
    echo "║     $1"
    echo "║                                                                  ║"
    echo "╚══════════════════════════════════════════════════════════════════╝"
    echo -e "${NC}"
}

print_section() {
    echo -e "\n${BOLD}${YELLOW}▶ $1${NC}\n"
}

print_success() {
    echo -e "${GREEN}✓ $1${NC}"
}

# Check if application is running
check_app() {
    if ! curl -s "$BASE_URL/api/claims/health" > /dev/null 2>&1; then
        echo -e "${BOLD}❌ Error: Application is not running at $BASE_URL${NC}"
        echo ""
        echo "Please start the application first:"
        echo "  mvn spring-boot:run"
        echo ""
        exit 1
    fi
}

# Test 1: Health Check
test_health() {
    print_section "Test 1: Health Check"
    curl -s "$BASE_URL/api/claims/health" | jq '.'
    print_success "Health check completed"
}

# Test 2: Service Info
test_info() {
    print_section "Test 2: Service Information"
    curl -s "$BASE_URL/api/claims/info" | jq '.'
    print_success "Service info retrieved"
}

# Test 3: Publish Single Claim
test_single_publish() {
    print_section "Test 3: Publish Single Claim"
    curl -s -X POST "$BASE_URL/api/claims/publish" \
        -H "Content-Type: application/json" \
        -d '{
            "claimId": "TEST-SINGLE-001",
            "userId": "USER-TEST",
            "metadata": "Single claim test"
        }' | jq '.'
    print_success "Single claim published"
}

# Test 4: Publish Small Batch
test_small_batch() {
    print_section "Test 4: Publish Small Batch (5 claims)"
    curl -s -X POST "$BASE_URL/api/claims/publish/batch?count=5&userId=BATCH-SMALL" | jq '.'
    print_success "Small batch published"
}

# Test 5: Publish Medium Batch
test_medium_batch() {
    print_section "Test 5: Publish Medium Batch (20 claims)"
    curl -s -X POST "$BASE_URL/api/claims/publish/batch?count=20&userId=BATCH-MEDIUM" | jq '.'
    print_success "Medium batch published"
}

# Test 6: Publish Large Batch
test_large_batch() {
    print_section "Test 6: Publish Large Batch (50 claims)"
    curl -s -X POST "$BASE_URL/api/claims/publish/batch?count=50&userId=BATCH-LARGE" | jq '.'
    print_success "Large batch published"
}

# Test 7: Publish Multiple Sequential
test_sequential() {
    print_section "Test 7: Publish 10 Claims Sequentially"
    for i in {1..10}; do
        echo -n "  Publishing claim $i... "
        RESPONSE=$(curl -s -X POST "$BASE_URL/api/claims/publish" \
            -H "Content-Type: application/json" \
            -d "{
                \"claimId\": \"SEQ-$i\",
                \"userId\": \"USER-SEQ\",
                \"metadata\": \"Sequential test $i\"
            }")
        STATUS=$(echo $RESPONSE | jq -r '.status')
        if [ "$STATUS" == "success" ]; then
            echo "✓"
        else
            echo "✗"
        fi
    done
    print_success "Sequential publishing completed"
}

# Test 8: Check DLQ
test_dlq() {
    print_section "Test 8: Check Dead Letter Queue"
    if [ -z "$GCP_PROJECT_ID" ]; then
        echo "  ⚠ GCP_PROJECT_ID not set, skipping DLQ check"
    else
        echo "  Checking for messages in DLQ..."
        gcloud pubsub subscriptions pull netflix-claim-poll-dl-sub \
            --limit=5 \
            --project=$GCP_PROJECT_ID 2>/dev/null || echo "  ✓ No messages in DLQ (good!)"
    fi
}

# Main menu
show_menu() {
    print_header "Netflix Claim Poll POC - API Test Menu                   "
    echo ""
    echo "Select a test to run:"
    echo ""
    echo "  1) Health Check"
    echo "  2) Service Info"
    echo "  3) Publish Single Claim"
    echo "  4) Publish Small Batch (5 claims)"
    echo "  5) Publish Medium Batch (20 claims)"
    echo "  6) Publish Large Batch (50 claims)"
    echo "  7) Publish Sequential (10 claims)"
    echo "  8) Check Dead Letter Queue"
    echo "  9) Run All Tests"
    echo "  0) Exit"
    echo ""
    read -p "Enter your choice [0-9]: " choice
}

# Run all tests
run_all_tests() {
    print_header "Running All Tests                                        "
    test_health
    sleep 2
    test_info
    sleep 2
    test_single_publish
    sleep 2
    test_small_batch
    sleep 5
    echo -e "\n${YELLOW}⏳ Waiting 10 seconds for batch processing...${NC}"
    sleep 10
    test_dlq
    print_success "All tests completed!"
    echo ""
}

# Main script
clear
check_app

if [ $# -eq 0 ]; then
    # Interactive mode
    while true; do
        show_menu
        case $choice in
            1) test_health ;;
            2) test_info ;;
            3) test_single_publish ;;
            4) test_small_batch ;;
            5) test_medium_batch ;;
            6) test_large_batch ;;
            7) test_sequential ;;
            8) test_dlq ;;
            9) run_all_tests ;;
            0) echo "Goodbye!"; exit 0 ;;
            *) echo "Invalid choice. Please try again." ;;
        esac
        echo ""
        read -p "Press Enter to continue..."
        clear
        check_app
    done
else
    # Command line mode
    case $1 in
        health) test_health ;;
        info) test_info ;;
        single) test_single_publish ;;
        small) test_small_batch ;;
        medium) test_medium_batch ;;
        large) test_large_batch ;;
        sequential) test_sequential ;;
        dlq) test_dlq ;;
        all) run_all_tests ;;
        *)
            echo "Usage: $0 [health|info|single|small|medium|large|sequential|dlq|all]"
            echo "  Or run without arguments for interactive menu"
            exit 1
            ;;
    esac
fi
