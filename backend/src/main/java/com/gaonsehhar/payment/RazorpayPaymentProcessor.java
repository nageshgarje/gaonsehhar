package com.gaonsehhar.payment;

import com.gaonsehhar.common.ApiException;
import com.gaonsehhar.order.PaymentStatus;
import com.gaonsehhar.payment.razorpay.RazorpayProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Online orders start unpaid; they become PAID only after Razorpay confirms the payment. */
@Component
public class RazorpayPaymentProcessor implements PaymentProcessor {
  private final RazorpayProperties props;
  public RazorpayPaymentProcessor(RazorpayProperties props){this.props=props;}
  public boolean supports(String paymentMethod){return "RAZORPAY".equals(paymentMethod);}
  public PaymentStatus process(String paymentReference) {
    if(!props.enabled()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Online payments are not set up yet — please choose cash on delivery");
    return PaymentStatus.PENDING;
  }
}
