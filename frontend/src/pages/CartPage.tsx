import { useState } from 'react'
import { placeOrder } from '../api'
import type { CartItem } from '../types'
import { formatINR, itemKey, lineTotal, packPrice, toOrderLines } from '../lib/packs'

type PaymentMethod = 'UPI' | 'CARD' | 'COD'

export default function CartPage({cart,changeQty,clear}:{cart:CartItem[],changeQty:(key:string,n:number)=>void,clear:()=>void}){
 const [done,setDone]=useState(false)
 const [loading,setLoading]=useState(false)
 const [error,setError]=useState('')
 const [payment,setPayment]=useState<PaymentMethod|null>(null)
 const [checkout,setCheckout]=useState(false)
 const [deliveryName,setDeliveryName]=useState('Village Customer')
 const [deliveryPhone,setDeliveryPhone]=useState('9999999999')
 const [deliveryAddress,setDeliveryAddress]=useState('Rampur cluster, delivery point')
 const [paymentReference,setPaymentReference]=useState('')
 const total=cart.reduce((s,i)=>s+lineTotal(i),0)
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
  if(payment==='UPI' && !paymentReference.trim()){setError('Enter your UPI ID');return}
  if(payment==='CARD' && !paymentReference.trim()){setError('Enter the card reference');return}
  setLoading(true);setError('')
  try{
   await placeOrder({items:toOrderLines(cart),deliveryName,deliveryPhone,deliveryAddress,paymentMethod:payment,paymentReference:paymentReference||undefined})
   clear();setDone(true)
  }catch(e){setError((e as Error).message)}finally{setLoading(false)}
 }

 if(done)return <div className="dashboard success"><span>✓</span><h1>Order placed</h1><p>Your producer-direct order has been received.</p><button onClick={()=>setDone(false)}>Continue shopping</button></div>
 return <div className="dashboard"><span className="eyebrow">Checkout</span><h1>Your basket</h1>{!cart.length?<div className="empty"><span>🧺</span><p>Your basket is empty.</p><a className="primary" href="/">Browse village produce</a></div>:<div className="cart-layout">
  <div className="cart-list">{cart.map(i=>{const key=itemKey(i);return <article key={key}><div className="cart-thumb">{i.product.imageUrl?<img src={i.product.imageUrl} alt={i.product.name}/>: '🌾'}</div><div className="cart-info"><strong>{i.product.name}</strong><small>{i.product.sellerName} · {i.product.village}</small><span className="pack-chip">{i.packKg?`${i.packKg} kg pack · ${formatINR(packPrice(i.product.price,i.packKg))}`:`${formatINR(i.product.price)} / ${i.product.unit}`}</span></div><div className="qty"><button aria-label="Decrease" onClick={()=>changeQty(key,i.quantity-1)}>−</button><span>{i.quantity}</span><button aria-label="Increase" disabled={(i.packKg??1)*(i.quantity+1)>i.product.stock} onClick={()=>changeQty(key,i.quantity+1)}>+</button></div><b>{formatINR(lineTotal(i))}</b><button className="remove-line" aria-label={`Remove ${i.product.name}`} onClick={()=>changeQty(key,0)}>✕</button></article>})}{totalKg>0&&<p className="cart-weight">Total weight of bulk packs: <b>{totalKg} kg</b></p>}</div>
  {!checkout?
   <aside className="summary checkout-payment">
    <h3>Select payment method</h3>
    <div className="payment-methods">
     <button type="button" className={payment==='UPI'?'active':''} onClick={()=>selectPayment('UPI')}><b>UPI</b><span>Pay instantly using UPI ID</span></button>
     <button type="button" className={payment==='CARD'?'active':''} onClick={()=>selectPayment('CARD')}><b>Card</b><span>Credit or debit card</span></button>
     <button type="button" className={payment==='COD'?'active':''} onClick={()=>selectPayment('COD')}><b>Cash on delivery</b><span>Pay when your order arrives</span></button>
    </div>
    <p className="total"><span>Amount payable</span><b>{formatINR(total)}</b></p>
   </aside>:
   <aside className="summary checkout-form">
    <button type="button" className="back-link" onClick={()=>setCheckout(false)}>← Change payment</button>
    <h3>Checkout details</h3>
    <label>Full name<input value={deliveryName} onChange={e=>setDeliveryName(e.target.value)}/></label>
    <label>Phone number<input value={deliveryPhone} onChange={e=>setDeliveryPhone(e.target.value)}/></label>
    <label>Delivery address<textarea value={deliveryAddress} onChange={e=>setDeliveryAddress(e.target.value)}/></label>
    {payment==='UPI'&&<label>UPI ID<input placeholder="name@upi" value={paymentReference} onChange={e=>setPaymentReference(e.target.value)}/></label>}
    {payment==='CARD'&&<label>Card reference (demo)<input placeholder="Last 4 digits" maxLength={4} value={paymentReference} onChange={e=>setPaymentReference(e.target.value.replace(/\D/g,''))}/></label>}
    <div className="checkout-method">Selected payment: <b>{payment==='COD'?'Cash on delivery':payment}</b></div>
    <p className="total"><span>Total</span><b>{formatINR(total)}</b></p>
    <button type="button" className="checkout-action" disabled={loading} onClick={place}>{loading?'Processing…':'Place order'}</button>
    {error&&<small className="error">{error}</small>}
   </aside>
  }
 </div>}</div>
}
