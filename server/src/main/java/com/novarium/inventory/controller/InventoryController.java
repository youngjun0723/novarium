package com.novarium.inventory.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.inventory.dto.InventoryResponse;
import com.novarium.inventory.service.InventoryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

  private final InventoryService inventoryService;

  public InventoryController(InventoryService inventoryService) {
    this.inventoryService = inventoryService;
  }

  /** 내 인벤토리 (0개는 빼고, 아이템 코드 순) */
  @GetMapping
  public List<InventoryResponse> list(@CurrentAccountId Long accountId) {
    return inventoryService.list(accountId);
  }
}
