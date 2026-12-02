package com.gaonsehhar.inventory;

import com.gaonsehhar.billing.PhoneNumbers;
import com.gaonsehhar.billing.RecipientResolver;
import com.gaonsehhar.notification.NotificationChannel;
import com.gaonsehhar.notification.NotificationDispatcher;
import com.gaonsehhar.product.Product;
import com.gaonsehhar.repository.ProductRepository;
import java.util.*;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reminds sellers (and the admin) when products run low:
 *  - instantly, when an order takes a product's stock below the threshold;
 *  - as a daily digest of everything below the threshold;
 *  - on demand from the admin API.
 */
@Service
public class LowStockAlertService {
  private static final Logger log=LoggerFactory.getLogger(LowStockAlertService.class);
  public record LowStockItem(Long productId, String name, int stock, String unit, String sellerName, String village) {}
  public record ReminderResult(int threshold, int lowStockProducts, int messagesSent, List<String> recipients) {}

  private final ProductRepository products;
  private final NotificationDispatcher dispatcher;
  private final RecipientResolver recipients;
  private final int threshold;
  private final String adminPhone;

  public LowStockAlertService(ProductRepository products, NotificationDispatcher dispatcher, RecipientResolver recipients,
      @Value("${app.alerts.low-stock-threshold:20}") int threshold, @Value("${app.alerts.admin-phone:}") String adminPhone) {
    this.products=products; this.dispatcher=dispatcher; this.recipients=recipients; this.threshold=threshold; this.adminPhone=adminPhone;
  }

  public int threshold(){return threshold;}

  /** True when this change moved stock from at/above the threshold to below it. */
  public static boolean crossedBelow(int previousStock, int currentStock, int threshold) {
    return previousStock>=threshold && currentStock<threshold;
  }

  @Transactional(readOnly=true)
  public List<LowStockItem> lowStock() {
    return products.findLowStock(threshold).stream().map(LowStockAlertService::item).toList();
  }

  @Async @Transactional(readOnly=true)
  public void afterOrder(Map<Long,Integer> quantities) {
    try {
      quantities.forEach((productId,ordered) -> products.findById(productId).ifPresent(p -> {
        if(crossedBelow(p.getStock()+ordered,p.getStock(),threshold)) {
          String text="GaonSeGhar stock alert: "+p.getName()+" has only "+p.getStock()+" "+p.getUnit()
            +" left (below "+threshold+"). Please restock soon.";
          notify(Set.of(Optional.ofNullable(p.getSeller().getPhone()).orElse(""),adminPhone),text);
        }
      }));
    } catch(Exception e) { log.warn("Low-stock check failed: {}", e.getMessage()); }
  }

  @Scheduled(cron="${app.alerts.low-stock-cron:0 0 9 * * *}", zone="Asia/Kolkata")
  public void dailyDigest() {
    try { remindAll(); } catch(Exception e) { log.warn("Daily low-stock reminder failed: {}", e.getMessage()); }
  }

  /** Sends one reminder per seller listing their low products, plus a full digest to the admin. */
  @Transactional(readOnly=true)
  public ReminderResult remindAll() {
    List<Product> low=products.findLowStock(threshold);
    if(low.isEmpty()) return new ReminderResult(threshold,0,0,List.of());
    Map<String,List<Product>> bySellerPhone=new LinkedHashMap<>();
    for(Product p:low) bySellerPhone.computeIfAbsent(Optional.ofNullable(p.getSeller().getPhone()).orElse(""),k -> new ArrayList<>()).add(p);
    Map<String,String> messages=new LinkedHashMap<>();
    bySellerPhone.forEach((phone,items) -> addMessage(messages,phone,digest(items)));
    addMessage(messages,adminPhone,digest(low));
    int sent=0;
    for(var entry:messages.entrySet()) if(dispatcher.send(NotificationChannel.SMS,entry.getKey(),entry.getValue()).delivered()) sent++;
    return new ReminderResult(threshold,low.size(),sent,messages.keySet().stream().map(PhoneNumbers::mask).toList());
  }

  /** Resolves the recipient (test-number override applies) and keeps one message per number — the longest digest wins. */
  private void addMessage(Map<String,String> messages, String phone, String text) {
    String to=recipients.resolve(phone);
    if(to!=null) messages.merge(to,text,(a,b) -> a.length()>=b.length() ? a : b);
  }

  private void notify(Set<String> phones, String text) {
    phones.stream().map(recipients::resolve).filter(Objects::nonNull).distinct()
      .forEach(to -> log.info("Low-stock alert -> {} [{}]", PhoneNumbers.mask(to), dispatcher.send(NotificationChannel.SMS,to,text).delivered()));
  }

  private String digest(List<Product> items) {
    String lines=items.stream().limit(8).map(p -> "- "+p.getName()+": "+p.getStock()+" "+p.getUnit()).collect(Collectors.joining("\n"));
    String more=items.size()>8 ? "\n+ "+(items.size()-8)+" more" : "";
    return "GaonSeGhar low-stock reminder ("+items.size()+" item(s) below "+threshold+"):\n"+lines+more+"\nPlease restock soon.";
  }

  private static LowStockItem item(Product p) {
    return new LowStockItem(p.getId(),p.getName(),p.getStock(),p.getUnit(),p.getSeller().getName(),p.getVillage());
  }
}
