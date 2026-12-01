import type { CartItem, Product } from '../types'

/** Bulk pack sizes offered for products sold by the kilogram. */
export const PACK_SIZES = [5, 10, 20, 50] as const
export type PackSize = typeof PACK_SIZES[number]

export const isWeighed = (p: Pick<Product, 'unit'>) => p.unit.trim().toLowerCase() === 'kg'

/** Pack sizes the seller can currently fulfil (pack weight must fit in remaining stock). */
export const availablePacks = (p: Pick<Product, 'unit' | 'stock'>): PackSize[] =>
  isWeighed(p) ? PACK_SIZES.filter(size => size <= p.stock) : []

/** Smallest pack that is in stock, or undefined when the product is not weighed / too low on stock. */
export const defaultPack = (p: Pick<Product, 'unit' | 'stock'>): PackSize | undefined => availablePacks(p)[0]

export const packPrice = (price: number, packKg?: number) => price * (packKg ?? 1)

export const lineKey = (productId: number, packKg?: number) => `${productId}:${packKg ?? 1}`
export const itemKey = (item: CartItem) => lineKey(item.product.id, item.packKg)

/** Total price of a basket line: unit price × pack weight × number of packs. */
export const lineTotal = (item: CartItem) => packPrice(item.product.price, item.packKg) * item.quantity

/** Quantity sent to the API, expressed in the product's stock unit (kg for weighed goods). */
export const unitsOrdered = (item: CartItem) => (item.packKg ?? 1) * item.quantity

export const formatINR = (value: number) =>
  `₹${value.toLocaleString('en-IN', { minimumFractionDigits: Number.isInteger(value) ? 0 : 2, maximumFractionDigits: 2 })}`

/** Combine basket lines into one API line per product (backend validates stock per product). */
export const toOrderLines = (cart: CartItem[]) => {
  const totals = new Map<number, number>()
  for (const item of cart) totals.set(item.product.id, (totals.get(item.product.id) ?? 0) + unitsOrdered(item))
  return Array.from(totals, ([productId, quantity]) => ({ productId, quantity }))
}
