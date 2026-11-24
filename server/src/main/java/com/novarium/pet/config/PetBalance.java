package com.novarium.pet.config;

import com.novarium.pet.domain.PetRule;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 펫 수치 (game-balance.yml의 balance.pet.*). PetRule 생성자가 값을 검증하므로 잘못된 값이면 서버 시작 때 실패한다. 상한은 V8의 CHECK
 * 제약과 맞물려 있다.
 */
@ConfigurationProperties("balance")
public record PetBalance(PetRule pet) {

  public PetBalance {
    if (pet == null) throw new IllegalStateException("game-balance.yml balance.pet이 없습니다");
  }
}
