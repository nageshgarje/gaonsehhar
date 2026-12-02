package com.gaonsehhar.order;

import com.gaonsehhar.user.User;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity @Table(name="orders")
public class Order {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="buyer_id") private User buyer;
 @Enumerated(EnumType.STRING) @Column(nullable=false) private OrderStatus status=OrderStatus.PLACED;
 @Column(name="delivery_name",nullable=false) private String deliveryName;
 @Column(name="delivery_phone",nullable=false) private String deliveryPhone;
 @Column(name="delivery_address",nullable=false) private String deliveryAddress;
 @Enumerated(EnumType.STRING) @Column(name="payment_method",nullable=false) private PaymentMethod paymentMethod=PaymentMethod.COD;
 @Enumerated(EnumType.STRING) @Column(name="payment_status",nullable=false) private PaymentStatus paymentStatus=PaymentStatus.PENDING;
 @Column(nullable=false) private BigDecimal subtotal=BigDecimal.ZERO;
 @Column(name="delivery_fee",nullable=false) private BigDecimal deliveryFee=BigDecimal.ZERO;
 @Column(nullable=false) private BigDecimal total;
 @Column(name="commission_rate",nullable=false) private BigDecimal commissionRate=BigDecimal.ZERO;
 @Column(name="platform_commission",nullable=false) private BigDecimal platformCommission=BigDecimal.ZERO;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt=Instant.now();
 @Version @Column(nullable=false) private long version;
 @Column(name="razorpay_order_id",length=40,unique=true) private String razorpayOrderId;
 @Column(name="razorpay_payment_id",length=40) private String razorpayPaymentId;
 @Column(name="paid_at") private Instant paidAt;
 @Column(name="idempotency_key", length=100, unique=true) private String idempotencyKey;
 @OneToMany(mappedBy="order",cascade=CascadeType.ALL,orphanRemoval=true) private List<OrderItem> items=new ArrayList<>();
 protected Order(){}
 public Order(User buyer,String deliveryName,String deliveryPhone,String deliveryAddress,PaymentMethod paymentMethod){this.buyer=buyer;this.deliveryName=deliveryName;this.deliveryPhone=deliveryPhone;this.deliveryAddress=deliveryAddress;this.paymentMethod=paymentMethod;this.total=BigDecimal.ZERO;}
 public void addItem(OrderItem item){items.add(item);item.setOrder(this);}
 public void setTotal(BigDecimal total){this.total=total;} public void setPaymentStatus(PaymentStatus paymentStatus){this.paymentStatus=paymentStatus;} public Long getId(){return id;} public User getBuyer(){return buyer;} public OrderStatus getStatus(){return status;} public PaymentMethod getPaymentMethod(){return paymentMethod;} public PaymentStatus getPaymentStatus(){return paymentStatus;} public BigDecimal getTotal(){return total;} public Instant getCreatedAt(){return createdAt;} public List<OrderItem> getItems(){return items;} public String getDeliveryName(){return deliveryName;} public String getDeliveryPhone(){return deliveryPhone;} public String getDeliveryAddress(){return deliveryAddress;}
 /** Records what the buyer pays (subtotal + delivery) and what the platform keeps from the sellers (commission). */
 public void applyCharges(BigDecimal subtotal,BigDecimal deliveryFee,BigDecimal commissionRate,BigDecimal platformCommission){
   this.subtotal=subtotal; this.deliveryFee=deliveryFee; this.total=subtotal.add(deliveryFee); this.commissionRate=commissionRate; this.platformCommission=platformCommission;
 }
 public BigDecimal getSubtotal(){return subtotal;} public BigDecimal getDeliveryFee(){return deliveryFee;} public BigDecimal getCommissionRate(){return commissionRate;} public BigDecimal getPlatformCommission(){return platformCommission;}
 public String getRazorpayOrderId(){return razorpayOrderId;} public String getRazorpayPaymentId(){return razorpayPaymentId;} public Instant getPaidAt(){return paidAt;}
 public void attachRazorpayOrder(String razorpayOrderId){this.razorpayOrderId=razorpayOrderId;}
 /** Idempotent: returns false when the order was already marked paid. */
 public boolean markPaidOnline(String paymentId){
   if(paymentStatus==PaymentStatus.PAID) return false;
   this.paymentStatus=PaymentStatus.PAID; this.razorpayPaymentId=paymentId; this.paidAt=Instant.now(); return true;
 }
 /** Cancels an order that was never paid for and puts its stock back. */
 public void expireUnpaid(){
   for(OrderItem item:items) item.getProduct().restoreStock(item.getQuantity());
   this.status=OrderStatus.CANCELLED; this.paymentStatus=PaymentStatus.FAILED;
 }
 public String getIdempotencyKey(){return idempotencyKey;}
 public void setIdempotencyKey(String idempotencyKey){this.idempotencyKey=idempotencyKey;}
 public void updateStatus(OrderStatus status){this.status=status;}
 public void updateDelivery(String deliveryName,String deliveryPhone,String deliveryAddress){
   this.deliveryName=deliveryName; this.deliveryPhone=deliveryPhone; this.deliveryAddress=deliveryAddress;
 }
}
