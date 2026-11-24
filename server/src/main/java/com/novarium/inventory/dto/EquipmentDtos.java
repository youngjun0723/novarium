package com.novarium.inventory.dto;

/** 장비·소모품 API (docs/04) */
public final class EquipmentDtos {

  private EquipmentDtos() {}

  /** null이면 해제 */
  public record EquipRequest(String itemCode) {}

  /**
   * 전투 밖 소모품 사용 결과.
   *
   * @param left 남은 개수
   */
  public record UseResponse(
      String itemCode, int left, int hp, int mp, int hpHealed, int mpRestored) {}
}
