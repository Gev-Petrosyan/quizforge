import { describe, expect, it } from 'vitest'

import { validateRegistration, type RegistrationForm } from '../authRules'

const VALID: RegistrationForm = {
  username: 'ada.lovelace',
  password: 'analytical-engine',
  confirmPassword: 'analytical-engine',
  displayName: 'Ada Lovelace',
}

describe('validateRegistration', () => {
  it('accepts a valid form, trimming the username and name', () => {
    expect(validateRegistration(VALID)).toEqual({})
    expect(validateRegistration({ ...VALID, username: '  Ada_L-1  ', displayName: ' Ada ' })).toEqual({})
  })

  it('applies the backend username pattern', () => {
    for (const username of ['ab', 'a'.repeat(31), 'with space', 'ünïcode', 'semi;colon']) {
      expect(validateRegistration({ ...VALID, username }).username).toBeDefined()
    }
    expect(validateRegistration({ ...VALID, username: 'a'.repeat(30) }).username).toBeUndefined()
  })

  it('limits passwords by length and by UTF-8 bytes', () => {
    expect(validateRegistration({ ...VALID, password: 'short', confirmPassword: 'short' }).password).toBeDefined()
    const ascii = 'a'.repeat(72)
    expect(validateRegistration({ ...VALID, password: ascii, confirmPassword: ascii }).password).toBeUndefined()
    // 25 × 3 bytes = 75 bytes, over BCrypt's limit even though it is only 25 characters.
    const euros = '€'.repeat(25)
    expect(validateRegistration({ ...VALID, password: euros, confirmPassword: euros }).password).toBeDefined()
  })

  it('requires a display name and a matching confirmation', () => {
    const errors = validateRegistration({ ...VALID, displayName: '   ', confirmPassword: 'different' })
    expect(Object.keys(errors).sort()).toEqual(['confirmPassword', 'displayName'])
  })
})
