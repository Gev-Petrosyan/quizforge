# QuizForge

An adaptive quiz platform. QuizForge generates multiple-choice quizzes (from a curated demo bank, or with
Claude), scores them on the server, and adapts the difficulty of each topic to the learner with a
deterministic, fully explained algorithm. Every adaptation step is stored with the parameters that produced
it, and the parameters can be tuned or reset from the UI.

Backend: Java 21 + Spring Boot 4 modular monolith on PostgreSQL. Frontend: Vue 3 + TypeScript + Tailwind CSS.

---

## 1. Project description

A learner picks a topic and difficulty, gets a validated quiz (4 options per question, exactly one correct,
with explanations), answers one question at a time, and submits. The backend scores the attempt, updates the
learner's **mastery** of that topic (0–1), picks the **next difficulty** for the topic, and records an
**adaptation event** that explains the change in plain language. Dashboards and analytics read the same
persisted data; nothing in the UI is mocked.

## 2. Feature overview

| Area | What it does |
| --- | --- |
| **Dashboard** | Completed quizzes, accuracy (correct answers / questions across all quizzes), overall mastery, topics practised, study time; recommended next quiz with a reason; weak areas (practised topics below the starting mastery, 0.50 by default); mastery by topic; popular topics; recent attempts. |
| **Quiz Factory** | Topic cards with current mastery, difficulty pre-selected from the algorithm (overridable), 3–8 questions, optional source material (AI mode), generate / regenerate / start, loading / error / success states. Answers are never sent to the browser before submission. |
| **Quiz Player** | One question at a time, 4 options, progress bar and question navigator, previous / next, keyboard shortcuts (1–4, A–D, ← →), optional elapsed-time timer, progress kept across page reloads, confirmation for unanswered questions, double-submit protection. |
| **Results** | Score, correct / incorrect / unanswered, longest streak, time taken, attempt score, mastery before → after, difficulty change with the decision and the full reasoning, per-question review with correct answers, explanations and sources, next-step actions. |
| **Learning Analytics** | *Progress*: mastery per topic, accuracy trend, mastery history per topic with band thresholds, topic table. *History*: paginated attempts and adaptation events (filter by topic / current epoch) with the parameters in effect. *Algorithm*: edit the parameters with live validation and a preview of their effect, restore defaults, reset adaptation. |

## 3. Architecture

A **modular monolith**: one deployable Spring Boot application, split into packages that own their data and
talk to each other only through services.

```
com.quizforge
├── profile      current learner (header-based stand-in for auth), preferences
├── topic        read-only topic catalogue
├── generation   QuizGenerationProvider abstraction, Demo + Anthropic providers, output validator, retries
├── quiz         immutable generated quizzes (questions, options, correct answers)
├── attempt      attempts, server-side scoring, submission
├── adaptation   deterministic engine (algorithm + difficulty policy), settings, mastery, event history, reset
├── dashboard    read model assembled from the modules above
└── shared       error handling (RFC 9457 problem details), config, paging, Difficulty enum, limits
```

The browser talks only to `/api`; in Docker, nginx serves the built frontend and proxies `/api` to the
backend. Details, request flows and the transaction / locking design: [docs/architecture.md](docs/architecture.md).

## 4. Technologies

| Layer | Stack |
| --- | --- |
| Backend | Java 21, Spring Boot 4.1 (Web MVC, Data JPA / Hibernate 7, Validation, Actuator), Flyway, PostgreSQL 17, springdoc-openapi 3, Anthropic Java SDK 3.18 |
| Tests | JUnit 5, AssertJ, Mockito, Spring MockMvc, Testcontainers (PostgreSQL), Vitest |
| Frontend | Vue 3.5 (Composition API, `<script setup>`), TypeScript, Vue Router, Vite 8, Tailwind CSS 4, Lucide icons, Geist font (self-hosted) |
| Runtime | Docker Compose: `postgres`, `backend` (JRE 21 Alpine), `frontend` (nginx) |

No Redis, Kafka or microservices: PostgreSQL row locks and transactions are enough for the consistency needs here.

## 5. Prerequisites

- **Docker** with Docker Compose v2 (needed for the one-command start *and* for the integration tests).
- For running outside Docker: **JDK 21**, **Maven 3.9+**, **Node.js 22.18+ or 24.12+** with npm.

## 6. Local installation (without Docker for the app)

```bash
# 1. Database only (host port 5434 by default, to avoid clashing with a local PostgreSQL on 5432)
docker compose up -d postgres

# 2. Backend on http://localhost:8080 (Flyway migrates the schema on startup)
cd backend
mvn spring-boot:run

# 3. Frontend on http://localhost:5173 (Vite proxies /api to the backend)
cd ../frontend
npm install
npm run dev
```

If port 8080 is taken, run the backend with `PORT=8090 mvn spring-boot:run` and the frontend with
`VITE_API_PROXY_TARGET=http://localhost:8090 npm run dev`.

## 7. Docker Compose startup

```bash
docker compose up -d --build
```

| URL | What |
| --- | --- |
| http://localhost:8081 | Application |
| http://localhost:8082/swagger-ui.html | Swagger UI |
| http://localhost:8082/actuator/health | Health check |

The backend waits for a healthy database and the frontend for a healthy backend. Data lives in the
`postgres-data` volume and survives `docker compose down`; `docker compose down -v` wipes it. Ports are
configurable through `QUIZFORGE_WEB_PORT`, `QUIZFORGE_API_PORT` and `QUIZFORGE_DB_PORT` (see `.env.example`).

**First steps:** open http://localhost:8081 and choose *Create an account* (any username, a password of at least
8 characters). To skip registration, start with a ready-made account instead:

```bash
QUIZFORGE_DEMO_PASSWORD=choose-a-password docker compose up -d --build   # then sign in as "demo"
```

Then follow the dashboard's recommendation: generate a quiz, answer it, and open the results to see how mastery
and difficulty adapted. *Learning Analytics → Algorithm* shows and tunes the parameters.

## 8. Database migrations

Flyway owns the schema; Hibernate only validates it (`ddl-auto: validate`), so the application refuses to
start if entities and schema drift apart.

- `V1__create_schema.sql`: tables, foreign keys, CHECK constraints, unique and partial indexes.
- `V2__seed_reference_data.sql`: the demo profile, its default adaptation settings and six topics.
- `V3__add_accounts_and_sessions.sql`: usernames, password hashes and sign-in sessions.
- `V4__add_difficulty_credit.sql`: quiz difficulty, performance and difficulty credit on adaptation events.

Migrations run automatically on every backend start. To add a change, create
`backend/src/main/resources/db/migration/V5__<description>.sql`; never edit an applied migration.

## 9. Demo mode

Demo mode is the default and needs no API key or network access. Quizzes are drawn from a curated bank of
**144 questions** (6 topics × 3 difficulties × 8) in `backend/src/main/resources/demo/question-bank.json`.
Each request picks a random subset and shuffles the options. The bank passes through the same validator as AI
output when the application starts, so a malformed entry fails fast. Source material is ignored in demo mode
(the UI says so).

## 10. Real AI provider (Claude)

The Anthropic provider uses the official Anthropic Java SDK with structured outputs: the response is parsed
straight into a typed record and then checked by the same validator as demo content. It is enabled with:

```bash
QUIZFORGE_GENERATION_PROVIDER=anthropic
```

Credentials:

- **On your own machine** (backend started with Maven): sign in once with `ant auth login` (opens the
  browser; a Claude Console account, no key to copy). Or set `ANTHROPIC_API_KEY`.
- **In Docker**: put `ANTHROPIC_API_KEY=...` in a `.env` file next to `docker-compose.yml` (git-ignored),
  then `docker compose up -d --build`.

If Claude Code warns that its own `/login` is expiring, run `/login` there first; otherwise Claude Code may
switch to the Console sign-in above and bill the conversation to that Console organisation.

Behaviour:

- Model `claude-opus-5-5` (override with `QUIZFORGE_ANTHROPIC_MODEL`), request timeout 90 s, and SDK-level
  retries (2, exponential backoff) for 429 / 5xx / connection errors.
- **Server-side fallbacks** are enabled: if the model declines a request, the API retries it on a fallback model.
- Output that fails validation (wrong option count, duplicate options, bad index, empty explanation, invalid
  URL, …) is regenerated once (`max-attempts: 2`), then reported as `502 GENERATION_INVALID_OUTPUT`.
- Provider errors map to safe codes (`GENERATION_UNAVAILABLE`, `GENERATION_RATE_LIMITED`,
  `GENERATION_MISCONFIGURED`, `GENERATION_REFUSED`). Keys and raw provider messages never reach the browser.
- User-supplied source material is wrapped and treated as untrusted reference text, not instructions.
- The AI call runs outside any database transaction, so a slow model never holds a connection.

The official SDK is used instead of hand-written HTTP because it brings typed structured outputs, retries,
timeouts and a typed error hierarchy.

## 11. Environment variables

| Variable | Default | Purpose |
| --- | --- | --- |
| `QUIZFORGE_DB_URL` | `jdbc:postgresql://localhost:5434/quizforge` | JDBC URL |
| `QUIZFORGE_DB_USER` / `QUIZFORGE_DB_PASSWORD` | `quizforge` / `quizforge` | Database credentials (local only) |
| `PORT` | `8080` | Backend HTTP port |
| `QUIZFORGE_GENERATION_PROVIDER` | `demo` | `demo` or `anthropic` |
| `ANTHROPIC_API_KEY` | – | Required for `anthropic` in Docker |
| `QUIZFORGE_SESSION_TTL` | `7d` | How long a sign-in stays valid |
| `QUIZFORGE_DEMO_PASSWORD` | – (disabled) | When set (8–72 chars), a `demo` account with this password is ready at startup. Local demos only |
| `QUIZFORGE_ANTHROPIC_MODEL` | `claude-opus-5-5` | Claude model id |
| `QUIZFORGE_ANTHROPIC_TIMEOUT` | `90s` | Per-request timeout |
| `QUIZFORGE_DB_PORT` / `QUIZFORGE_API_PORT` / `QUIZFORGE_WEB_PORT` | `5434` / `8082` / `8081` | Docker host ports |
| `VITE_API_PROXY_TARGET` | `http://localhost:8080` | Vite dev-server proxy target |

Templates: [`.env.example`](.env.example) and [`frontend/.env.example`](frontend/.env.example).

## 12. API documentation

Swagger UI: `/swagger-ui.html`, OpenAPI JSON: `/v3/api-docs`. Endpoint reference, request examples and error
codes: [docs/api.md](docs/api.md).

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/dashboard` | Dashboard read model |
| GET / PUT | `/api/profile` | Profile and preferences |
| GET | `/api/topics`, `/api/topics/{id}` | Topic catalogue |
| GET | `/api/quizzes/generator` | Active provider and limits |
| POST | `/api/quizzes/generate` | Generate and store a quiz (201) |
| GET | `/api/quizzes/{id}` | Quiz without answers |
| POST | `/api/attempts` | Start an attempt (201) |
| POST | `/api/attempts/{id}/submit` | Submit answers; returns review + adaptation |
| GET | `/api/attempts/{id}`, `/api/attempts?status&page&size` | Attempt detail / history |
| GET | `/api/adaptation`, `/api/adaptation/topics` | Parameters, epoch; mastery per topic |
| GET | `/api/adaptation/events?topicId&currentEpochOnly&page&size` | Adaptation history |
| PUT | `/api/adaptation/settings` | Change parameters (validated) |
| POST | `/api/adaptation/settings/restore-defaults` | Restore default parameters only |
| POST | `/api/adaptation/reset` | Full adaptation reset |

Errors are RFC 9457 problem details with a stable `code` (and `violations` for validation errors).

## 13. Database structure

| Table | Holds |
| --- | --- |
| `profiles` | Learner, preferences (question count 3–8, timer on/off) and credentials: unique lower-case username, BCrypt password hash |
| `auth_sessions` | One row per sign-in: SHA-256 hash of the bearer token (never the token itself), creation and expiry |
| `topics` | Catalogue: slug, name, description, category, curated popularity |
| `quizzes` | One generated quiz: profile, topic, difficulty, provider, question count |
| `quiz_questions` | Text, explanation, optional source title / URL, position |
| `quiz_options` | 4 per question; a partial unique index allows at most one `is_correct` (the generation validator guarantees exactly one) |
| `quiz_attempts` | Status, timestamps, duration, correct count, accuracy, attempt score; a CHECK ties completion fields to status |
| `attempt_answers` | Selected option per question (nullable = unanswered), correctness; unique per attempt + question |
| `adaptation_settings` | One row per profile: the 8 parameters as `NUMERIC(5,4)`, epoch, last reset, optimistic version; CHECKs enforce weight sums and threshold order |
| `topic_mastery` | One row per profile + topic: mastery `NUMERIC(7,6)`, current difficulty, attempt count, last attempt |
| `adaptation_events` | Append-only log: type, epoch, before / after values, decision, reason, quiz difficulty, performance and difficulty credit, and a snapshot of all 8 parameters |

Quizzes are immutable once generated (regenerating creates a new quiz), so a past attempt always shows exactly
the questions that were answered.

## 14. Adaptation formulas

```
accuracy      = correct answers / total questions
streak score  = longest run of consecutive correct answers / total questions
performance   = accuracyWeight × accuracy + streakWeight × streakScore
attempt score = performance × difficulty credit (EASY 0.65, MEDIUM 0.90, HARD 1.00)
new mastery   = previousMasteryWeight × old mastery + latestAttemptWeight × attempt score   (clamped to [0, 1])
```

The learner may pick any difficulty, so the **difficulty credit** stops easy quizzes from counting as much as
hard ones: perfect EASY quizzes alone converge to 0.65 mastery and never reach HARD, which has to be earned on
MEDIUM. Each event stores the quiz difficulty and credit it used.

Difficulty bands: mastery **< 0.40 → EASY**, **0.40–0.75 → MEDIUM**, **> 0.75 → HARD**. Two safeguards stop
difficulty from thrashing:

- **Hysteresis**: difficulty only moves once mastery passes the threshold by the margin (0.03).
  EASY→MEDIUM needs ≥ 0.43, MEDIUM→HARD ≥ 0.78; HARD→MEDIUM needs ≤ 0.72, MEDIUM→EASY ≤ 0.37.
- **One step at a time**: EASY never jumps straight to HARD, or the reverse.

All arithmetic uses `BigDecimal` with 6 decimal places and HALF_EVEN rounding, so the same inputs always give
the same outputs. Full derivation and edge cases: [docs/adaptation-algorithm.md](docs/adaptation-algorithm.md).

## 15. Initial and configurable weights

| Parameter | Default | Allowed |
| --- | --- | --- |
| Previous mastery weight / latest attempt weight | 0.75 / 0.25 | latest in [0.05, 0.95]; the pair sums to 1 |
| Accuracy weight / streak weight | 0.80 / 0.20 | accuracy in [0.50, 1]; the pair sums to 1 |
| EASY threshold / HARD threshold | 0.40 / 0.75 | each in [0.05, 0.95]; HARD − EASY ≥ 0.10 |
| Hysteresis margin | 0.03 | [0, 0.10]; 2 × margin < band width |
| Initial mastery | 0.50 (→ MEDIUM) | [0.10, 0.90] |

The backend validates every change (`422 INVALID_ADAPTATION_SETTINGS` lists each violated rule); the UI
mirrors the same rules for instant feedback. A change applies to future quizzes only: existing mastery is
not recalculated, and the change itself is logged as a `SETTINGS_UPDATED` event.

## 16. Example calculation

Defaults, a topic at the initial 0.50 / MEDIUM, and a MEDIUM quiz with **4 of 5 correct and a longest streak
of 3**:

```
accuracy      = 4/5 = 0.80          streak score = 3/5 = 0.60
performance   = 0.80 × 0.80 + 0.20 × 0.60 = 0.76
attempt score = 0.76 × 0.90 (MEDIUM credit) = 0.684
new mastery   = 0.75 × 0.50 + 0.25 × 0.684 = 0.546  → MEDIUM band → difficulty stays MEDIUM
```

With the latest attempt weight raised to 0.40, a perfect HARD quiz from 0.50 gives `0.60 × 0.50 + 0.40 × 1.0 =
0.70` instead of 0.625. A multi-attempt walk-through including hysteresis is in
[docs/adaptation-algorithm.md](docs/adaptation-algorithm.md#worked-example).

## 17. Storage of adaptation state

- **Current state**: `adaptation_settings` (parameters + epoch) and `topic_mastery` (one row per practised topic).
  A topic with no row is at the initial mastery and difficulty.
- **History**: `adaptation_events`, one row per completed attempt (unique on `attempt_id`), parameter change
  or reset. Each row stores the inputs, outputs, decision, a human-readable reason and a snapshot of the
  parameters used, so any past decision can be audited even after the parameters change.
- **Consistency**: submitting an attempt is one transaction. The attempt row is locked (`SELECT … FOR
  UPDATE`, which serializes duplicate submits), then the settings row, then mastery and the event are written.
  Every adaptation write takes the settings lock first, so attempts, parameter changes and resets for one
  profile never interleave.

## 18. Reset behaviour

`POST /api/adaptation/reset` (the *Reset adaptation* button, with a confirmation dialog) runs in one transaction:

1. Deletes the profile's `topic_mastery` rows, so every topic is back at 0.50 / MEDIUM.
2. Restores the default parameters.
3. Increments the **epoch** and records `last_reset_at`.
4. Writes a `RESET` event explaining what happened.

**Kept**: all quiz attempts and results, and the entire adaptation history; older events are labelled with
their epoch. Mastery, difficulty and recommendations start fresh (the mastery rows are gone), and the mastery
history chart shows the current epoch only. Attempt statistics on the dashboard (completed quizzes, accuracy,
study time) still count every epoch, because the attempts themselves are kept. History shows everything (or
only the current epoch, via a filter).

*Restore default parameters* is a separate, lighter action: it resets the parameters only and leaves mastery
untouched.

## 19. Testing

```bash
cd backend
mvn verify          # unit tests (Surefire) + integration tests against PostgreSQL in Testcontainers (Failsafe)
mvn test            # unit tests only, no Docker needed

cd frontend
npm run test:unit -- --run   # Vitest
npm run type-check
npm run lint
npm run build
```

| Suite | Covers |
| --- | --- |
| `QuizScoringServiceTest` | all correct, zero correct, streaks, unanswered questions, empty submission, foreign question / option, duplicate answers |
| `QuizGenerationValidationTest` | JSON structure, question count, difficulty, exactly 4 unique options, index range, empty text / explanation, lengths, URL validity, duplicates |
| `QuizGenerationServiceTest`, `DemoQuizGenerationProviderTest` | bounded retry on malformed output, no retry on outages, provider selection, demo bank integrity and shuffling |
| `AdaptationAlgorithmTest`, `DifficultySelectionTest` | formulas, precision, mastery bounds, determinism, band edges, hysteresis, one-step rule |
| `AdaptationServiceTest`, `AdaptationResetTest`, `AdaptationSettingsValidationTest` | first attempt, changed weights, event content and epoch, reset, invalid weights |
| `QuizCompletionFlowIT` | demo generation without answer leaks, full completion flow, persistence, duplicate and *concurrent* duplicate submit |
| `AdaptationPersistenceIT` | mastery across attempts and difficulty increase, changed weights, invalid weights, reset after several attempts, restore defaults |
| `ApiValidationIT` | Bean Validation, malformed JSON, 404s, another profile's quiz / attempt, invalid / empty answers, OpenAPI |
| `FailureHandlingIT` | AI outage (503, no details leaked), malformed AI output (retry, then 502), a failure mid-submission rolling back everything |

## 20. Known limitations

- **Basic accounts only.** Learners register and sign in with a username and password (BCrypt; bearer tokens
  backed by server-side sessions). There is no password reset, e-mail verification or account deletion yet.
  After 5 failed sign-ins a username is locked for 15 minutes; the count is kept in memory, so it resets on
  restart and would need a shared store with several instances. The seeded demo profile from V2 has no
  credentials unless `QUIZFORGE_DEMO_PASSWORD` is set, which turns it into the `demo` account.
- **The Claude provider has not generated a quiz against the live API.** Without a key it starts with a
  warning and the real API's 401 is shown as a clear configuration error; a successful call has not been made
  because no API key was used while building the project. It compiles against the official SDK, and
  the provider-independent parts (validation, bounded retry, outage and malformed-output handling) are tested
  through the provider abstraction. The Anthropic-specific request building and exception mapping have no
  automated tests. Demo mode is fully tested.
- The demo bank has 8 questions per topic and difficulty, so repeated quizzes reuse questions.
- The timer shows elapsed time; there is no time limit.
- Changing parameters does not recalculate existing mastery (deliberately; see section 15).
- Topics are seeded by migration; there is no admin UI.
- In-progress attempts never expire, and unsent answers are kept per browser tab (`sessionStorage`).
- No rate limiting on quiz generation; add it before exposing the AI provider publicly.
- Frontend automated tests cover the formatting and validation logic only. The screens were checked
  manually in a real browser (desktop 1440 px and mobile 390 px), not by a committed end-to-end suite.

---

AI-assisted development notes are in [ai-history/](ai-history/README.md).
