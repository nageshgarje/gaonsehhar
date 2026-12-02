import { describe, expect, it } from 'vitest'
import { formatINR, itemKey, lineKey, packPrice, unitsOrdered } from './packs'
import type { Product } from '../types'

const dal: Product = { id: 7, sellerId: 1, sellerName: 'A', name: 'Toor Dal', description: '', category: 'Pulses', price: 165, stock: 60, unit: 'kg' }

describe('formatINR', () => {
  it('uses Indian digit grouping', () => {
    expect(formatINR(123456)).toBe('₹1,23,456')
    expect(formatINR(10000000)).toBe('₹1,00,00,000')
  })
  it('shows paise with two decimals only when present', () => {
    expect(formatINR(280)).toBe('₹280')
    expect(formatINR(96.5)).toBe('₹96.50')
    expect(formatINR(1833.456)).toBe('₹1,833.46')
  })
})

describe('basket lines', () => {
  it('keys lines by product and pack so different packs stay separate', () => {
    expect(lineKey(7, 5)).toBe('7:5')
    expect(lineKey(7)).toBe('7:1')
    expect(itemKey({ product: dal, packKg: 20, quantity: 1 })).not.toBe(itemKey({ product: dal, packKg: 5, quantity: 1 }))
  })
  it('prices packs and converts to stock units', () => {
    expect(packPrice(165, 5)).toBe(825)
    expect(packPrice(165)).toBe(165)
    expect(unitsOrdered({ product: dal, packKg: 50, quantity: 2 })).toBe(100)
    expect(unitsOrdered({ product: { ...dal, unit: 'jar' }, quantity: 3 })).toBe(3)
  })
})
