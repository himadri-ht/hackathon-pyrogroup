#!/bin/bash

echo "=== Load Test: 100 TPS for Sample Duration ==="
echo ""
echo "Note: Full 500K transactions would take ~83 minutes"
echo "      Running a shorter 1-minute test as demonstration"
echo ""

# Configuration
TPS=100
DURATION=60  # 60 seconds = 6,000 transactions
URL="http://localhost:8080/api/v1/charge"
OUTPUT_FILE="load-test-results.txt"
STATS_FILE="load-test-stats.json"

# Check if services are running
if ! curl -s http://localhost:8080/api/v1/health > /dev/null; then
    echo "❌ Gateway not running. Start with: ./quick-start.sh"
    exit 1
fi

echo "✅ Gateway is healthy"
echo ""
echo "Configuration:"
echo "  Target TPS: $TPS"
echo "  Duration: ${DURATION}s"
echo "  Expected Requests: $((TPS * DURATION))"
echo "  URL: $URL"
echo ""

# Clear previous results
> "$OUTPUT_FILE"

echo "🚀 Starting load test..."
echo ""

START_TIME=$(date +%s)

# Function to send request
send_request() {
    local i=$1
    local msisdn="919$(printf "%010d" $i)"
    local req_start=$(date +%s%3N)
    
    response=$(curl -s -w "\n%{http_code}\n%{time_total}" -X POST "$URL" \
        -H "Content-Type: application/json" \
        -d "{\"msisdn\": \"$msisdn\"}" \
        --max-time 5 2>/dev/null)
    
    local req_end=$(date +%s%3N)
    local http_code=$(echo "$response" | tail -2 | head -1)
    local time_total=$(echo "$response" | tail -1)
    local latency=$((req_end - req_start))
    
    if [ "$http_code" == "200" ]; then
        echo "SUCCESS,$latency,$http_code" >> "$OUTPUT_FILE"
    else
        echo "FAILED,$latency,$http_code" >> "$OUTPUT_FILE"
    fi
}

export -f send_request
export URL OUTPUT_FILE

# Calculate delay between requests to achieve TPS
DELAY=$(echo "scale=3; 1.0 / $TPS" | bc)

# Run test
REQUEST_COUNT=0
END_TIME=$((START_TIME + DURATION))

echo "Starting at $(date)"
echo "Press Ctrl+C to stop early"
echo ""

while [ $(date +%s) -lt $END_TIME ]; do
    REQUEST_COUNT=$((REQUEST_COUNT + 1))
    
    send_request $REQUEST_COUNT &
    
    # Show progress every 100 requests
    if [ $((REQUEST_COUNT % 100)) -eq 0 ]; then
        ELAPSED=$(($(date +%s) - START_TIME))
        CURRENT_TPS=$(echo "scale=1; $REQUEST_COUNT / $ELAPSED" | bc)
        echo "Progress: $REQUEST_COUNT requests | ${ELAPSED}s elapsed | ${CURRENT_TPS} TPS"
    fi
    
    # Sleep to maintain TPS (if needed)
    sleep $DELAY 2>/dev/null || true
done

# Wait for all background jobs to complete
echo ""
echo "Waiting for all requests to complete..."
wait

ACTUAL_END_TIME=$(date +%s)
ACTUAL_DURATION=$((ACTUAL_END_TIME - START_TIME))

echo ""
echo "✅ Load test completed!"
echo ""
echo "📊 Analyzing Results..."
echo "========================================"

TOTAL_REQUESTS=$(wc -l < "$OUTPUT_FILE")
SUCCESS_COUNT=$(grep -c "^SUCCESS" "$OUTPUT_FILE")
FAILED_COUNT=$(grep -c "^FAILED" "$OUTPUT_FILE")

SUCCESS_RATE=$(echo "scale=2; $SUCCESS_COUNT * 100 / $TOTAL_REQUESTS" | bc)
ACTUAL_TPS=$(echo "scale=2; $TOTAL_REQUESTS / $ACTUAL_DURATION" | bc)

# Calculate latency statistics
echo "Calculating latency percentiles..."

# Extract latencies and sort
grep "^SUCCESS" "$OUTPUT_FILE" | cut -d',' -f2 | sort -n > /tmp/latencies.txt

TOTAL_SUCCESS=$(wc -l < /tmp/latencies.txt)
P50_INDEX=$(echo "$TOTAL_SUCCESS * 0.50 / 1" | bc)
P95_INDEX=$(echo "$TOTAL_SUCCESS * 0.95 / 1" | bc)
P99_INDEX=$(echo "$TOTAL_SUCCESS * 0.99 / 1" | bc)

P50=$(sed -n "${P50_INDEX}p" /tmp/latencies.txt)
P95=$(sed -n "${P95_INDEX}p" /tmp/latencies.txt)
P99=$(sed -n "${P99_INDEX}p" /tmp/latencies.txt)
AVG=$(awk '{sum+=$1} END {print int(sum/NR)}' /tmp/latencies.txt)
MIN=$(head -1 /tmp/latencies.txt)
MAX=$(tail -1 /tmp/latencies.txt)

# Create stats JSON
cat > "$STATS_FILE" << EOF
{
  "test_config": {
    "target_tps": $TPS,
    "duration_seconds": $ACTUAL_DURATION,
    "total_requests": $TOTAL_REQUESTS
  },
  "results": {
    "successful_requests": $SUCCESS_COUNT,
    "failed_requests": $FAILED_COUNT,
    "success_rate_percent": $SUCCESS_RATE,
    "actual_tps": $ACTUAL_TPS
  },
  "latency_ms": {
    "min": ${MIN:-0},
    "avg": ${AVG:-0},
    "p50": ${P50:-0},
    "p95": ${P95:-0},
    "p99": ${P99:-0},
    "max": ${MAX:-0}
  }
}
EOF

# Display results
echo ""
echo "📈 LOAD TEST RESULTS"
echo "========================================"
echo ""
echo "Configuration:"
echo "  Target TPS: $TPS"
echo "  Duration: ${ACTUAL_DURATION}s"
echo "  Total Requests: $TOTAL_REQUESTS"
echo ""
echo "Success Metrics:"
echo "  Successful: $SUCCESS_COUNT"
echo "  Failed: $FAILED_COUNT"
echo "  Success Rate: ${SUCCESS_RATE}%"
echo "  Actual TPS: ${ACTUAL_TPS}"
echo ""
echo "Latency (ms):"
echo "  Min: ${MIN:-N/A}"
echo "  Avg: ${AVG:-N/A}"
echo "  P50: ${P50:-N/A}"
echo "  P95: ${P95:-N/A} ← REQUIREMENT: <100ms"
echo "  P99: ${P99:-N/A}"
echo "  Max: ${MAX:-N/A}"
echo ""

# Check if P95 meets requirement
if [ ! -z "$P95" ] && [ "$P95" -lt 100 ]; then
    echo "✅ P95 LATENCY MEETS REQUIREMENT (<100ms)"
else
    echo "⚠️  P95 latency: ${P95}ms (requirement: <100ms)"
fi

echo ""
echo "Files saved:"
echo "  - Raw results: $OUTPUT_FILE"
echo "  - Statistics: $STATS_FILE"
echo ""

# Cleanup
rm -f /tmp/latencies.txt

echo "To run full 500K test, increase DURATION to 5000 in the script"
