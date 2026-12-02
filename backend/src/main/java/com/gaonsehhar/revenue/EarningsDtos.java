package com.gaonsehhar.revenue;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class EarningsDtos {
  public record SellerEarning(Long sellerId, String sellerName, long orders, BigDecimal sales, BigDecimal commission, BigDecimal payout) {}
  /** Marketplace-wide numbers. platformRevenue = commission + delivery fees. */
  public record PlatformEarnings(int days, long orders, BigDecimal grossSales, BigDecimal deliveryFees, BigDecimal commission,
      BigDecimal platformRevenue, BigDecimal sellerPayouts, BigDecimal averageOrderValue, BigDecimal commissionPercent,
      long featuredProducts, List<SellerEarning> topSellers) {}
  public record SellerSale(Long orderId, Instant orderedAt, String status, String productName, Integer quantity,
      BigDecimal amount, BigDecimal commission, BigDecimal payout) {}
  public record SellerEarnings(int days, long orders, BigDecimal sales, BigDecimal commission, BigDecimal payout,
      BigDecimal commissionPercent, List<SellerSale> recentSales) {}
}
