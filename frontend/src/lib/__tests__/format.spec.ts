import { describe, expect, it } from 'vitest'

import { clock, decimal, duration, mastery, percent, relativeTime, signedDelta } from '../format'

describe('format', () => {
  it('formats decimals like the backend explanations', () => {
    expect(decimal(0.5)).toBe('0.50')
    expect(decimal(0.425)).toBe('0.425')
    expect(mastery(null)).toBe('—')
    expect(signedDelta(0.065)).toBe('+0.065')
    expect(signedDelta(-0.125)).toBe('−0.125')
    expect(signedDelta(0)).toBe('±0.00')
  })

  it('formats percentages and durations', () => {
    expect(percent(0.756)).toBe('76%')
    expect(duration(42)).toBe('42s')
    expect(duration(125)).toBe('2m 05s')
    expect(duration(3720)).toBe('1h 2m')
    expect(clock(75)).toBe('01:15')
  })

  it('formats relative time', () => {
    const now = new Date('2026-12-08T12:00:00Z')
    expect(relativeTime('2026-12-08T11:58:00Z', now)).toBe('2 minutes ago')
    expect(relativeTime('2026-12-06T12:00:00Z', now)).toBe('2 days ago')
  })
})
