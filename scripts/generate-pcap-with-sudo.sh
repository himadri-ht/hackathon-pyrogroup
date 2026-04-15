#!/bin/bash

echo "=== Generating transaction_flow.pcap ==="
echo ""
echo "This will capture REST + Diameter traffic for 10 transactions"
echo ""

# Check if running as root
if [ "$EUID" -ne 0 ]; then 
    echo "⚠️  This script needs root privileges to capture packets"
    echo "   Re-running with sudo..."
    exec sudo "$0" "$@"
fi

TEMP_PCAP="/tmp/transaction_flow_temp.pcap"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_DIR="$(dirname "$SCRIPT_DIR")"
FINAL_PCAP="$PROJECT_DIR/transaction_flow.pcap"
CAPTURE_DURATION=20

echo "📸 Starting packet capture..."
echo "   Interface: lo (loopback)"
echo "   Ports: 8080 (REST) + 3868 (Diameter)"
echo "   Duration: ${CAPTURE_DURATION}s"
echo "   Output: $FINAL_PCAP"
echo ""

# Start tshark capture to /tmp (root has permissions)
tshark -i lo -w "$TEMP_PCAP" -f "port 8080 or port 3868" > /tmp/tshark.log 2>&1 &
TSHARK_PID=$!

echo "Capture started (PID: $TSHARK_PID)"
echo ""

# Wait for tshark to initialize
sleep 2

echo "🚀 Sending 10 charge requests as regular user..."
echo ""

# Run as the actual user (not root)
ACTUAL_USER="${SUDO_USER:-$USER}"
sudo -u "$ACTUAL_USER" bash << 'ENDUSER'
for i in {1..10}; do
    MSISDN="91987654${i}210"
    echo "  Request $i: MSISDN=$MSISDN"
    
    curl -s -X POST http://localhost:8080/api/v1/charge \
        -H "Content-Type: application/json" \
        -d "{\"msisdn\": \"$MSISDN\"}" > /dev/null
    
    sleep 1
done
ENDUSER

echo ""
echo "⏳ Waiting for final packets..."
sleep 3

echo ""
echo "🛑 Stopping capture..."
kill $TSHARK_PID 2>/dev/null
sleep 2

# Move from /tmp to final location and fix permissions
if [ -f "$TEMP_PCAP" ]; then
    mv "$TEMP_PCAP" "$FINAL_PCAP"
    ACTUAL_USER="${SUDO_USER:-$USER}"
    if [ -n "$ACTUAL_USER" ] && [ "$ACTUAL_USER" != "root" ]; then
        chown "$ACTUAL_USER" "$FINAL_PCAP" 2>/dev/null
    fi
    chmod 644 "$FINAL_PCAP"
fi

echo ""
echo "📊 Analyzing captured traffic..."
echo "========================================"

PCAP_FILE="$FINAL_PCAP"

if [ -f "$PCAP_FILE" ]; then
    FILE_SIZE=$(ls -lh "$PCAP_FILE" | awk '{print $5}')
    echo "✅ PCAP created: $PCAP_FILE ($FILE_SIZE)"
    echo ""
    
    TOTAL_PACKETS=$(tshark -r "$PCAP_FILE" 2>&1 | wc -l)
    echo "Total packets: $TOTAL_PACKETS"
    
    HTTP_COUNT=$(tshark -r "$PCAP_FILE" -Y "http" 2>&1 | wc -l)
    echo "HTTP packets: $HTTP_COUNT"
    
    DIAMETER_COUNT=$(tshark -r "$PCAP_FILE" -Y "diameter" 2>&1 | wc -l)
    echo "Diameter messages: $DIAMETER_COUNT"
    
    CER_COUNT=$(tshark -r "$PCAP_FILE" -Y "diameter.cmd.code == 257" 2>&1 | wc -l)
    echo "  - CER/CEA: $CER_COUNT"
    
    CCR_COUNT=$(tshark -r "$PCAP_FILE" -Y "diameter.cmd.code == 272" 2>&1 | wc -l)
    echo "  - CCR/CCA: $CCR_COUNT"
    
    echo ""
    echo "Sample packets (first 15):"
    tshark -r "$PCAP_FILE" -c 15 2>&1
    
    echo ""
    echo "🎉 SUCCESS! transaction_flow.pcap is ready!"
    echo ""
    echo "✅ Contains:"
    echo "   - REST API calls (HTTP)"
    echo "   - Diameter CER/CEA handshake"
    echo "   - $((CCR_COUNT / 2)) CCR/CCA transaction pairs"
    echo ""
    echo "View with Wireshark: wireshark $PCAP_FILE"
else
    echo "❌ Failed to create PCAP"
    cat /tmp/tshark.log
fi
