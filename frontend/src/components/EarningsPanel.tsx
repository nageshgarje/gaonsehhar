import { useEffect, useState } from 'react'
import { adminEarnings } from '../api'
import type { PlatformEarnings } from '../types'
import { formatINR } from '../lib/packs'

const PERIODS=[7,30,90] as const

export default function EarningsPanel(){
 const [days,setDays]=useState<number>(30)
 const [data,setData]=useState<PlatformEarnings|null>(null)
 const [error,setError]=useState('')
 useEffect(()=>{setError('');adminEarnings(days).then(setData).catch(e=>setError((e as Error).message))},[days])
 return <section className="earnings">
  <div className="earnings-head">
   <div><span className="eyebrow">Your income</span><h2>Marketplace earnings</h2><small>Commission ({data?.commissionPercent??'…'}% of each sale) + delivery fees. Cancelled orders are excluded.</small></div>
   <div className="period" role="group" aria-label="Period">{PERIODS.map(d=><button key={d} className={d===days?'active':''} aria-pressed={d===days} onClick={()=>setDays(d)}>{d} days</button>)}</div>
  </div>
  {error&&<p className="notice">{error}</p>}
  <div className="stats earnings-stats">
   <article className="hero-stat"><small>Your revenue</small><strong>{data?formatINR(data.platformRevenue):'…'}</strong><span>{data?`${formatINR(data.commission)} commission + ${formatINR(data.deliveryFees)} delivery`:''}</span></article>
   <article><small>Gross sales (GMV)</small><strong>{data?formatINR(data.grossSales):'…'}</strong><span>{data?`${data.orders} order${data.orders===1?'':'s'}`:''}</span></article>
   <article><small>Avg. order value</small><strong>{data?formatINR(data.averageOrderValue):'…'}</strong><span>incl. delivery</span></article>
   <article><small>Owed to sellers</small><strong>{data?formatINR(data.sellerPayouts):'…'}</strong><span>{data?`${data.featuredProducts} featured listing${data.featuredProducts===1?'':'s'}`:''}</span></article>
  </div>
  {data&&(data.topSellers.length?<div className="seller-table">
   <table><thead><tr><th>Seller</th><th>Orders</th><th>Sales</th><th>Your commission</th><th>Seller payout</th></tr></thead>
   <tbody>{data.topSellers.map(s=><tr key={s.sellerId}><td>{s.sellerName}</td><td>{s.orders}</td><td>{formatINR(s.sales)}</td><td className="gain">{formatINR(s.commission)}</td><td>{formatINR(s.payout)}</td></tr>)}</tbody></table>
  </div>:<p className="muted">No sales in the last {data.days} days yet.</p>)}
 </section>
}
