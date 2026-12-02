package com.gaonsehhar.inventory;

import com.gaonsehhar.inventory.LowStockAlertService.LowStockItem;
import com.gaonsehhar.inventory.LowStockAlertService.ReminderResult;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/admin/stock","/api/v1/admin/stock"})
@PreAuthorize("hasRole('ADMIN')")
public class AdminStockController {
  private final LowStockAlertService alerts;
  public AdminStockController(LowStockAlertService alerts){this.alerts=alerts;}

  @GetMapping("/low") public List<LowStockItem> low(){return alerts.lowStock();}
  @PostMapping("/low/remind") public ReminderResult remind(){return alerts.remindAll();}
}
