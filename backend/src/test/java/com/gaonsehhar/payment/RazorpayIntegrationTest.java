package com.gaonsehhar.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaonsehhar.order.Order;
import com.gaonsehhar.order.OrderStatus;
import com.gaonsehhar.order.PaymentStatus;
import com.gaonsehhar.payment.razorpay.RazorpayGateway;
import com.gaonsehhar.payment.razorpay.RazorpayService;
import com.gaonsehhar.payment.razorpay.RazorpaySignatures;
import com.gaonsehhar.product.Product;
import com.gaonsehhar.repository.BillRepository;
import com.gaonsehhar.repository.OrderRepository;
import com.gaonsehhar.repository.ProductRepository;
import com.gaonsehhar.repository.UserRepository;
import com.gaonsehhar.user.Role;
import com.gaonsehhar.user.User;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
  "app.payments.razorpay.key-id=rzp_test_dummykey",
  "app.payments.razorpay.key-secret=test_key_secret",
  "app.payments.razorpay.webhook-secret=test_webhook_secret"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RazorpayIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper mapper;
  @Autowired UserRepository users;
  @Autowired ProductRepository products;
  @Autowired OrderRepository orders;
  @Autowired BillRepository bills;
  @Autowired PasswordEncoder passwords;
  @Autowired RazorpayService razorpay;
  @Autowired JdbcTemplate jdbc;
  @MockitoBean RazorpayGateway gateway;
  Long productId;

  @BeforeEach void reset() {
    bills.deleteAll(); orders.deleteAll(); products.deleteAll(); users.deleteAll();
    users.save(new User("Customer","customer@gaonsehhar.test",passwords.encode("customer123456"),null,"Rampur",Role.CUSTOMER));
    users.save(new User("Other","other@gaonsehhar.test",passwords.encode("other123456"),null,"Rampur",Role.CUSTOMER));
    User seller=users.save(new User("Seller","seller@gaonsehhar.test",passwords.encode("seller123456"),null,"Rampur",Role.SELLER));
    productId=products.save(new Product(seller,"Organic Rice","Village red rice","Grains",new BigDecimal("120.00"),50,"kg",null,"Rampur")).getId();
    when(gateway.createOrder(anyLong(),anyString(),anyMap())).thenReturn("order_TEST123");
  }

  private String login(String email, String password) throws Exception {
    var r=mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
      .content(mapper.writeValueAsString(Map.of("email",email,"password",password)))).andExpect(status().isOk()).andReturn();
    return "Bearer "+mapper.readTree(r.getResponse().getContentAsString()).get("token").asText();
  }

  private Long placeOnlineOrder(String token, int kg) throws Exception {
    String body="{\"items\":[{\"productId\":"+productId+",\"quantity\":"+kg+"}],\"deliveryName\":\"Asha\",\"deliveryPhone\":\"9876543210\",\"deliveryAddress\":\"Rampur\",\"paymentMethod\":\"RAZORPAY\"}";
    var r=mvc.perform(post("/api/v1/orders").header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(body))
      .andExpect(status().isCreated()).andExpect(jsonPath("$.paymentStatus").value("PENDING")).andReturn();
    return mapper.readTree(r.getResponse().getContentAsString()).get("id").asLong();
  }

  @Test void configIsPublicAndNeverExposesTheSecret() throws Exception {
    mvc.perform(get("/api/v1/payments/config")).andExpect(status().isOk())
      .andExpect(jsonPath("$.razorpayEnabled").value(true)).andExpect(jsonPath("$.keyId").value("rzp_test_dummykey"))
      .andExpect(jsonPath("$.testMode").value(true))
      .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("test_key_secret"))));
  }

  @Test void buyerPaysOnlineAndSignatureMarksOrderPaid() throws Exception {
    String token=login("customer@gaonsehhar.test","customer123456");
    Long orderId=placeOnlineOrder(token,2); // Rs.240 + Rs.40 delivery = Rs.280 = 28000 paise

    mvc.perform(post("/api/v1/orders/{id}/razorpay",orderId).header("Authorization",token)).andExpect(status().isOk())
      .andExpect(jsonPath("$.razorpayOrderId").value("order_TEST123")).andExpect(jsonPath("$.amount").value(28000))
      .andExpect(jsonPath("$.currency").value("INR")).andExpect(jsonPath("$.keyId").value("rzp_test_dummykey"));
    // Opening checkout again reuses the same Razorpay order.
    mvc.perform(post("/api/v1/orders/{id}/razorpay",orderId).header("Authorization",token)).andExpect(status().isOk());
    verify(gateway,times(1)).createOrder(eq(28000L),eq("order_"+orderId),anyMap());

    // Another customer cannot open checkout for this order.
    mvc.perform(post("/api/v1/orders/{id}/razorpay",orderId).header("Authorization",login("other@gaonsehhar.test","other123456"))).andExpect(status().isNotFound());

    // A forged signature is rejected.
    mvc.perform(post("/api/v1/orders/{id}/razorpay/verify",orderId).header("Authorization",token).contentType(MediaType.APPLICATION_JSON)
      .content("{\"razorpayOrderId\":\"order_TEST123\",\"razorpayPaymentId\":\"pay_ABC\",\"razorpaySignature\":\"forged\"}"))
      .andExpect(status().isBadRequest());
    assertEquals(PaymentStatus.PENDING,orders.findById(orderId).orElseThrow().getPaymentStatus());

    String signature=RazorpaySignatures.hmacSha256Hex("order_TEST123|pay_ABC","test_key_secret");
    mvc.perform(post("/api/v1/orders/{id}/razorpay/verify",orderId).header("Authorization",token).contentType(MediaType.APPLICATION_JSON)
      .content("{\"razorpayOrderId\":\"order_TEST123\",\"razorpayPaymentId\":\"pay_ABC\",\"razorpaySignature\":\""+signature+"\"}"))
      .andExpect(status().isOk()).andExpect(jsonPath("$.paymentStatus").value("PAID")).andExpect(jsonPath("$.paymentId").value("pay_ABC"));

    mvc.perform(get("/api/v1/orders/{id}/bill",orderId).header("Authorization",token)).andExpect(status().isOk())
      .andExpect(jsonPath("$.paymentMethod").value("RAZORPAY")).andExpect(jsonPath("$.paymentStatus").value("PAID"));
    // Paid orders cannot be paid again.
    mvc.perform(post("/api/v1/orders/{id}/razorpay",orderId).header("Authorization",token)).andExpect(status().isConflict());
  }

  @Test void webhookConfirmsPaymentWhenBrowserWasClosed() throws Exception {
    String token=login("customer@gaonsehhar.test","customer123456");
    Long orderId=placeOnlineOrder(token,10); // Rs.1200, free delivery
    mvc.perform(post("/api/v1/orders/{id}/razorpay",orderId).header("Authorization",token)).andExpect(status().isOk());
    String payload="{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_WH1\",\"order_id\":\"order_TEST123\",\"amount\":120000,\"status\":\"captured\"}}}}";

    mvc.perform(post("/api/v1/payments/razorpay/webhook").contentType(MediaType.APPLICATION_JSON).content(payload)
      .header("X-Razorpay-Signature","bad")).andExpect(status().isBadRequest());
    mvc.perform(post("/api/v1/payments/razorpay/webhook").contentType(MediaType.APPLICATION_JSON).content(payload)
      .header("X-Razorpay-Signature",RazorpaySignatures.hmacSha256Hex(payload,"test_webhook_secret"))).andExpect(status().isOk());
    Order order=orders.findById(orderId).orElseThrow();
    assertEquals(PaymentStatus.PAID,order.getPaymentStatus());
    assertEquals("pay_WH1",order.getRazorpayPaymentId());
  }

  @Test void unpaidOnlineOrdersExpireAndReturnStock() throws Exception {
    String token=login("customer@gaonsehhar.test","customer123456");
    Long orderId=placeOnlineOrder(token,5);
    assertEquals(45,products.findById(productId).orElseThrow().getStock());
    jdbc.update("update orders set created_at=? where id=?",java.sql.Timestamp.from(Instant.now().minus(31,ChronoUnit.MINUTES)),orderId);

    assertEquals(1,razorpay.expireUnpaidOrders());
    Order order=orders.findById(orderId).orElseThrow();
    assertEquals(OrderStatus.CANCELLED,order.getStatus());
    assertEquals(PaymentStatus.FAILED,order.getPaymentStatus());
    assertEquals(50,products.findById(productId).orElseThrow().getStock());
    mvc.perform(post("/api/v1/orders/{id}/razorpay",orderId).header("Authorization",token)).andExpect(status().isConflict());
  }

  @Test void demoUpiPaymentsAreRefusedOnceRazorpayIsConfigured() throws Exception {
    String token=login("customer@gaonsehhar.test","customer123456");
    String body="{\"items\":[{\"productId\":"+productId+",\"quantity\":1}],\"deliveryName\":\"Asha\",\"deliveryPhone\":\"9876543210\",\"deliveryAddress\":\"Rampur\",\"paymentMethod\":\"UPI\",\"paymentReference\":\"fake@upi\"}";
    mvc.perform(post("/api/v1/orders").header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
    assertTrue(orders.findAll().isEmpty());
  }
}
