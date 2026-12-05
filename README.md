# DriftWatch

**Config drift detection and change timeline for Spring Boot services, becoming an AI incident investigator.**

"Works in SIT, breaks in UAT" is usually a config difference nobody noticed: a flag missing in one
environment, a timeout changed by hand in Parameter Store, a deploy that shipped right before the error spike.
DriftWatch captures the effective configuration of every service in every environment, compares them,
and records a timeline of every config change and deployment. That timeline is the evidence that
[later phases](docs/ROADMAP.md) hand to a team of AI agents to find root causes automatically.

![DriftWatch UI](docs/ui-preview-mock-data.png)
<sub>UI preview rendered with mock data. Replace with a live screenshot.</sub>

> **Status:** Phase 1 of 6 (core platform). See the [roadmap](docs/ROADMAP.md).

## What Phase 1 does

- **Captures config** from two kinds of source:
  - Spring Boot **Actuator** `/actuator/env` of running services (config-file property sources only, precedence-aware)
  - **AWS Systems Manager Parameter Store** paths (LocalStack locally), including SecureStrings
- **Masks secrets before anything is stored:** key-name patterns + Shannon-entropy detection + salted
  HMAC-SHA256 fingerprints. DriftWatch can tell that UAT's password differs from (or equals) SIT's without ever storing it.
- **Detects drift** between environments with severity rules:

  | Kind | Severity | Example |
  |---|---|---|
  | `MISSING` | HIGH | flag set in SIT, absent in UAT |
  | `VALUE_MISMATCH` | WARN | `payments.timeout-ms` 3000 vs 1500 |
  | `VALUE_MISMATCH` on expected keys / secrets | INFO | URLs, hosts; per-env passwords |
  | `SHARED_SECRET` | WARN | same signing key in SIT and UAT |

- **Tracks changes over time:** a snapshot is stored only when content changes (content hash), with a key-level diff.
- **Records deployments** from GitLab Deployment Hooks or any CI via a token-protected API.
- **Streams events** through **Kafka** (keyed by service) to a live **SSE** feed in the React dashboard.

## Architecture

```mermaid
flowchart LR
  subgraph Targets
    A1[checkin-service SIT<br/>/actuator/env]
    A2[checkin-service UAT<br/>/actuator/env]
    S[(AWS Parameter Store<br/>payments-service)]
    G[GitLab<br/>Deployment Hook]
  end

  subgraph Core[driftwatch-core · Spring Boot 4 / Java 21]
    SRC[ConfigSource strategy<br/>Actuator · SSM] --> MASK[SecretMasker<br/>patterns · entropy · HMAC]
    MASK --> SNAP[CaptureService<br/>hash · diff]
    SNAP --> DRIFT[DriftEngine]
    DEP[Deployment API] --> TL
    SNAP --> TL[TimelineService]
    DRIFT --> TL
  end

  A1 & A2 & S --> SRC
  G --> DEP
  SNAP & DRIFT & TL --> M[(MongoDB)]
  TL --> K[[Kafka<br/>driftwatch.events]]
  K --> SSE[SSE stream] --> UI[React UI]
```

## Quickstart

Requires Docker. One command runs everything (Mongo, Kafka in KRaft mode, LocalStack, two demo services, core, UI):

```bash
docker compose -f infra/docker-compose.yml up --build
# UI:  http://localhost:3000     API: http://localhost:8080/api/services
./scripts/demo.sh   # baseline → drift → GitLab deploy → Parameter Store change → timeline
```

Local development:

```bash
docker compose -f infra/docker-compose.yml up -d mongo kafka localstack checkin-sit checkin-uat
cd driftwatch-core && mvn spring-boot:run
cd driftwatch-ui && npm install && npm run dev      # http://localhost:3000
mvn verify                                          # all Java tests (repo root)
```

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/services` | services, per-environment source health, drift counts |
| GET | `/api/services/{service}/drift` | latest drift report |
| GET | `/api/services/{service}/snapshots?environment=uat` | snapshot history |
| GET | `/api/snapshots/{id}` | one masked snapshot |
| GET | `/api/timeline?service=&limit=` | timeline events |
| GET | `/api/stream` | live events (Server-Sent Events) |
| POST | `/api/capture` | capture all targets now |
| POST | `/api/webhooks/gitlab` | GitLab Deployment Hook (`X-Gitlab-Token`) |
| POST | `/api/deployments` | generic deployment event from any CI (`X-Gitlab-Token`) |

## Design decisions

Short ADRs in [docs/DECISIONS.md](docs/DECISIONS.md): fingerprints instead of secrets, snapshot-on-change,
Kafka keying and consumer-group semantics, the known Mongo→Kafka dual write (outbox planned), severity rules.

## Tech

Java 21 · Spring Boot 4 · Spring Kafka · Spring Data MongoDB · AWS SDK v2 (SSM) · Apache Kafka (KRaft) ·
MongoDB · LocalStack · React 19 · TypeScript · Vite · Docker Compose · GitHub Actions / GitLab CI

**Coming next:** LangGraph multi-agent RCA · Pinecone hybrid RAG · Llama 3 · guardrails (Prompt Guard 2, Llama Guard) ·
Amazon Bedrock AgentCore · k6. See the [roadmap](docs/ROADMAP.md).

## Repository layout

```
driftwatch-core/        Spring Boot core (sources, masking, drift, timeline, API)
demo-checkin-service/   demo target with SIT/UAT profiles and deliberate drift
driftwatch-ui/          React dashboard
infra/                  docker-compose + LocalStack Parameter Store seed
scripts/demo.sh         end-to-end demo
docs/                   roadmap, decisions, Claude Code playbook
```
