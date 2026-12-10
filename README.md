# AmiLingo

> AI learning platform — Java online business backend + Python local AI inference + frontend


## Architecture Overview

```
AmiLingo/platform/
├── src/main/java/com/amilingo/platform/   ← Java main backend (Spring Boot 4.1.1)
│   ├── api/          REST controllers (Auth / User / Pet)
│   ├── common/       Annotations, AOP aspects, config, DTOs, exceptions, utilities
│   ├── component/    Redis cache engines, login strategies, mail service
│   ├── infra/ai/     AI gateway abstraction (AiGateway interface + NoopAiGateway + PythonAiGateway)
│   └── module/       Business modules (user / pet / lang / career / contest / interest / paper / patent / research)
├── src/main/python/OfflineAssistant/      ← Python offline AI assistant (FastAPI + llama.cpp)
│   ├── backend/      API routes, prompt management, AI clients, writing-grading services
│   ├── frontend/     IELTS demo frontend (pure static HTML + JS)
│   ├── models/       GGUF model files (not committed)
│   └── llama.cpp/    llama.cpp source (not committed)
└── docs/             Team conventions, iteration roadmap
```

| End | Tech stack | Port | Responsibility |
|---|---|---|---|
| Java main backend | Spring Boot 4.1.1 + Java 21 | 8080 | Online business: login/registration, pets, JWT auth, Redis caching, AOP rate limiting, AI gateway |
| Python offline assistant | FastAPI + llama.cpp (GGUF) | 8000 | Local AI inference: IELTS/CET essay grading, sentence-level revision, model-essay retrieval, image recognition grading |
| IELTS frontend demo | Native HTML + JS (no build tooling) | 8080 | Writing/speaking/listening/reading practice pages, onboarding assessment |

---

## Java Backend

### Run locally
```bash
mvn clean package -DskipTests
```
Make sure you have installed:
* Redis 8.0.x
* MySQL
* Java 21+

Run
```bash
java -DDATABASE_PASSWORD=your-db-password -DDATABASE_HOST=your-db-host-url -DDATABASE_USERNAME=your-db-username -DREDIS_HOST=your-redis-host -DREDIS_PASSWORD=your-redis-password -DJWT_SECRET=jwt-secret-of-at-least-32-chars -jar target/build-0.0.1-SNAPSHOT.jar
```

### AI Gateway

The Java-side `AiGateway` interface defines 4 atomic capabilities (chat / chatJson / embed / similarity) and has two implementations:

| Implementation | Description |
|---|---|
| `NoopAiGateway` | Stub that throws `UnsupportedOperationException`; context fallback when Python is not running |
| `PythonAiGateway` | `@Primary` implementation; calls the Python FastAPI service over HTTP, supports `exam_type`-based routing |

---

## Python Offline Assistant (OfflineAssistant)

### Run locally

**Prerequisites:**
* Python 3.13+
* llama.cpp compiled (or use the prebuilt `llama-server.exe`)
* Two GGUF models: `gemma-4-E2B_q4_0-it.gguf` (chat) + `gemma-4-E2B-it-mmproj.gguf` (multimodal) + `Qwen3-Embedding-0.6B-Q8_0.gguf` (embedding)

**Start the 3 services:**

```bash
# Run all commands below from platform/src/main/python/OfflineAssistant

# Window 1: chat llama-server (Gemma, 127.0.0.1:8081; image recognition auto-enabled when mmproj is detected)
backend\scripts\start_llama.bat

# Window 2: embedding llama-server (Qwen3-Embedding, 127.0.0.1:8082, used for model-essay retrieval)
backend\scripts\start_embed.bat

# Window 3: FastAPI gateway (:8000)
pip install -r requirements.txt
python main.py
```

**Start the frontend demo (window 4):**
```bash
cd frontend\IELTS
python -m http.server 8080
# Open http://localhost:8080 in a browser
```

Prerequisites: Python 3.13+; place `gemma-4-E2B_q4_0-it.gguf`, `gemma-4-E2B-it-mmproj.gguf` (multimodal) and `Qwen3-Embedding-0.6B-Q8_0.gguf` under `models/` (model files are not committed); llama.cpp compiled so `llama-server.exe` exists.

| Method | Path | Description |
|---|---|---|
| POST | `/api/v1/writing/grade` | Text essay grading (CET4/CET6/IELTS_A/IELTS_G) |
| POST | `/api/v1/writing/grade-image` | Image essay recognition + grading (multimodal, requires mmproj) |
| GET | `/api/v1/writing/health` | Health check for both llama-servers |

### Prompt management

The single source of prompts lives on the Python side (`backend/app/prompts/`):

```
prompts/
├── registry.py          ← dispatches by exam_type
├── writing_prompts.py   ← CET4/CET6 scoring + sentence-level revision
└── ielts_prompts.py     ← IELTS TR/CC/LR/GRA scoring
```

Adding a new exam type only requires one new `xxx_prompts.py` plus one registration line in `registry.py`.

### Unified response structure

All grading endpoints return a unified JSON schema (one frontend renderer for every exam):

```json
{
  "exam_type": "IELTS_A",
  "overall": 6.5,
  "dimensions": { "TR": 6.5, "CC": 6.0, "LR": 6.5, "GRA": 6.5 },
  "dimension_labels": { "TR": "Task Response", "CC": "Coherence & Cohesion", ... },
  "feedback": "Overall performance is close to 6.5...",
  "next_actions": ["...", "...", "..."],
  "sentences": [...]
}
```

---

## Contributing

> [!NOTE]
> Everyone must follow these rules before developing, to avoid conflicts and duplication:
> - Re-implementing existing classes, entities, features, utils etc. is forbidden.
> - Do not push to the `main` branch directly. Everyone must create their own branch, push to `dev`, then open a pull request into `main` — see [git.md](docs/util/git.md).
> - After finishing an iteration, append a development doc for the current changes (architecture, from module to class) based on [iteration-development-roadmap.md](docs/iteration-development-roadmap.md), to set strict conventions for other developers and help them understand the code. Prevent others from writing duplicate code. Keep the doc logically clear; do not introduce every single class — go from business chains, to architecture, to modules, and finally to the key integration-testable classes and utils.
> - After finishing iteration tasks, describe your task status appropriately in each table column using the icons from [scrum.md](docs/util/scrum.md).
> - All backend developers develop 100% based on this document: [iteration-development-roadmap.md](docs/iteration-development-roadmap.md)

## Development schedule: 3 sprints (2 weeks each)

> Three two-week sprints cover the whole product from the core closed loop, through business modules, to refinement & hardening. User stories are maintained in Leangoo in both Chinese and English, and are organized by milestone below.

| Sprint | Milestone (Chinese) | Milestone (English) | Scope |
|---|---|---|---|
| Sprint 1 | 里程碑1：核心闭环 | Core Loop | account & auth, pet companion, AI essay grading |
| Sprint 2 | 里程碑2：业务板块 | Business Modules | research project, paper, patent, career, contest |
| Sprint 3 | 里程碑3：完善加固 | Refinement | paper/patent/research permissions, review flows & progress linkage |

### Sprint 1 · Core Loop (account + pet + English writing grading)

| Task | Owner | Status | Build | Test | Backend doc (must read) | Frontend API doc (must read) |
|---|---|---|---|---|---|---|
| App foundation, login, database, caching | Loirsa | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | [frontend-api-doc.md](docs/frontend-api-doc.md) |
| lang language-learning module skeleton, `infra/ai` AI gateway (AiGateway / NoopAiGateway / PythonAiGateway), AI writing-grading chain (WritingScorer), Python offline assistant OfflineAssistant (FastAPI + llama.cpp: text/image essay grading, prompt registry, sentence-level revision, model-essay retrieval), wiring real AI into WYK300's IELTS frontend demo (with offline mock degradation) | QianLi071 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | [writing-frontend-api.md](docs/writing-frontend-api.md) |
| IELTS frontend demo (pages / timetable / scheduling / assessment flow) | WYK300 | ✅ done | ✅ passed | ✅ passed | — | — |
| Pet companion (entity + XP calc) | QianLi071 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |

### Sprint 2 · Business Modules (research + paper + patent + career + contest)

| Task | Owner | Status | Build | Test | Backend doc (must read) | Frontend API doc (must read) |
|---|---|---|---|---|---|---|
| Research project module (create / team / milestones / progress / guidance) | SHENQUE520 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |
| Paper ledger module (topic / outline / submission / review tracking) | SHENQUE520 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |
| Patent ledger module (disclosure / status / output linkage / material card) | SHENQUE520 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |
| Career & internship module (job discovery / risk check / match analysis / application progress / offer compare) | Yolanda9085 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | [career-job-discovery.md](docs/career-job-discovery.md) |
| Contest module (competitions / registration / teams / submissions / judging / certificates / notifications) | WYK300 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |

### Sprint 3 · Refinement (paper/patent/research permissions & progress linkage)

| Task | Owner | Status | Build | Test | Backend doc (must read) | Frontend API doc (must read) |
|---|---|---|---|---|---|---|
| Paper permission & review-flow hardening (collaboration permissions / attachments / versions / outline validation / resubmission) | SHENQUE520 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |
| Patent disclosure-review & application-affairs management (access / disclosure review / claims versions / office actions / fees) | SHENQUE520 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |
| Research approval / member-permission / progress-linkage hardening | SHENQUE520 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |
| Academic onboarding & research time management | SHENQUE520 | ✅ done | ✅ backend compiles | ✅ dedicated academic tests | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |
| Interest module (tags / user interests / recommendation) | Yolanda9085 | ✅ done | ✅ passed | ✅ passed | [iteration-development-roadmap.md](docs/iteration-development-roadmap.md) | — |
