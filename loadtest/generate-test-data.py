import csv
import sys

# Generate test data for JMeter
with open('test-data.csv', 'w', newline='') as csvfile:
    writer = csv.writer(csvfile)
    writer.writerow(['msisdn'])
    
    # Generate 500,000 unique MSISDNs
    for i in range(500000):
        msisdn = f"91{9000000000 + i}"
        writer.writerow([msisdn])

print("Generated 500,000 test MSISDNs in test-data.csv")
