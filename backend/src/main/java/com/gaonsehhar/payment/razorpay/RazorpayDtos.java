package com.gaonsehhar.payment.razorpay;

import jakarta.validation.constraints.NotBlank;

public class RazorpayDtos {
  /** Everything the browser needs to open Razorpay Checkout. Never contains the key secret. */
  public record CheckoutResponse(Long orderId, String keyId, String razorpayOrderId, long amount, String currency,
      String businessName, String description, String customerName, String customerPhone, String customerEmail, boolean testMode) {}
  /** The three values Razorpay Checkout hands to the success handler. */
  public record VerifyRequest(@NotBlank String razorpayOrderId, @NotBlank String razorpayPaymentId, @NotBlank String razorpaySignature) {}
  public record PaymentResult(Long orderId, String paymentStatus, String paymentId) {}
  public record PaymentConfig(boolean razorpayEnabled, String keyId, boolean testMode) {}
}
