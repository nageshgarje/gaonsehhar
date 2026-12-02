export type Role = 'CUSTOMER' | 'SELLER' | 'ADMIN'
export interface User { id:number; name:string; email:string; role:Role; village?:string }
export interface Product { id:number; sellerId:number; sellerName:string; name:string; description:string; category:string; price:number; stock:number; unit:string; imageUrl?:string; village?:string; featured?:boolean }
export interface AuthResponse { token:string; user:User }
/** quantity = number of packs; packKg is set for products sold by weight (5/10/20/50 kg). */
export interface CartItem { product:Product; quantity:number; packKg?:number }
export type PaymentMethod = 'UPI'|'CARD'|'COD'|'RAZORPAY'
export interface Order { id:number; status:string; paymentMethod:PaymentMethod; paymentStatus:'PENDING'|'PAID'|'FAILED'; subtotal?:number; deliveryFee?:number; total:number; createdAt:string; deliveryName:string; deliveryPhone:string; deliveryAddress:string; items:{productName:string; quantity:number; unitPrice:number}[] }
export type SmsStatus = 'PENDING'|'SENT'|'LOGGED'|'FAILED'|'SKIPPED'
export interface BillLine { productName:string; quantity:number; unit:string; unitPrice:number; amount:number }
export interface Bill { billNumber:string; orderId:number; issuedAt:string; customerName:string; customerPhone:string; deliveryAddress:string; paymentMethod:PaymentMethod; paymentStatus:string; items:BillLine[]; subtotal:number; deliveryFee:number; total:number; sms:{status:SmsStatus; sentTo?:string; sentAt?:string; error?:string} }
export interface LowStockItem { productId:number; name:string; stock:number; unit:string; sellerName:string; village?:string }
export interface ReminderResult { threshold:number; lowStockProducts:number; messagesSent:number; recipients:string[] }
export interface Pricing { deliveryFee:number; freeDeliveryAbove:number; commissionPercent:number }
export interface SellerEarning { sellerId:number; sellerName:string; orders:number; sales:number; commission:number; payout:number }
export interface PlatformEarnings { days:number; orders:number; grossSales:number; deliveryFees:number; commission:number; platformRevenue:number; sellerPayouts:number; averageOrderValue:number; commissionPercent:number; featuredProducts:number; topSellers:SellerEarning[] }
export interface SellerSale { orderId:number; orderedAt:string; status:string; productName:string; quantity:number; amount:number; commission:number; payout:number }
export interface SellerEarnings { days:number; orders:number; sales:number; commission:number; payout:number; commissionPercent:number; recentSales:SellerSale[] }
export interface PaymentConfig { razorpayEnabled:boolean; keyId?:string; testMode:boolean }
export interface RazorpayCheckout { orderId:number; keyId:string; razorpayOrderId:string; amount:number; currency:string; businessName:string; description:string; customerName:string; customerPhone:string; customerEmail:string; testMode:boolean }
