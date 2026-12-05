# DriftWatch: context for Claude Code

## What this is
Portfolio project of Surya (Java/Spring Boot backend engineer, ~2 yrs, learning AI engineering).
DriftWatch detects config drift between environments and keeps a change timeline; later phases add
AI agents that investigate incidents. Full plan: `docs/ROADMAP.md`. Current phase: **Phase 1**.

## Learning mode (important)
Surya must be able to explain every line in interviews.
- Before writing code for a non-trivial task, give a short plan and wait for approval.
- After changes, explain *why* in 3–6 bullets: patterns used and trade-offs.
- When a task is small and educational, suggest he writes it himself and offer to review instead.
- Record significant design choices in `docs/DECISIONS.md` (ADR style, short).

## Layout
- `driftwatch-core/`: Spring Boot 4, Java 21. Packages: `model`, `guard`, `source`, `snapshot`, `drift`, `deploy`, `timeline`, `api`, `config`
- `demo-checkin-service/`: fake airline check-in service, profiles `sit` / `uat`, deliberate drift
- `driftwatch-ui/`: React 19 + TypeScript + Vite
- `infra/`: docker-compose (Mongo, Kafka KRaft, LocalStack SSM), LocalStack seed script
- `scripts/demo.sh`: end-to-end demo against the compose stack

## Commands
- Build + test all Java: `mvn verify` (repo root)
- Run core locally: `cd driftwatch-core && mvn spring-boot:run` (needs infra up)
- Infra only: `docker compose -f infra/docker-compose.yml up -d mongo kafka localstack checkin-sit checkin-uat`
- Whole stack: `docker compose -f infra/docker-compose.yml up --build` → UI http://localhost:3000
- UI dev: `cd driftwatch-ui && npm install && npm run dev`

## Rules
- **Secrets:** raw config values must never be logged, persisted, returned by the API or sent to an LLM.
  Everything goes through `SecretMasker`. `RawValue.toString()` is redacted on purpose; keep it that way.
- **Pure domain logic:** `DriftEngine`, `ChangeDetector`, `SecretMasker`, parsers have no Spring imports
  and are unit-tested without a Spring context. Keep new domain logic the same way.
- **Spring Boot 4:** modular starters (`spring-boot-starter-webmvc`, `-kafka`, `-data-mongodb`), test starters
  per module, **Jackson 3** (`tools.jackson.*` packages; annotations stay `com.fasterxml.jackson.annotation`).
  Use `RestClient`, not `RestTemplate`.
- Constructor injection only; records for DTOs and documents.
- Every behaviour change ships with tests. Run `mvn verify` before saying a task is done.
- Don't add dependencies without saying why and asking first.
- Never commit `.env`, keys or tokens. Defaults in yml are local-dev placeholders only.
- Commits: Conventional Commits (`feat:`, `fix:`, `test:`, `docs:`, `refactor:`, `chore:`).
