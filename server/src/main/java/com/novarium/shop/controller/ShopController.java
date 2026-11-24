package com.novarium.shop.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.shop.dto.ShopDtos.ItemResponse;
import com.novarium.shop.dto.ShopDtos.PurchaseRequest;
import com.novarium.shop.dto.ShopDtos.PurchaseResponse;
import com.novarium.shop.service.ShopService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/shops")
public class ShopController {

  private final ShopService shopService;

  public ShopController(ShopService shopService) {
    this.shopService = shopService;
  }

  @GetMapping("/{shopCode}/items")
  public List<ItemResponse> items(@PathVariable String shopCode) {
    return shopService.items(shopCode);
  }

  @PostMapping("/{shopCode}/purchase")
  public PurchaseResponse purchase(
      @CurrentAccountId Long accountId,
      @PathVariable String shopCode,
      @Valid @RequestBody PurchaseRequest request) {
    return shopService.purchase(accountId, shopCode, request.itemCode(), request.quantity());
  }
}
