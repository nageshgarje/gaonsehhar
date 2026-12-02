package com.gaonsehhar.events;

import java.util.Map;

/**
 * Published inside the order transaction; listeners act on it after commit. quantities = productId -> units ordered.
 * sendBill is false for online (Razorpay) orders: their bill SMS goes out once the payment is confirmed.
 */
public record OrderPlacedEvent(Long orderId, Map<Long,Integer> quantities, boolean sendBill) {}
