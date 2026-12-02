package com.gaonsehhar.revenue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * How the marketplace earns: a commission taken from each seller's sales, plus a delivery fee
 * the buyer pays on small orders. All values come from configuration (app.revenue.*).
 */
@Component
public class PricingPolicy {
  private final BigDecimal commissionPercent;
  private final BigDecimal deliveryFee;
  private final BigDecimal freeDeliveryAbove;

  public PricingPolicy(@Value("${app.revenue.commission-percent:5}") BigDecimal commissionPercent,
                       @Value("${app.revenue.delivery-fee:40}") BigDecimal deliveryFee,
                       @Value("${app.revenue.free-delivery-above:999}") BigDecimal freeDeliveryAbove) {
    if(commissionPercent.signum()<0 || commissionPercent.compareTo(BigDecimal.valueOf(100))>0)
      throw new IllegalArgumentException("app.revenue.commission-percent must be between 0 and 100");
    this.commissionPercent=commissionPercent; this.deliveryFee=deliveryFee.max(BigDecimal.ZERO); this.freeDeliveryAbove=freeDeliveryAbove;
  }

  public static PricingPolicy defaults(){return new PricingPolicy(BigDecimal.valueOf(5),BigDecimal.valueOf(40),BigDecimal.valueOf(999));}

  public record Charges(BigDecimal subtotal, BigDecimal deliveryFee, BigDecimal total, BigDecimal commissionRate, BigDecimal commission) {}
  public record PublicPricing(BigDecimal deliveryFee, BigDecimal freeDeliveryAbove, BigDecimal commissionPercent) {}

  /** Delivery is free once the basket value reaches the threshold. */
  public BigDecimal deliveryFeeFor(BigDecimal subtotal) {
    return subtotal.signum()==0 || subtotal.compareTo(freeDeliveryAbove)>=0 ? BigDecimal.ZERO : deliveryFee;
  }

  public static BigDecimal commission(BigDecimal amount, BigDecimal ratePercent) {
    return amount.multiply(ratePercent).divide(BigDecimal.valueOf(100),2,RoundingMode.HALF_UP);
  }

  public Charges quote(BigDecimal subtotal) {
    BigDecimal fee=deliveryFeeFor(subtotal);
    return new Charges(subtotal,fee,subtotal.add(fee),commissionPercent,commission(subtotal,commissionPercent));
  }

  public PublicPricing publicPricing(){return new PublicPricing(deliveryFee,freeDeliveryAbove,commissionPercent);}
}
