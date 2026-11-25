package com.novarium.dorm.domain;

import java.util.Set;

/** 가구 하나를 놓은 자리. (x, y)는 왼쪽 위 칸, rotation은 0·90·180·270 */
public record Placement(String itemCode, int x, int y, int rotation) {

  static final Set<Integer> ROTATIONS = Set.of(0, 90, 180, 270);

  /** 회전을 반영한 차지 크기: 90·270도면 가로·세로가 바뀐다 */
  Size footprint(Size base) {
    return rotation % 180 == 0 ? base : new Size(base.height(), base.width());
  }
}
