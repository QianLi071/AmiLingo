## Deliverable 1: Core ER diagram (4 tables)

**Keep it simple — get the MVP working first, 4 tables:**

```sql
-- 1. Users (reused for login)
users:
  id, username, password, email, created_at

-- 2. Learning records (core transaction log, shared by all zones)
learning_records:
  id, user_id, zone (lang/contest/career/interest),
  task_name, score (0-100), duration_minutes,
  created_at

-- 3. Pet status (one row per user)
pets:
  user_id (primary key), name, exp, level,
  evolution_stage (egg/baby/adult/legend),
  last_fed_at, mood (happy/sad/neutral)

-- 4. Points / achievements (lightweight incentives)
user_stats:
  user_id (primary key), total_exp, total_days,
  current_streak, badges (JSON array)
```

**Key conventions:**
- The `zone` field is an enum: `lang` / `contest` / `career` / `interest`; B/C/D each only write their own value.
- The pet XP formula is provided as a single utility by A: `PetUtil.calcExp(score, duration)` — everyone calls the same one.

---

## Deliverable 2: Unified API doc template (3 core endpoints)

**The 3 endpoints everyone must implement, in exactly the same shape:**

### Endpoint 1: Submit a learning record (core)

```
POST /api/study/submit
Request body:
{
  "zone": "lang",           // B/C/D fill in their own
  "taskName": "Speaking lesson 3",
  "score": 85,              // score returned by AI correction
  "duration": 15            // minutes
}

Response body (unified format):
{
  "code": 200,
  "data": {
    "petExpGained": 30,        // XP gained this time
    "petNewLevel": 5,          // level after level-up
    "petEvolution": "adult",   // evolution stage; original value if unchanged
    "badges": ["persistent"]   // newly earned badges (if any)
  }
}
```

### Endpoint 2: Query pet status (polled by the frontend)

```
GET /api/pet/status
Response body:
{
  "code": 200,
  "data": {
    "name": "Charmander",
    "level": 5,
    "exp": 320,
    "expToNext": 100,
    "evolution": "adult",
    "mood": "happy"
  }
}
```

### Endpoint 3: Per-zone home data (defined by each owner)

```
GET /api/lang/dashboard   → implemented by B
GET /api/contest/dashboard → implemented by C
GET /api/career/dashboard  → implemented by D
GET /api/interest/dashboard → implemented by D (or E as well)

// Each returns the recommendations, progress, etc. that its own zone needs
```

---

## Deliverable 3: Code package structure (mandatory, unified)

```
com.amilingo.platform
├── common              // owned by A, shared by everyone
│   ├── config          // unified configuration
│   ├── util            // PetUtil, AiUtil, AuthUtil
│   └── dto             // unified Result<T>
├── module
│   ├── user            // A owns login/registration
│   ├── pet             // A owns core pet logic
│   ├── lang            // B owns, separate package
│   ├── contest         // C owns
│   ├── career          // D owns
│   └── interest        // D owns (or someone else)
└── infra
    ├── ai              // A wraps AI calls (Mock→real switching)
    └── audit           // A wraps comment moderation
```

**Iron rules:**
- B/C/D may **only modify** code under their own `module`; touching `common` or `infra` is forbidden.
- To add a shared method, ask A to evaluate it and have A add it centrally.

---

## Git branch strategy (conflict prevention)

```
main (production branch, direct pushes forbidden)
  ↑
dev (main development branch)
  ↑
feature/zone-lang    ← developed by B
feature/zone-contest ← developed by C
feature/zone-career  ← developed by D
feature/zone-interest← D or E
feature/frontend     ← developed by E
```

---

## Supplementary API doc: paper / patent / research-project ledger modules

> The three modules below are academic-output ledgers, independent of the pet-growth main flow, for users to record and manage their academic experience.
> Response bodies use the unified `Result<T>` wrapper: `{ "code": 200, "message": "ok", "data": ... }`

---

### Paper ledger `/api/paper`

```
GET    /api/paper?userId={userId}   list all papers of a user
GET    /api/paper/{id}              get a single paper
POST   /api/paper                   create a paper
PUT    /api/paper/{id}              update a paper
DELETE /api/paper/{id}              delete a paper
```

Request/response fields: `id, userId, title, authorOrder, journal, level, status, submissionDate, acceptanceDate, publicationDate, doi, attachments`

- `level`: SCI Q1 / SCI Q2 / EI / CCF-A / CCF-B / core journal / regular journal
- `status`: WRITING / SUBMITTED / ACCEPTED / PUBLISHED

---

### Patent ledger `/api/patent`

```
GET    /api/patent?userId={userId}  list all patents of a user
GET    /api/patent/{id}             get a single patent
POST   /api/patent                  create a patent
PUT    /api/patent/{id}             update a patent
DELETE /api/patent/{id}             delete a patent
```

Request/response fields: `id, userId, name, type, applicationNumber, grantNumber, inventorOrder, status, applicationDate, grantDate, attachments`

- `type`: INVENTION / UTILITY / DESIGN
- `status`: APPLIED / SUBSTANTIVE_EXAM / GRANTED / REJECTED

---

### Research-project ledger `/api/research`

```
GET    /api/research?userId={userId} list all research projects of a user
GET    /api/research/{id}            get a single research project
POST   /api/research                 create a research project
PUT    /api/research/{id}            update a research project
DELETE /api/research/{id}            delete a research project
```

Request/response fields: `id, userId, projectName, role, supervisor, laboratory, startDate, endDate, status, outcome, attachments`

- `status`: ONGOING / COMPLETED / SUSPENDED

---

## Three-Sprint Delivery Plan

> This kickoff defines the MVP skeleton (Deliverables 1–3) and the unified conventions. The full product is delivered across three two-week sprints; each sprint's user stories are tracked in Leangoo (Chinese + English versions) and map back to the module boundaries below.

### Sprint 1 · Core Loop (里程碑1)

| Sprint scope | Modules / deliverables |
|---|---|
| Account & auth | `module/user` — login/register (email/password, phone, SMS code), profile/avatar/password editing |
| Pet companion | `module/pet` — pet entity, XP calc via `PetUtil.calcExp`, level/evolution |
| AI essay grading | `module/lang` + `infra/ai` + Python `OfflineAssistant` — text/image essay grading, sentence-level revision, model-essay retrieval, offline degradation |

### Sprint 2 · Business Modules (里程碑2)

| Sprint scope | Modules / deliverables |
|---|---|
| Research project | `module/research` — create project, join/team, milestones & tasks, progress, advisor guidance |
| Paper ledger | `module/paper` — topic, outline & draft, submission, advisor feedback, review status |
| Patent ledger | `module/patent` — disclosure, status, output linkage, material card |
| Career & internship | `module/career` — job discovery, risk check, match analysis, application progress, offer compare |
| Contest | `module/contest` — competitions, registration, teams, submissions, judging, certificates, notifications |

### Sprint 3 · Refinement (里程碑3)

| Sprint scope | Modules / deliverables |
|---|---|
| Paper hardening | collaboration permissions, attachments, version restore, outline validation, resubmission, review-flow validation |
| Patent hardening | access control, disclosure review, claim versions, office actions & replies, fee/voucher records |
| Research hardening | approval bypass prevention, member permissions, progress linkage, paused status, output-patent links |
| Academic onboarding | `module/research` academic questionnaire, guidance, time allocation & reminders |
| Interest | `module/interest` — interest tags, user interests, recommendation |
