import { useEffect, useState } from 'react'
import { lowStock, sendLowStockReminder } from '../api'
import type { LowStockItem } from '../types'

export default function LowStockPanel(){
 const [items,setItems]=useState<LowStockItem[]|null>(null)
 const [status,setStatus]=useState('')
 const [sending,setSending]=useState(false)
 const load=()=>lowStock().then(setItems).catch(e=>{setItems([]);setStatus((e as Error).message)})
 useEffect(()=>{load()},[])
 const remind=async()=>{
  setSending(true);setStatus('')
  try{const r=await sendLowStockReminder();setStatus(r.lowStockProducts?`Reminder sent: ${r.messagesSent} SMS to ${r.recipients.join(', ')||'no valid number'}`:'All products are above the threshold — nothing to send.')}
  catch(e){setStatus((e as Error).message)}finally{setSending(false)}
 }
 return <section className="low-stock">
  <div className="low-stock-head">
   <div><h2>⚠️ Low stock <span className="count">{items?.length??'…'}</span></h2><small>Products with fewer than 20 units left. Sellers get an SMS when an order takes stock below 20, plus a daily 9 AM reminder.</small></div>
   <button onClick={remind} disabled={sending||!items?.length}>{sending?'Sending…':'📱 Send reminder now'}</button>
  </div>
  {status&&<p className="notice">{status}</p>}
  {items&&!items.length?<p className="ok">✓ Everything is well stocked.</p>:
   <ul>{items?.map(i=><li key={i.productId}><div><b>{i.name}</b><small>{i.sellerName}{i.village?` · ${i.village}`:''}</small></div><span className={i.stock<10?'level critical':'level'}>{i.stock} {i.unit}</span></li>)}</ul>}
 </section>
}
