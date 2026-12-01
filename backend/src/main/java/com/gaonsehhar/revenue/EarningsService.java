package com.gaonsehhar.revenue;

import com.gaonsehhar.order.Order;
import com.gaonsehhar.order.OrderItem;
import com.gaonsehhar.repository.OrderRepository;
import com.gaonsehhar.repository.ProductRepository;
import com.gaonsehhar.revenue.EarningsDtos.*;
import com.gaonsehhar.user.User;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EarningsService {
  private static final int TOP_SELLERS=10, RECENT_SALES=25;
  private final OrderRepository orders;
  private final ProductRepository products;
  private final PricingPolicy pricing;

  public EarningsService(OrderRepository orders, ProductRepository products, PricingPolicy pricing) {
    this.orders=orders; this.products=products; this.pricing=pricing;
  }

  static int clampDays(int days){return Math.max(1,Math.min(days,366));}
  private static Instant since(int days){return Instant.now().minus(Duration.ofDays(days));}

  @Transactional(readOnly=true)
  public PlatformEarnings platform(int requestedDays) {
    int days=clampDays(requestedDays);
    List<Order> list=orders.findRevenueOrdersSince(since(days));
    BigDecimal gross=BigDecimal.ZERO, fees=BigDecimal.ZERO, commission=BigDecimal.ZERO, paid=BigDecimal.ZERO;
    Map<Long,SellerAcc> bySeller=new LinkedHashMap<>();
    for(Order o:list) {
      gross=gross.add(o.getSubtotal()); fees=fees.add(o.getDeliveryFee()); commission=commission.add(o.getPlatformCommission()); paid=paid.add(o.getTotal());
      for(OrderItem i:o.getItems()) bySeller.computeIfAbsent(i.getSeller().getId(),id -> new SellerAcc(i.getSeller())).add(o,i);
    }
    List<SellerEarning> top=bySeller.values().stream().map(SellerAcc::toDto)
      .sorted(Comparator.comparing(SellerEarning::sales).reversed()).limit(TOP_SELLERS).toList();
    BigDecimal aov=list.isEmpty() ? BigDecimal.ZERO : paid.divide(BigDecimal.valueOf(list.size()),2,RoundingMode.HALF_UP);
    return new PlatformEarnings(days,list.size(),gross,fees,commission,commission.add(fees),gross.subtract(commission),aov,
      pricing.publicPricing().commissionPercent(),products.countByActiveTrueAndFeaturedTrue(),top);
  }

  @Transactional(readOnly=true)
  public SellerEarnings seller(User seller, int requestedDays) {
    int days=clampDays(requestedDays);
    List<OrderItem> items=orders.findSellerItemsSince(seller.getId(),since(days));
    BigDecimal sales=BigDecimal.ZERO, commission=BigDecimal.ZERO;
    Set<Long> orderIds=new HashSet<>();
    List<SellerSale> recent=new ArrayList<>();
    for(OrderItem i:items) {
      BigDecimal amount=i.getAmount(), cut=PricingPolicy.commission(amount,i.getOrder().getCommissionRate());
      sales=sales.add(amount); commission=commission.add(cut); orderIds.add(i.getOrder().getId());
      if(recent.size()<RECENT_SALES) recent.add(new SellerSale(i.getOrder().getId(),i.getOrder().getCreatedAt(),i.getOrder().getStatus().name(),
        i.getProductName(),i.getQuantity(),amount,cut,amount.subtract(cut)));
    }
    return new SellerEarnings(days,orderIds.size(),sales,commission,sales.subtract(commission),pricing.publicPricing().commissionPercent(),recent);
  }

  private static final class SellerAcc {
    final User seller; final Set<Long> orders=new HashSet<>(); BigDecimal sales=BigDecimal.ZERO, commission=BigDecimal.ZERO;
    SellerAcc(User seller){this.seller=seller;}
    void add(Order o, OrderItem i) {
      orders.add(o.getId()); sales=sales.add(i.getAmount()); commission=commission.add(PricingPolicy.commission(i.getAmount(),o.getCommissionRate()));
    }
    SellerEarning toDto(){return new SellerEarning(seller.getId(),seller.getName(),orders.size(),sales,commission,sales.subtract(commission));}
  }
}
