package com.gaonsehhar.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaonsehhar.product.Product;
import com.gaonsehhar.user.Role;
import com.gaonsehhar.user.User;
import com.gaonsehhar.repository.OrderRepository;
import com.gaonsehhar.repository.ProductRepository;
import com.gaonsehhar.repository.UserRepository;
import com.gaonsehhar.repository.BillRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MarketplaceApiIntegrationTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper mapper;
  @Autowired UserRepository users;
  @Autowired ProductRepository products;
  @Autowired OrderRepository orders;
  @Autowired PasswordEncoder passwords;
  @Autowired BillRepository bills;

  @BeforeEach void reset() {
    bills.deleteAll(); orders.deleteAll(); products.deleteAll(); users.deleteAll();
    users.save(new User("Admin", "admin@gaonsehhar.test", passwords.encode("admin123456"), null, "Rampur", Role.ADMIN));
    users.save(new User("Customer", "customer@gaonsehhar.test", passwords.encode("customer123456"), null, "Rampur", Role.CUSTOMER));
    User seller=users.save(new User("Seller", "seller@gaonsehhar.test", passwords.encode("seller123456"), null, "Rampur", Role.SELLER));
    products.save(new Product(seller, "Organic Rice", "Village red rice", "Grains", new BigDecimal("120.00"), 20, "kg", null, "Rampur"));
  }

  private String login(String email, String password) throws Exception {
    MvcResult result=mvc.perform(post("/api/v1/auth/login")
      .contentType(MediaType.APPLICATION_JSON)
      .content(mapper.writeValueAsString(Map.of("email",email,"password",password))))
      .andExpect(status().isOk()).andReturn();
    return mapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
  }

  @Test void customerCanRegisterAndBrowseButCannotManageProducts() throws Exception {
    mvc.perform(post("/api/v1/auth/register")
      .contentType(MediaType.APPLICATION_JSON)
      .content(mapper.writeValueAsString(Map.of("name","New Customer", "email","new.customer@test.local", "password","customer123456", "role","CUSTOMER"))))
      .andExpect(status().isCreated()).andExpect(jsonPath("$.user.role").value("CUSTOMER"));

    mvc.perform(get("/api/v1/products?category=Grains&q=rice"))
      .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].name").value("Organic Rice"));

    String customerToken=login("customer@gaonsehhar.test", "customer123456");
    mvc.perform(post("/api/v1/admin/products")
      .header("Authorization", "Bearer "+customerToken)
      .contentType(MediaType.APPLICATION_JSON)
      .content(productJson("Forbidden Rice", "desc")))
      .andExpect(status().isForbidden());

    Long id=products.findAll().get(0).getId();
    mvc.perform(put("/api/v1/admin/products/{id}", id)
      .header("Authorization", "Bearer "+customerToken)
      .contentType(MediaType.APPLICATION_JSON)
      .content(productJson("Changed by customer", "desc")))
      .andExpect(status().isForbidden());
  }

  @Test void adminCanCreateAndUpdateProductDetails() throws Exception {
    String adminToken=login("admin@gaonsehhar.test", "admin123456");
    MvcResult created=mvc.perform(post("/api/v1/admin/products")
      .header("Authorization", "Bearer "+adminToken)
      .contentType(MediaType.APPLICATION_JSON)
      .content(productJson("Wheat", "Fresh village wheat")))
      .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Wheat")).andReturn();
    Long id=mapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

    mvc.perform(put("/api/v1/admin/products/{id}", id)
      .header("Authorization", "Bearer "+adminToken)
      .contentType(MediaType.APPLICATION_JSON)
      .content(productJson("Updated Wheat", "Updated description")))
      .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated Wheat"))
      .andExpect(jsonPath("$.description").value("Updated description"));
  }

  @Test void customerCanPlaceOrderAgainstPublicCatalog() throws Exception {
    String customerToken=login("customer@gaonsehhar.test", "customer123456");
    Long id=products.findAll().get(0).getId();
    String body="{\"items\":[{\"productId\":"+id+",\"quantity\":2}],\"deliveryName\":\"Customer\",\"deliveryPhone\":\"9999999999\",\"deliveryAddress\":\"Rampur delivery point\",\"paymentMethod\":\"UPI\",\"paymentReference\":\"demo@upi\"}";
    mvc.perform(post("/api/v1/orders")
      .header("Authorization", "Bearer "+customerToken)
      .contentType(MediaType.APPLICATION_JSON).content(body))
      .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PLACED")).andExpect(jsonPath("$.paymentMethod").value("UPI"));
  }

  @Test void customerCanTrackOrderThroughDelivery() throws Exception {
    String customerToken=login("customer@gaonsehhar.test", "customer123456");
    String adminToken=login("admin@gaonsehhar.test", "admin123456");
    Long productId=products.findAll().get(0).getId();
    String body="{\"items\":[{\"productId\":"+productId+",\"quantity\":1}],\"deliveryName\":\"Delivery Customer\",\"deliveryPhone\":\"9999999999\",\"deliveryAddress\":\"12 Village Road, Rampur\",\"paymentMethod\":\"UPI\",\"paymentReference\":\"customer@upi\"}";
    MvcResult placed=mvc.perform(post("/api/v1/orders").header("Authorization","Bearer "+customerToken)
      .header("Idempotency-Key","delivery-flow-1").contentType(MediaType.APPLICATION_JSON).content(body))
      .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PLACED"))
      .andExpect(jsonPath("$.deliveryAddress").value("12 Village Road, Rampur")).andReturn();
    Long orderId=mapper.readTree(placed.getResponse().getContentAsString()).get("id").asLong();

    for (String status : new String[]{"CONFIRMED","SHIPPED","DELIVERED"}) {
      mvc.perform(patch("/api/v1/orders/{id}/status",orderId).param("status",status)
        .header("Authorization","Bearer "+adminToken)).andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value(status));
    }
    mvc.perform(get("/api/v1/orders").header("Authorization","Bearer "+customerToken))
      .andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("DELIVERED"))
      .andExpect(jsonPath("$[0].deliveryAddress").value("12 Village Road, Rampur"));
  }

  @Test void orderGeneratesItemisedBillThatOnlyTheBuyerOrAdminCanSee() throws Exception {
    String customerToken=login("customer@gaonsehhar.test", "customer123456");
    Long productId=products.findAll().get(0).getId();
    String body="{\"items\":[{\"productId\":"+productId+",\"quantity\":5},{\"productId\":"+productId+",\"quantity\":10}],\"deliveryName\":\"Asha\",\"deliveryPhone\":\"9876543210\",\"deliveryAddress\":\"Rampur\",\"paymentMethod\":\"COD\"}";
    MvcResult placed=mvc.perform(post("/api/v1/orders").header("Authorization","Bearer "+customerToken)
      .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated()).andReturn();
    Long orderId=mapper.readTree(placed.getResponse().getContentAsString()).get("id").asLong();

    org.junit.jupiter.api.Assertions.assertTrue(bills.findByOrderId(orderId).isPresent(), "bill is generated when the order is placed");
    mvc.perform(get("/api/v1/orders/{id}/bill",orderId).header("Authorization","Bearer "+customerToken))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.billNumber").value(org.hamcrest.Matchers.matchesPattern("GSG-\\d{8}-0*"+orderId)))
      .andExpect(jsonPath("$.items[0].quantity").value(15))
      .andExpect(jsonPath("$.items[0].unit").value("kg"))
      .andExpect(jsonPath("$.items[0].amount").value(1800.0))
      .andExpect(jsonPath("$.total").value(1800.0));

    mvc.perform(post("/api/v1/orders/{id}/bill/send",orderId).header("Authorization","Bearer "+customerToken))
      .andExpect(status().isOk()).andExpect(jsonPath("$.sms.status").value("LOGGED"))
      .andExpect(jsonPath("$.sms.sentTo").value("******3210"));

    String adminToken=login("admin@gaonsehhar.test", "admin123456");
    mvc.perform(get("/api/v1/orders/{id}/bill",orderId).header("Authorization","Bearer "+adminToken)).andExpect(status().isOk());
    mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
      .content(mapper.writeValueAsString(Map.of("name","Other","email","other@test.local","password","other123456","role","CUSTOMER"))))
      .andExpect(status().isCreated());
    String otherToken=login("other@test.local","other123456");
    mvc.perform(get("/api/v1/orders/{id}/bill",orderId).header("Authorization","Bearer "+otherToken)).andExpect(status().isNotFound());
  }

  @Test void rejectsInvalidDeliveryPhone() throws Exception {
    String customerToken=login("customer@gaonsehhar.test", "customer123456");
    Long productId=products.findAll().get(0).getId();
    String body="{\"items\":[{\"productId\":"+productId+",\"quantity\":1}],\"deliveryName\":\"Asha\",\"deliveryPhone\":\"12345\",\"deliveryAddress\":\"Rampur\",\"paymentMethod\":\"COD\"}";
    mvc.perform(post("/api/v1/orders").header("Authorization","Bearer "+customerToken)
      .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
  }

  @Test void adminSeesLowStockProductsAndCanSendReminder() throws Exception {
    String adminToken=login("admin@gaonsehhar.test", "admin123456");
    User seller=users.findByEmailIgnoreCase("seller@gaonsehhar.test").orElseThrow();
    products.save(new Product(seller, "Wild Honey", "Raw honey", "Natural Products", new BigDecimal("280.00"), 7, "jar", null, "Rampur"));
    mvc.perform(get("/api/v1/admin/stock/low").header("Authorization","Bearer "+adminToken))
      .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
      .andExpect(jsonPath("$[0].name").value("Wild Honey")).andExpect(jsonPath("$[0].stock").value(7));
    mvc.perform(post("/api/v1/admin/stock/low/remind").header("Authorization","Bearer "+adminToken))
      .andExpect(status().isOk()).andExpect(jsonPath("$.threshold").value(20)).andExpect(jsonPath("$.lowStockProducts").value(1));
    String customerToken=login("customer@gaonsehhar.test", "customer123456");
    mvc.perform(get("/api/v1/admin/stock/low").header("Authorization","Bearer "+customerToken)).andExpect(status().isForbidden());
  }

  @Test void smallOrdersPayDeliveryAndPlatformEarnsCommission() throws Exception {
    String customerToken=login("customer@gaonsehhar.test", "customer123456");
    Long productId=products.findAll().get(0).getId();
    // 2 kg x Rs.120 = Rs.240, below the Rs.999 free-delivery threshold -> Rs.40 delivery
    String small="{\"items\":[{\"productId\":"+productId+",\"quantity\":2}],\"deliveryName\":\"Asha\",\"deliveryPhone\":\"9876543210\",\"deliveryAddress\":\"Rampur\",\"paymentMethod\":\"COD\"}";
    mvc.perform(post("/api/v1/orders").header("Authorization","Bearer "+customerToken).contentType(MediaType.APPLICATION_JSON).content(small))
      .andExpect(status().isCreated()).andExpect(jsonPath("$.subtotal").value(240.0))
      .andExpect(jsonPath("$.deliveryFee").value(40.0)).andExpect(jsonPath("$.total").value(280.0));
    // 10 kg x Rs.120 = Rs.1200 -> free delivery
    String large=small.replace("\"quantity\":2","\"quantity\":10");
    mvc.perform(post("/api/v1/orders").header("Authorization","Bearer "+customerToken).contentType(MediaType.APPLICATION_JSON).content(large))
      .andExpect(status().isCreated()).andExpect(jsonPath("$.deliveryFee").value(0.0)).andExpect(jsonPath("$.total").value(1200.0));

    mvc.perform(get("/api/v1/pricing")).andExpect(status().isOk())
      .andExpect(jsonPath("$.deliveryFee").value(40)).andExpect(jsonPath("$.freeDeliveryAbove").value(999));

    String adminToken=login("admin@gaonsehhar.test", "admin123456");
    mvc.perform(get("/api/v1/admin/earnings").header("Authorization","Bearer "+adminToken)).andExpect(status().isOk())
      .andExpect(jsonPath("$.orders").value(2)).andExpect(jsonPath("$.grossSales").value(1440.0))
      .andExpect(jsonPath("$.commission").value(72.0)).andExpect(jsonPath("$.deliveryFees").value(40.0))
      .andExpect(jsonPath("$.platformRevenue").value(112.0)).andExpect(jsonPath("$.sellerPayouts").value(1368.0))
      .andExpect(jsonPath("$.topSellers[0].sellerName").value("Seller")).andExpect(jsonPath("$.topSellers[0].payout").value(1368.0));

    String sellerToken=login("seller@gaonsehhar.test", "seller123456");
    mvc.perform(get("/api/v1/seller/earnings").header("Authorization","Bearer "+sellerToken)).andExpect(status().isOk())
      .andExpect(jsonPath("$.orders").value(2)).andExpect(jsonPath("$.sales").value(1440.0))
      .andExpect(jsonPath("$.commission").value(72.0)).andExpect(jsonPath("$.payout").value(1368.0))
      .andExpect(jsonPath("$.recentSales.length()").value(2));
    mvc.perform(get("/api/v1/admin/earnings").header("Authorization","Bearer "+customerToken)).andExpect(status().isForbidden());
    mvc.perform(get("/api/v1/seller/earnings").header("Authorization","Bearer "+customerToken)).andExpect(status().isForbidden());
  }

  @Test void featuredProductsAreListedFirst() throws Exception {
    User seller=users.findByEmailIgnoreCase("seller@gaonsehhar.test").orElseThrow();
    Product honey=products.save(new Product(seller, "Wild Honey", "Raw honey", "Natural Products", new BigDecimal("280.00"), 30, "jar", null, "Rampur"));
    String adminToken=login("admin@gaonsehhar.test", "admin123456");
    mvc.perform(patch("/api/v1/admin/products/{id}/featured",honey.getId()).header("Authorization","Bearer "+adminToken)
      .contentType(MediaType.APPLICATION_JSON).content("{\"featured\":true}"))
      .andExpect(status().isOk()).andExpect(jsonPath("$.featured").value(true));
    mvc.perform(get("/api/v1/products")).andExpect(status().isOk())
      .andExpect(jsonPath("$.content[0].name").value("Wild Honey")).andExpect(jsonPath("$.content[0].featured").value(true))
      .andExpect(jsonPath("$.content[1].featured").value(false));
    String customerToken=login("customer@gaonsehhar.test", "customer123456");
    mvc.perform(patch("/api/v1/admin/products/{id}/featured",honey.getId()).header("Authorization","Bearer "+customerToken)
      .contentType(MediaType.APPLICATION_JSON).content("{\"featured\":false}")).andExpect(status().isForbidden());
  }

  @Test void protectedEndpointsRequireSignInAndOnlinePaymentsAreOffWithoutKeys() throws Exception {
    mvc.perform(get("/api/v1/products")).andExpect(status().isOk());
    mvc.perform(get("/api/v1/payments/config")).andExpect(status().isOk()).andExpect(jsonPath("$.razorpayEnabled").value(false));
    mvc.perform(get("/api/v1/orders")).andExpect(status().is4xxClientError());
    mvc.perform(get("/api/v1/admin/earnings")).andExpect(status().is4xxClientError());
    mvc.perform(post("/api/v1/orders/1/razorpay")).andExpect(status().is4xxClientError());
    // Webhook is public (Razorpay calls it) but refuses to act without a configured secret.
    mvc.perform(post("/api/v1/payments/razorpay/webhook").contentType(MediaType.APPLICATION_JSON).content("{}"))
      .andExpect(status().isServiceUnavailable());

    String customerToken=login("customer@gaonsehhar.test", "customer123456");
    Long productId=products.findAll().get(0).getId();
    String body="{\"items\":[{\"productId\":"+productId+",\"quantity\":1}],\"deliveryName\":\"Asha\",\"deliveryPhone\":\"9876543210\",\"deliveryAddress\":\"Rampur\",\"paymentMethod\":\"RAZORPAY\"}";
    mvc.perform(post("/api/v1/orders").header("Authorization","Bearer "+customerToken).contentType(MediaType.APPLICATION_JSON).content(body))
      .andExpect(status().isServiceUnavailable());
    org.junit.jupiter.api.Assertions.assertEquals(20, products.findById(productId).orElseThrow().getStock(), "no stock is reserved");
  }

  private String productJson(String name, String description) throws Exception {
    return mapper.writeValueAsString(Map.of("name",name,"description",description,"category","Grains","price",new BigDecimal("100.00"),"stock",10,"unit","kg","village","Rampur"));
  }
}
