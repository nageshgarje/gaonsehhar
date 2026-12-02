package com.gaonsehhar.billing;

public enum DeliveryStatus {
  /** Bill generated, SMS not attempted yet. */
  PENDING,
  /** Accepted by the SMS provider. */
  SENT,
  /** No SMS provider configured — message written to the application log only. */
  LOGGED,
  FAILED,
  /** No valid mobile number to send to. */
  SKIPPED
}
