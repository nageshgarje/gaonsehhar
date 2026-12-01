package com.gaonsehhar.billing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Decides which mobile number a message goes to. When app.notifications.test-phone is set (for testing),
 * every bill and reminder is redirected to that number instead of real customers/sellers.
 */
@Component
public class RecipientResolver {
  private static final Logger log=LoggerFactory.getLogger(RecipientResolver.class);
  private final String testPhone;

  public RecipientResolver(@Value("${app.notifications.test-phone:}") String testPhone) {
    this.testPhone=PhoneNumbers.normalize(testPhone);
    if(this.testPhone!=null) log.warn("Notification test mode: all SMS go to {}", PhoneNumbers.mask(this.testPhone));
  }

  /** @return 10-digit number to send to, or null when there is no valid number. */
  public String resolve(String intendedPhone) {
    return testPhone!=null ? testPhone : PhoneNumbers.normalize(intendedPhone);
  }

  public boolean testMode(){return testPhone!=null;}
}
