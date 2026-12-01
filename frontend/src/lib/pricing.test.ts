import { describe, expect, it } from 'vitest'
import { DEFAULT_PRICING, amountToFreeDelivery, deliveryFeeFor } from './pricing'

describe('delivery pricing', () => {
  it('charges delivery below the free-delivery threshold', () => {
    expect(deliveryFeeFor(240, DEFAULT_PRICING)).toBe(40)
    expect(amountToFreeDelivery(240, DEFAULT_PRICING)).toBe(759)
  })
  it('is free at or above the threshold and for an empty basket', () => {
    expect(deliveryFeeFor(999, DEFAULT_PRICING)).toBe(0)
    expect(deliveryFeeFor(1200, DEFAULT_PRICING)).toBe(0)
    expect(deliveryFeeFor(0, DEFAULT_PRICING)).toBe(0)
    expect(amountToFreeDelivery(1200, DEFAULT_PRICING)).toBe(0)
  })
})
