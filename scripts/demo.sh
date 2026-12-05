#!/usr/bin/env bash
# Walks through the Phase 1 demo against a running compose stack.
# Usage: ./scripts/demo.sh
set -euo pipefail
API=${API:-http://localhost:8080/api}
TOKEN=${WEBHOOK_TOKEN:-local-dev-token-change-me}
COMPOSE="docker compose -f $(dirname "$0")/../infra/docker-compose.yml"

step() { printf "\n\033[1;36m▶ %s\033[0m\n" "$*"; }

step "1. Capture all targets now (baseline + drift)"
curl -s -X POST "$API/capture"; echo

step "2. Drift report for checkin-service (Actuator source)"
curl -s "$API/services/checkin-service/drift" | head -c 1500; echo

step "3. A deployment lands on UAT (simulating a GitLab Deployment Hook)"
curl -s -X POST "$API/webhooks/gitlab" \
  -H "Content-Type: application/json" -H "X-Gitlab-Token: $TOKEN" \
  -d '{"object_kind":"deployment","status":"success","environment":"uat","short_sha":"9f3c2ab",
       "project":{"name":"payments-service"},"user":{"username":"surya"},
       "deployable_url":"https://gitlab.example.com/payments/-/jobs/1234"}'; echo

step "4. Someone changes a UAT parameter in Parameter Store"
$COMPOSE exec -T localstack awslocal ssm put-parameter --overwrite \
  --name /driftwatch/payments-service/uat/settlement/batch-size --value 50 --type String >/dev/null
curl -s -X POST "$API/capture" >/dev/null

step "5. Timeline for payments-service: deploy, then config change, then new drift"
curl -s "$API/timeline?service=payments-service&limit=10" | head -c 2000; echo

step "Open the UI: http://localhost:3000"
