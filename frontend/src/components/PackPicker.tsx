import { PACK_SIZES, packPrice, formatINR } from '../lib/packs'
import type { Product } from '../types'

export default function PackPicker({product,value,onChange,showPrice=false}:{product:Product,value?:number,onChange:(kg:number)=>void,showPrice?:boolean}){
 return <div className="packs" role="radiogroup" aria-label={`Pack size for ${product.name}`}>
  {PACK_SIZES.map(kg=>{
   const disabled=kg>product.stock
   return <button key={kg} type="button" role="radio" aria-checked={value===kg} disabled={disabled}
    className={value===kg?'pack active':'pack'} onClick={()=>onChange(kg)} title={disabled?`Only ${product.stock} kg in stock`:undefined}>
    <b>{kg} kg</b>{showPrice&&<small>{formatINR(packPrice(product.price,kg))}</small>}
   </button>
  })}
 </div>
}
