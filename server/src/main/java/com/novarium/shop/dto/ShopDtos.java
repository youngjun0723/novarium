package com.novarium.shop.dto;

import com.novarium.item.domain.Item;
import com.novarium.item.domain.ItemTheme;
import com.novarium.item.domain.ItemType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 상점 API (docs/04 상점) */
public final class ShopDtos {

  private ShopDtos() {}

  /** 한 번에 1~99개 (요청 크기 검증. 밸런스 수치가 아니라 yml에 두지 않는다 — 아이템당 999 상한은 DB CHECK가 기준) */
  public record PurchaseRequest(
      @NotBlank String itemCode, @NotNull @Min(1) @Max(99) Integer quantity) {}

  public record ItemResponse(
      String code,
      String name,
      ItemType type,
      int price,
      int healHp,
      int healMp,
      int magBonus,
      int reqLevel,
      int reqYear,
      int width,
      int height,
      ItemTheme theme) {

    public static ItemResponse of(Item i) {
      return new ItemResponse(
          i.getCode(),
          i.getName(),
          i.getType(),
          i.getPrice(),
          i.getHealHp(),
          i.getHealMp(),
          i.getMagBonus(),
          i.getReqLevel(),
          i.getReqYear(),
          i.getWidth(),
          i.getHeight(),
          i.getTheme());
    }
  }

  /**
   * @param quantity 이번에 산 개수
   * @param owned 산 뒤 가진 개수
   * @param stardust 남은 별가루
   */
  public record PurchaseResponse(String itemCode, int quantity, int owned, int stardust) {}
}
