package com.gaonsehhar.payment.razorpay;

import com.gaonsehhar.payment.razorpay.RazorpayDtos.*;
import com.gaonsehhar.user.User;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
public class RazorpayController {
  private final RazorpayService razorpay;
  public RazorpayController(RazorpayService razorpay){this.razorpay=razorpay;}

  @GetMapping({"/api/payments/config","/api/v1/payments/config"})
  public PaymentConfig config(){return razorpay.config();}

  @PostMapping({"/api/orders/{id}/razorpay","/api/v1/orders/{id}/razorpay"})
  public CheckoutResponse checkout(@PathVariable Long id, @AuthenticationPrincipal User buyer){return razorpay.checkout(id,buyer);}

  @PostMapping({"/api/orders/{id}/razorpay/verify","/api/v1/orders/{id}/razorpay/verify"})
  public PaymentResult verify(@PathVariable Long id, @AuthenticationPrincipal User buyer, @Valid @RequestBody VerifyRequest request){return razorpay.verify(id,buyer,request);}

  /** Set this URL as the webhook in the Razorpay dashboard (events: payment.captured, order.paid). */
  @PostMapping({"/api/payments/razorpay/webhook","/api/v1/payments/razorpay/webhook"})
  public void webhook(@RequestBody String body, @RequestHeader(value="X-Razorpay-Signature",required=false) String signature){razorpay.webhook(body,signature);}
}
