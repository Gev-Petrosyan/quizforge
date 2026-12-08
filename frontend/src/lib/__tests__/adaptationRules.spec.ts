import { describe, expect, it } from 'vitest'

import type { Parameters } from '@/api/types'
import { complement, findViolations, previewMastery, sameParameters } from '../adaptationRules'

const DEFAULTS: Parameters = {
  previousMasteryWeight: 0.75,
  latestAttemptWeight: 0.25,
  accuracyWeight: 0.8,
  streakWeight: 0.2,
  easyUpperThreshold: 0.4,
  hardLowerThreshold: 0.75,
  hysteresisMargin: 0.03,
  initialMastery: 0.5,
}

describe('findViolations', () => {
  it('accepts the defaults', () => {
    expect(findViolations(DEFAULTS)).toEqual([])
  })

  it('sums decimals exactly, so 0.7 + 0.3 is valid', () => {
    expect(findViolations({ ...DEFAULTS, previousMasteryWeight: 0.7, latestAttemptWeight: 0.3 })).toEqual([])
  })

  it('mirrors the backend messages', () => {
    const violations = findViolations({
      ...DEFAULTS,
      previousMasteryWeight: 0.7,
      latestAttemptWeight: 0.4,
      accuracyWeight: 0.3,
      streakWeight: 0.7,
      easyUpperThreshold: 0.6,
      hardLowerThreshold: 0.65,
      hysteresisMargin: 0.05,
    })
    expect(violations).toEqual([
      'Previous mastery weight and latest attempt weight must add up to 1.',
      'Accuracy weight must be between 0.50 and 1.',
      'The HARD threshold must be at least 0.10 above the EASY threshold.',
      'The hysteresis margin must be less than half the width of the MEDIUM band.',
    ])
  })

  it('rejects missing values and more than four decimals', () => {
    expect(findViolations({ ...DEFAULTS, initialMastery: Number.NaN })).toEqual(['Every parameter needs a numeric value.'])
    expect(findViolations({ ...DEFAULTS, initialMastery: 0.50001 })).toContain('Use at most four decimal places.')
  })
})

describe('helpers', () => {
  it('complement keeps pairs summing to one', () => {
    expect(complement(0.35)).toBe(0.65)
    expect(complement(0.1)).toBe(0.9)
  })

  it('previews the same numbers as the backend algorithm', () => {
    expect(previewMastery(DEFAULTS, 0.5, 1, 1)).toBeCloseTo(0.625)
    expect(previewMastery(DEFAULTS, 0.5, 0.8, 0.6)).toBeCloseTo(0.565)
    expect(previewMastery(DEFAULTS, 0.5, 0, 0)).toBeCloseTo(0.375)
  })

  it('compares parameters at stored precision', () => {
    expect(sameParameters(DEFAULTS, { ...DEFAULTS, accuracyWeight: 0.8000000001 })).toBe(true)
    expect(sameParameters(DEFAULTS, { ...DEFAULTS, accuracyWeight: 0.81, streakWeight: 0.19 })).toBe(false)
  })
})
