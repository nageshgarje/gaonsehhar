package com.gaonsehhar.billing;

import static org.junit.jupiter.api.Assertions.*;

import com.gaonsehhar.billing.BillDtos.BillLine;
import com.gaonsehhar.inventory.LowStockAlertService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class BillingUnitTest {
  @Test void normalizesIndianMobileNumbers() {
    assertEquals("9123456780", PhoneNumbers.normalize("9123456780"));
    assertEquals("9123456780", PhoneNumbers.normalize("+91 91234 56780"));
    assertEquals("9123456780", PhoneNumbers.normalize("09123456780"));
    assertEquals("+919123456780", PhoneNumbers.e164("9123456780"));
    assertNull(PhoneNumbers.normalize("12345"));
    assertNull(PhoneNumbers.normalize("1234567890"));
    assertEquals("******6780", PhoneNumbers.mask("9123456780"));
  }

  @Test void redirectsToTestPhoneWhenConfigured() {
    assertEquals("9123456780", new RecipientResolver("9123456780").resolve("9876543210"));
    assertEquals("9876543210", new RecipientResolver("").resolve("9876543210"));
    assertNull(new RecipientResolver("").resolve("not a phone"));
  }

  @Test void formatsItemisedSmsBill() {
    String text=BillFormatter.sms("GSG-20261201-000042", 42L, Instant.parse("2026-12-01T06:30:00Z"), "Asha",
      List.of(new BillLine("Sona Wheat", 30, "kg", new BigDecimal("48.00"), new BigDecimal("1440.00")),
              new BillLine("Forest Wild Honey", 1, "jar", new BigDecimal("280.00"), new BigDecimal("280.00"))),
      new BigDecimal("40.00"), new BigDecimal("1760.00"), "COD", "PENDING");
    assertTrue(text.startsWith("GaonSeGhar Bill GSG-20261201-000042\nOrder #42 | 01 Dec 2026, 12:00 PM"), text);
    assertTrue(text.contains("- Sona Wheat 30 kg x Rs.48 = Rs.1,440\n"), text);
    assertTrue(text.contains("Delivery: Rs.40\nTOTAL: Rs.1,760 (Cash on delivery, PENDING)"), text);
    assertFalse(text.contains("₹"));
  }

  @Test void lowStockAlertOnlyWhenCrossingThreshold() {
    assertTrue(LowStockAlertService.crossedBelow(20, 18, 20));
    assertTrue(LowStockAlertService.crossedBelow(25, 19, 20));
    assertFalse(LowStockAlertService.crossedBelow(19, 15, 20));
    assertFalse(LowStockAlertService.crossedBelow(30, 20, 20));
  }

  @Test void razorpaySignatureMatchesDocumentedHmac() {
    // HMAC-SHA256("order_X|pay_Y", "secret") — independently computed with openssl.
    String sig=com.gaonsehhar.payment.razorpay.RazorpaySignatures.hmacSha256Hex("order_X|pay_Y","secret");
    assertEquals("bff0253d929e5412fff37172ea2b01ce8c27545979cf78d688763d7eb9307cef", sig);
    assertTrue(com.gaonsehhar.payment.razorpay.RazorpaySignatures.validPayment("order_X","pay_Y",sig,"secret"));
    assertFalse(com.gaonsehhar.payment.razorpay.RazorpaySignatures.validPayment("order_X","pay_Z",sig,"secret"));
    assertFalse(com.gaonsehhar.payment.razorpay.RazorpaySignatures.validPayment("order_X","pay_Y",null,"secret"));
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.CsvSource({"12345", "5123456789", "98765432101", "abc", "''"})
  void rejectsInvalidMobileNumbers(String raw) {
    assertNull(PhoneNumbers.normalize(raw));
    assertEquals(raw, PhoneNumbers.e164(raw), "non-Indian numbers are passed through unchanged");
  }

  @Test void handlesMissingNumbers() {
    assertNull(PhoneNumbers.normalize(null));
    assertNull(new RecipientResolver("").resolve(null));
  }

  @Test void smsBillShowsFreeDeliveryAndTruncatesLongOrders() {
    List<BillLine> lines=java.util.stream.IntStream.rangeClosed(1,8)
      .mapToObj(n -> new BillLine("Item "+n,1,"kg",new BigDecimal("150"),new BigDecimal("150"))).toList();
    String text=BillFormatter.sms("GSG-1",1L,Instant.parse("2026-12-01T06:30:00Z"),"Asha",lines,BigDecimal.ZERO,new BigDecimal("1200"),"RAZORPAY","PAID");
    assertTrue(text.contains("Delivery: FREE\n"), text);
    assertTrue(text.contains("- Item 6 "), text);
    assertFalse(text.contains("- Item 7 "), text);
    assertTrue(text.contains("+ 2 more item(s)"), text);
    assertTrue(text.contains("TOTAL: Rs.1,200 (Paid online, PAID)"), text);
  }

  @Test void moneyUsesIndianGroupingAndKeepsPaise() {
    assertEquals("Rs.1,23,456", BillFormatter.money(new BigDecimal("123456")));
    assertEquals("Rs.96.50", BillFormatter.money(new BigDecimal("96.5")));
    assertEquals("Rs.40", BillFormatter.money(new BigDecimal("40.00")));
    assertEquals("Rs.999", BillFormatter.money(new BigDecimal("999")));
    assertEquals("Rs.1,00,00,000.25", BillFormatter.money(new BigDecimal("10000000.25")));
    assertEquals("Rs.0", BillFormatter.money(BigDecimal.ZERO));
  }
}
