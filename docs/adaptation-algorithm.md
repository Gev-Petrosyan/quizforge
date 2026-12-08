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

## Step 1: attempt score (`AdaptationAlgorithm.evaluateAttempt`)

```
accuracy      = correct / total
streakScore   = longestStreak / total
attemptScore  = accuracyWeight × accuracy + streakWeight × streakScore
```

Accuracy dominates (its weight is at least 0.50). The streak term rewards consistent knowledge over lucky
guesses: 3 of 6 correct in a row scores higher than 3 of 6 scattered. Impossible inputs (total ≤ 0,
correct > total, streak > correct, negatives) throw `IllegalArgumentException`; they can only come from a bug,
because the scorer derives them from validated data.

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

> 4 of 5 correct (accuracy 0.80) with a longest streak of 3 (streak score 0.60) gives attempt score
> 0.76 = 0.80 × 0.80 + 0.20 × 0.60. Mastery 0.50 → 0.565 = 0.75 × 0.50 + 0.25 × 0.76. Mastery 0.565 is
> within the MEDIUM band [0.40, 0.75], so difficulty stays MEDIUM.

The Results page shows it right after submission, and History lists it for every past attempt.

## Worked example

Default parameters, one topic, five quizzes of 5 questions. `DocumentedExampleTest` runs exactly these steps,
so this table cannot drift from the code.

| # | Result | Attempt score | Mastery | Band | Difficulty | Decision |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 4/5, streak 3 | 0.8×0.8 + 0.2×0.6 = **0.76** | 0.75×0.50 + 0.25×0.76 = **0.565** | MEDIUM | MEDIUM | `UNCHANGED` |
| 2 | 5/5 | **1.00** | 0.75×0.565 + 0.25 = **0.67375** | MEDIUM | MEDIUM | `UNCHANGED` |
| 3 | 5/5 | **1.00** | 0.75×0.67375 + 0.25 = 0.7553125 → **0.755312** | HARD | MEDIUM | `HELD_BY_MARGIN` (needs ≥ 0.78) |
| 4 | 5/5 | **1.00** | 0.75×0.755312 + 0.25 = **0.816484** | HARD | **HARD** | `INCREASED` |
| 5 | 1/5, streak 1 | 0.8×0.2 + 0.2×0.2 = **0.20** | 0.75×0.816484 + 0.25×0.20 = **0.662363** | MEDIUM | **MEDIUM** | `DECREASED` (≤ 0.72) |

Step 3 shows the margin at work: mastery is in the HARD band, but only 0.005 above the threshold, so the
learner stays on MEDIUM until the evidence is clearer. Step 3 also shows HALF_EVEN rounding (…3125 → …312).

## Changing parameters

`PUT /api/adaptation/settings` validates the whole set (`AdaptationParametersValidator`):

- **Weight pairs sum to exactly 1**, so mastery stays a convex combination within [0, 1].
- **Latest attempt weight in [0.05, 0.95]**: at 0 mastery would never move; at 1 it would forget all history.
- **Accuracy weight ≥ 0.50**, so the streak bonus can never outweigh getting answers right.
- **Thresholds in [0.05, 0.95] with a MEDIUM band of at least 0.10**, so every level stays reachable.
- **Hysteresis margin in [0, 0.10] and less than half the band width**, otherwise MEDIUM could become
  impossible to leave.
- **Initial mastery in [0.10, 0.90]**.

New values apply from the next attempt on. Existing mastery is **not** recalculated: it was computed
correctly under the rules in force at the time, and every event keeps a snapshot of those rules. The change is
logged as a `SETTINGS_UPDATED` event that lists each changed value (for example `latest attempt weight 0.25 →
0.40`).

## Reset

Reset clears all `topic_mastery` rows, restores the default parameters, increments the **epoch** and logs a
`RESET` event, all in one transaction. Attempts and earlier events are kept and stay labelled with their
epoch. Views that describe the learner's *current* state (dashboard, recommendations, mastery history chart)
use the current epoch; History can show everything.

An epoch counter was chosen over deleting or flagging old events: history stays append-only and auditable,
and "since the last reset" is a simple indexed filter.

## Concurrency

Every write that touches adaptation state locks the profile's `adaptation_settings` row first (`SELECT … FOR
UPDATE`). A quiz submission, a parameter change and a reset for the same profile therefore run one after
another, and a submission always uses one consistent parameter set. Submissions also lock the attempt row,
so a duplicate submit waits, sees the attempt already completed and gets `409 ATTEMPT_ALREADY_SUBMITTED`.
That case is tested with two concurrent requests in `QuizCompletionFlowIT`.
