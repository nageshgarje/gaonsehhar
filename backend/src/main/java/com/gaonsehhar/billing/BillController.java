package com.gaonsehhar.billing;

import com.gaonsehhar.billing.BillDtos.BillResponse;
import com.gaonsehhar.user.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/orders/{orderId}/bill","/api/v1/orders/{orderId}/bill"})
public class BillController {
  private final BillingService billing;
  public BillController(BillingService billing){this.billing=billing;}

  @GetMapping public BillResponse view(@PathVariable Long orderId, @AuthenticationPrincipal User user){return billing.view(orderId,user);}
  @PostMapping("/send") public BillResponse resend(@PathVariable Long orderId, @AuthenticationPrincipal User user){return billing.resend(orderId,user);}
}
