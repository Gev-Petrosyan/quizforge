# Adaptation algorithm

The algorithm is plain, deterministic Java in `com.quizforge.adaptation.engine`, with no AI involved. Given the
same attempt and parameters it always produces the same mastery, difficulty and explanation. The README
summarises the formulas and parameters; this document covers the reasoning, the edge cases and a full worked
example.

## Inputs

For each completed attempt the scorer (`QuizScoringService`) produces:

| Input | Meaning |
| --- | --- |
| `correct` | Questions answered correctly |
| `total` | Questions in the quiz; unanswered questions count as incorrect |
| `longestStreak` | Longest run of consecutive correct answers, in question order; an unanswered question breaks it |
| `quizDifficulty` | The difficulty of the quiz that was taken (the learner may pick any level) |

## Step 1: attempt score (`AdaptationAlgorithm.evaluateAttempt`)

```
accuracy         = correct / total
streakScore      = longestStreak / total
performanceScore = accuracyWeight × accuracy + streakWeight × streakScore
attemptScore     = performanceScore × difficultyCredit(quizDifficulty)
```

Accuracy dominates (its weight is at least 0.50). The streak term rewards consistent knowledge over lucky
guesses: 3 of 6 correct in a row scores higher than 3 of 6 scattered. Impossible inputs (total ≤ 0,
correct > total, streak > correct, negatives) throw `IllegalArgumentException`; they can only come from a bug,
because the scorer derives them from validated data.

### Difficulty credit

| Quiz difficulty | Credit | Highest mastery repeated perfect quizzes converge to |
| --- | --- | --- |
| EASY | 0.65 | 0.65: the MEDIUM band, below HARD (0.75 + margin 0.03) |
| MEDIUM | 0.90 | 0.90: HARD is reachable |
| HARD | 1.00 | 1.00 |

The learner chooses the difficulty in the Quiz Factory; the adaptive one is only the default. Without the credit,
a perfect EASY quiz raised mastery exactly as much as a perfect HARD one, so three perfect EASY quizzes moved a
new topic to HARD without a single hard question answered. Because mastery is a moving average, repeating one
score converges to that score, so each credit is the ceiling that level can demonstrate. HARD has to be earned on
MEDIUM quizzes: about 0.87 performance (0.78 / 0.90) sustained.

The credits are constants in `AdaptationAlgorithm`, not tunable parameters: they describe how much evidence a
level provides, not a learner preference. Each event stores `quiz_difficulty`, `performance_score` and
`difficulty_credit` (migration V4), so a decision stays explainable even if the constants change. Events from
before V4 have these columns empty; their attempt score had no credit.

## Step 2: mastery update (`AdaptationAlgorithm.updateMastery`)

```
newMastery = previousMasteryWeight × oldMastery + latestAttemptWeight × attemptScore
```

This is an exponential moving average. With the default 0.25 for the latest attempt, the effect of one quiz
fades geometrically (25 %, then 18.75 %, then 14 %, …), so mastery reflects a trend rather than the last
quiz. Because both inputs are in [0, 1] and the weights sum to 1, the result is a convex combination and
always stays in [0, 1]. It is clamped anyway as a guard.

### Precision

All values are `BigDecimal` with **scale 6** and **HALF_EVEN** rounding (`Decimals`). The database stores
mastery as `NUMERIC(7,6)` and parameters as `NUMERIC(5,4)`, so the values in memory, in the database and in the
API are identical. `double` is never used for these values.

## Step 3: difficulty selection (`DifficultyPolicy.select`)

1. **Band**: the band the mastery falls into.

   | Mastery | Band |
   | --- | --- |
   | `< easyUpperThreshold` (0.40) | EASY |
   | `easyUpperThreshold … hardLowerThreshold` (0.40 to 0.75, both inclusive) | MEDIUM |
   | `> hardLowerThreshold` (0.75) | HARD |

2. **Hysteresis**: the current difficulty only changes once mastery clears the boundary by the margin.
   Moving up needs `mastery ≥ threshold + margin`; moving down needs `mastery ≤ threshold − margin`. Without
   this, a learner hovering around 0.40 would flip between EASY and MEDIUM on every quiz.
3. **One step at a time**: if the band is two levels away (EASY ↔ HARD), the difficulty moves one level and
   the decision is `STEP_LIMITED`.

| Decision | When |
| --- | --- |
| `UNCHANGED` | Mastery is inside the current difficulty's band |
| `INCREASED` / `DECREASED` | The band differs and mastery cleared the margin |
| `HELD_BY_MARGIN` | The band differs, but mastery is within the margin of the boundary |
| `STEP_LIMITED` | The band is two levels away; moved one level |

The first quiz on a topic starts from `initialMastery` (0.50) and the difficulty of its band (MEDIUM).

## Explanation

`AdaptationService` composes a sentence for every event from the same numbers the engine used, for example:

> 4 of 5 correct (accuracy 0.80) with a longest streak of 3 (streak score 0.60) gives performance
> 0.76 = 0.80 × 0.80 + 0.20 × 0.60. A MEDIUM quiz counts 0.90 of it, so the attempt score is 0.684.
> Mastery 0.50 → 0.546 = 0.75 × 0.50 + 0.25 × 0.684. Mastery 0.546 is within the MEDIUM band [0.40, 0.75],
> so difficulty stays MEDIUM.

The Results page shows it right after submission, and History lists it for every past attempt.

## Worked example

Default parameters, one topic, six quizzes of 5 questions. The learner follows the recommendation, so each quiz
is taken at the current difficulty. `DocumentedExampleTest` runs exactly these steps, so this table cannot drift
from the code.

| # | Quiz | Result | Performance × credit = attempt score | Mastery | Band | Difficulty | Decision |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | MEDIUM | 4/5, streak 3 | (0.8×0.8 + 0.2×0.6) × 0.90 = 0.76 × 0.90 = **0.684** | 0.75×0.50 + 0.25×0.684 = **0.546** | MEDIUM | MEDIUM | `UNCHANGED` |
| 2 | MEDIUM | 5/5 | 1.00 × 0.90 = **0.90** | 0.75×0.546 + 0.25×0.90 = **0.6345** | MEDIUM | MEDIUM | `UNCHANGED` |
| 3 | MEDIUM | 5/5 | **0.90** | 0.75×0.6345 + 0.225 = **0.700875** | MEDIUM | MEDIUM | `UNCHANGED` |
| 4 | MEDIUM | 5/5 | **0.90** | 0.75×0.700875 + 0.225 = 0.75065625 → **0.750656** | HARD | MEDIUM | `HELD_BY_MARGIN` (needs ≥ 0.78) |
| 5 | MEDIUM | 5/5 | **0.90** | 0.75×0.750656 + 0.225 = **0.787992** | HARD | **HARD** | `INCREASED` |
| 6 | HARD | 1/5, streak 1 | (0.8×0.2 + 0.2×0.2) × 1.00 = **0.20** | 0.75×0.787992 + 0.25×0.20 = **0.640994** | MEDIUM | **MEDIUM** | `DECREASED` (≤ 0.72) |

Step 4 shows the margin at work: mastery is in the HARD band, but less than 0.001 above the threshold, so the
learner stays on MEDIUM until the evidence is clearer. It also shows the six-decimal rounding (…65625 → …656).

For comparison, the same learner taking only perfect EASY quizzes would converge towards 0.65 and stay on
MEDIUM (`perfectEasyQuizzesAloneNeverReachHard` in `AdaptationAlgorithmTest`).

## Changing parameters

`PUT /api/adaptation/settings` validates the whole set (`AdaptationParametersValidator`):

- **Weight pairs sum to exactly 1**, so mastery stays a convex combination within [0, 1].
- **Latest attempt weight in [0.05, 0.95]**: at 0 mastery would never move; at 1 it would forget all history.
- **Accuracy weight ≥ 0.50**, so the streak bonus can never outweigh getting answers right.
- **Thresholds in [0.05, 0.95] with a MEDIUM band of at least 0.10**, so every level stays reachable.
- **Hysteresis margin in [0, 0.10] and less than half the band width**, otherwise MEDIUM could become
  impossible to leave.
- **EASY threshold + margin below 0.65, HARD threshold + margin below 0.90.** A level's quizzes never lift
  mastery past its difficulty credit, and the learner is recommended the level they are on. With, say, an EASY
  threshold of 0.74 and a margin of 0.10, leaving EASY would need 0.84 while EASY quizzes stop at 0.65: the
  learner would stay on EASY however well they answered.
- **Initial mastery in [0.10, 0.90]**.

New values apply from the next attempt on. Existing mastery is **not** recalculated: it was computed
correctly under the rules in force at the time, and every event keeps a snapshot of those rules. The change is
logged as a `SETTINGS_UPDATED` event that lists each changed value (for example `latest attempt weight 0.25 →
0.40`).

## Reset

Reset clears all `topic_mastery` rows, restores the default parameters, increments the **epoch** and logs a
`RESET` event, all in one transaction. Attempts and earlier events are kept and stay labelled with their
epoch. Views that describe the learner's *current* state (topic mastery, recommendations, mastery history
chart) use the current epoch. Attempt statistics on the dashboard (completed quizzes, accuracy, study time)
span all epochs, because attempts are kept. History can show everything.

An epoch counter was chosen over deleting or flagging old events: history stays append-only and auditable,
and "since the last reset" is a simple indexed filter.

## Concurrency

Every write that touches adaptation state locks the profile's `adaptation_settings` row first (`SELECT … FOR
UPDATE`). A quiz submission, a parameter change and a reset for the same profile therefore run one after
another, and a submission always uses one consistent parameter set. Submissions also lock the attempt row,
so a duplicate submit waits, sees the attempt already completed and gets `409 ATTEMPT_ALREADY_SUBMITTED`.
That case is tested with two concurrent requests in `QuizCompletionFlowIT`.
