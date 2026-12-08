import type { Difficulty, Parameters } from '@/api/types'

/**
 * Client-side mirror of the backend's AdaptationParametersValidator, for instant feedback while editing.
 * The backend stays the authority: it re-validates every request with the same rules.
 * Values are compared in basis points (x10 000) so decimal input like 0.1 + 0.9 sums exactly.
 */
export const LIMITS = {
  latestAttemptWeight: { min: 0.05, max: 0.95 },
  accuracyWeight: { min: 0.5, max: 1 },
  threshold: { min: 0.05, max: 0.95 },
  minMediumBandWidth: 0.1,
  hysteresisMargin: { min: 0, max: 0.1 },
  initialMastery: { min: 0.1, max: 0.9 },
} as const

/**
 * Mirror of AdaptationAlgorithm.difficultyCredit: the share of a quiz's performance that counts as mastery.
 * It is also the highest mastery quizzes of that level can reach.
 */
export const DIFFICULTY_CREDIT: Record<Difficulty, number> = { EASY: 0.65, MEDIUM: 0.9, HARD: 1 }

const BASIS = 10_000
const bp = (value: number) => Math.round(value * BASIS)

function between(label: string, value: number, min: number, max: number, out: string[]) {
  if (bp(value) < bp(min) || bp(value) > bp(max)) {
    out.push(`${label} must be between ${trim(min)} and ${trim(max)}.`)
  }
}

/** Same text as BigDecimal.toPlainString() of the backend limits: 1, 0, 0.50, 0.05. */
function trim(value: number): string {
  return Number.isInteger(value) ? String(value) : value.toFixed(2)
}

/** Leaving a level must need less mastery than that level's own quizzes can reach (see the backend validator). */
function reachable(threshold: string, value: number, margin: number, levelBelow: Difficulty, out: string[]) {
  const ceiling = DIFFICULTY_CREDIT[levelBelow]
  if (bp(value) + bp(margin) >= bp(ceiling)) {
    out.push(
      `The ${threshold} threshold plus the hysteresis margin must be below ${trim(ceiling)}, the highest mastery ${levelBelow} quizzes can reach.`,
    )
  }
}

export function findViolations(p: Parameters): string[] {
  const out: string[] = []
  const values = Object.values(p)
  if (values.some((value) => typeof value !== 'number' || Number.isNaN(value))) {
    return ['Every parameter needs a numeric value.']
  }
  if (values.some((value) => Math.abs(value * BASIS - bp(value)) > 1e-6)) {
    out.push('Use at most four decimal places.')
  }
  if (bp(p.previousMasteryWeight) + bp(p.latestAttemptWeight) !== BASIS) {
    out.push('Previous mastery weight and latest attempt weight must add up to 1.')
  }
  between('Latest attempt weight', p.latestAttemptWeight, LIMITS.latestAttemptWeight.min, LIMITS.latestAttemptWeight.max, out)
  if (bp(p.accuracyWeight) + bp(p.streakWeight) !== BASIS) {
    out.push('Accuracy weight and streak weight must add up to 1.')
  }
  between('Accuracy weight', p.accuracyWeight, LIMITS.accuracyWeight.min, LIMITS.accuracyWeight.max, out)
  between('EASY threshold', p.easyUpperThreshold, LIMITS.threshold.min, LIMITS.threshold.max, out)
  between('HARD threshold', p.hardLowerThreshold, LIMITS.threshold.min, LIMITS.threshold.max, out)
  const bandWidth = bp(p.hardLowerThreshold) - bp(p.easyUpperThreshold)
  if (bandWidth < bp(LIMITS.minMediumBandWidth)) {
    out.push('The HARD threshold must be at least 0.10 above the EASY threshold.')
  }
  between('Hysteresis margin', p.hysteresisMargin, LIMITS.hysteresisMargin.min, LIMITS.hysteresisMargin.max, out)
  if (bp(p.hysteresisMargin) * 2 >= bandWidth) {
    out.push('The hysteresis margin must be less than half the width of the MEDIUM band.')
  }
  reachable('EASY', p.easyUpperThreshold, p.hysteresisMargin, 'EASY', out)
  reachable('HARD', p.hardLowerThreshold, p.hysteresisMargin, 'MEDIUM', out)
  between('Initial mastery', p.initialMastery, LIMITS.initialMastery.min, LIMITS.initialMastery.max, out)
  return out
}

/** Complement of a weight so the pair sums to exactly 1, rounded to the stored 4 decimals. */
export function complement(value: number): number {
  return (BASIS - bp(value)) / BASIS
}

export function sameParameters(a: Parameters, b: Parameters): boolean {
  return (Object.keys(a) as (keyof Parameters)[]).every((key) => bp(a[key]) === bp(b[key]))
}

/**
 * Same formulas as the backend AdaptationAlgorithm, used only to preview what a parameter change means.
 * performance  = accuracyWeight * accuracy + streakWeight * streakScore
 * attemptScore = performance * difficultyCredit(quizDifficulty)
 * mastery      = previousMasteryWeight * previous + latestAttemptWeight * attemptScore
 */
export function previewMastery(
  p: Parameters,
  previous: number,
  accuracy: number,
  streakScore: number,
  quizDifficulty: Difficulty,
): number {
  const performance = Math.min(1, Math.max(0, p.accuracyWeight * accuracy + p.streakWeight * streakScore))
  const attemptScore = performance * DIFFICULTY_CREDIT[quizDifficulty]
  return Math.min(1, Math.max(0, p.previousMasteryWeight * previous + p.latestAttemptWeight * attemptScore))
}
