import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { orderBill, resendBill } from '../api'
import type { Bill } from '../types'
import { formatINR } from '../lib/packs'

const SMS_LABEL:Record<Bill['sms']['status'],string>={
 PENDING:'Sending bill by SMS…', SENT:'Bill sent by SMS', LOGGED:'SMS provider not configured — bill logged on the server',
 FAILED:'SMS could not be delivered', SKIPPED:'No valid mobile number for SMS',
}
const PAYMENT:Record<string,string>={UPI:'UPI',CARD:'Card',COD:'Cash on delivery',RAZORPAY:'Paid online (Razorpay)'}
const when=(iso?:string)=>iso?new Date(iso).toLocaleString('en-IN',{dateStyle:'medium',timeStyle:'short'}):''

export default function BillPage(){
 const {id}=useParams()
 const [bill,setBill]=useState<Bill>()
 const [error,setError]=useState('')
 const [sending,setSending]=useState(false)
 useEffect(()=>{
  if(!id)return
  let tries=0, timer:ReturnType<typeof setTimeout>
  const load=()=>orderBill(Number(id)).then(b=>{setBill(b);if(b.sms.status==='PENDING'&&tries++<5)timer=setTimeout(load,1500)}).catch(e=>setError((e as Error).message))
  load(); return()=>clearTimeout(timer)
 },[id])
 const resend=async()=>{setSending(true);setError('');try{setBill(await resendBill(Number(id)))}catch(e){setError((e as Error).message)}finally{setSending(false)}}

 if(error&&!bill)return <div className="dashboard"><p className="notice">{error}</p><Link to="/orders">← Back to orders</Link></div>
 if(!bill)return <p className="empty">Generating your bill…</p>
 const totalKg=bill.items.filter(i=>i.unit.toLowerCase()==='kg').reduce((s,i)=>s+i.quantity,0)
 return <div className="dashboard bill-page">
  <div className="bill-toolbar no-print">
   <Link to="/orders" className="back">← Back to orders</Link>
   <div><button className="ghost" onClick={resend} disabled={sending}>{sending?'Sending…':'📱 Resend SMS'}</button><button onClick={()=>window.print()}>🖨 Print / Save PDF</button></div>
  </div>
  <div className={`sms-status no-print ${bill.sms.status.toLowerCase()}`}>
   <span>{bill.sms.status==='SENT'?'✓':bill.sms.status==='FAILED'?'!':'i'}</span>
   <div><b>{SMS_LABEL[bill.sms.status]}</b>{bill.sms.sentTo&&<small>to {bill.sms.sentTo}{bill.sms.sentAt?` · ${when(bill.sms.sentAt)}`:''}</small>}{bill.sms.status==='FAILED'&&bill.sms.error&&<small>{bill.sms.error}</small>}</div>
  </div>
  {error&&<p className="error no-print">{error}</p>}
  <article className="invoice">
   <header className="invoice-head">
    <div><div className="brand"><span aria-hidden>ग</span>GaonSeGhar</div><small>Village-direct marketplace · Rampur cluster</small></div>
    <div className="invoice-meta"><h1>Bill / Invoice</h1><b>{bill.billNumber}</b><small>Issued {when(bill.issuedAt)}</small><small>Order #{bill.orderId}</small></div>
   </header>
   <section className="invoice-parties">
    <div><small>Billed to</small><b>{bill.customerName}</b><span>{bill.customerPhone}</span><span>{bill.deliveryAddress}</span></div>
    <div><small>Payment</small><b>{PAYMENT[bill.paymentMethod]??bill.paymentMethod}</b><span className={`pay-badge ${bill.paymentStatus.toLowerCase()}`}>{bill.paymentStatus}</span></div>
   </section>
   <table className="invoice-table">
    <thead><tr><th>#</th><th>Item</th><th>Qty</th><th>Rate</th><th>Amount</th></tr></thead>
    <tbody>{bill.items.map((i,n)=><tr key={n}><td>{n+1}</td><td>{i.productName}</td><td>{i.quantity} {i.unit}</td><td>{formatINR(i.unitPrice)} / {i.unit}</td><td>{formatINR(i.amount)}</td></tr>)}</tbody>
   </table>
   <div className="invoice-totals">
    {totalKg>0&&<p><span>Total weight</span><b>{totalKg} kg</b></p>}
    <p><span>Subtotal</span><b>{formatINR(bill.subtotal)}</b></p>
    <p><span>Delivery</span><b>{bill.deliveryFee?formatINR(bill.deliveryFee):'Free'}</b></p>
    <p className="grand"><span>Total payable</span><b>{formatINR(bill.total)}</b></p>
   </div>
   <footer className="invoice-foot">Fresh produce sold directly by village farmers. Thank you for buying village-direct!</footer>
  </article>
 </div>
}
