import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

vi.mock('../api', () => ({
  startRazorpay: vi.fn(),
  verifyRazorpay: vi.fn(),
  paymentConfig: vi.fn(),
}))
import { startRazorpay, verifyRazorpay } from '../api'
import { PaymentCancelled, payWithRazorpay } from './razorpay'

type Options = Record<string, any>
let opened: Options | undefined

/** Stand-in for Razorpay's checkout.js; the test decides how the popup ends. */
function installFakeRazorpay(outcome: (o: Options) => void) {
  class FakeRazorpay {
    constructor(private options: Options) { opened = options }
    on() {}
    open() { outcome(this.options) }
  }
  vi.stubGlobal('window', { Razorpay: FakeRazorpay })
}

const checkout = {
  orderId: 12, keyId: 'rzp_test_abc', razorpayOrderId: 'order_X', amount: 28000, currency: 'INR', businessName: 'GaonSeGhar',
  description: 'Order #12', customerName: 'Asha', customerPhone: '9876543210', customerEmail: 'a@test.local', testMode: true,
}

beforeEach(() => {
  opened = undefined
  vi.mocked(startRazorpay).mockResolvedValue(checkout)
  vi.mocked(verifyRazorpay).mockResolvedValue({ orderId: 12, paymentStatus: 'PAID', paymentId: 'pay_1' })
})
afterEach(() => { vi.unstubAllGlobals(); vi.clearAllMocks() })

describe('payWithRazorpay', () => {
  it('opens checkout with the server-created order and verifies the signed response', async () => {
    installFakeRazorpay(o => o.handler({ razorpay_order_id: 'order_X', razorpay_payment_id: 'pay_1', razorpay_signature: 'sig' }))
    await payWithRazorpay(12)
    expect(startRazorpay).toHaveBeenCalledWith(12)
    expect(opened).toMatchObject({ key: 'rzp_test_abc', order_id: 'order_X', amount: 28000, currency: 'INR', prefill: { contact: '9876543210' } })
    expect(opened).not.toHaveProperty('key_secret')
    expect(verifyRazorpay).toHaveBeenCalledWith(12, { razorpayOrderId: 'order_X', razorpayPaymentId: 'pay_1', razorpaySignature: 'sig' })
  })

  it('reports a cancelled payment when the buyer closes the popup', async () => {
    installFakeRazorpay(o => o.modal.ondismiss())
    await expect(payWithRazorpay(12)).rejects.toBeInstanceOf(PaymentCancelled)
    expect(verifyRazorpay).not.toHaveBeenCalled()
  })

  it('fails when the server rejects the payment signature', async () => {
    vi.mocked(verifyRazorpay).mockRejectedValue(new Error('Payment could not be verified'))
    installFakeRazorpay(o => o.handler({ razorpay_order_id: 'order_X', razorpay_payment_id: 'pay_1', razorpay_signature: 'forged' }))
    await expect(payWithRazorpay(12)).rejects.toThrow('Payment could not be verified')
  })

  it('surfaces server errors before checkout opens (e.g. bad Razorpay keys)', async () => {
    vi.mocked(startRazorpay).mockRejectedValue(new Error('Razorpay: Authentication failed'))
    installFakeRazorpay(() => { throw new Error('should not open') })
    await expect(payWithRazorpay(12)).rejects.toThrow('Authentication failed')
    expect(opened).toBeUndefined()
  })
})
