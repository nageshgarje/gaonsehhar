package com.gaonsehhar.revenue;

import com.gaonsehhar.revenue.EarningsDtos.PlatformEarnings;
import com.gaonsehhar.revenue.EarningsDtos.SellerEarnings;
import com.gaonsehhar.user.User;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
public class EarningsController {
  private final EarningsService earnings;
  public EarningsController(EarningsService earnings){this.earnings=earnings;}

  @GetMapping({"/api/admin/earnings","/api/v1/admin/earnings"}) @PreAuthorize("hasRole('ADMIN')")
  public PlatformEarnings platform(@RequestParam(defaultValue="30") int days){return earnings.platform(days);}

  @GetMapping({"/api/seller/earnings","/api/v1/seller/earnings"}) @PreAuthorize("hasRole('SELLER')")
  public SellerEarnings seller(@AuthenticationPrincipal User seller, @RequestParam(defaultValue="30") int days){return earnings.seller(seller,days);}
}
