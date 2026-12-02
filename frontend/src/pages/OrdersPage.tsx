import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { myOrders } from '../api'
import type { Order } from '../types'
import { formatINR } from '../lib/packs'
import { PaymentCancelled, payWithRazorpay } from '../lib/razorpay'

const METHOD:Record<string,string>={COD:'Cash on delivery',RAZORPAY:'Online',UPI:'UPI',CARD:'Card'}

export default function OrdersPage(){
 const [orders,setOrders]=useState<Order[]>([])
 const [offline,setOffline]=useState(false)
 const [paying,setPaying]=useState<number|null>(null)
 const [message,setMessage]=useState('')
 const load=()=>myOrders().then(setOrders).catch(()=>{setOffline(true);setOrders([])})
 useEffect(()=>{load()},[])
 const pay=async(id:number)=>{
  setPaying(id);setMessage('')
  try{await payWithRazorpay(id);setMessage(`Payment received for order #${id}. Your bill is on its way by SMS.`);await load()}
  catch(e){if(!(e instanceof PaymentCancelled))setMessage((e as Error).message);await load()}
  finally{setPaying(null)}
 }
 const stage=(status:string)=>['PLACED','CONFIRMED','SHIPPED','DELIVERED'].indexOf(status)
 return <div className="dashboard"><h1>Your orders</h1>{offline&&<p className="notice">Unable to load orders. Make sure you are signed in and the API is running.</p>}
 {message&&<p className="notice">{message}</p>}
 {!orders.length&&!offline&&<p className="empty">You have not placed an order yet.</p>}
 <div className="orders">{orders.map(o=>{
  const current=Math.max(stage(o.status),0)
  const awaitingPayment=o.paymentMethod==='RAZORPAY'&&o.paymentStatus==='PENDING'&&o.status!=='CANCELLED'
  return <article className="order-card" key={o.id}>
   <div className="order-summary"><div><small>ORDER #{o.id}</small><strong>{o.status}</strong></div><span>{o.items.map(i=>`${i.quantity} × ${i.productName}`).join(', ')}</span><small className={`pay-state ${o.paymentStatus.toLowerCase()}`}>{METHOD[o.paymentMethod]??o.paymentMethod} · {o.paymentStatus==='PENDING'&&o.paymentMethod==='RAZORPAY'?'NOT PAID':o.paymentStatus}</small><b>{formatINR(o.total)}</b></div>
   {awaitingPayment&&<div className="pay-banner"><span>Payment pending — unpaid online orders are cancelled after 30 minutes.</span><button disabled={paying===o.id} onClick={()=>pay(o.id)}>{paying===o.id?'Opening…':`Pay ${formatINR(o.total)}`}</button></div>}
   <div className="delivery-details"><b>Delivery address</b><span>{o.deliveryName} · {o.deliveryPhone}</span><span>{o.deliveryAddress}</span><Link className="bill-link" to={`/orders/${o.id}/bill`}>🧾 View bill</Link></div>
   {o.status==='CANCELLED'?<p className="cancelled-note">This order was cancelled.</p>:
   <ol className="tracking">{['Placed','Confirmed','Shipped','Delivered'].map((label,index)=><li className={index<=current?'complete':''} key={label}><span>{index<=current?'✓':index+1}</span>{label}</li>)}</ol>}
  </article>
 })}</div></div>
}
