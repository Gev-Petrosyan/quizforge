import type { Difficulty, DifficultyDecision, ProviderType } from '@/api/types'

export function percent(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—'
  return `${Math.round(value * 100)}%`
}

/** Same rule as the backend explanations: three decimals, trailing zero dropped down to two (0.425, 0.50). */
export function decimal(value: number): string {
  return value.toFixed(3).replace(/(\.\d\d)0$/, '$1')
}

/** Mastery is shown on its native 0-1 scale, matching the algorithm docs and event reasons. */
export function mastery(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—'
  return decimal(value)
}

export function signedDelta(value: number): string {
  const rounded = Math.round(value * 1000) / 1000
  if (rounded === 0) return '±0.00'
  return `${rounded > 0 ? '+' : '−'}${decimal(Math.abs(rounded))}`
}

export function duration(totalSeconds: number | null | undefined): string {
  if (totalSeconds === null || totalSeconds === undefined) return '—'
  const hours = Math.floor(totalSeconds / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  if (hours > 0) return `${hours}h ${minutes}m`
  if (minutes > 0) return `${minutes}m ${seconds.toString().padStart(2, '0')}s`
  return `${seconds}s`
}

export function clock(totalSeconds: number): string {
  const minutes = Math.floor(totalSeconds / 60)
  const seconds = totalSeconds % 60
  return `${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}`
}

const relativeFormat = new Intl.RelativeTimeFormat('en', { numeric: 'auto' })
const RELATIVE_STEPS: [Intl.RelativeTimeFormatUnit, number][] = [
  ['second', 60],
  ['minute', 60],
  ['hour', 24],
  ['day', 7],
  ['week', 4.35],
  ['month', 12],
  ['year', Number.POSITIVE_INFINITY],
]

export function relativeTime(iso: string | null | undefined, now: Date = new Date()): string {
  if (!iso) return '—'
  let delta = (new Date(iso).getTime() - now.getTime()) / 1000
  for (const [unit, size] of RELATIVE_STEPS) {
    if (Math.abs(delta) < size) {
      return relativeFormat.format(Math.round(delta), unit)
    }
    delta /= size
  }
  return '—'
}

const dateTimeFormat = new Intl.DateTimeFormat('en', { dateStyle: 'medium', timeStyle: 'short' })
const shortDateFormat = new Intl.DateTimeFormat('en', { month: 'short', day: 'numeric' })

export function dateTime(iso: string | null | undefined): string {
  return iso ? dateTimeFormat.format(new Date(iso)) : '—'
}

export function shortDate(iso: string | null | undefined): string {
  return iso ? shortDateFormat.format(new Date(iso)) : '—'
}

export const DIFFICULTY_LABEL: Record<Difficulty, string> = {
  EASY: 'Easy',
  MEDIUM: 'Medium',
  HARD: 'Hard',
}

export const DIFFICULTIES: Difficulty[] = ['EASY', 'MEDIUM', 'HARD']

export const DECISION_LABEL: Record<DifficultyDecision, string> = {
  INCREASED: 'Difficulty raised',
  DECREASED: 'Difficulty lowered',
  UNCHANGED: 'Difficulty kept',
  HELD_BY_MARGIN: 'Held by margin',
  STEP_LIMITED: 'One step at a time',
}

export const PROVIDER_LABEL: Record<ProviderType, string> = {
  DEMO: 'Demo question bank',
  ANTHROPIC: 'Claude',
}

export function pluralize(count: number, singular: string, plural = `${singular}s`): string {
  return `${count} ${count === 1 ? singular : plural}`
}
