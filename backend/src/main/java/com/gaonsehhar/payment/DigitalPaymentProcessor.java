package com.gaonsehhar.payment;

import com.gaonsehhar.common.AppConstants;
import com.gaonsehhar.common.ApiException;
import com.gaonsehhar.order.PaymentStatus;
import com.gaonsehhar.payment.razorpay.RazorpayProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Demo UPI/card payments: marks the order PAID without collecting any money.
 * Switched off automatically once Razorpay is configured, so real orders cannot be marked paid for free.
 */
@Component
public class DigitalPaymentProcessor implements PaymentProcessor {
  private final boolean enabled;
  public DigitalPaymentProcessor(){this.enabled=true;}
  @Autowired public DigitalPaymentProcessor(RazorpayProperties razorpay, @Value("${app.payments.demo-methods-enabled:true}") boolean demoEnabled) {
    this.enabled=demoEnabled && !razorpay.enabled();
  }
  public boolean supports(String paymentMethod) {
    return AppConstants.PAYMENT_UPI.equals(paymentMethod) || AppConstants.PAYMENT_CARD.equals(paymentMethod);
  }
  public PaymentStatus process(String paymentReference) {
    if(!enabled) throw new ApiException(HttpStatus.BAD_REQUEST,"Demo UPI/card payments are disabled — pay online with Razorpay or choose cash on delivery");
    return PaymentStatus.PAID;
  }
}
