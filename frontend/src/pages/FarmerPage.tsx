import { useEffect, useState } from 'react'
import { sellerEarnings } from '../api'
import type { SellerEarnings } from '../types'
import { formatINR } from '../lib/packs'

const PERIODS=[7,30,90] as const
const when=(iso:string)=>new Date(iso).toLocaleDateString('en-IN',{day:'numeric',month:'short'})

export default function FarmerPage(){
 const [days,setDays]=useState<number>(30)
 const [data,setData]=useState<SellerEarnings|null>(null)
 const [error,setError]=useState('')
 useEffect(()=>{setError('');sellerEarnings(days).then(setData).catch(e=>setError((e as Error).message))},[days])
 return <div className="dashboard">
  <div className="welcome"><div><span className="eyebrow">Seller workspace</span><h1>Namaste, Producer!</h1><p>Your sales and what you take home after the marketplace fee.</p></div>
   <div className="period" role="group" aria-label="Period">{PERIODS.map(d=><button key={d} className={d===days?'active':''} aria-pressed={d===days} onClick={()=>setDays(d)}>{d} days</button>)}</div></div>
  {error&&<p className="notice">{error}</p>}
  <div className="stats">
   <article><small>Sales</small><strong>{data?formatINR(data.sales):'…'}</strong></article>
   <article><small>Orders</small><strong>{data?.orders??'…'}</strong></article>
   <article><small>Marketplace fee ({data?.commissionPercent??'…'}%)</small><strong className="fee">{data?`−${formatINR(data.commission)}`:'…'}</strong></article>
   <article className="hero-stat"><small>Your payout</small><strong>{data?formatINR(data.payout):'…'}</strong></article>
  </div>
  <h2>Recent sales</h2>
  {data&&(data.recentSales.length?<div className="seller-table"><table>
   <thead><tr><th>Order</th><th>Date</th><th>Item</th><th>Status</th><th>Sale</th><th>Fee</th><th>You get</th></tr></thead>
   <tbody>{data.recentSales.map((s,i)=><tr key={i}><td>#{s.orderId}</td><td>{when(s.orderedAt)}</td><td>{s.productName} · {s.quantity}</td><td>{s.status}</td><td>{formatINR(s.amount)}</td><td>−{formatINR(s.commission)}</td><td className="gain">{formatINR(s.payout)}</td></tr>)}</tbody>
  </table></div>:<p className="muted">No sales in the last {data.days} days yet.</p>)}
 </div>
}
