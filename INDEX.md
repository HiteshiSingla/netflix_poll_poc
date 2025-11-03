# Netflix Claim Poll POC - Documentation Index

Complete guide to all project documentation and resources.

---

## 🚀 Getting Started (Start Here!)

### For Immediate Testing
📄 **[QUICKSTART.md](QUICKSTART.md)**
- Get running in 5 minutes
- Minimal setup steps
- Quick testing commands
- Perfect for first-time users

### For Complete Setup
📄 **[SETUP-GUIDE.md](SETUP-GUIDE.md)**
- Detailed step-by-step instructions
- Prerequisite verification
- GCP configuration
- Troubleshooting section
- Recommended for production setup

---

## 📖 Core Documentation

### Main Documentation
📄 **[README.md](README.md)**
- Complete project overview
- Architecture diagram
- Configuration reference
- Testing scenarios
- Monitoring guide
- **Read this for comprehensive understanding**

### Project Overview
📄 **[PROJECT-SUMMARY.md](PROJECT-SUMMARY.md)**
- High-level summary
- Key features
- Technology stack
- Use cases
- Success metrics
- **Read this for executive summary**

### Architecture Deep Dive
📄 **[ARCHITECTURE-EXPLANATION.md](ARCHITECTURE-EXPLANATION.md)**
- Detailed architecture
- Business logic explanation
- Message flow diagrams
- Configuration tuning
- Production readiness
- **Read this for technical details**

---

## 🧪 Testing Documentation

### API Testing
📄 **[API-TESTING-GUIDE.md](API-TESTING-GUIDE.md)**
- All API endpoints with examples
- Testing scenarios (basic, batch, retry, load)
- cURL commands
- Postman collection
- Log analysis
- Performance testing
- **Read this before testing**

---

## 🛠️ Scripts & Tools

### Setup Script
📜 **[setup-pubsub.sh](setup-pubsub.sh)**
- Automated Pub/Sub resource creation
- Creates topics and subscriptions
- Configures retry policies
- Verifies setup
- **Run this first after authentication**

```bash
./setup-pubsub.sh
```

### Testing Script
📜 **[test-api.sh](test-api.sh)**
- Interactive API testing menu
- Quick test commands
- Health checks
- Batch publishing
- DLQ verification
- **Use this for easy testing**

```bash
./test-api.sh
```

---

## 📁 Source Code Organization

### Application Entry Point
📦 **NetflixClaimPollApplication.java**
- Main Spring Boot application
- Startup configuration
- Application banner

### Configuration
📦 **config/PubSubConfig.java**
- Pub/Sub integration setup
- Message converter configuration
- Channel adapter configuration
- Manual ACK mode setup

### Controllers
📦 **controller/ClaimController.java**
- REST API endpoints
- `/api/claims/publish` - Single claim
- `/api/claims/publish/batch` - Multiple claims
- `/api/claims/health` - Health check
- `/api/claims/info` - Service info

### Services
📦 **service/ClaimPublisher.java**
- Publishes messages to Pub/Sub topic
- Synchronous publishing
- JSON serialization

📦 **service/BatchClaimConsumer.java**
- Batch message accumulation
- Parallel processing
- ACK/NACK logic
- Retry handling

📦 **service/NetflixApiService.java**
- Netflix API simulation
- Configurable response rates
- Intentional failure support
- **Replace with real API in production**

### Models
📦 **model/ClaimRequest.java**
- Claim request data structure
- claimId, userId, timestamp, metadata

📦 **model/ClaimResponse.java**
- Netflix API response structure
- status, message, processing time

📦 **model/ClaimStatus.java**
- Status enumeration
- CLAIMED, NOT_CLAIMED, PROCESSING, ERROR, NOT_FOUND

### Configuration File
📦 **application.yml**
- Spring Boot configuration
- Pub/Sub settings
- Batch processing config
- Netflix API simulation settings
- Logging configuration

---

## 📚 Documentation by Audience

### For Developers
1. **[QUICKSTART.md](QUICKSTART.md)** - Get started fast
2. **[SETUP-GUIDE.md](SETUP-GUIDE.md)** - Complete setup
3. **[ARCHITECTURE-EXPLANATION.md](ARCHITECTURE-EXPLANATION.md)** - Understand the code
4. **[README.md](README.md)** - Reference guide

### For Testers
1. **[QUICKSTART.md](QUICKSTART.md)** - Initial setup
2. **[API-TESTING-GUIDE.md](API-TESTING-GUIDE.md)** - Testing scenarios
3. **test-api.sh** - Testing tool
4. **[README.md](README.md)** - Testing section

### For Architects
1. **[PROJECT-SUMMARY.md](PROJECT-SUMMARY.md)** - Overview
2. **[ARCHITECTURE-EXPLANATION.md](ARCHITECTURE-EXPLANATION.md)** - Technical details
3. **[README.md](README.md)** - Complete documentation

### For Managers
1. **[PROJECT-SUMMARY.md](PROJECT-SUMMARY.md)** - Executive summary
2. **[README.md](README.md)** - Feature overview

---

## 🎯 Documentation by Task

### "I want to set up the project"
→ **[SETUP-GUIDE.md](SETUP-GUIDE.md)** or **[QUICKSTART.md](QUICKSTART.md)**

### "I want to understand the architecture"
→ **[ARCHITECTURE-EXPLANATION.md](ARCHITECTURE-EXPLANATION.md)**

### "I want to test the APIs"
→ **[API-TESTING-GUIDE.md](API-TESTING-GUIDE.md)**

### "I want to understand retry behavior"
→ **[ARCHITECTURE-EXPLANATION.md](ARCHITECTURE-EXPLANATION.md)** (Retry section)

### "I want to see all features"
→ **[PROJECT-SUMMARY.md](PROJECT-SUMMARY.md)**

### "I need troubleshooting help"
→ **[SETUP-GUIDE.md](SETUP-GUIDE.md)** (Troubleshooting section)

### "I want to run tests"
→ **test-api.sh** and **[API-TESTING-GUIDE.md](API-TESTING-GUIDE.md)**

### "I want production deployment guide"
→ **[ARCHITECTURE-EXPLANATION.md](ARCHITECTURE-EXPLANATION.md)** (Production Readiness)

---

## 🔧 Quick Commands Reference

### Setup Commands
```bash
# Set project ID
export GCP_PROJECT_ID="your-project-id"

# Authenticate
gcloud auth application-default login

# Create Pub/Sub resources
./setup-pubsub.sh

# Build project
mvn clean package

# Run application
mvn spring-boot:run
```

### Testing Commands
```bash
# Health check
curl http://localhost:8080/api/claims/health

# Publish single claim
curl -X POST http://localhost:8080/api/claims/publish \
  -H "Content-Type: application/json" \
  -d '{"userId":"USER-123","metadata":"Test"}'

# Publish batch
curl -X POST "http://localhost:8080/api/claims/publish/batch?count=10&userId=TEST"

# Interactive testing
./test-api.sh
```

### Monitoring Commands
```bash
# Check subscription
gcloud pubsub subscriptions describe netflix-claim-poll-sub \
  --project=$GCP_PROJECT_ID

# Check DLQ
gcloud pubsub subscriptions pull netflix-claim-poll-dl-sub \
  --limit=5 --project=$GCP_PROJECT_ID

# View logs
tail -f logs/application.log
```

---

## 📋 File Summary

| File | Type | Lines | Purpose |
|------|------|-------|---------|
| README.md | Doc | ~550 | Main documentation |
| QUICKSTART.md | Doc | ~180 | 5-minute setup |
| SETUP-GUIDE.md | Doc | ~450 | Detailed setup |
| API-TESTING-GUIDE.md | Doc | ~580 | API testing guide |
| ARCHITECTURE-EXPLANATION.md | Doc | ~650 | Architecture details |
| PROJECT-SUMMARY.md | Doc | ~550 | Project overview |
| INDEX.md | Doc | ~250 | This file |
| setup-pubsub.sh | Script | ~120 | Pub/Sub setup |
| test-api.sh | Script | ~180 | API testing |
| pom.xml | Config | ~90 | Maven config |
| application.yml | Config | ~70 | App config |
| NetflixClaimPollApplication.java | Java | ~50 | Main app |
| PubSubConfig.java | Java | ~80 | Config |
| ClaimController.java | Java | ~160 | REST API |
| ClaimPublisher.java | Java | ~75 | Publisher |
| BatchClaimConsumer.java | Java | ~400 | Consumer |
| NetflixApiService.java | Java | ~110 | API mock |
| ClaimRequest.java | Java | ~35 | Model |
| ClaimResponse.java | Java | ~35 | Model |
| ClaimStatus.java | Java | ~15 | Enum |

**Total Documentation**: ~2,900 lines  
**Total Code**: ~960 lines  
**Total Scripts**: ~300 lines

---

## 🎓 Learning Path

### Day 1: Setup & Basic Understanding
1. Read **PROJECT-SUMMARY.md** (15 min)
2. Follow **QUICKSTART.md** (15 min)
3. Run application and test basic APIs (30 min)

### Day 2: Deep Dive
1. Read **ARCHITECTURE-EXPLANATION.md** (45 min)
2. Review source code (60 min)
3. Test retry scenarios (30 min)

### Day 3: Advanced Testing
1. Read **API-TESTING-GUIDE.md** (30 min)
2. Run all test scenarios (60 min)
3. Monitor retries and DLQ (30 min)

### Day 4: Production Preparation
1. Review production checklist in **ARCHITECTURE-EXPLANATION.md**
2. Plan real Netflix API integration
3. Design monitoring and alerting strategy

---

## 🆘 Getting Help

### Documentation Not Clear?
- Check multiple documents - they complement each other
- Look for examples in **API-TESTING-GUIDE.md**
- Review source code comments

### Setup Issues?
- **SETUP-GUIDE.md** has detailed troubleshooting
- Verify prerequisites (Java 11, Maven, gcloud)
- Check GCP authentication

### Testing Problems?
- Use **test-api.sh** for easier testing
- Check application logs
- Verify Pub/Sub resources exist

### Understanding Architecture?
- **ARCHITECTURE-EXPLANATION.md** has diagrams and flows
- Review message flow scenarios
- Check batch processing explanation

---

## ✅ Checklist for New Users

- [ ] Read PROJECT-SUMMARY.md
- [ ] Follow QUICKSTART.md
- [ ] Set up GCP project and authenticate
- [ ] Run setup-pubsub.sh
- [ ] Build and start application
- [ ] Test with test-api.sh
- [ ] Publish test messages
- [ ] Observe batch processing in logs
- [ ] Enable intentional failures
- [ ] Monitor retries
- [ ] Check Dead Letter Queue
- [ ] Read ARCHITECTURE-EXPLANATION.md
- [ ] Review source code
- [ ] Plan production deployment

---

## 🎉 Success Indicators

You're ready for production when:

✅ All documentation read and understood  
✅ Application runs without errors  
✅ Messages publish and process successfully  
✅ Retries work as expected  
✅ DLQ receives failed messages  
✅ You understand ACK/NACK decisions  
✅ Monitoring shows accurate metrics  
✅ You can explain the architecture  
✅ You've tested edge cases  
✅ Production checklist completed  

---

## 📞 Support

For issues or questions:
1. Check relevant documentation
2. Review troubleshooting sections
3. Examine application logs
4. Verify GCP Console metrics

---

**Documentation Version**: 1.0  
**Last Updated**: 2024-01-15  
**Total Pages**: 7 documents + 2 scripts + source code

---

**Happy Learning!** 🚀

Start with **QUICKSTART.md** if you're new, or **README.md** for comprehensive documentation.
