package com.gaonsehhar.billing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class BillDtos {
  public record BillLine(String productName, Integer quantity, String unit, BigDecimal unitPrice, BigDecimal amount) {}
  public record SmsDelivery(DeliveryStatus status, String sentTo, Instant sentAt, String error) {}
  public record BillResponse(String billNumber, Long orderId, Instant issuedAt, String customerName, String customerPhone,
      String deliveryAddress, String paymentMethod, String paymentStatus, List<BillLine> items, BigDecimal subtotal, BigDecimal deliveryFee, BigDecimal total, SmsDelivery sms) {}
}
