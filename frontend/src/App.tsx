import { useEffect, useState } from 'react'
import { Link, NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import type { AuthResponse, CartItem, Product, User } from './types'
import { lineKey, itemKey } from './lib/packs'
import Home from './pages/Home'
import AuthPage from './pages/AuthPage'
import ProductPage from './pages/ProductPage'
import CartPage from './pages/CartPage'
import OrdersPage from './pages/OrdersPage'
import FarmerPage from './pages/FarmerPage'
import AdminPage from './pages/AdminPage'
import BillPage from './pages/BillPage'

export type AddToCart=(product:Product,packKg?:number,count?:number)=>void
const loadCart=():CartItem[]=>{try{return JSON.parse(localStorage.getItem('cart')||'[]')}catch{return []}}

export default function App(){
 const [user,setUser]=useState<User|null>(()=>{try{return JSON.parse(localStorage.getItem('user')||'null')}catch{return null}})
 const [cart,setCart]=useState<CartItem[]>(loadCart)
 const [toast,setToast]=useState('')
 const [menu,setMenu]=useState(false)
 const location=useLocation()
 useEffect(()=>{try{localStorage.setItem('cart',JSON.stringify(cart))}catch{/* storage unavailable */}},[cart])
 useEffect(()=>{setMenu(false);window.scrollTo(0,0)},[location.pathname])
 useEffect(()=>{if(!toast)return;const t=setTimeout(()=>setToast(''),2200);return()=>clearTimeout(t)},[toast])

 const saved=(value:AuthResponse)=>{localStorage.setItem('token',value.token);localStorage.setItem('user',JSON.stringify(value.user));setUser(value.user)}
 const logout=()=>{localStorage.removeItem('token');localStorage.removeItem('user');setUser(null)}
 const addToCart:AddToCart=(product,packKg,count=1)=>{
  const key=lineKey(product.id,packKg)
  setCart(old=>old.some(i=>itemKey(i)===key)?old.map(i=>itemKey(i)===key?{...i,quantity:i.quantity+count}:i):[...old,{product,packKg,quantity:count}])
  setToast(`${packKg?`${count} × ${packKg} kg `:''}${product.name} added to basket`)
 }
 const changeQty=(key:string,quantity:number)=>setCart(old=>quantity<=0?old.filter(i=>itemKey(i)!==key):old.map(i=>itemKey(i)===key?{...i,quantity}:i))
 const count=cart.reduce((sum,i)=>sum+i.quantity,0)

 return <>
  <header className="site-header">
   <div className="header-inner">
    <Link to="/" className="brand"><span aria-hidden>ग</span>GaonSeGhar</Link>
    <button className="menu-toggle" aria-label="Toggle menu" aria-expanded={menu} onClick={()=>setMenu(m=>!m)}>{menu?'✕':'☰'}</button>
    <nav className={menu?'open':''}>
     <NavLink to="/" end>Marketplace</NavLink>
     {user?.role==='SELLER'&&<NavLink to="/farmer">Seller portal</NavLink>}
     {user?.role==='ADMIN'&&<NavLink to="/admin">Admin</NavLink>}
     {user&&<NavLink to="/orders">My orders</NavLink>}
     {user?<><span className="user-name">Hi, {user.name.split(' ')[0]}</span><button className="logout" onClick={logout}>Logout</button></>:<Link className="login" to="/login">Sign in</Link>}
    </nav>
    <Link className="cart-link" to="/cart" aria-label={`Basket, ${count} items`}><span aria-hidden>🧺</span><b>{count}</b></Link>
   </div>
  </header>
  <main><Routes>
   <Route path="/" element={<Home addToCart={addToCart}/>}/>
   <Route path="/products/:id" element={<ProductPage addToCart={addToCart}/>}/>
   <Route path="/cart" element={<CartPage cart={cart} changeQty={changeQty} clear={()=>setCart([])}/>}/>
   <Route path="/orders" element={user?<OrdersPage/>:<Navigate to="/login"/>}/>
   <Route path="/orders/:id/bill" element={user?<BillPage/>:<Navigate to="/login"/>}/>
   <Route path="/farmer" element={user?.role==='SELLER'?<FarmerPage/>:<Navigate to="/"/>}/>
   <Route path="/admin" element={user?.role==='ADMIN'?<AdminPage/>:<Navigate to="/"/>}/>
   <Route path="/login" element={user?<Navigate to="/"/>:<AuthPage onAuth={saved}/>}/>
   <Route path="*" element={<Navigate to="/"/>}/>
  </Routes></main>
  {toast&&<div className="toast" role="status"><span>✓</span>{toast}<Link to="/cart">View basket</Link></div>}
  <footer>
   <div className="footer-inner">
    <div><Link to="/" className="brand light"><span aria-hidden>ग</span>GaonSeGhar</Link><p>Growing livelihoods, nourishing homes. Honest produce straight from village farmers to your kitchen.</p></div>
    <div><b>Shop</b><Link to="/">Grains & pulses</Link><Link to="/">Fresh vegetables</Link><Link to="/">Spices & oils</Link></div>
    <div><b>Bulk packs</b><span>5 kg · 10 kg · 20 kg · 50 kg</span><span>Better value for families & kirana stores</span></div>
    <div><b>Village direct</b><span>One marketplace.</span><span>Many communities.</span></div>
   </div>
   <small className="copyright">© {new Date().getFullYear()} GaonSeGhar · Made with care in rural India</small>
  </footer>
 </>
}
