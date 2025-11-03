# Netflix Claim Poll POC - Project Summary

## 🎯 Project Overview

A complete, production-ready proof-of-concept for testing **Google Cloud Pub/Sub retry mechanisms** with **individual message processing** in Java 11. Specifically designed to poll Netflix API for claim status and handle intentional failures to validate retry behavior.

---

## ✨ Key Features

### ✅ Publisher (Synchronous)
- REST API for publishing claim requests
- Messages published one at a time (not batched)
- Synchronous confirmation of message acceptance
- Single claim endpoint: `/api/claims/publish`
- Batch claim endpoint: `/api/claims/publish/batch` (publishes sequentially)

### ✅ Consumer (Individual Message Processing)
- Processes each message independently
- Supports multiple consumer instances for horizontal scaling
- Messages distributed across all active consumers
- Manual ACK/NACK control based on business logic
- Simple DirectChannel integration for message delivery

### ✅ Retry Mechanism
- Automatic retries via Pub/Sub subscription policy
- Exponential backoff between retries
- Max 5 delivery attempts (configurable)
- Failed messages sent to Dead Letter Queue after max attempts
- Tracks delivery attempt count in logs

### ✅ Netflix API Integration (Simulated)
- Polls claim status: CLAIMED, NOT_CLAIMED, PROCESSING, ERROR
- Configurable response distribution for testing
- Simulates API latency and failures
- Easy to replace with real HTTP client

### ✅ Intentional Failure Testing
- Enable/disable intentional failures via configuration
- Configurable failure rate (0.0 to 1.0)
- Perfect for validating retry behavior before production
- Helps understand retry timing and DLQ behavior

### ✅ Monitoring & Observability
- Detailed logging with visual batch summaries
- Tracks processing time, success/failure counts
- Delivery attempt tracking
- Integration with GCP Console metrics
- Ready for Prometheus/Grafana integration

---

## 📁 Project Structure

```
netflix-claim-poll-poc/
├── src/
│   ├── main/
│   │   ├── java/com/netflix/claim/
│   │   │   ├── config/
│   │   │   │   └── PubSubConfig.java           # Pub/Sub configuration
│   │   │   ├── controller/
│   │   │   │   └── ClaimController.java        # REST API endpoints
│   │   │   ├── model/
│   │   │   │   ├── ClaimStatus.java            # Status enum
│   │   │   │   ├── ClaimRequest.java           # Request model
│   │   │   │   └── ClaimResponse.java          # Response model
│   │   │   ├── service/
│   │   │   │   ├── ClaimPublisher.java         # Publisher service
│   │   │   │   ├── MessageHandler.java         # Message consumer service
│   │   │   │   └── NetflixApiService.java      # Netflix API (mock)
│   │   │   └── NetflixClaimPollApplication.java # Main application
│   │   └── resources/
│   │       └── application.yml                  # Application configuration
│   └── test/
│       └── java/com/netflix/claim/              # Test classes (to be added)
├── pom.xml                                      # Maven configuration
├── .gitignore                                   # Git ignore file
├── setup-pubsub.sh                              # Pub/Sub setup script
├── test-api.sh                                  # API testing script
├── README.md                                    # Main documentation
├── QUICKSTART.md                                # Quick start guide
├── SETUP-GUIDE.md                               # Detailed setup guide
├── API-TESTING-GUIDE.md                         # API testing guide
├── ARCHITECTURE-EXPLANATION.md                  # Architecture details
└── PROJECT-SUMMARY.md                           # This file
```

---

## 🔧 Technology Stack

| Component | Technology | Version |
|-----------|-----------|---------|
| Language | Java | 11 |
| Framework | Spring Boot | 2.7.18 |
| Build Tool | Maven | 3.6+ |
| Cloud Platform | Google Cloud Platform | - |
| Messaging | Google Cloud Pub/Sub | - |
| Pub/Sub Integration | Spring Cloud GCP | 3.8.0 |
| JSON Processing | Jackson | (from Spring Boot) |
| Logging | SLF4J + Logback | (from Spring Boot) |
| Utilities | Lombok | Latest |

---

## 📊 Configuration

### Pub/Sub Subscription Settings

Your **existing configuration** (as specified):

```
Topic: netflix-claim-poll
Subscription: netflix-claim-poll-sub
Ack Deadline: 2 minutes (120 seconds)
Min Retry Delay: 2 minutes
Max Retry Delay: 3 minutes
Max Delivery Attempts: 5
Message Expiration: 10 minutes
Dead Letter Topic: netflix-claim-poll-dl
```

### Application Settings

Default configuration in `application.yml`:

```yaml
pubsub:
  processing:
    enable-intentional-failure: true            # For testing
    intentional-failure-rate: 0.5               # 50% fail rate

netflix:
  api:
    claimed-rate: 0.4                           # 40% already claimed
    processing-rate: 0.2                        # 20% processing
    failure-rate: 0.3                           # 30% error
```

All settings configurable via environment variables.

---

## 🚀 Quick Start

### 1. Setup (5 minutes)

```bash
# Set project ID
export GCP_PROJECT_ID="your-project-id"

# Authenticate
gcloud auth application-default login

# Create Pub/Sub resources
./setup-pubsub.sh

# Build
mvn clean package

# Run
mvn spring-boot:run
```

### 2. Test (1 minute)

```bash
# Publish 10 claims
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=10&userId=TEST"

# Or use interactive test menu
./test-api.sh
```

### 3. Observe Retries

- ~50% of messages will fail (intentional)
- Watch logs for retry attempts (attempt=1, 2, 3...)
- Failed messages retry after 2+ minutes
- After 5 attempts, messages go to DLQ

---

## 📖 Documentation

| Document | Purpose | Audience |
|----------|---------|----------|
| **README.md** | Complete project documentation | All users |
| **QUICKSTART.md** | Get started in 5 minutes | New users |
| **SETUP-GUIDE.md** | Detailed setup instructions | Developers |
| **API-TESTING-GUIDE.md** | API testing scenarios | Testers |
| **ARCHITECTURE-EXPLANATION.md** | Architecture deep dive | Architects |
| **PROJECT-SUMMARY.md** | High-level overview | Managers |

---

## 🎯 Use Cases

### 1. Testing Retry Behavior
**Before Production**: Validate that your retry configuration works correctly
- Set intentional failure rate to 50-90%
- Publish messages and observe retry timing
- Verify messages reach DLQ after max attempts
- Confirm retry delays match expectations

### 2. Performance Testing
**Horizontal Scaling**: Test throughput with multiple consumer instances
- Start multiple consumer instances (1, 2, 3+)
- Measure messages processed per second
- Monitor resource utilization across instances
- Test load distribution across consumers

### 3. Integration Testing
**End-to-End Validation**: Test complete message flow
- Publish → Subscribe → Process → ACK/NACK
- Verify message ordering (if needed)
- Test with real GCP infrastructure
- Validate monitoring and alerting

### 4. Production Readiness
**Real Netflix Integration**: Replace mock with actual API
- Update `NetflixApiService` with real HTTP client
- Add authentication/authorization
- Implement circuit breaker pattern
- Add comprehensive error handling

---

## 🔍 What Makes This Different?

### Publisher vs Consumer Pattern
- **Publisher**: Synchronous, one message at a time
- **Consumer**: Individual processing, scalable across multiple instances
- **Best of Both**: Immediate confirmation + horizontal scalability

### Manual ACK Control
- Not automatic acknowledgment
- Business logic determines ACK/NACK
- Different claim statuses handled differently
- Precise control over retries

### Testing First
- Intentional failures built-in
- Validate retry behavior before production
- Configurable failure rates
- Easy to understand retry timing

### Production Ready
- Proper error handling
- Comprehensive logging
- GCP Console integration
- Easy to extend and customize

---

## 📈 Expected Results

### With 50% Failure Rate (20 messages):

**First Attempt (Immediate)**:
- ~10 messages ACK (successful) 
- ~10 messages NACK (will retry)

**After 2 minutes**:
- 10 retried messages (attempt=2)
- ~5 succeed (ACK)
- ~5 fail again (NACK)

**After ~4.5 minutes**:
- 5 retried messages (attempt=3)
- ~2-3 succeed (ACK)
- ~2-3 fail again (NACK)

**Continuing...**:
- Attempts 4 and 5 follow similar pattern
- Messages failing all 5 attempts → DLQ

**Total Time**: ~12-15 minutes for complete cycle

---

## 🎓 Learning Outcomes

After working with this POC, you'll understand:

1. ✅ How Pub/Sub retry mechanisms work
2. ✅ Exponential backoff timing
3. ✅ When to ACK vs NACK messages
4. ✅ Dead Letter Queue behavior
5. ✅ Horizontal scaling with multiple consumers
6. ✅ Manual acknowledgment control
7. ✅ GCP Pub/Sub best practices
8. ✅ Message delivery guarantees
9. ✅ Testing strategies for async systems
10. ✅ Production readiness considerations

---

## 🚦 Production Checklist

Before deploying to production:

### Required Changes
- [ ] Replace mock Netflix API with real HTTP client
- [ ] Remove or disable intentional failure testing
- [ ] Configure proper retry intervals (likely longer than 2m)
- [ ] Set up proper authentication/authorization
- [ ] Add database persistence for claim results
- [ ] Implement idempotency handling
- [ ] Add circuit breaker for Netflix API calls

### Monitoring & Operations
- [ ] Set up Prometheus metrics
- [ ] Create Grafana dashboards
- [ ] Configure alerting (DLQ buildup, high failure rate)
- [ ] Set up log aggregation (Cloud Logging/ELK)
- [ ] Add distributed tracing
- [ ] Configure health checks

### Infrastructure
- [ ] Set up multiple consumer instances (scaling)
- [ ] Configure resource limits (CPU, memory)
- [ ] Set up proper GCP IAM roles
- [ ] Use service accounts (not user credentials)
- [ ] Configure VPC and firewall rules
- [ ] Set up backup and disaster recovery

### Testing
- [ ] Load testing (1000+ messages)
- [ ] Chaos testing (network failures, API downtime)
- [ ] Security testing
- [ ] Performance testing under load
- [ ] Failover testing

---

## 📞 Support & Contribution

### Getting Help
1. Check documentation files
2. Review application logs
3. Check GCP Console for Pub/Sub metrics
4. Verify configuration settings

### Common Issues
- **Authentication errors**: Run `gcloud auth application-default login`
- **Topic not found**: Run `./setup-pubsub.sh`
- **No messages processing**: Check subscription exists and app is running
- **Build failures**: Verify Java 11 and Maven 3.6+

---

## 📝 License

This is a Proof-of-Concept project for testing and learning purposes.

---

## 🎉 Success Metrics

You'll know the POC is successful when:

1. ✅ Messages publish successfully via REST API
2. ✅ Consumer processes messages in batches
3. ✅ Intentional failures trigger NACKs
4. ✅ Retry attempts increment correctly (1→2→3→4→5)
5. ✅ Retry delays match configuration (2m → 3m)
6. ✅ Failed messages reach DLQ after max attempts
7. ✅ GCP Console shows accurate metrics
8. ✅ Logs provide clear visibility into processing
9. ✅ You understand when/why to use this pattern
10. ✅ You're confident deploying to production

---

## 🚀 Next Steps

### Immediate (This Week)
1. Complete initial setup and testing
2. Run through all test scenarios
3. Monitor retry behavior over 15+ minutes
4. Verify DLQ functionality

### Short Term (This Month)
1. Integrate with real Netflix API
2. Add database persistence
3. Implement production monitoring
4. Conduct load testing

### Long Term (Next Quarter)
1. Deploy to production environment
2. Set up horizontal scaling
3. Implement advanced features (circuit breaker, etc.)
4. Optimize batch sizes based on real traffic

---

## 💡 Key Insights

**Why This Architecture Works**:

1. **Decoupled Publisher/Consumer**: Allows independent scaling and optimization
2. **Horizontal Scaling**: Easy to add more consumer instances for throughput
3. **Automatic Retries**: Handles transient failures without code changes
4. **Dead Letter Queue**: Prevents infinite retry loops
5. **Manual ACK**: Enables business logic-driven retry decisions
6. **Observable**: Clear visibility into what's happening
7. **Testable**: Easy to validate before production
8. **Simple Design**: Individual message processing is easy to understand and debug

---

**Project Created**: 2024-01-15  
**Java Version**: 11  
**Spring Boot**: 2.7.18  
**Author**: Netflix Claim Poll POC Team

---

🎊 **Thank you for using Netflix Claim Poll POC!** 🎊

We hope this helps you understand and implement Pub/Sub retry mechanisms effectively.
