import { useEffect, useState } from 'react'
import { pricing as fetchPricing } from '../api'
import type { Pricing } from '../types'

/** Mirrors the backend defaults (app.revenue.*) so the basket can show charges even before the API answers. */
export const DEFAULT_PRICING: Pricing = { deliveryFee: 40, freeDeliveryAbove: 999, commissionPercent: 5 }

export const deliveryFeeFor = (subtotal: number, p: Pricing) =>
  subtotal <= 0 || subtotal >= p.freeDeliveryAbove ? 0 : p.deliveryFee

/** Rupees still needed for free delivery, or 0 when it already applies. */
export const amountToFreeDelivery = (subtotal: number, p: Pricing) =>
  subtotal <= 0 ? 0 : Math.max(0, p.freeDeliveryAbove - subtotal)

export function usePricing() {
  const [value, setValue] = useState<Pricing>(DEFAULT_PRICING)
  useEffect(() => { fetchPricing().then(setValue).catch(() => { /* keep defaults when the API is unreachable */ }) }, [])
  return value
}
