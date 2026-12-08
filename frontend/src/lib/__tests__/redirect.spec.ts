import { describe, expect, it } from 'vitest'

import { safeRedirect } from '../redirect'

describe('safeRedirect', () => {
  it('keeps in-app paths', () => {
    expect(safeRedirect('/analytics/history?page=2')).toBe('/analytics/history?page=2')
  })

  it('falls back for anything that could leave the app or loop', () => {
    for (const value of [undefined, null, ['/'], '', 'https://evil.example', '//evil.example', '/\\evil', '/login']) {
      expect(safeRedirect(value)).toBe('/')
    }
  })
})
