# DriftWatch AI — Phase-wise Roadmap

**End goal:** an autonomous incident investigator. When an alert fires, a team of AI agents inspects
config drift, deployments, logs and past incidents, then writes a root-cause report with evidence.
A human approves any fix.

**Pace assumption:** ~8–10 focused hours/week alongside the job. Estimates are ranges; quality > speed.

| Phase | Theme | Est. | Status |
|---|---|---|---|
| 1 | Core platform: drift detection + change timeline (no AI) | 1–2 wks | ✅ code delivered, needs local run + push |
| 2 | First agent: single-agent RCA with Llama 3 | 2–3 wks | ⏳ |
| 3 | Production RAG: Pinecone hybrid search + ingestion guardrail | 2 wks | ⏳ |
| 4 | Multi-agent + 4-layer guardrails + routing + caching | 3 wks | ⏳ |
| 5 | Amazon Bedrock AgentCore deployment | 2 wks | ⏳ |
| 6 | Prove it: simulator, evals, k6, hardening, write-up | 2–3 wks | ⏳ |

---

## Phase 1: Core platform (no AI)

**Goal:** a working system that captures config from many services and environments, finds drift,
and keeps a timeline of everything that changed. Every later phase uses this timeline as evidence.

**Delivered in this repo**
- Spring Boot 4 / Java 21 core: Actuator + AWS Parameter Store sources (Strategy pattern)
- Secret masking guardrail: key patterns + Shannon-entropy detection + salted HMAC fingerprints
- Drift engine: MISSING / VALUE_MISMATCH / SHARED_SECRET with severity rules
- Change detection with content hashing (snapshots stored only when something changed)
- GitLab Deployment Hook + generic deployment API (constant-time token check)
- Kafka event stream (`driftwatch.events`, keyed by service) → SSE live feed
- MongoDB persistence; React + TypeScript dashboard; Docker Compose for the whole stack
- Demo check-in service (SIT/UAT) and LocalStack SSM seed with deliberate drift
- Unit tests for all domain logic; GitHub Actions + GitLab CI

**Your remaining tasks (Claude Code sessions 1–4, see playbook)**
1. `mvn verify` passes locally; fix any Spring Boot 4 compile issues
2. `docker compose up` runs end to end; `scripts/demo.sh` works
3. Add Testcontainers integration tests (Mongo + Kafka) for `CaptureService` and `TimelineService`
4. Replace the mock screenshot with a real one; push to GitHub; CI is green

**Done when:** a fresh clone runs with one command, CI is green, and you can explain every class.

**Learning outcomes:** Kafka producers/consumers and partitions, consumer groups (broadcast vs
work-queue), MongoDB document modelling, AWS SDK v2 + Parameter Store, Docker multi-stage builds,
Compose healthchecks, SSE, CI pipelines.

**Resume (after "done when"):**
> Built a config drift detection platform (Spring Boot 4, Kafka, MongoDB, AWS Parameter Store) that
> snapshots service configuration across environments, masks secrets via salted HMAC fingerprints,
> and streams a live change timeline.

---

## Phase 2: First agent (single-agent RCA)

**Goal:** when drift or an alert appears, one AI agent investigates using tools and writes an RCA.

**Build**
- Core: `Incident` model + alert ingestion endpoint (Alertmanager-style webhook); `incidents` Kafka topic
- **Error-spike simulator** in the demo service (an endpoint that starts failing when a config key is wrong)
- New `driftwatch-agents` service: **Python 3.12 + FastAPI + LangGraph**
  - Consumes `incidents` with a *shared* consumer group (work-queue: each incident handled once)
  - Tools = typed calls to the core REST API: `get_drift`, `get_timeline`, `get_snapshot_diff`
  - Model: **Llama 3** via Ollama locally (interface kept swappable)
  - Writes the RCA back: `POST /api/incidents/{id}/rca` (structured output, Pydantic schema)
- UI: Incidents page with the RCA and the agent's step trace

**Done when:** break a config key in UAT → alert → the agent's RCA names the drifted key and the deploy before it.

**Learning:** LangGraph state graphs, tool calling, structured outputs, Python service design, polyglot Kafka.

---

## Phase 3: Production RAG (Pinecone hybrid search)

**Goal:** the agent learns from runbooks and past postmortems, not just live data.

**Build**
- `knowledge/` folder of 20–30 realistic runbooks and postmortems (write some, generate some, edit all)
- Async ingestion pipeline: upload → Kafka `docs.ingest` → parse → chunk → embed → index
- **Ingestion guardrail:** every chunk screened by **Llama Prompt Guard 2** before indexing
- **Pinecone hybrid index:** BM25 full-text + dense vectors, metadata (service, env, severity, doc type)
- Retrieval: query rewriting → metadata filter → hybrid retrieve → fusion (RRF) → reranker
- `search_runbooks` tool added to the agent
- **Retrieval eval:** 30 labelled queries; compare semantic-only vs BM25-only vs hybrid (recall@5, MRR)

**Done when:** the eval table shows hybrid beating semantic-only, with real numbers in the README.

**Learning:** chunking strategies, embeddings, sparse vs dense, RRF, reranking, retrieval metrics.

---

## Phase 4: Multi-agent + guardrails + routing

**Goal:** the full investigation team, made safe and cost-aware.

**Build**
- LangGraph **supervisor** + specialists running in parallel: config-drift, deploy-history, log, runbook
- **RCA writer** agent: every claim must cite evidence (snapshot id, event id, log line, doc chunk)
- **4-layer guardrails**
  1. Ingestion: Prompt Guard 2 (Phase 3)
  2. Input: secret/PII redaction before any prompt (reuse `SecretMasker` logic + Presidio); log lines treated as untrusted
  3. Output: **Llama Guard** safety check + **grounding check** (reject uncited claims)
  4. Action: remediation (rollback a parameter) only after **human approval** in the UI
- **LLM routing:** Llama 3 for classification/clustering/query rewriting; a stronger model for the final RCA
- **Semantic cache** (Redis + embeddings) for repeated alerts during alert storms
- Cost + token tracking per investigation

**Done when:** a log line containing a prompt-injection payload is blocked, a rollback waits for approval,
and cost per investigation with vs without routing/caching is measured.

---

## Phase 5: Amazon Bedrock AgentCore

**Goal:** run the agents on managed agent infrastructure, the way enterprises do.

**Build**
- **AgentCore Runtime:** deploy the LangGraph agent service
- **AgentCore Gateway:** expose the core REST API (OpenAPI) as MCP tools; connect your own MCP server
- **AgentCore Memory:** long-term incident history per service
- **AgentCore Identity:** Cognito-backed auth for invoking agents and approving actions
- **AgentCore Observability:** traces per investigation step
- **AgentCore Policy:** hard limits on which tools agents may call
- AWS billing alarm on day 1; tear down after demos

**Done when:** the same demo runs with agents on AgentCore, and a trace screenshot is in the README.

---

## Phase 6: Prove it

**Build**
- **Incident simulator:** generates 50 labelled incidents (bad config, bad deploy, Kafka lag, missing secret)
- **Eval harness:** RCA accuracy (root cause correct?), evidence precision, latency, cost; results table in README
- **k6 suites** (`perf/`): spike = alert storm (500 alerts / 60s), soak = 2h config churn, stress = RAG queries;
  p95 + error-rate thresholds enforced in CI
- **Hardening:** transactional outbox (fixes the Mongo→Kafka dual write), retries + circuit breakers
  (Resilience4j) on sources, idempotent consumers
- **Ship:** 3-minute demo video, architecture write-up blog post, portfolio page

**Done when:** a stranger can read the README in 5 minutes and understand what it does, how well it works
(numbers), and how it's built.

---

## Resume verb rule

| Status | Verb |
|---|---|
| Phase complete and pushed (code runs, tests pass) | **Built / Implemented** |
| In progress | **Designing / Building** |
| Not started | Don't list it |

Never claim a metric you haven't measured. Every number on the resume must be reproducible from this repo.
