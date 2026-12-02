package com.gaonsehhar.order;

public enum PaymentMethod {
  UPI,
  CARD,
  COD,
  /** Paid online through Razorpay Checkout (UPI, cards, netbanking, wallets). */
  RAZORPAY
}
