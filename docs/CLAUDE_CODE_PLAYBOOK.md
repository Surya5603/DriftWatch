# Building DriftWatch with Claude Code: playbook

## The one rule
**Claude Code writes fast; you must understand everything it writes.** An interviewer will open any file
and ask "why?". If you can't answer, it doesn't go in. Use Claude Code as a senior pair programmer, not a vending machine.

---

## 0. One-time setup

```bash
# 1. Unzip, enter the repo, make it a git repo
cd driftwatch
git init && git add . && git commit -m "feat: phase 1 core platform (drift detection, timeline, UI)"

# 2. Create an EMPTY repo on GitHub named driftwatch (no README), then:
git branch -M main
git remote add origin https://github.com/<your-username>/driftwatch.git
git push -u origin main

# 3. Start Claude Code inside the repo
claude
```

You need locally: **JDK 21, Maven 3.9+, Node 22, Docker Desktop**.
`CLAUDE.md` is already written, so Claude Code knows the project, rules and commands from the first message.
You don't need `/init`.

---

## 1. The loop (every feature, every session)

1. **One feature per session.** Start with a clean context (`/clear`) for each new feature.
2. **Plan first:** press `Shift+Tab` to cycle into **Plan mode**, describe the feature, read the plan, push back, approve.
3. **Implement:** let it write code + tests.
4. **Verify:** `/verify` (custom command below) runs the build and tests.
5. **Understand:** `/explain <file or class>`. Read the diff yourself (`git diff`). Ask until it's clear.
6. **Commit:** small Conventional Commits. Push a branch → open a PR → CI runs → merge.
7. **Interview yourself:** `/interview-me <topic>` once a week.

Branch per phase: `phase-1-hardening`, `phase-2-agent`, …

---

## 2. Custom slash commands (already in `.claude/commands/`)

| Command | What it does |
|---|---|
| `/verify` | Runs `mvn verify` + UI build, fixes failures, reports what it changed |
| `/explain <target>` | Explains a file/class like a senior engineer: purpose, flow, patterns, trade-offs, likely interview questions |
| `/next-task` | Reads ROADMAP.md, finds the next unchecked task in the current phase, proposes a plan |
| `/interview-me <topic>` | Asks you 5 interview questions about your own code, one at a time, and grades the answers |

---

## 3. Phase 1 sessions (do these first, before applying anywhere)

### Session 1: make it build
```
Run `mvn verify` from the repo root. This code was written against Spring Boot 4.0.0 without being
compiled, so expect a few errors (Boot 4 starter names, Jackson 3 packages, API changes).
Fix them one at a time with minimal changes, explaining each fix. Do not change behaviour or remove tests.
Then bump Spring Boot and the AWS SDK BOM to the latest stable patch versions and re-run.
Finally add the Maven wrapper (mvn -N wrapper:wrapper) and update README commands to ./mvnw.
```

### Session 2: run it end to end
```
Start the whole stack with docker compose (infra/docker-compose.yml) and run scripts/demo.sh.
Diagnose anything that fails (Kafka listeners, LocalStack init, Actuator /env parsing, Mongo URI property names).
Show me the drift report for checkin-service and confirm it contains: MISSING feature.flags.mobile-boarding-pass,
WARN payments.timeout-ms, SHARED_SECRET db.password. Explain each fix.
```

### Session 3: integration tests
```
Plan mode. Add Testcontainers integration tests (MongoDB + Kafka) for:
1) CaptureService: first capture → SNAPSHOT_BASELINE; unchanged capture → no new snapshot; changed → CONFIG_CHANGED with correct diff
2) DriftService: DRIFT_DETECTED emitted only for newly appearing actionable keys, DRIFT_RESOLVED when fixed
3) TimelineService publishes to Kafka with the service name as key
Use a stub ConfigSource instead of real Actuator/SSM. Use the Boot 4 testcontainers support.
```

### Session 4: polish + publish
```
Take a real screenshot of the UI with the demo running (replace docs/ui-preview-mock-data.png),
update README, make sure CI is green on GitHub, and review the repo like a hiring manager:
list the top 5 things that would make a bad first impression and fix them.
```

**Now Phase 1 is "Built".** Update the resume, then start Phase 2.

---

## 4. Starting prompts for later phases

**Phase 2: first agent**
```
/next-task
Context: we're starting Phase 2 in docs/ROADMAP.md. Plan mode. First design the Incident model, the alert
ingestion endpoint in core and the incidents Kafka topic. Then propose the structure of a new Python
service driftwatch-agents (FastAPI + LangGraph) that consumes incidents with a shared consumer group and calls
the core REST API as tools. Llama 3 via Ollama. Explain LangGraph concepts as you go. I'm new to them.
```

**Phase 3: RAG**
```
Plan mode. Phase 3: design the ingestion pipeline and Pinecone hybrid index (BM25 full-text + dense).
Include: chunking strategy with reasoning, metadata schema, Prompt Guard 2 screening per chunk, query rewriting,
RRF fusion, reranking. Then design the retrieval eval (30 labelled queries; semantic vs BM25 vs hybrid).
```

**Phase 4: multi-agent + guardrails**
```
Plan mode. Phase 4: convert the single agent into a LangGraph supervisor with 4 parallel specialists + RCA writer.
Design the 4 guardrail layers from ROADMAP.md as separate, testable modules, with a test per attack
(prompt injection in a log line, secret in a config value, uncited claim, unapproved rollback).
```

**Phase 5: AgentCore**
```
Plan mode. Phase 5: deploy driftwatch-agents to Amazon Bedrock AgentCore Runtime. Map each AgentCore service
(Gateway, Memory, Identity, Observability, Policy) to our architecture. Start with a cost estimate and a teardown
script; I'm on a personal budget.
```

**Phase 6: prove it**
```
Plan mode. Phase 6: design the incident simulator (50 labelled incidents), the eval harness and k6 suites
(spike = alert storm, soak, stress) with CI thresholds. Then the transactional outbox refactor.
```

---

## 5. Habits that make this an interview weapon
- Keep `docs/DECISIONS.md` updated. Each ADR is a ready-made interview answer.
- After each phase, write 5 lines in the README "What I learned" section in your own words.
- Write at least one class per phase entirely yourself, then ask Claude Code to review it.
- Never paste real company code, config or secrets into prompts (TCS policy + common sense).
- If Claude Code proposes something you don't understand, say "explain like I'm going to be grilled on this", then decide.

## 6. Things not to do
- Don't let a session run long on many features; context gets muddy. `/clear` often.
- Don't accept "tests pass" without seeing the output.
- Don't push generated code you haven't read.
- Don't claim a phase on your resume until its "done when" is true.
