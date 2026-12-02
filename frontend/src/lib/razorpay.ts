import { useEffect, useState } from 'react'
import { paymentConfig, startRazorpay, verifyRazorpay } from '../api'
import type { PaymentConfig } from '../types'

const CHECKOUT_SRC = 'https://checkout.razorpay.com/v1/checkout.js'

interface RazorpaySuccess { razorpay_order_id: string; razorpay_payment_id: string; razorpay_signature: string }
interface RazorpayInstance { open(): void; on(event: string, cb: (r: { error?: { description?: string } }) => void): void }
declare global { interface Window { Razorpay?: new (options: Record<string, unknown>) => RazorpayInstance } }

let loader: Promise<void> | null = null
/** Loads Razorpay's checkout.js once. */
export function loadRazorpay(): Promise<void> {
  if (window.Razorpay) return Promise.resolve()
  loader ??= new Promise<void>((resolve, reject) => {
    const script = document.createElement('script')
    script.src = CHECKOUT_SRC
    script.async = true
    script.onload = () => resolve()
    script.onerror = () => { loader = null; reject(new Error('Could not load Razorpay. Check your internet connection and try again.')) }
    document.body.appendChild(script)
  })
  return loader
}

export class PaymentCancelled extends Error {
  constructor() { super('Payment was not completed. You can pay later from My orders.'); this.name = 'PaymentCancelled' }
}

/**
 * Opens Razorpay Checkout for an order and resolves once the backend has verified the payment signature.
 * Rejects with PaymentCancelled if the buyer closes the popup.
 */
export async function payWithRazorpay(orderId: number): Promise<void> {
  const [checkout] = await Promise.all([startRazorpay(orderId), loadRazorpay()])
  if (!window.Razorpay) throw new Error('Razorpay checkout is unavailable')
  const Razorpay = window.Razorpay
  await new Promise<void>((resolve, reject) => {
    const rzp = new Razorpay({
      key: checkout.keyId,
      order_id: checkout.razorpayOrderId,
      amount: checkout.amount,
      currency: checkout.currency,
      name: checkout.businessName,
      description: checkout.description,
      prefill: { name: checkout.customerName, contact: checkout.customerPhone, email: checkout.customerEmail },
      notes: { orderId: String(checkout.orderId) },
      theme: { color: '#2f5a39' },
      handler: (r: RazorpaySuccess) => {
        verifyRazorpay(orderId, { razorpayOrderId: r.razorpay_order_id, razorpayPaymentId: r.razorpay_payment_id, razorpaySignature: r.razorpay_signature })
          .then(() => resolve(), reject)
      },
      modal: { ondismiss: () => reject(new PaymentCancelled()), confirm_close: true },
    })
    // Razorpay lets the buyer retry inside the popup after a failure, so failures are only surfaced if they then close it.
    rzp.on('payment.failed', () => { /* buyer can retry in the same popup */ })
    rzp.open()
  })
}

export function usePaymentConfig() {
  const [config, setConfig] = useState<PaymentConfig | null>(null)
  useEffect(() => { paymentConfig().then(setConfig).catch(() => setConfig({ razorpayEnabled: false, testMode: false })) }, [])
  return config
}
