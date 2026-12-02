package com.gaonsehhar.billing;

import com.gaonsehhar.events.OrderPlacedEvent;
import com.gaonsehhar.events.PaymentReceivedEvent;
import com.gaonsehhar.inventory.LowStockAlertService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** After an order commits: generate its bill right away, then send the SMS and check stock levels in the background. */
@Component
public class OrderPlacedListener {
  private static final Logger log=LoggerFactory.getLogger(OrderPlacedListener.class);
  private final BillingService billing;
  private final BillSmsJob smsJob;
  private final LowStockAlertService stockAlerts;

  public OrderPlacedListener(BillingService billing, BillSmsJob smsJob, LowStockAlertService stockAlerts) {
    this.billing=billing; this.smsJob=smsJob; this.stockAlerts=stockAlerts;
  }

  @TransactionalEventListener(phase=TransactionPhase.AFTER_COMMIT)
  public void onOrderPlaced(OrderPlacedEvent event) {
    try {
      Long billId=billing.issue(event.orderId());
      if(event.sendBill()) smsJob.send(billId);
    }
    catch(Exception e) { log.warn("Could not issue bill for order {}: {}", event.orderId(), e.getMessage()); }
    stockAlerts.afterOrder(event.quantities());
  }

  /** Online orders: send the bill once the payment is confirmed, so the SMS shows it as paid. */
  @TransactionalEventListener(phase=TransactionPhase.AFTER_COMMIT)
  public void onPaymentReceived(PaymentReceivedEvent event) {
    try { smsJob.send(billing.issue(event.orderId())); }
    catch(Exception e) { log.warn("Could not send paid bill for order {}: {}", event.orderId(), e.getMessage()); }
  }

  @Component
  public static class BillSmsJob {
    private final BillingService billing;
    public BillSmsJob(BillingService billing){this.billing=billing;}
    @Async public void send(Long billId) {
      try { billing.send(billId); }
      catch(Exception e) { log.warn("Bill SMS failed for bill {}: {}", billId, e.getMessage()); }
    }
  }
}
