import { describe, expect, it } from 'vitest'
import { receiptNumber } from './whatsapp'

describe('receipt number', () => {
  it('cuts a UUID to its first 8 hex digits', () => {
    expect(receiptNumber('5b279e90-e878-4c1a-9f3e-2a7d1c0b9e44')).toBe('5B279E90')
  })
  it('keeps a numeric id as it is', () => {
    expect(receiptNumber('12')).toBe('12')
  })
})
