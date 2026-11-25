package com.novarium.dorm.domain;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 방 배치 검증 (docs/03 §8). Spring·DB 없이 배치·가구 크기·보유 수만 받아 판정한다.
 *
 * <p>확인 순서: 가구인가·회전 → 범위(OUT_OF_BOUNDS) → 겹침(OVERLAP) → 보유 수량(ITEM_NOT_OWNED). 앞의 둘은 배치 하나만 보면 알 수
 * 있고, 겹침·보유는 전체를 봐야 한다. 실패하면 details의 index로 몇 번째 배치인지 알려 준다.
 */
public final class DormLayout {

  private DormLayout() {}

  public static void validate(
      int roomWidth,
      int roomHeight,
      List<Placement> placements,
      Map<String, Size> furniture,
      Map<String, Integer> owned) {
    for (int i = 0; i < placements.size(); i++) {
      Placement p = placements.get(i);
      Size base = furniture.get(p.itemCode());
      if (base == null) {
        throw new BusinessException(
            ErrorCode.NOT_FURNITURE, Map.of("index", i, "itemCode", String.valueOf(p.itemCode())));
      }
      if (!Placement.ROTATIONS.contains(p.rotation())) {
        throw new BusinessException(
            ErrorCode.BAD_REQUEST, Map.of("index", i, "rotation", p.rotation()));
      }
      Size f = p.footprint(base);
      // 더하지 않고 빼서 비교한다: x + 너비는 아주 큰 x에서 int가 넘쳐 음수가 된다 (리뷰 반영)
      if (p.x() < 0
          || p.y() < 0
          || p.x() > roomWidth - f.width()
          || p.y() > roomHeight - f.height()) {
        throw new BusinessException(ErrorCode.OUT_OF_BOUNDS, Map.of("index", i));
      }
    }

    // 칸마다 누가 차지했나 (위 검사로 모두 방 안이다)
    int[] taken = new int[roomWidth * roomHeight];
    for (int i = 0; i < placements.size(); i++) {
      Placement p = placements.get(i);
      Size f = p.footprint(furniture.get(p.itemCode()));
      for (int dy = 0; dy < f.height(); dy++) {
        for (int dx = 0; dx < f.width(); dx++) {
          int cell = (p.y() + dy) * roomWidth + (p.x() + dx);
          if (taken[cell] != 0) {
            throw new BusinessException(
                ErrorCode.OVERLAP, Map.of("index", i, "with", taken[cell] - 1));
          }
          taken[cell] = i + 1;
        }
      }
    }

    // 종류마다 놓은 수 ≤ 가진 수 (코드 순으로 확인해 에러가 항상 같게)
    Map<String, Integer> placed = new TreeMap<>();
    for (Placement p : placements) placed.merge(p.itemCode(), 1, Integer::sum);
    Map<String, Integer> have = new HashMap<>(owned);
    for (Map.Entry<String, Integer> e : placed.entrySet()) {
      int own = have.getOrDefault(e.getKey(), 0);
      if (e.getValue() > own) {
        throw new BusinessException(
            ErrorCode.ITEM_NOT_OWNED,
            Map.of("itemCode", e.getKey(), "owned", own, "placed", e.getValue()));
      }
    }
  }
}
