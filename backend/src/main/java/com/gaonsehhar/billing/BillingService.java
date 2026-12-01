package com.gaonsehhar.billing;

import com.gaonsehhar.billing.BillDtos.*;
import com.gaonsehhar.common.ApiException;
import com.gaonsehhar.notification.NotificationChannel;
import com.gaonsehhar.notification.NotificationDispatcher;
import com.gaonsehhar.notification.NotificationResult;
import com.gaonsehhar.order.Order;
import com.gaonsehhar.repository.BillRepository;
import com.gaonsehhar.repository.OrderRepository;
import com.gaonsehhar.user.Role;
import com.gaonsehhar.user.User;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BillingService {
  private static final Logger log=LoggerFactory.getLogger(BillingService.class);
  private final BillRepository bills;
  private final OrderRepository orders;
  private final NotificationDispatcher dispatcher;
  private final RecipientResolver recipients;

  public BillingService(BillRepository bills, OrderRepository orders, NotificationDispatcher dispatcher, RecipientResolver recipients) {
    this.bills=bills; this.orders=orders; this.dispatcher=dispatcher; this.recipients=recipients;
  }

  /** Creates the bill for an order if it does not exist yet. Runs in its own transaction (called after the order commits). */
  @Transactional(propagation=Propagation.REQUIRES_NEW)
  public Long issue(Long orderId) {
    return bills.findByOrderId(orderId).orElseGet(() -> bills.save(new Bill(order(orderId)))).getId();
  }

  /** Sends (or re-sends) the bill by SMS and records the outcome on the bill. */
  @Transactional
  public BillResponse send(Long billId) {
    Bill bill=bills.findById(billId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,"Bill not found"));
    deliver(bill);
    return toResponse(bill);
  }

  @Transactional
  public BillResponse view(Long orderId, User user) {
    return toResponse(billFor(orderId,user));
  }

  @Transactional
  public BillResponse resend(Long orderId, User user) {
    Bill bill=billFor(orderId,user);
    deliver(bill);
    return toResponse(bill);
  }

  private Bill billFor(Long orderId, User user) {
    Order order=user.getRole()==Role.ADMIN ? order(orderId)
      : orders.findByIdAndBuyerId(orderId,user.getId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,"Order not found"));
    return bills.findByOrderId(orderId).orElseGet(() -> {
      try { return bills.saveAndFlush(new Bill(order)); }
      catch(DataIntegrityViolationException raced) { return bills.findByOrderId(orderId).orElseThrow(() -> raced); }
    });
  }

  private void deliver(Bill bill) {
    Order order=bill.getOrder();
    String to=recipients.resolve(order.getDeliveryPhone());
    if(to==null) {
      bill.recordDelivery(null,DeliveryStatus.SKIPPED,null,"No valid mobile number on the order");
      return;
    }
    BillResponse view=toResponse(bill);
    String text=BillFormatter.sms(view.billNumber(),view.orderId(),view.issuedAt(),view.customerName(),view.items(),view.deliveryFee(),view.total(),view.paymentMethod(),view.paymentStatus());
    NotificationResult result=dispatcher.send(NotificationChannel.SMS,to,text);
    if(dispatcher.hasSender(NotificationChannel.WHATSAPP)) dispatcher.send(NotificationChannel.WHATSAPP,to,text);
    DeliveryStatus status=!result.delivered() ? DeliveryStatus.FAILED
      : NotificationDispatcher.LOG_ONLY.equals(result.providerReference()) ? DeliveryStatus.LOGGED : DeliveryStatus.SENT;
    bill.recordDelivery(to,status,result.providerReference(),result.error());
    log.info("Bill {} for order {} -> {} [{}]", bill.getBillNumber(), order.getId(), PhoneNumbers.mask(to), status);
  }

  private Order order(Long orderId) {
    return orders.findById(orderId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,"Order not found"));
  }

  BillResponse toResponse(Bill bill) {
    Order order=bill.getOrder();
    List<BillLine> lines=order.getItems().stream().map(i -> new BillLine(i.getProductName(),i.getQuantity(),i.getProduct().getUnit(),
      i.getUnitPrice(),i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))).toList();
    return new BillResponse(bill.getBillNumber(),order.getId(),bill.getIssuedAt(),order.getDeliveryName(),order.getDeliveryPhone(),
      order.getDeliveryAddress(),order.getPaymentMethod().name(),order.getPaymentStatus().name(),lines,order.getSubtotal(),order.getDeliveryFee(),bill.getTotal(),
      new SmsDelivery(bill.getSmsStatus(),PhoneNumbers.mask(bill.getRecipientPhone()),bill.getSmsSentAt(),bill.getSmsError()));
  }
}
