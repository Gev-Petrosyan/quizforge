# Development log (AI-written summary)

> This is a summary written by the AI agent after the work was done. It is **not** an export of the
> conversation; see `README.md` for how to attach the original.

## Process

1. **Audit**:
   - The repository was empty apart from the specification.
   - Google Antigravity was not available in the environment, so it was not used.
   - Tools used: the Claude Code file, shell and Playwright browser tools.
   - Skills used: `claude-api` (Anthropic SDK usage), `dataviz` (charts) and `design-taste-frontend`
     (design direction).
   - Local ports 5432 and 8080 were already taken by other software, so the database moved to host port 5434
     and a temporary backend ran on 8090.
2. **Architecture**: a modular monolith with one package per capability, Flyway as the only schema source, and
   a deterministic adaptation engine with no Spring dependencies.
3. **Backend**: migrations, entities, services, controllers, error handling, the demo and Anthropic
   providers. Then manual API smoke tests with `curl`, covering the happy path and every listed error case.
4. **Tests**: 82 unit tests (later 87 with the documented-example test) and 22 Testcontainers integration
   tests, run with `mvn verify`.
5. **Frontend**: Vue 3 + TypeScript, scaffolded with `create-vue`, plus Tailwind 4, Lucide icons and a
   self-hosted Geist font. Type-check, lint, Vitest and build were run after each round of changes.
6. **Integration and visual QA**: the full workflow was run in Playwright at 1440 px and 390 px: generate,
   answer by keyboard, reload mid-quiz, submit with an unanswered question, results, analytics, parameter
   edit, reset dialog and error states. Then everything ran under Docker Compose with a restart persistence
   check.

## Key decisions

- **Epoch-based reset**: a reset increments an epoch instead of deleting history. Attempts and events stay
  auditable, and "since the last reset" becomes a simple filter.
- **Parameter snapshot on every event**: the 8 parameters are an embeddable record stored on both the settings
  row and each event, so every past decision can be explained even after the parameters change.
- **Settings-row lock as the serialization point**: attempt submission, parameter changes and resets all lock
  the profile's settings row first. That gives one consistent ordering and no deadlocks. The attempt row lock
  handles duplicate submits, and `@Version` is a second guard.
- **Hysteresis plus a one-step rule**: these were added to the specified bands so difficulty does not flip on
  every quiz near a threshold.
- **AI call outside the transaction**: generation can take tens of seconds and must not hold a database
  connection.
- **Immutable quizzes**: regenerating creates a new quiz, so past attempts always show the exact questions
  answered.
- **Official Anthropic SDK with structured outputs** instead of hand-written HTTP and JSON parsing. AI output
  and the demo bank go through the same validator.

## Problems found and fixed

| Problem | Cause | Fix |
| --- | --- | --- |
| An integration test expected mastery 0.789063, but got 0.789062 | The test was wrong: 0.7890625 rounds HALF_EVEN to …062 | Corrected the expectation and noted the rounding mode in the test |
| A rollback test failed with "no existing transaction" | Stubbing a spy of a `@Transactional(MANDATORY)` service invoked the transactional proxy | The failure is injected one layer lower, in the plain `AdaptationAlgorithm` bean |
| A client-side validation message read "between 0.5 and 1.0" | JavaScript number formatting differed from `BigDecimal.toPlainString()` | Matched the backend format; a Vitest test pins the messages |
| Pages scrolled horizontally on mobile (Analytics) | An absolutely positioned `sr-only` element inside a table escaped the scroll container; tables ignore `width: 1px` | Cards and table wrappers became containing blocks; the screen-reader table moved into a wrapper `div` |
| The backend container failed to start | `RandomGenerator.getDefault()` needs the `jdk.random` module, which the slim JRE image lacks | Replaced with `java.util.Random` (thread-safe, in `java.base`) |
| Chart threshold labels collided with the data line | Inline labels at fixed positions | Moved them into a legend under the chart |
| The "Strongest" and "Needs most work" tiles showed the same topic | Only one practised topic | The second tile now asks to practise two topics first |

## Not done

- The Anthropic provider was not run against the live API (no key was used).
- The UI checks were exploratory, done with Playwright through the agent's browser tools; they are not
  committed as an end-to-end suite.
