package com.gaonsehhar.billing;

import com.gaonsehhar.order.Order;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Entity @Table(name="bills")
public class Bill {
  private static final DateTimeFormatter NUMBER_DATE=DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneId.of("Asia/Kolkata"));

  @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
  @OneToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="order_id",unique=true) private Order order;
  @Column(name="bill_number",nullable=false,unique=true,length=40) private String billNumber;
  @Column(name="issued_at",nullable=false,updatable=false) private Instant issuedAt=Instant.now();
  @Column(nullable=false) private BigDecimal total;
  @Column(name="recipient_phone",length=20) private String recipientPhone;
  @Enumerated(EnumType.STRING) @Column(name="sms_status",nullable=false,length=20) private DeliveryStatus smsStatus=DeliveryStatus.PENDING;
  @Column(name="sms_reference",length=120) private String smsReference;
  @Column(name="sms_error",length=500) private String smsError;
  @Column(name="sms_sent_at") private Instant smsSentAt;
  @Version @Column(nullable=false) private long version;

  protected Bill(){}
  public Bill(Order order) {
    this.order=order;
    this.total=order.getTotal();
    this.billNumber="GSG-"+NUMBER_DATE.format(order.getCreatedAt())+"-"+String.format("%06d",order.getId());
  }

  public void recordDelivery(String recipient, DeliveryStatus status, String reference, String error) {
    this.recipientPhone=recipient; this.smsStatus=status; this.smsReference=reference;
    this.smsError=error==null ? null : error.substring(0,Math.min(error.length(),500));
    this.smsSentAt=Instant.now();
  }

  public Long getId(){return id;} public Order getOrder(){return order;} public String getBillNumber(){return billNumber;}
  public Instant getIssuedAt(){return issuedAt;} public BigDecimal getTotal(){return total;} public String getRecipientPhone(){return recipientPhone;}
  public DeliveryStatus getSmsStatus(){return smsStatus;} public String getSmsReference(){return smsReference;} public String getSmsError(){return smsError;}
  public Instant getSmsSentAt(){return smsSentAt;}
}
