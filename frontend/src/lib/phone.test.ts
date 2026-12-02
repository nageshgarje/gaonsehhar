import { describe, expect, it } from 'vitest'
import { normalizeIndianMobile } from './phone'

describe('normalizeIndianMobile', () => {
  it.each([
    ['9876543210', '9876543210'],
    ['+91 98765 43210', '9876543210'],
    ['91-9876543210', '9876543210'],
    ['09876543210', '9876543210'],
    [' 6000000000 ', '6000000000'],
  ])('accepts %s', (raw, expected) => expect(normalizeIndianMobile(raw)).toBe(expected))

  it.each(['', '12345', '5123456789', '98765432101', '+1 415 555 0100', 'abcdefghij'])('rejects %s', raw =>
    expect(normalizeIndianMobile(raw)).toBeNull())
})
