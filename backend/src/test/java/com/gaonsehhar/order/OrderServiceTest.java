package com.gaonsehhar.order;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static com.gaonsehhar.order.OrderDtos.*;

import com.gaonsehhar.common.ApiException;
import com.gaonsehhar.events.OrderPlacedEvent;
import com.gaonsehhar.payment.CashOnDeliveryProcessor;
import com.gaonsehhar.payment.DigitalPaymentProcessor;
import com.gaonsehhar.payment.PaymentProcessorFactory;
import com.gaonsehhar.payment.RazorpayPaymentProcessor;
import com.gaonsehhar.payment.razorpay.RazorpayProperties;
import com.gaonsehhar.product.Product;
import com.gaonsehhar.repository.OrderRepository;
import com.gaonsehhar.repository.ProductRepository;
import com.gaonsehhar.revenue.PricingPolicy;
import com.gaonsehhar.service.OrderService;
import com.gaonsehhar.user.Role;
import com.gaonsehhar.user.User;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

class OrderServiceTest {
  private final User seller=new User("Seller","seller@test.com","hash",null,null,Role.SELLER);
  private final User buyer=new User("Buyer","buyer@test.com","hash",null,null,Role.CUSTOMER);
  private ProductRepository products;
  private OrderRepository orders;
  private ApplicationEventPublisher events;
  private OrderService service;
  private Product rice;

  @BeforeEach void setUp() {
    products=mock(ProductRepository.class);
    orders=mock(OrderRepository.class);
    events=mock(ApplicationEventPublisher.class);
    when(orders.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));
    rice=new Product(seller,"Rice","Red rice","Grains",new BigDecimal("120.00"),50,"kg",null,"Rampur");
    when(products.findByIdForUpdate(1L)).thenReturn(Optional.of(rice));
    var razorpay=new RazorpayProperties("rzp_test_x","secret","",30);
    var payments=new PaymentProcessorFactory(List.of(new DigitalPaymentProcessor(),new CashOnDeliveryProcessor(),new RazorpayPaymentProcessor(razorpay)));
    service=new OrderService(orders,products,payments,null,events,PricingPolicy.defaults());
  }

  private static CreateOrderRequest request(PaymentMethod method, OrderLine... lines) {
    return new CreateOrderRequest(List.of(lines),"Asha","9876543210","Rampur",method,method==PaymentMethod.UPI?"a@upi":null);
  }

  @Test void rejectsInsufficientStock() {
    assertThrows(ApiException.class, () -> service.create(request(PaymentMethod.COD,new OrderLine(1L,51)),buyer));
    assertEquals(50, rice.getStock(), "stock is untouched when the order is rejected");
  }

  @Test void rejectsUnknownProduct() {
    ApiException e=assertThrows(ApiException.class, () -> service.create(request(PaymentMethod.COD,new OrderLine(99L,1)),buyer));
    assertEquals(404, e.getStatus().value());
  }

  @Test void smallOrderPaysDeliveryAndRecordsCommission() {
    OrderResponse r=service.create(request(PaymentMethod.COD,new OrderLine(1L,2)),buyer);
    assertEquals(0, new BigDecimal("240").compareTo(r.subtotal()));
    assertEquals(0, new BigDecimal("40").compareTo(r.deliveryFee()));
    assertEquals(0, new BigDecimal("280").compareTo(r.total()));
    assertEquals(PaymentStatus.PENDING, r.paymentStatus());
    ArgumentCaptor<Order> saved=ArgumentCaptor.forClass(Order.class);
    verify(orders).save(saved.capture());
    assertEquals(new BigDecimal("12.00"), saved.getValue().getPlatformCommission());
    assertEquals(48, rice.getStock());
  }

  @Test void duplicateLinesForTheSameProductAreMerged() {
    OrderResponse r=service.create(request(PaymentMethod.COD,new OrderLine(1L,5),new OrderLine(1L,10)),buyer);
    assertEquals(1, r.items().size());
    assertEquals(15, r.items().get(0).quantity());
    assertEquals(0, new BigDecimal("1800").compareTo(r.total()), "Rs.1800 is above the free-delivery threshold");
    assertEquals(35, rice.getStock());
  }

  @Test void codOrdersSendTheBillImmediately() {
    service.create(request(PaymentMethod.COD,new OrderLine(1L,1)),buyer);
    ArgumentCaptor<Object> event=ArgumentCaptor.forClass(Object.class);
    verify(events).publishEvent(event.capture());
    assertTrue(((OrderPlacedEvent)event.getValue()).sendBill());
  }

  @Test void onlineOrdersWaitForPaymentBeforeSendingTheBill() {
    OrderResponse r=service.create(request(PaymentMethod.RAZORPAY,new OrderLine(1L,1)),buyer);
    assertEquals(PaymentStatus.PENDING, r.paymentStatus());
    ArgumentCaptor<Object> event=ArgumentCaptor.forClass(Object.class);
    verify(events).publishEvent(event.capture());
    OrderPlacedEvent placed=(OrderPlacedEvent)event.getValue();
    assertFalse(placed.sendBill());
    assertEquals(List.of(1), List.copyOf(placed.quantities().values()));
  }

  @Test void onlineOrdersCannotBeMarkedPaidThroughTheDemoEndpoint() {
    Order order=new Order(buyer,"Asha","9876543210","Rampur",PaymentMethod.RAZORPAY);
    when(orders.findByIdAndBuyerId(7L,null)).thenReturn(Optional.of(order));
    ApiException e=assertThrows(ApiException.class, () -> service.processPayment(7L,new PaymentRequest("x@upi"),buyer));
    assertEquals(409, e.getStatus().value());
    assertEquals(PaymentStatus.PENDING, order.getPaymentStatus());
  }

  @Test void idempotencyKeyReturnsTheExistingOrder() {
    Order existing=new Order(buyer,"Asha","9876543210","Rampur",PaymentMethod.COD);
    when(orders.findByIdempotencyKey("key-1")).thenReturn(Optional.of(existing));
    service.create(request(PaymentMethod.COD,new OrderLine(1L,1)),buyer,"key-1");
    verify(orders,never()).save(any());
    assertEquals(50, rice.getStock());
  }
}
