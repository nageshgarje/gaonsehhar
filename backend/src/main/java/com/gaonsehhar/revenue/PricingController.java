package com.gaonsehhar.revenue;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PricingController {
  private final PricingPolicy pricing;
  public PricingController(PricingPolicy pricing){this.pricing=pricing;}
  @GetMapping({"/api/pricing","/api/v1/pricing"}) public PricingPolicy.PublicPricing pricing(){return pricing.publicPricing();}
}
