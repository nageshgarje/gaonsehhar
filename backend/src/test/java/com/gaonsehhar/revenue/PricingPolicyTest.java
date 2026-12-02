package com.gaonsehhar.revenue;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PricingPolicyTest {
  private final PricingPolicy pricing=PricingPolicy.defaults(); // 5% commission, Rs.40 delivery, free from Rs.999

  private static BigDecimal rs(String v){return new BigDecimal(v);}

  @ParameterizedTest(name="subtotal {0} -> delivery {1}")
  @CsvSource({"0,0", "1,40", "240,40", "998.99,40", "999,0", "999.01,0", "5000,0"})
  void deliveryIsFreeFromThreshold(String subtotal, String fee) {
    assertEquals(0, rs(fee).compareTo(pricing.deliveryFeeFor(rs(subtotal))));
  }

  @Test void quoteAddsDeliveryToTotalButCommissionOnlyOnGoods() {
    var q=pricing.quote(rs("240.00"));
    assertEquals(rs("240.00"), q.subtotal());
    assertEquals(0, rs("40").compareTo(q.deliveryFee()));
    assertEquals(0, rs("280").compareTo(q.total()));
    assertEquals(rs("12.00"), q.commission());
    assertEquals(0, rs("5").compareTo(q.commissionRate()));
  }

  @Test void commissionRoundsHalfUpToPaise() {
    assertEquals(rs("0.03"), PricingPolicy.commission(rs("0.50"), rs("5")));   // 0.025 -> 0.03
    assertEquals(rs("96.50"), PricingPolicy.commission(rs("1930"), rs("5")));
    assertEquals(rs("0.00"), PricingPolicy.commission(rs("1000"), rs("0")));
    assertEquals(rs("24.75"), PricingPolicy.commission(rs("990"), rs("2.5")));
  }

  @Test void rejectsCommissionOutsideZeroToHundred() {
    assertThrows(IllegalArgumentException.class, () -> new PricingPolicy(rs("-1"), rs("40"), rs("999")));
    assertThrows(IllegalArgumentException.class, () -> new PricingPolicy(rs("100.01"), rs("40"), rs("999")));
    assertDoesNotThrow(() -> new PricingPolicy(rs("100"), rs("40"), rs("999")));
  }

  @Test void negativeDeliveryFeeIsTreatedAsZero() {
    assertEquals(0, BigDecimal.ZERO.compareTo(new PricingPolicy(rs("5"), rs("-10"), rs("999")).deliveryFeeFor(rs("100"))));
  }

  @Test void publicPricingExposesTheConfiguredValues() {
    var p=new PricingPolicy(rs("7.5"), rs("30"), rs("500")).publicPricing();
    assertEquals(rs("7.5"), p.commissionPercent());
    assertEquals(rs("30"), p.deliveryFee());
    assertEquals(rs("500"), p.freeDeliveryAbove());
  }

  @Test void earningsPeriodIsClampedToOneYear() {
    assertEquals(1, EarningsService.clampDays(0));
    assertEquals(1, EarningsService.clampDays(-5));
    assertEquals(30, EarningsService.clampDays(30));
    assertEquals(366, EarningsService.clampDays(10_000));
  }
}
