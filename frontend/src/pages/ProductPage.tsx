import { useEffect, useState } from 'react'
import { useParams, Link } from 'react-router-dom'
import { product } from '../api'
import type { Product } from '../types'
import type { AddToCart } from '../App'
import PackPicker from '../components/PackPicker'
import { defaultPack, formatINR, isWeighed, packPrice } from '../lib/packs'

export default function ProductPage({addToCart}:{addToCart:AddToCart}){
 const {id}=useParams()
 const [item,setItem]=useState<Product>()
 const [pack,setPack]=useState<number|undefined>()
 const [count,setCount]=useState(1)
 useEffect(()=>{if(id)product(Number(id)).then(p=>{setItem(p);if(p)setPack(defaultPack(p))})},[id])
 if(!item)return <p className="empty">Loading product…</p>
 const weighed=isWeighed(item)
 const perUnit=weighed?pack:1
 const maxCount=perUnit?Math.max(1,Math.floor(item.stock/perUnit)):1
 const unavailable=!item.stock||(weighed&&!pack)
 const total=packPrice(item.price,weighed?pack:undefined)*count
 return <div className="detail">
  <div className="detail-image">{item.imageUrl?<img src={item.imageUrl} alt={item.name}/>:<span>🌾</span>}</div>
  <div className="detail-info">
   <Link to="/" className="back">← Back to marketplace</Link>
   <small className="origin">{item.category} · {item.village}</small>
   <h1>{item.name}</h1>
   <p>{item.description}</p>
   <div className="farmer"><span className="avatar">👩🏽‍🌾</span><span><small>Grown & packed by</small><strong>{item.sellerName}</strong><small>{item.village} village</small></span></div>
   <div className="detail-price">{formatINR(item.price)}<span> / {item.unit}</span></div>
   {weighed&&<div className="field"><span className="label">Choose pack size</span><PackPicker product={item} value={pack} onChange={kg=>{setPack(kg);setCount(1)}} showPrice/></div>}
   <div className="buy-row">
    <div className="qty" aria-label="Number of packs"><button onClick={()=>setCount(c=>Math.max(1,c-1))} disabled={count<=1}>−</button><span>{count}</span><button onClick={()=>setCount(c=>Math.min(maxCount,c+1))} disabled={count>=maxCount}>+</button></div>
    <button className="primary-btn" disabled={unavailable} onClick={()=>addToCart(item,weighed?pack:undefined,count)}>{unavailable?'Out of stock':`Add to basket · ${formatINR(total)}`}</button>
   </div>
   <p className="stock-note">{item.stock>0?`${item.stock} ${item.unit} available${weighed&&pack?` · ${count} × ${pack} kg = ${count*pack} kg`:''}`:'Currently out of stock'}</p>
  </div>
 </div>
}
