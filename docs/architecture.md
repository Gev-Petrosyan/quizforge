# Architecture

## Shape

```
Browser ──► nginx (frontend container)
              ├── /            static Vue build (SPA fallback to index.html)
              └── /api/**  ──► Spring Boot (backend container) ──► PostgreSQL
                                     └── generation ──► Anthropic API (only when provider=anthropic)
```

In development the Vite dev server plays nginx's role and proxies `/api` to the backend, so the browser
always talks to a single origin and the backend needs no CORS configuration.

## Backend modules

One Spring Boot application, organised by business capability. Each module owns its entities and
repositories. Other modules write through its **services**, never its repositories, and controllers return
**DTO records**, never entities. One deliberate read-only exception: `DashboardService` queries
`QuizAttemptRepository` directly for aggregate statistics, a read-model shortcut.

| Module | Owns | Depends on |
| --- | --- | --- |
| `shared` | `ApiException` hierarchy, `GlobalExceptionHandler`, `PageResponse`, `Difficulty`, `QuizLimits`, `Clock` / `RandomGenerator` beans | – |
| `profile` | `Profile` (with username and BCrypt hash), the `CurrentProfile` argument resolver (reads the security principal) | shared |
| `auth` | Registration, sign-in, sign-out (`AuthService`), server-side sessions behind bearer tokens (`SessionService`, `auth_sessions`), the stateless `SecurityConfig` + bearer filter | profile, adaptation, shared |
| `topic` | `Topic` (read-only catalogue) | shared |
| `generation` | `QuizGenerationProvider` + `Demo…` / `Anthropic…` implementations, `GeneratedQuizValidator`, `QuizGenerationService` (provider selection, bounded retries) | shared |
| `quiz` | `Quiz` → `QuizQuestion` → `QuizOption` (immutable aggregate) | topic, generation |
| `attempt` | `QuizAttempt` → `AttemptAnswer`, `QuizScoringService` (pure), `AttemptService` | quiz, adaptation |
| `adaptation` | engine (`AdaptationAlgorithm`, `DifficultyPolicy`, `Decimals`), `AdaptationSettings`, `TopicMastery`, `AdaptationEvent`, settings / reset / recommendation services | topic |
| `dashboard` | `DashboardService` read model | attempt, adaptation, topic |

The engine classes are pure functions over `BigDecimal` with no Spring or persistence dependencies, so the core
rules are unit-tested without mocks.

## Request flows

### Generate a quiz: `POST /api/quizzes/generate`

1. Bean Validation on the request (topic, difficulty, 3–8 questions, source ≤ 2000 chars).
2. `QuizService.generate` loads the topic and calls `QuizGenerationService` **outside a transaction**, so a
   90-second AI call never holds a database connection.
3. The provider returns a `GeneratedQuiz`; `GeneratedQuizValidator` checks it. Invalid content is regenerated
   up to `max-attempts` (2) times, then mapped to `502 GENERATION_INVALID_OUTPUT`. Transport errors are retried
   inside the SDK and then mapped to safe 503 codes.
4. The validated quiz is saved in one short transaction (quiz, questions and options, with the correct flags).
5. The response has no correctness flags and no explanations.

### Submit an attempt: `POST /api/attempts/{id}/submit`

All in **one transaction**:

1. Lock the attempt row (`PESSIMISTIC_WRITE`), scoped to the current profile (another profile's attempt gives 404).
2. Already completed → `409 ATTEMPT_ALREADY_SUBMITTED`.
3. `QuizScoringService` checks the answers against the quiz (unknown question, option of another question,
   duplicate answers → `422 INVALID_SUBMISSION` listing all problems; empty → `422 EMPTY_SUBMISSION`) and scores
   them. Correctness comes from the database, never from the client.
4. `AdaptationService.applyCompletedAttempt` locks the settings row, updates or creates `topic_mastery`, and
   appends an `adaptation_events` row (unique per attempt).
5. The attempt is completed with its answers, accuracy, score and duration.

Any exception rolls everything back. The attempt stays `IN_PROGRESS` and can be submitted again
(`FailureHandlingIT` injects a failure at step 4 to prove it).

## Consistency and locking

| Risk | Protection |
| --- | --- |
| Double click / two tabs submit the same attempt | Attempt row lock + status check; unique `adaptation_events.attempt_id`; UI disables the button |
| Submission racing a parameter change or reset | All adaptation writes lock the profile's settings row first, in the same order, so there is no deadlock |
| Lost updates on settings | `@Version` optimistic locking as a second guard → `409 CONCURRENT_MODIFICATION` |
| Invalid data reaching the database | Bean Validation → service rules → database constraints (CHECKs for weight sums, ranges and completion fields; a partial unique index for at most one correct option per question) |
| Entity / schema drift | Flyway is the only schema source; Hibernate runs with `ddl-auto: validate` |
| Changing history | Quizzes are immutable; attempts and events are never updated after completion, only appended |

## Error handling

`GlobalExceptionHandler` turns everything into RFC 9457 `ProblemDetail` responses with a stable `code`:

- `ApiException` subclasses carry their own status and code (`ResourceNotFoundException`,
  `ConflictException`, `BusinessRuleViolationException`, `QuizGenerationException`).
- Validation errors → `400 VALIDATION_FAILED` with a sorted `violations` list.
- Locking failures → `409 CONCURRENT_MODIFICATION`; integrity violations → `409 DATA_CONFLICT`.
- Anything else → `500 INTERNAL_ERROR` with a generic message. The cause is logged server-side and stack
  traces are never sent (`server.error.include-stacktrace: never`).

## Frontend

```
src/
├── api/            typed fetch client (timeouts, ApiError from problem details) and endpoint functions
├── composables/    useResource (loading / error / data with stale-response protection), useProfile, useToast
├── lib/            formatting, client-side mirror of the parameter rules (tested with Vitest)
├── components/
│   ├── ui/         design system: AppButton, AppCard, AppBadge, DifficultyBadge, SegmentedControl, ConfirmDialog
│   │               (native <dialog>), EmptyState, ErrorState, SkeletonBlock, StatTile, MasteryMeter, PaginationBar, ToastHost
│   ├── charts/     TrendLineChart (SVG, crosshair tooltip, keyboard navigation, screen-reader table), MasteryBars
│   └── layout/     AppShell (sidebar on desktop, bottom navigation on mobile), BrandMark
└── views/          Dashboard, QuizFactory, QuizPlayer (focus mode, no app navigation), Results, analytics/*
```

Design tokens (colours, radii, shadows, fonts) are defined once in `src/styles/main.css` with Tailwind's
`@theme`; components use only these tokens. Difficulty is shown as a label plus 1–3 bars, so it never
depends on colour alone. All views handle loading (skeletons), empty and error (with retry) states.

## Deliberate simplifications

- **Authentication** is a header-based stand-in (see README, known limitations). Ownership checks are
  already in the services.
- **No caching or message broker**: one Postgres instance handles the load of a single-user prototype.
  The dashboard is a handful of indexed aggregate queries.
- **No hexagonal ports and adapters, and no CQRS framework**: the only real extension point (quiz
  providers) has an interface; everything else is a concrete Spring service.
