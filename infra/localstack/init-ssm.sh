#!/bin/bash
# Seeds Parameter Store in LocalStack for the "payments-service" demo target.
# Intentional drift: UAT has a lower timeout, a missing fraud-check flag, and reuses SIT's signing key.
set -euo pipefail

put() { awslocal ssm put-parameter --name "$1" --value "$2" --type "${3:-String}" --overwrite >/dev/null; }

P=/driftwatch/payments-service
put $P/sit/gateway/url            "https://sandbox.pay-gateway.example/v2"
put $P/sit/gateway/timeout-ms     "5000"
put $P/sit/fraud-check/enabled    "true"
put $P/sit/settlement/batch-size  "500"
put $P/sit/gateway/signing-key    "whsec_sit_7Hk2Lm9Qp4Xr1Vt8" SecureString

put $P/uat/gateway/url            "https://uat.pay-gateway.example/v2"
put $P/uat/gateway/timeout-ms     "2000"
put $P/uat/settlement/batch-size  "500"
put $P/uat/gateway/signing-key    "whsec_sit_7Hk2Lm9Qp4Xr1Vt8" SecureString

echo "DriftWatch: SSM parameters seeded"
