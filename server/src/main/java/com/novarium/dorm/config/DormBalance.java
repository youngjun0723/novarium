package com.novarium.dorm.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 기숙사 방 크기 (game-balance.yml balance.dorm, docs/03 §8). DB 범위를 넘는 값이면 서버 시작 때 실패한다 */
@ConfigurationProperties("balance.dorm")
public record DormBalance(int width, int height) {

  /** V13 ck_placement_position: x 0~9, y 0~5 */
  static final int DB_MAX_WIDTH = 10;

  static final int DB_MAX_HEIGHT = 6;

  public DormBalance {
    if (width < 2 || width > DB_MAX_WIDTH || height < 2 || height > DB_MAX_HEIGHT) {
      throw new IllegalStateException(
          "balance.dorm은 2×2 ~ "
              + DB_MAX_WIDTH
              + "×"
              + DB_MAX_HEIGHT
              + " (넓히려면 V13 CHECK도 새 마이그레이션으로)");
    }
  }
}
