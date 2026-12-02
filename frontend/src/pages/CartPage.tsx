import { useState } from 'react'
import { Link } from 'react-router-dom'
import { placeOrder } from '../api'
import { normalizeIndianMobile } from '../lib/phone'
import type { CartItem, PaymentMethod } from '../types'
import { formatINR, itemKey, lineTotal, packPrice, toOrderLines } from '../lib/packs'
import { amountToFreeDelivery, deliveryFeeFor, usePricing } from '../lib/pricing'
import { PaymentCancelled, payWithRazorpay, usePaymentConfig } from '../lib/razorpay'

/** paid: online payment confirmed · unpaid: online order placed but popup closed · cod: pay on delivery */
type Done = { id:number; payment:'paid'|'unpaid'|'cod' }

export default function CartPage({cart,changeQty,clear}:{cart:CartItem[],changeQty:(key:string,n:number)=>void,clear:()=>void}){
 const [done,setDone]=useState<Done|null>(null)
 const payConfig=usePaymentConfig()
 const online=!!payConfig?.razorpayEnabled
 const [loading,setLoading]=useState(false)
 const [error,setError]=useState('')
 const [payment,setPayment]=useState<PaymentMethod|null>(null)
 const [checkout,setCheckout]=useState(false)
 const [deliveryName,setDeliveryName]=useState('Village Customer')
 const [deliveryPhone,setDeliveryPhone]=useState('')
 const [deliveryAddress,setDeliveryAddress]=useState('Rampur cluster, delivery point')
 const [paymentReference,setPaymentReference]=useState('')
 const pricing=usePricing()
 const subtotal=cart.reduce((s,i)=>s+lineTotal(i),0)
 const deliveryFee=deliveryFeeFor(subtotal,pricing)
 const total=subtotal+deliveryFee
 const toFree=amountToFreeDelivery(subtotal,pricing)
 const charges=<div className="charges">
  <p><span>Items</span><b>{formatINR(subtotal)}</b></p>
  <p><span>Delivery</span>{deliveryFee?<b>{formatINR(deliveryFee)}</b>:<b className="free">FREE</b>}</p>
  {toFree>0?<div className="free-nudge"><span>🚚 Add <b>{formatINR(toFree)}</b> more for free delivery</span><i style={{width:`${Math.min(100,subtotal/pricing.freeDeliveryAbove*100)}%`}}/></div>
   :<div className="free-nudge done"><span>✓ You've unlocked free delivery</span></div>}
 </div>
 const totalKg=cart.reduce((s,i)=>s+(i.packKg??0)*i.quantity,0)

 const selectPayment=(method:PaymentMethod)=>{
  setPayment(method)
  setPaymentReference('')
  setError('')
  setCheckout(true)
 }

 const place=async()=>{
  if(!payment){setError('Select a payment method');return}
  if(!deliveryName.trim() || !deliveryPhone.trim() || !deliveryAddress.trim()){setError('Please complete the delivery details');return}
  if(!normalizeIndianMobile(deliveryPhone)){setError('Enter a valid 10-digit mobile number — your bill is sent there by SMS');return}
  if(payment==='UPI' && !paymentReference.trim()){setError('Enter your UPI ID');return}
  if(payment==='CARD' && !paymentReference.trim()){setError('Enter the card reference');return}
  setLoading(true);setError('')
  try{
   const order=await placeOrder({items:toOrderLines(cart),deliveryName,deliveryPhone,deliveryAddress,paymentMethod:payment,paymentReference:paymentReference||undefined})
   clear()
   if(payment!=='RAZORPAY'){setDone({id:order.id,payment:payment==='COD'?'cod':'paid'});return}
   try{await payWithRazorpay(order.id);setDone({id:order.id,payment:'paid'})}
   catch(e){setDone({id:order.id,payment:'unpaid'});if(!(e instanceof PaymentCancelled))setError((e as Error).message)}
  }catch(e){setError((e as Error).message)}finally{setLoading(false)}
 }

 if(done)return <div className="dashboard success">
  <span className={done.payment==='unpaid'?'warn':''}>{done.payment==='unpaid'?'!':'✓'}</span>
  <h1>{done.payment==='unpaid'?'Order placed — payment pending':done.payment==='paid'?'Payment received':'Order placed'}</h1>
  <p>{done.payment==='unpaid'
   ?<>Order #{done.id} is reserved for 30 minutes. Complete the payment from My orders, or it will be cancelled automatically.</>
   :<>Your producer-direct order #{done.id} has been received.<br/>Your bill is being sent to your mobile number by SMS.</>}</p>
  {error&&<p className="error">{error}</p>}
  <div className="success-actions">{done.payment==='unpaid'
   ?<><Link className="primary" to="/orders">Pay now from My orders</Link><Link className="ghost" to="/">Continue shopping</Link></>
   :<><Link className="primary" to={`/orders/${done.id}/bill`}>🧾 View bill</Link><Link className="ghost" to="/">Continue shopping</Link></>}</div>
 </div>
 return <div className="dashboard"><span className="eyebrow">Checkout</span><h1>Your basket</h1>{!cart.length?<div className="empty"><span>🧺</span><p>Your basket is empty.</p><a className="primary" href="/">Browse village produce</a></div>:<div className="cart-layout">
  <div className="cart-list">{cart.map(i=>{const key=itemKey(i);return <article key={key}><div className="cart-thumb">{i.product.imageUrl?<img src={i.product.imageUrl} alt={i.product.name}/>: '🌾'}</div><div className="cart-info"><strong>{i.product.name}</strong><small>{i.product.sellerName} · {i.product.village}</small><span className="pack-chip">{i.packKg?`${i.packKg} kg pack · ${formatINR(packPrice(i.product.price,i.packKg))}`:`${formatINR(i.product.price)} / ${i.product.unit}`}</span></div><div className="qty"><button aria-label="Decrease" onClick={()=>changeQty(key,i.quantity-1)}>−</button><span>{i.quantity}</span><button aria-label="Increase" disabled={(i.packKg??1)*(i.quantity+1)>i.product.stock} onClick={()=>changeQty(key,i.quantity+1)}>+</button></div><b>{formatINR(lineTotal(i))}</b><button className="remove-line" aria-label={`Remove ${i.product.name}`} onClick={()=>changeQty(key,0)}>✕</button></article>})}{totalKg>0&&<p className="cart-weight">Total weight of bulk packs: <b>{totalKg} kg</b></p>}</div>
  {!checkout?
   <aside className="summary checkout-payment">
    <h3>Select payment method</h3>
    <div className="payment-methods">
     {online&&<button type="button" className={payment==='RAZORPAY'?'active':''} onClick={()=>selectPayment('RAZORPAY')}><b>Pay online {payConfig?.testMode&&<em className="test-badge">TEST MODE</em>}</b><span>UPI, cards, netbanking & wallets — secured by Razorpay</span></button>}
     {payConfig&&!online&&<>
      <button type="button" className={payment==='UPI'?'active':''} onClick={()=>selectPayment('UPI')}><b>UPI <em className="test-badge">DEMO</em></b><span>No money is collected — set up Razorpay for real payments</span></button>
      <button type="button" className={payment==='CARD'?'active':''} onClick={()=>selectPayment('CARD')}><b>Card <em className="test-badge">DEMO</em></b><span>No money is collected — set up Razorpay for real payments</span></button>
     </>}
     <button type="button" className={payment==='COD'?'active':''} onClick={()=>selectPayment('COD')}><b>Cash on delivery</b><span>Pay when your order arrives</span></button>
    </div>
    {charges}
    <p className="total"><span>Amount payable</span><b>{formatINR(total)}</b></p>
   </aside>:
   <aside className="summary checkout-form">
    <button type="button" className="back-link" onClick={()=>setCheckout(false)}>← Change payment</button>
    <h3>Checkout details</h3>
    <label>Full name<input value={deliveryName} onChange={e=>setDeliveryName(e.target.value)}/></label>
    <label>Mobile number<input type="tel" inputMode="numeric" placeholder="10-digit mobile — bill is sent here" value={deliveryPhone} onChange={e=>setDeliveryPhone(e.target.value)}/></label>
    <label>Delivery address<textarea value={deliveryAddress} onChange={e=>setDeliveryAddress(e.target.value)}/></label>
    {payment==='UPI'&&<label>UPI ID<input placeholder="name@upi" value={paymentReference} onChange={e=>setPaymentReference(e.target.value)}/></label>}
    {payment==='CARD'&&<label>Card reference (demo)<input placeholder="Last 4 digits" maxLength={4} value={paymentReference} onChange={e=>setPaymentReference(e.target.value.replace(/\D/g,''))}/></label>}
    <div className="checkout-method">Selected payment: <b>{payment==='COD'?'Cash on delivery':payment==='RAZORPAY'?'Pay online (Razorpay)':payment}</b></div>
    {charges}
    <p className="total"><span>Total</span><b>{formatINR(total)}</b></p>
    <button type="button" className="checkout-action" disabled={loading} onClick={place}>{loading?'Processing…':payment==='RAZORPAY'?`Pay ${formatINR(total)}`:'Place order'}</button>
    {error&&<small className="error">{error}</small>}
   </aside>
  }
 </div>}</div>
}
