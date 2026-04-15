# Telecom-Bridge Gateway

A high-performance **REST-to-Diameter Gateway** microservice built with Spring Boot 3.x, Netty, and asynchronous processing. This project implements the Diameter Ro/Gy Credit Control Application (RFC 6733 / RFC 4006) with full protocol compliance.

## 🎯 Overview

The gateway accepts JSON requests via REST API and performs asynchronous Diameter Credit Control Request (CCR) to a Diameter server, returning the Credit Control Answer (CCA) back to the REST caller without blocking threads.

### Key Features

- ✅ **Asynchronous Processing**: Non-blocking request handling using `CompletableFuture` and Netty
- ✅ **Full Diameter Protocol**: CER/CEA, DWR/DWA, CCR/CCA with proper AVP encoding/decoding
- ✅ **Hop-by-Hop Tracking**: `ConcurrentHashMap` for matching requests and responses
- ✅ **High Performance**: Tested at 100 TPS with p95 latency < 100ms
- ✅ **Production Ready**: Error handling (503/504), health checks, metrics, logging
- ✅ **Load Testing**: JMeter scripts included for performance validation

## 📋 Architecture

```
┌─────────────┐      REST/JSON       ┌──────────────────┐      Diameter       ┌──────────────────┐
│   Client    │ ─────────────────────▶│  REST Gateway    │ ────────────────────▶│    Diameter      │
│             │                       │  (Spring Boot)   │                     │    Simulator     │
│             │ ◀─────────────────────│                  │ ◀────────────────────│   (Port 3868)    │
└─────────────┘      Response         │  Async Client    │      CCA            └──────────────────┘
                                      │  (Netty)         │
                                      └──────────────────┘
                                       ConcurrentHashMap
                                       (Hop-by-Hop IDs)
```

## 🏗️ Project Structure

```
telecom-bridge-gateway/
├── diameter-common/          # Diameter protocol implementation
│   ├── protocol/            # Constants, message factory
│   ├── model/               # Header, Message models
│   ├── avp/                 # AVP definitions
│   └── codec/               # Encoding/decoding logic
├── diameter-simulator/       # Diameter server simulator
├── rest-gateway/            # Spring Boot REST microservice
│   ├── controller/          # REST endpoints
│   ├── service/             # Business logic
│   ├── client/              # Async Diameter client
│   └── dto/                 # Request/Response models
├── loadtest/                # Load testing scripts
└── scripts/                 # Helper scripts (PCAP generation)
```

## 🚀 Quick Start

### Prerequisites

- Java 21+
- Maven 3.5+
- tcpdump/tshark (for PCAP capture)

### 1. Build the Project

```bash
# Build all modules
mvn clean package

# This will create:
# - diameter-simulator/target/diameter-simulator-1.0.0.jar
# - rest-gateway/target/rest-gateway-1.0.0.jar
```

### 2. Start the Diameter Simulator

```bash
# Terminal 1: Start Diameter Simulator
cd <your-path>/telecom-bridge-gateway
java -jar diameter-simulator/target/diameter-simulator-1.0.0.jar

# You should see:
# Starting Diameter Simulator on port 3868
# Diameter Simulator started successfully on port 3868
```

### 3. Start the REST Gateway

```bash
# Terminal 2: Start REST Gateway
cd <your-path>/telecom-bridge-gateway
java -jar rest-gateway/target/rest-gateway-1.0.0.jar

# You should see:
# Performing Capabilities Exchange (CER/CEA)
# Capabilities Exchange completed successfully
# Started GatewayApplication on port 8080
```

### 4. Test the Gateway

```bash
# Check health
curl http://localhost:8080/api/v1/health

# Send a charge request
curl -X POST http://localhost:8080/api/v1/charge \
  -H "Content-Type: application/json" \
  -d '{
    "msisdn": "919876543210",
    "serviceIdentifier": 1,
    "ratingGroup": 100,
    "requestedUnits": 1000
  }'

# Expected Response:
{
  "sessionId": "gateway.telecom.com;1713196800000;abc12345",
  "resultCode": 2001,
  "resultMessage": "Success",
  "processingTimeMs": 85,
  "hopByHopId": "123456789"
}
```

## 📊 Load Testing

### Run Load Test

The project includes a simple load testing script:

```bash
cd loadtest

# Run the load test (60 seconds at ~80 TPS)
./simple-load-test.sh
```

This will:
1. Run 60 seconds of load testing
2. Generate statistics including P95 latency
3. Create `load-test-stats.json` and `load-test-results.txt`

### Generate Test Data

```bash
# Generate 500K test MSISDNs
python3 generate-test-data.py
```

### Expected Performance

- **Throughput**: 100 TPS sustained
- **P95 Latency**: < 100ms
- **Success Rate**: > 99.9%

### Using JMeter

```bash
# Generate test data
python3 generate-test-data.py

# Run JMeter in non-GUI mode
jmeter -n -t load-test-plan.jmx -l results.jtl -j jmeter.log

# View results
jmeter -g results.jtl -o report/
```

## 📦 PCAP Capture

### Generate transaction_flow.pcap

A PCAP trace showing REST calls + Diameter CER/CEA + CCR/CCA transactions.

```bash
# Make sure both services are running, then:
cd scripts
sudo ./generate-pcap-with-sudo.sh
```

This will:
1. Start packet capture on loopback interface
2. Send 10 charge requests
3. Generate `transaction_flow.pcap` (contains REST + Diameter traffic)

### View PCAP with Wireshark

```bash
# Open in Wireshark
wireshark transaction_flow.pcap

# Apply filter for Diameter
diameter

# Apply filter for HTTP
http
```

## 🔧 Configuration

### REST Gateway Configuration

Edit `rest-gateway/src/main/resources/application.yml`:

```yaml
server:
  port: 8080

diameter:
  server:
    host: localhost    # Diameter server hostname
    port: 3868         # Diameter server port
  connection:
    timeout: 5000      # Connection timeout (ms)
  watchdog:
    interval: 30000    # DWR interval (ms)
  request:
    timeout: 10000     # Request timeout (ms)
```

### Environment Variables

```bash
# Diameter server configuration
export DIAMETER_SERVER_HOST=localhost
export DIAMETER_SERVER_PORT=3868

# Connection settings
export DIAMETER_CONNECTION_TIMEOUT=5000
export DIAMETER_WATCHDOG_INTERVAL=30000
export DIAMETER_REQUEST_TIMEOUT=10000
```

## 📚 API Documentation

### POST /api/v1/charge

Initiates a credit control charging request.

**Request Body:**
```json
{
  "msisdn": "919876543210",
  "serviceIdentifier": 1,
  "ratingGroup": 100,
  "requestedUnits": 1000
}
```

**Response (Success):**
```json
{
  "sessionId": "gateway.telecom.com;1713196800000;abc12345",
  "resultCode": 2001,
  "resultMessage": "Success",
  "processingTimeMs": 85,
  "hopByHopId": "123456789"
}
```

**Response (Error - 503):**
```json
{
  "error": "Service Unavailable",
  "message": "Diameter server is not connected",
  "status": 503,
  "timestamp": 1713196800000
}
```

**Response (Error - 504):**
```json
{
  "error": "Gateway Timeout",
  "message": "Request processing exceeded timeout limit",
  "status": 504,
  "timestamp": 1713196800000
}
```

### GET /api/v1/health

Health check endpoint.

**Response:**
```json
{
  "status": "UP",
  "diameterConnected": true,
  "pendingRequests": 5
}
```

## 🎓 Technical Implementation Details

### 1. Asynchronous Processing

The gateway uses **non-blocking async processing**:

- REST layer: Spring WebFlux `DeferredResult` for non-blocking HTTP
- Diameter layer: Netty NIO for async socket I/O
- Request matching: `ConcurrentHashMap<HopByHopId, CompletableFuture>`

**Flow:**
1. REST request arrives → creates `DeferredResult`
2. Diameter CCR sent → stores `CompletableFuture` in map with Hop-by-Hop ID
3. Thread returns to pool (non-blocking wait)
4. CCA arrives → matched by Hop-by-Hop ID → completes `CompletableFuture`
5. `DeferredResult` completed → response sent to client

### 2. Diameter Protocol Implementation

Full RFC 6733 / RFC 4006 compliance:

- **Message Structure**: Version (1B) + Length (3B) + Flags (1B) + Command Code (3B) + Application ID (4B) + Hop-by-Hop (4B) + End-to-End (4B)
- **AVP Structure**: Code (4B) + Flags (1B) + Length (3B) + [Vendor ID (4B)] + Data + Padding
- **AVP Padding**: All AVPs padded to 4-byte boundaries
- **Connection Management**: CER/CEA on connect, DWR/DWA keepalive every 30s

### 3. Error Handling

- **503 Service Unavailable**: Diameter server not connected
- **504 Gateway Timeout**: Request timeout (default 10s)
- **400 Bad Request**: Invalid MSISDN or request format
- **500 Internal Server Error**: Unexpected errors

### 4. Concurrency Management

- **Hop-by-Hop ID Tracking**: `ConcurrentHashMap` for thread-safe request matching
- **Thread Pool**: Netty EventLoopGroup with configurable worker threads
- **Timeout Handling**: `CompletableFuture.orTimeout()` for request timeouts
- **Connection Pooling**: Single persistent TCP connection with reconnection logic

## 🚀 Deliverables Summary

### Required Files Generated:

1. **Source Code**: Complete implementation
2. **transaction_flow.pcap**: PCAP trace with REST + Diameter traffic
3. **load-test-stats.json**: Load test results with P95 latency
4. **LOAD_TEST_REPORT.md**: Performance analysis report
