package com.gaonsehhar.events;

/** Published when an online payment for an order is confirmed; the bill SMS (now showing PAID) is sent after commit. */
public record PaymentReceivedEvent(Long orderId) {}
