package com.gaonsehhar.payment.razorpay;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** HMAC-SHA256 signature checks, as documented by Razorpay for checkout responses and webhooks. */
public final class RazorpaySignatures {
  private RazorpaySignatures(){}

  public static String hmacSha256Hex(String payload, String secret) {
    try {
      Mac mac=Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
      return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    } catch(Exception e) { throw new IllegalStateException("HMAC-SHA256 unavailable",e); }
  }

  /** Checkout success: signature = HMAC(razorpay_order_id + "|" + razorpay_payment_id, key_secret). */
  public static boolean validPayment(String razorpayOrderId, String paymentId, String signature, String keySecret) {
    return matches(hmacSha256Hex(razorpayOrderId+"|"+paymentId,keySecret),signature);
  }

  /** Webhook: X-Razorpay-Signature = HMAC(raw request body, webhook_secret). */
  public static boolean validWebhook(String rawBody, String signature, String webhookSecret) {
    return matches(hmacSha256Hex(rawBody,webhookSecret),signature);
  }

  private static boolean matches(String expected, String actual) {
    return actual!=null && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),actual.trim().getBytes(StandardCharsets.UTF_8));
  }
}
