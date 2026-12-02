package com.gaonsehhar.billing;

import com.gaonsehhar.billing.BillDtos.BillLine;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Builds the plain-text bill sent by SMS. Uses "Rs." rather than the rupee sign so it stays in the GSM charset. */
public final class BillFormatter {
  private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a",Locale.ENGLISH).withZone(ZoneId.of("Asia/Kolkata"));
  private static final int MAX_LINES=6;
  private BillFormatter(){}

  /** Indian rupee format with lakh/crore grouping (Rs.1,23,456.50). Shows paise only when present. */
  public static String money(BigDecimal value) {
    BigDecimal v=value.setScale(2,java.math.RoundingMode.HALF_UP);
    String sign=v.signum()<0 ? "-" : "";
    String[] parts=v.abs().toPlainString().split("\\.");
    String whole=parts[0], paise=parts[1];
    StringBuilder grouped=new StringBuilder();
    if(whole.length()>3) {
      String head=whole.substring(0,whole.length()-3);
      for(int i=0;i<head.length();i++) {
        if(i>0 && (head.length()-i)%2==0) grouped.append(',');
        grouped.append(head.charAt(i));
      }
      grouped.append(',').append(whole.substring(whole.length()-3));
    } else grouped.append(whole);
    return "Rs."+sign+grouped+("00".equals(paise) ? "" : "."+paise);
  }

  public static String sms(String billNumber, Long orderId, Instant issuedAt, String customerName, List<BillLine> lines,
      BigDecimal deliveryFee, BigDecimal total, String paymentMethod, String paymentStatus) {
    StringBuilder text=new StringBuilder()
      .append("GaonSeGhar Bill ").append(billNumber).append('\n')
      .append("Order #").append(orderId).append(" | ").append(DATE.format(issuedAt)).append('\n')
      .append("Dear ").append(customerName).append(",\n");
    lines.stream().limit(MAX_LINES).forEach(l -> text.append("- ").append(l.productName()).append(' ')
      .append(l.quantity()).append(' ').append(l.unit()).append(" x ").append(money(l.unitPrice()))
      .append(" = ").append(money(l.amount())).append('\n'));
    if(lines.size()>MAX_LINES) text.append("+ ").append(lines.size()-MAX_LINES).append(" more item(s)\n");
    if(deliveryFee!=null) text.append("Delivery: ").append(deliveryFee.signum()==0 ? "FREE" : money(deliveryFee)).append('\n');
    return text.append("TOTAL: ").append(money(total)).append(" (")
      .append("COD".equals(paymentMethod) ? "Cash on delivery" : "RAZORPAY".equals(paymentMethod) ? "Paid online" : paymentMethod).append(", ").append(paymentStatus).append(")\n")
      .append("Thank you for buying village-direct!").toString();
  }
}
