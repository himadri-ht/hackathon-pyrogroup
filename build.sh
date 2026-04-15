#!/bin/bash

echo "=== Building Telecom Bridge Gateway ==="
echo ""

# Check Java version
echo "Checking Java version..."
java -version

if [ $? -ne 0 ]; then
    echo "Error: Java is not installed or not in PATH"
    exit 1
fi

echo ""
echo "Building project with Maven..."
mvn clean package -DskipTests

if [ $? -eq 0 ]; then
    echo ""
    echo "✅ Build successful!"
    echo ""
    echo "Artifacts created:"
    echo "  - diameter-simulator/target/diameter-simulator-1.0.0.jar"
    echo "  - rest-gateway/target/rest-gateway-1.0.0.jar"
    echo ""
    echo "Next steps:"
    echo "  1. Start Diameter Simulator: java -jar diameter-simulator/target/diameter-simulator-1.0.0.jar"
    echo "  2. Start REST Gateway: java -jar rest-gateway/target/rest-gateway-1.0.0.jar"
    echo "  3. Test: curl http://localhost:8080/api/v1/health"
else
    echo ""
    echo "❌ Build failed! Check the error messages above."
    exit 1
fi
