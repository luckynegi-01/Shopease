import { api } from './api'

const loadScript = () => new Promise((resolve, reject) => {
  if (window.Razorpay) return resolve()
  const s = document.createElement('script')
  s.src = 'https://checkout.razorpay.com/v1/checkout.js'
  s.onload = resolve
  s.onerror = () => { s.remove(); reject(new Error('Could not load Razorpay. Check your internet.')) }
  document.body.appendChild(s)
})

export async function payOrder(orderId, user) {
  await loadScript()
  const d = await api(`/api/orders/${orderId}/razorpay-order`, { method: 'POST' })
  const result = await new Promise((resolve, reject) => {
    new window.Razorpay({
      key: d.keyId,
      order_id: d.razorpayOrderId,
      amount: d.amount,
      currency: 'INR',
      name: 'ShopEase',
      description: `Order #${orderId}`,
      prefill: { name: user?.name, email: user?.email },
      handler: resolve,
      modal: { ondismiss: () => reject(new Error('Payment cancelled')) }
    }).open()
  })
  await api(`/api/orders/${orderId}/verify-payment`, {
    method: 'POST',
    body: {
      razorpayOrderId: result.razorpay_order_id,
      razorpayPaymentId: result.razorpay_payment_id,
      signature: result.razorpay_signature
    }
  })
}