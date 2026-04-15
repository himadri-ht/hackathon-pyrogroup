#!/bin/bash

echo "=== Telecom Bridge Gateway Load Test ==="
echo ""

# Check if JMeter is installed
if ! command -v jmeter &> /dev/null; then
    echo "Error: JMeter is not installed or not in PATH"
    echo "Please install JMeter from: https://jmeter.apache.org/download_jmeter.cgi"
    exit 1
fi

# Generate test data
echo "Generating test data (500K MSISDNs)..."
python3 generate-test-data.py

if [ ! -f "test-data.csv" ]; then
    echo "Error: Failed to generate test data"
    exit 1
fi

echo "Test data generated successfully"
echo ""

# Check if services are running
echo "Checking if gateway is available..."
if ! curl -s http://localhost:8080/api/v1/health > /dev/null; then
    echo "Warning: Gateway service is not responding on http://localhost:8080"
    echo "Please start the gateway service before running the load test"
    exit 1
fi

echo "Gateway is ready"
echo ""

# Run load test
echo "Starting load test..."
echo "Target: 100 TPS"
echo "Duration: ~5000 seconds (500K transactions)"
echo "Test results will be saved to: load-test-results.jtl"
echo ""

jmeter -n -t load-test-plan.jmx -l load-test-results.jtl -j jmeter.log

echo ""
echo "Load test completed!"
echo ""
echo "Results summary:"
echo "================"

# Display summary if awk is available
if command -v awk &> /dev/null; then
    echo ""
    echo "Processing results..."
    
    # Calculate statistics
    awk -F',' 'NR>1 {
        count++
        sum+=$2
        if($8=="true") success++
        else failed++
        latencies[NR]=$2
    }
    END {
        print "Total Requests:", count
        print "Successful:", success
        print "Failed:", failed
        print "Success Rate:", (success/count)*100 "%"
        print "Average Response Time:", sum/count "ms"
        
        # Calculate p95
        asort(latencies)
        p95_index = int(count * 0.95)
        print "P95 Response Time:", latencies[p95_index] "ms"
    }' load-test-results.jtl
else
    echo "Install 'awk' for detailed statistics"
fi

echo ""
echo "Full results available in: load-test-results.jtl"
echo "JMeter log available in: jmeter.log"
