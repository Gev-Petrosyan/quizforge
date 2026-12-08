# API reference

Base path `/api`, JSON in and out. Interactive documentation: `/swagger-ui.html` (OpenAPI JSON at
`/v3/api-docs`). Decimal values (mastery, weights, accuracy) are JSON numbers on a 0–1 scale; timestamps are
ISO-8601 UTC.

**Authentication.** Every endpoint except the three below needs `Authorization: Bearer <token>`; a missing,
unknown, revoked or expired token gives `401 UNAUTHENTICATED`. Requests act on the signed-in learner's profile.
Resources of another profile are reported as `404`, so their existence is not revealed. `/actuator/health`,
`/actuator/info` and the API docs are public.

## Authentication

| Method | Path | Request → response | Errors |
| --- | --- | --- | --- |
| POST | `/auth/register` | `{username, password, displayName}` → 201 `AuthResponse` | 400 `VALIDATION_FAILED`; 409 `USERNAME_TAKEN` (`demo` is always reserved); 422 `INVALID_PASSWORD` (over 72 UTF-8 bytes) |
| POST | `/auth/login` | `{username, password}` → 200 `AuthResponse` | 401 `INVALID_CREDENTIALS` (same for unknown user and wrong password); 429 `TOO_MANY_SIGN_IN_ATTEMPTS` after 5 consecutive failures for the username, for 15 minutes |
| POST | `/auth/logout` | bearer token → 204 | none: idempotent, also 204 without a valid token |

- `AuthResponse`: `token` (43 characters), `expiresAt`, `profile` (`ProfileResponse`).
- Username: 3–30 of `A–Z a–z 0–9 . _ -`, stored lower-case, unique ignoring case. Password: 8–72 characters
  and at most 72 UTF-8 bytes (the BCrypt limit). Display name: not blank, at most 80.
- Each sign-in creates a separate session valid for `quizforge.auth.session-ttl` (default 7 days); other
  devices stay signed in. Only the SHA-256 hash of a token is stored.

## Topics and profile

| Method | Path | Response |
| --- | --- | --- |
| GET | `/topics` | `Topic[]` ordered by popularity: `id, slug, name, description, category, popularity` |
| GET | `/topics/{id}` | `Topic` |
| GET | `/profile` | `{ id, displayName, preferredQuestionCount, timerEnabled }` |
| PUT | `/profile` | Same body (all fields required; question count 3–8) |

## Quizzes

`GET /quizzes/generator` returns the active provider and its limits:
`{ provider: "DEMO" | "ANTHROPIC", minQuestions, maxQuestions, maxSourceContextLength }`.

`POST /quizzes/generate`:

```json
{ "topicId": 1, "difficulty": "MEDIUM", "questionCount": 5, "sourceContext": "optional, ≤ 2000 chars" }
```

`201 Created` with a `Location` header. The body is the quiz without answers:

```json
{
  "id": 12, "topic": { "id": 1, "slug": "java-core", "name": "Java Core" },
  "difficulty": "MEDIUM", "questionCount": 5, "provider": "DEMO", "createdAt": "…",
  "questions": [ { "id": 40, "position": 0, "text": "…", "options": [ { "id": 160, "position": 0, "text": "…" } ] } ]
}
```

`GET /quizzes/{id}` returns the same shape.

## Attempts

| Method | Path | Notes |
| --- | --- | --- |
| POST | `/attempts` | `{ "quizId": 12 }` → `201` with an `IN_PROGRESS` attempt detail. One attempt per quiz: an in-progress attempt is returned again; a completed quiz gives `409 QUIZ_ALREADY_COMPLETED` (its results reveal the answers) |
| POST | `/attempts/{id}/submit` | `{ "answers": [ { "questionId": 40, "optionId": 161 } ] }` (questions may be skipped) |
| GET | `/attempts/{id}` | Attempt detail |
| GET | `/attempts?status=COMPLETED&page=0&size=20` | `PageResponse<AttemptSummary>`, newest first; `status` optional |

Attempt detail: `id, status, quizId, topic, difficulty, provider, startedAt, submittedAt, durationSeconds,
questions[], result, adaptation`. While `IN_PROGRESS`, `result`, `adaptation`, option `correct` flags and
explanations are `null`. Once completed:

```json
"result": { "correctCount": 4, "incorrectCount": 1, "unansweredCount": 0, "totalQuestions": 5,
            "accuracy": 0.8, "longestStreak": 3, "attemptScore": 0.76 },
"adaptation": { "accuracy": 0.8, "streakScore": 0.6, "attemptScore": 0.76,
                "previousMastery": 0.5, "newMastery": 0.565,
                "previousDifficulty": "MEDIUM", "newDifficulty": "MEDIUM", "decision": "UNCHANGED",
                "reason": "4 of 5 correct (accuracy 0.80) … so difficulty stays MEDIUM.",
                "parameters": { "previousMasteryWeight": 0.75, "…": "…" } }
```

Each question then carries `selectedOptionId`, `correct`, `explanation`, `sourceTitle`, `sourceUrl`, and each
option its `correct` flag.

## Adaptation

| Method | Path | Response |
| --- | --- | --- |
| GET | `/adaptation` | `{ parameters, defaults, initialDifficulty, epoch, lastResetAt, updatedAt }` |
| GET | `/adaptation/topics` | Per topic: `topic, category, mastery, currentDifficulty, band, attemptsCount, lastAttemptAt, practiced` |
| GET | `/adaptation/events?topicId=&currentEpochOnly=false&page=0&size=20` | `PageResponse<AdaptationEvent>`, newest first (`size` 1–100) |
| PUT | `/adaptation/settings` | All 8 parameters, ≤ 4 decimals each → the overview |
| POST | `/adaptation/settings/restore-defaults` | Overview (parameters only; mastery untouched) |
| POST | `/adaptation/reset` | `{ topicsReset, epoch, parameters, message }` |

Parameters body:

```json
{ "previousMasteryWeight": 0.75, "latestAttemptWeight": 0.25, "accuracyWeight": 0.80, "streakWeight": 0.20,
  "easyUpperThreshold": 0.40, "hardLowerThreshold": 0.75, "hysteresisMargin": 0.03, "initialMastery": 0.50 }
```

Event: `id, type (ATTEMPT_COMPLETED | SETTINGS_UPDATED | RESET), epoch, topic?, attemptId?, previousMastery?,
newMastery?, accuracy?, streakScore?, attemptScore?, previousDifficulty?, newDifficulty?, decision?, reason,
parameters, createdAt`. Fields marked `?` are set only for attempt events.

## Dashboard

`GET /dashboard` returns `{ statistics, recentAttempts (5), topicMastery, weakAreas (≤ 3, mastery < weakAreaThreshold), weakAreaThreshold (the current `initialMastery`, 0.50 by default),
bandThresholds { easyUpperThreshold, hardLowerThreshold } (the learner's current bands), recommendation, popularTopics (4) }`, where `statistics = { completedQuizzes, averageAccuracy, overallMastery,
topicsPracticed, totalTopics, totalStudySeconds }`.

The recommendation picks, in order:

1. The most popular topic, if nothing has been practised yet.
2. Otherwise the weakest practised topic, if its mastery is below `weakAreaThreshold` (the current initial mastery).
3. Otherwise the most popular unpractised topic.
4. Otherwise the topic with the lowest mastery.

It always comes with a `reason`.

## Errors

RFC 9457 problem details:

```json
{ "type": "about:blank", "title": "Unprocessable Content", "status": 422, "instance": "/api/adaptation/settings",
  "detail": "The adaptation settings are not valid.", "code": "INVALID_ADAPTATION_SETTINGS",
  "violations": ["Previous mastery weight and latest attempt weight must add up to 1."] }
```

| Status | Code | When |
| --- | --- | --- |
| 400 | `VALIDATION_FAILED` | Bean Validation failed (`violations` = `field: message`) |
| 400 | `BAD_REQUEST` | Malformed JSON, unknown enum value, wrong parameter type |
| 404 | `PROFILE_NOT_FOUND`, `TOPIC_NOT_FOUND`, `QUIZ_NOT_FOUND`, `ATTEMPT_NOT_FOUND` | Missing, or owned by another profile |
| 409 | `ATTEMPT_ALREADY_SUBMITTED` | Second submission of an attempt |
| 409 | `QUIZ_ALREADY_COMPLETED` | Starting or submitting an attempt of a quiz that already has a completed attempt |
| 409 | `USERNAME_TAKEN` | Registration with a taken or reserved username |
| 429 | `TOO_MANY_SIGN_IN_ATTEMPTS` | Sign-in locked for this username after repeated failures |
| 409 | `CONCURRENT_MODIFICATION`, `DATA_CONFLICT` | Lock or integrity conflict; retry |
| 422 | `EMPTY_SUBMISSION`, `INVALID_SUBMISSION` | No answers; answers that do not belong to the quiz, or duplicates |
| 422 | `INVALID_ADAPTATION_SETTINGS` | Parameter rules violated |
| 422 | `GENERATION_UNSUPPORTED`, `GENERATION_REFUSED` | Demo bank cannot serve the request; the model declined |
| 502 | `GENERATION_INVALID_OUTPUT` | Generated content failed validation after retries |
| 503 | `GENERATION_UNAVAILABLE`, `GENERATION_RATE_LIMITED`, `GENERATION_MISCONFIGURED` | Provider unreachable, timed out, rate-limited or not configured |
| 500 | `INTERNAL_ERROR` | Unexpected; details only in the server log |
