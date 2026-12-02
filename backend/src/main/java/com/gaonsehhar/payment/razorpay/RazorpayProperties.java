package com.gaonsehhar.payment.razorpay;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Razorpay API keys (Dashboard → Account & Settings → API Keys). Online payments are switched on when both keys are set. */
@Component
public class RazorpayProperties {
  private final String keyId, keySecret, webhookSecret;
  private final int unpaidExpiryMinutes;

  public RazorpayProperties(@Value("${app.payments.razorpay.key-id:}") String keyId,
                            @Value("${app.payments.razorpay.key-secret:}") String keySecret,
                            @Value("${app.payments.razorpay.webhook-secret:}") String webhookSecret,
                            @Value("${app.payments.razorpay.unpaid-expiry-minutes:30}") int unpaidExpiryMinutes) {
    this.keyId=keyId.trim(); this.keySecret=keySecret.trim(); this.webhookSecret=webhookSecret.trim();
    this.unpaidExpiryMinutes=Math.max(5,unpaidExpiryMinutes);
  }

  public boolean enabled(){return !keyId.isEmpty() && !keySecret.isEmpty();}
  public boolean testMode(){return keyId.startsWith("rzp_test_");}
  public String keyId(){return keyId;}
  String keySecret(){return keySecret;}
  String webhookSecret(){return webhookSecret;}
  public int unpaidExpiryMinutes(){return unpaidExpiryMinutes;}
}
