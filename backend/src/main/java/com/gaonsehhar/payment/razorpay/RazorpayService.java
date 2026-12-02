package com.gaonsehhar.payment.razorpay;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaonsehhar.common.ApiException;
import com.gaonsehhar.events.PaymentReceivedEvent;
import com.gaonsehhar.order.Order;
import com.gaonsehhar.order.OrderStatus;
import com.gaonsehhar.order.PaymentMethod;
import com.gaonsehhar.order.PaymentStatus;
import com.gaonsehhar.payment.razorpay.RazorpayDtos.*;
import com.gaonsehhar.repository.OrderRepository;
import com.gaonsehhar.user.User;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class RazorpayService {
  private static final Logger log=LoggerFactory.getLogger(RazorpayService.class);
  private final OrderRepository orders;
  private final RazorpayGateway gateway;
  private final RazorpayProperties props;
  private final ApplicationEventPublisher events;
  private final ObjectMapper mapper;
  private final TransactionTemplate tx;

  public RazorpayService(OrderRepository orders, RazorpayGateway gateway, RazorpayProperties props,
                         ApplicationEventPublisher events, ObjectMapper mapper, TransactionTemplate tx) {
    this.orders=orders; this.gateway=gateway; this.props=props; this.events=events; this.mapper=mapper; this.tx=tx;
  }

  public PaymentConfig config(){return new PaymentConfig(props.enabled(),props.enabled()?props.keyId():null,props.testMode());}

  static long toPaise(BigDecimal rupees){return rupees.movePointRight(2).setScale(0,java.math.RoundingMode.HALF_UP).longValueExact();}

  /** Creates (once) the Razorpay order for one of the buyer's unpaid online orders. */
  @Transactional
  public CheckoutResponse checkout(Long orderId, User buyer) {
    requireEnabled();
    Order order=lockOwned(orderId,buyer);
    if(order.getPaymentMethod()!=PaymentMethod.RAZORPAY) throw new ApiException(HttpStatus.CONFLICT,"This order is not an online-payment order");
    if(order.getPaymentStatus()==PaymentStatus.PAID) throw new ApiException(HttpStatus.CONFLICT,"This order is already paid");
    if(order.getStatus()==OrderStatus.CANCELLED) throw new ApiException(HttpStatus.CONFLICT,"This order was cancelled because it was not paid in time — please order again");
    long amount=toPaise(order.getTotal());
    if(order.getRazorpayOrderId()==null)
      order.attachRazorpayOrder(gateway.createOrder(amount,"order_"+order.getId(),Map.of("orderId",String.valueOf(order.getId()))));
    return new CheckoutResponse(order.getId(),props.keyId(),order.getRazorpayOrderId(),amount,"INR","GaonSeGhar",
      "Order #"+order.getId(),order.getDeliveryName(),order.getDeliveryPhone(),buyer.getEmail(),props.testMode());
  }

  /** Called from the checkout success handler. The signature proves the payment came from Razorpay for this order. */
  @Transactional
  public PaymentResult verify(Long orderId, User buyer, VerifyRequest request) {
    requireEnabled();
    Order order=lockOwned(orderId,buyer);
    if(order.getRazorpayOrderId()==null || !order.getRazorpayOrderId().equals(request.razorpayOrderId())
       || !RazorpaySignatures.validPayment(request.razorpayOrderId(),request.razorpayPaymentId(),request.razorpaySignature(),props.keySecret())) {
      log.warn("Rejected Razorpay payment verification for order {}", orderId);
      throw new ApiException(HttpStatus.BAD_REQUEST,"Payment could not be verified");
    }
    markPaid(order,request.razorpayPaymentId());
    return new PaymentResult(order.getId(),order.getPaymentStatus().name(),order.getRazorpayPaymentId());
  }

  /** Razorpay webhook (payment.captured / order.paid) — confirms payments even if the buyer closed the browser. */
  @Transactional
  public void webhook(String rawBody, String signature) {
    if(props.webhookSecret().isEmpty()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Razorpay webhook secret is not configured");
    if(!RazorpaySignatures.validWebhook(rawBody,signature,props.webhookSecret())) throw new ApiException(HttpStatus.BAD_REQUEST,"Invalid webhook signature");
    JsonNode root;
    try { root=mapper.readTree(rawBody); } catch(Exception e) { throw new ApiException(HttpStatus.BAD_REQUEST,"Invalid webhook body"); }
    String event=root.path("event").asText();
    if(!"payment.captured".equals(event) && !"order.paid".equals(event)) return;
    JsonNode payment=root.path("payload").path("payment").path("entity");
    String razorpayOrderId=payment.path("order_id").asText(root.path("payload").path("order").path("entity").path("id").asText(""));
    if(razorpayOrderId.isEmpty()) return;
    orders.findByRazorpayOrderIdForUpdate(razorpayOrderId).ifPresentOrElse(order -> {
      long paid=payment.path("amount").asLong(-1);
      if(paid!=toPaise(order.getTotal())) { log.error("Razorpay {} amount {} paise does not match order {} total {}", razorpayOrderId, paid, order.getId(), order.getTotal()); return; }
      markPaid(order,payment.path("id").asText());
    }, () -> log.warn("Razorpay webhook for unknown order {}", razorpayOrderId));
  }

  /** Cancels online orders left unpaid for too long, so their stock goes back on sale. */
  @Scheduled(fixedDelayString="${app.payments.razorpay.expiry-check-ms:300000}", initialDelayString="${app.payments.razorpay.expiry-check-ms:300000}")
  public int expireUnpaidOrders() {
    Instant before=Instant.now().minus(Duration.ofMinutes(props.unpaidExpiryMinutes()));
    int expired=0;
    for(Long id:orders.findUnpaidOnlineOrderIds(before)) {
      Boolean done=tx.execute(status -> orders.findByIdForUpdate(id).filter(o -> o.getPaymentStatus()==PaymentStatus.PENDING && o.getStatus()==OrderStatus.PLACED)
        .map(o -> { o.expireUnpaid(); return true; }).orElse(false));
      if(Boolean.TRUE.equals(done)) { expired++; log.info("Cancelled unpaid online order {} and restored its stock", id); }
    }
    return expired;
  }

  private void markPaid(Order order, String paymentId) {
    if(!order.markPaidOnline(paymentId)) return;
    if(order.getStatus()==OrderStatus.CANCELLED)
      log.error("Payment {} received for cancelled order {} — refund it from the Razorpay dashboard", paymentId, order.getId());
    else events.publishEvent(new PaymentReceivedEvent(order.getId()));
    log.info("Order {} paid online (Razorpay payment {})", order.getId(), paymentId);
  }

  private Order lockOwned(Long orderId, User buyer) {
    return orders.findByIdForUpdate(orderId).filter(o -> o.getBuyer().getId().equals(buyer.getId()))
      .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,"Order not found"));
  }

  private void requireEnabled() {
    if(!props.enabled()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,"Online payments are not set up yet — please choose cash on delivery");
  }
}
