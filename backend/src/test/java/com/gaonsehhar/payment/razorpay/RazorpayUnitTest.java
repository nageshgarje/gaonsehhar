package com.gaonsehhar.payment.razorpay;

import static org.junit.jupiter.api.Assertions.*;

import com.gaonsehhar.common.ApiException;
import com.gaonsehhar.order.PaymentStatus;
import com.gaonsehhar.payment.DigitalPaymentProcessor;
import com.gaonsehhar.payment.RazorpayPaymentProcessor;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class RazorpayUnitTest {
  private static RazorpayProperties props(String keyId, String secret){return new RazorpayProperties(keyId,secret,"wh",30);}

  @Test void convertsRupeesToPaise() {
    assertEquals(28000L, RazorpayService.toPaise(new BigDecimal("280")));
    assertEquals(28050L, RazorpayService.toPaise(new BigDecimal("280.50")));
    assertEquals(1L, RazorpayService.toPaise(new BigDecimal("0.01")));
    assertEquals(120000L, RazorpayService.toPaise(new BigDecimal("1200.00")));
  }

  @Test void enabledOnlyWithBothKeysAndDetectsTestMode() {
    assertFalse(props("","").enabled());
    assertFalse(props("rzp_test_x","").enabled());
    assertFalse(props("","secret").enabled());
    assertTrue(props(" rzp_test_x ","secret").enabled());
    assertTrue(props("rzp_test_x","secret").testMode());
    assertFalse(props("rzp_live_x","secret").testMode());
  }

  @Test void unpaidExpiryHasAFiveMinuteFloor() {
    assertEquals(5, new RazorpayProperties("k","s","",1).unpaidExpiryMinutes());
    assertEquals(45, new RazorpayProperties("k","s","",45).unpaidExpiryMinutes());
  }

  @Test void webhookSignatureCoversTheExactBody() {
    String body="{\"event\":\"payment.captured\"}";
    String sig=RazorpaySignatures.hmacSha256Hex(body,"whsec");
    assertTrue(RazorpaySignatures.validWebhook(body,sig,"whsec"));
    assertFalse(RazorpaySignatures.validWebhook(body+" ",sig,"whsec"), "any change to the body invalidates it");
    assertFalse(RazorpaySignatures.validWebhook(body,sig,"other-secret"));
    assertFalse(RazorpaySignatures.validWebhook(body,"","whsec"));
  }

  @Test void razorpayOrdersStartUnpaidAndNeedKeys() {
    assertEquals(PaymentStatus.PENDING, new RazorpayPaymentProcessor(props("rzp_test_x","s")).process(null));
    ApiException e=assertThrows(ApiException.class, () -> new RazorpayPaymentProcessor(props("","")).process(null));
    assertEquals(503, e.getStatus().value());
  }

  @Test void demoUpiAndCardAreOffOnceRazorpayIsConfigured() {
    assertEquals(PaymentStatus.PAID, new DigitalPaymentProcessor(props("",""),true).process("a@upi"));
    assertThrows(ApiException.class, () -> new DigitalPaymentProcessor(props("rzp_test_x","s"),true).process("a@upi"));
    assertThrows(ApiException.class, () -> new DigitalPaymentProcessor(props("",""),false).process("a@upi"));
  }
}
