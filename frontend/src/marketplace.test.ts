import { describe, expect, it } from 'vitest'
import { availablePacks, defaultPack, lineTotal, toOrderLines, isWeighed } from './lib/packs'
import type { Product } from './types'
export const formatPrice=(price:number)=>`₹${price.toFixed(2)}`
const wheat:Product={id:1,sellerId:1,sellerName:'A',name:'Wheat',description:'',category:'Grains',price:48,stock:30,unit:'kg'}
const honey:Product={...wheat,id:2,unit:'jar',stock:10,price:280}
describe('marketplace formatting',()=>{it('formats village product prices',()=>{expect(formatPrice(350)).toBe('₹350.00')})})
describe('weight packs',()=>{
 it('offers 5/10/20/50 kg packs only for kg products, limited by stock',()=>{
  expect(isWeighed(wheat)).toBe(true)
  expect(availablePacks(wheat)).toEqual([5,10,20])
  expect(availablePacks({...wheat,stock:200})).toEqual([5,10,20,50])
  expect(availablePacks(honey)).toEqual([])
  expect(defaultPack(wheat)).toBe(5)
 })
 it('prices a line as unit price × pack weight × packs',()=>{
  expect(lineTotal({product:wheat,packKg:10,quantity:2})).toBe(960)
  expect(lineTotal({product:honey,quantity:3})).toBe(840)
 })
 it('sends kilograms to the API and merges packs of the same product',()=>{
  expect(toOrderLines([{product:wheat,packKg:5,quantity:2},{product:wheat,packKg:20,quantity:1},{product:honey,quantity:3}]))
   .toEqual([{productId:1,quantity:30},{productId:2,quantity:3}])
 })
})
