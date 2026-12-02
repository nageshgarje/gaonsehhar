import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { products } from '../api'
import type { Product } from '../types'
import type { AddToCart } from '../App'
import PackPicker from '../components/PackPicker'
import { defaultPack, formatINR, isWeighed, packPrice } from '../lib/packs'

const CATEGORIES:[string,string,string][]=[
 ['All','All products','🧺'],['Grains','Grains','🌾'],['Pulses','Pulses','🫘'],['Vegetables','Vegetables','🥕'],['Fruits','Fruits','🥭'],
 ['Spices','Spices','🌶️'],['Oilseeds','Oilseeds','🥜'],['Natural Products','Natural','🍯'],['Farm Inputs','Farm inputs','🌱'],
]

function ProductCard({p,addToCart}:{p:Product,addToCart:AddToCart}){
 const [pack,setPack]=useState<number|undefined>(defaultPack(p))
 const weighed=isWeighed(p)
 const outOfStock=!p.stock||(weighed&&!pack)
 return <article className={p.featured?'card is-featured':'card'}>
  <Link to={`/products/${p.id}`} className="visual">
   {p.imageUrl?<img loading="lazy" src={p.imageUrl} alt={p.name}/>:<span>🌾</span>}
   <b className="tag">{p.category}</b>
   {p.stock>0&&p.stock<20&&<b className="tag low">Only {p.stock} left</b>}
   {p.featured&&<b className="tag featured">★ Featured</b>}
  </Link>
  <div className="card-body">
   <small className="origin">📍 {p.village} · {p.sellerName}</small>
   <h3><Link to={`/products/${p.id}`}>{p.name}</Link></h3>
   <p>{p.description}</p>
   {weighed&&<PackPicker product={p} value={pack} onChange={setPack}/>}
   <div className="card-foot">
    <div className="price-row">
     <strong>{formatINR(packPrice(p.price,weighed?pack:undefined))}</strong>
     <span>{weighed&&pack?`${pack} kg · ${formatINR(p.price)}/kg`:`per ${p.unit}`}</span>
    </div>
    <button className="add" onClick={()=>addToCart(p,weighed?pack:undefined)} disabled={outOfStock} aria-label={`Add ${p.name} to basket`}>{outOfStock?'Sold out':'Add'}</button>
   </div>
  </div>
 </article>
}

export default function Home({addToCart}:{addToCart:AddToCart}){
 const [items,setItems]=useState<Product[]>([]); const [loading,setLoading]=useState(true)
 const [query,setQuery]=useState(''); const [category,setCategory]=useState('All'); const [error,setError]=useState('')
 useEffect(()=>{products().then(setItems).catch(e=>setError(e.message)).finally(()=>setLoading(false))},[])
 const visible=useMemo(()=>items.filter(p=>(category==='All'||p.category===category)&&`${p.name} ${p.description} ${p.sellerName} ${p.village??''}`.toLowerCase().includes(query.toLowerCase())),[items,category,query])
 const pick=(c:string)=>{setCategory(c);document.getElementById('shop')?.scrollIntoView({behavior:'smooth'})}
 return <>
  <section className="hero">
   <div className="hero-copy">
    <span className="eyebrow">Freshly gathered from local farms</span>
    <h1>Goodness from <i>our gaon</i>, to your ghar.</h1>
    <p>Buy honest grains, pulses, spices and essentials directly from village farmers — now in value bulk packs of <b>5, 10, 20 & 50 kg</b>.</p>
    <div className="hero-actions"><a className="primary" href="#shop">Shop village produce →</a><a className="ghost" href="#bulk">Why bulk packs?</a></div>
    <div className="hero-proof"><span><strong>40+</strong>village makers</span><span><strong>8</strong>categories</span><span><strong>100%</strong>traceable</span></div>
   </div>
   <div className="hero-art" aria-hidden>
    <div className="farm-sun"/><div className="hill back"/><div className="hill front"/>
    <div className="sack s1"><b>50</b>kg</div><div className="sack s2"><b>20</b>kg</div><div className="sack s3"><b>5</b>kg</div>
    <div className="hero-badge">FROM<strong>GAON</strong>WITH LOVE</div>
   </div>
  </section>

  <section className="trust"><span>✓ Verified village makers</span><span>✓ Producer-direct prices</span><span>✓ Fresh & traceable</span><span>✓ Local delivery</span></section>

  <section id="shop" className="market">
   <div className="section-head">
    <div><span className="eyebrow">Village marketplace</span><h2>Fresh from nearby farms</h2></div>
    <label className="search"><span aria-hidden>🔍</span><input value={query} onChange={e=>setQuery(e.target.value)} placeholder="Search products, farmers or villages"/></label>
   </div>
   <div className="category-strip">{CATEGORIES.map(([value,label,icon])=><button key={value} className={category===value?'active':''} onClick={()=>pick(value)}><span>{icon}</span><b>{label}</b></button>)}</div>
   {error&&<p className="error">{error}</p>}
   <p className="result-count">{loading?'Loading village produce…':`${visible.length} product${visible.length===1?'':'s'}${category!=='All'?` in ${category}`:''}`}</p>
   <div className="grid">
    {loading?Array.from({length:8},(_,i)=><div className="card skeleton" key={i}/>):visible.map(p=><ProductCard key={p.id} p={p} addToCart={addToCart}/>)}
   </div>
   {!loading&&!visible.length&&<div className="empty"><span>🌾</span><p>No village products match your search.</p><button className="ghost" onClick={()=>{setQuery('');setCategory('All')}}>Clear filters</button></div>}
  </section>

  <section id="bulk" className="bulk">
   <div><span className="eyebrow">Bulk packs</span><h2>Stock up the way your village does.</h2><p>Grains, pulses, vegetables and spices sold by the kilo now come in 5, 10, 20 and 50 kg packs — packed fresh at the farm and delivered to your door.</p></div>
   <ul>{[['5 kg','Small family, monthly'],['10 kg','Family of four'],['20 kg','Joint family / hostel'],['50 kg','Kirana & restaurants']].map(([w,d])=><li key={w}><b>{w}</b><span>{d}</span></li>)}</ul>
  </section>
 </>
}
