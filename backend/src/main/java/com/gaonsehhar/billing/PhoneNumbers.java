package com.gaonsehhar.billing;

/** Helpers for Indian mobile numbers. Internally numbers are kept as 10 national digits. */
public final class PhoneNumbers {
  private PhoneNumbers(){}

  /** Returns the 10-digit national number, or null when the input is not a valid Indian mobile number. */
  public static String normalize(String raw) {
    if(raw==null) return null;
    String digits=raw.replaceAll("\\D","");
    if(digits.length()==12 && digits.startsWith("91")) digits=digits.substring(2);
    if(digits.length()==11 && digits.startsWith("0")) digits=digits.substring(1);
    return digits.matches("[6-9]\\d{9}") ? digits : null;
  }

  public static String e164(String raw) {
    String n=normalize(raw);
    return n==null ? raw : "+91"+n;
  }

  /** e.g. ******6780 — used in API responses and logs so full numbers are not exposed. */
  public static String mask(String raw) {
    if(raw==null || raw.length()<4) return raw;
    return "*".repeat(raw.length()-4)+raw.substring(raw.length()-4);
  }
}
