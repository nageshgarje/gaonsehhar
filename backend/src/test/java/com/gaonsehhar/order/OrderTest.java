package com.gaonsehhar.order;

import static org.junit.jupiter.api.Assertions.*;

import com.gaonsehhar.product.Product;
import com.gaonsehhar.user.Role;
import com.gaonsehhar.user.User;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class OrderTest {
  private final User seller=new User("Seller","s@test.com","hash",null,null,Role.SELLER);
  private final User buyer=new User("Buyer","b@test.com","hash",null,null,Role.CUSTOMER);

  @Test void applyChargesSetsTotalAsSubtotalPlusDelivery() {
    Order o=new Order(buyer,"A","9876543210","Rampur",PaymentMethod.COD);
    o.applyCharges(new BigDecimal("240"),new BigDecimal("40"),new BigDecimal("5"),new BigDecimal("12.00"));
    assertEquals(0, new BigDecimal("280").compareTo(o.getTotal()));
    assertEquals(new BigDecimal("12.00"), o.getPlatformCommission());
  }

  @Test void markPaidOnlineIsIdempotent() {
    Order o=new Order(buyer,"A","9876543210","Rampur",PaymentMethod.RAZORPAY);
    assertTrue(o.markPaidOnline("pay_1"));
    assertFalse(o.markPaidOnline("pay_2"), "second confirmation (e.g. webhook after checkout) is ignored");
    assertEquals(PaymentStatus.PAID, o.getPaymentStatus());
    assertEquals("pay_1", o.getRazorpayPaymentId());
    assertNotNull(o.getPaidAt());
  }

  @Test void expiringAnUnpaidOrderRestoresStock() {
    Product honey=new Product(seller,"Honey","Raw","Natural",new BigDecimal("280"),10,"jar",null,"Rampur");
    honey.decrementStock(3);
    Order o=new Order(buyer,"A","9876543210","Rampur",PaymentMethod.RAZORPAY);
    o.addItem(new OrderItem(honey,3));
    o.expireUnpaid();
    assertEquals(10, honey.getStock());
    assertEquals(OrderStatus.CANCELLED, o.getStatus());
    assertEquals(PaymentStatus.FAILED, o.getPaymentStatus());
  }

  @Test void orderItemSnapshotsPriceAndSeller() {
    Product rice=new Product(seller,"Rice","Red","Grains",new BigDecimal("120.00"),50,"kg",null,"Rampur");
    OrderItem item=new OrderItem(rice,15);
    rice.patch(null,null,null,new BigDecimal("150.00"),null,null,null,null);
    assertEquals(new BigDecimal("120.00"), item.getUnitPrice(), "price is fixed at order time");
    assertEquals(new BigDecimal("1800.00"), item.getAmount());
    assertSame(seller, item.getSeller());
  }
}
