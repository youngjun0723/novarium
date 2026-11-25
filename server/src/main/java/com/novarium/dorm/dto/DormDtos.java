package com.novarium.dorm.dto;

import com.novarium.dorm.domain.Placement;
import com.novarium.item.domain.ItemTheme;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 기숙사 API (docs/04 기숙사) */
public final class DormDtos {

  private DormDtos() {}

  /**
   * 배치 전체 저장. placements는 최대 60개 — 밸런스 수치가 아니라 요청 크기 제한이다. V13 CHECK가 허용하는 가장 큰 방(10×6)의 칸 수라
   * balance.dorm을 줄여도 맞는 배치는 항상 이 안에 들고, 실제 판정(범위·겹침)은 DormLayout이 한다.
   */
  public record SaveRequest(
      @NotNull @PositiveOrZero Long version,
      @NotNull @Size(max = 60) List<@Valid @NotNull PlacementBody> placements) {

    public List<Placement> toPlacements() {
      return placements.stream().map(PlacementBody::toPlacement).toList();
    }
  }

  public record PlacementBody(
      @NotBlank String itemCode,
      @NotNull Integer x,
      @NotNull Integer y,
      @NotNull Integer rotation) {

    Placement toPlacement() {
      return new Placement(itemCode, x, y, rotation);
    }
  }

  /** 놓인 가구. width·height는 회전 0도 기준 크기 (클라이언트가 rotation으로 돌린다) */
  public record PlacementView(
      String itemCode, String name, int x, int y, int rotation, int width, int height) {}

  /** 가진 가구 (가방에 있는 개수와 그중 방에 놓은 개수) */
  public record FurnitureView(
      String itemCode,
      String name,
      int width,
      int height,
      ItemTheme theme,
      int owned,
      int placed) {}

  public record RoomResponse(
      int width,
      int height,
      long version,
      List<PlacementView> placements,
      List<FurnitureView> furniture) {}
}
