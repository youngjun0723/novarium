package com.novarium.battle.domain;

import com.novarium.student.domain.Element;
import java.util.Optional;

/** 몬스터가 나오는 들판 (docs/03-시스템설계.md §3.1). 클라이언트는 전투 시작 때 이 코드만 보낸다 */
public enum Field {
  /** 재바람 들판 (잿불 언덕) */
  ASHWIND_PLAINS,
  /** 얼음안개 물가 (서리호수 마을) */
  FROSTMIST_SHORE;

  /** 출신 마을의 들판 (불 → 잿불 언덕, 서리 → 서리호수). MVP 밖 원소는 아직 마을이 없다 */
  public static Optional<Field> homeOf(Element element) {
    return switch (element) {
      case FIRE -> Optional.of(ASHWIND_PLAINS);
      case FROST -> Optional.of(FROSTMIST_SHORE);
      case NATURE, STORM -> Optional.empty();
    };
  }
}
