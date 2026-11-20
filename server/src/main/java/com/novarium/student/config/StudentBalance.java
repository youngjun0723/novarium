package com.novarium.student.config;

import com.novarium.student.domain.Element;
import com.novarium.student.domain.EnergyRule;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 학생 수치 (game-balance.yml의 balance.student.*). 값을 바꿀 때는 docs/03-시스템설계.md §1도 같이 고친다.
 *
 * <p>잘못된 값은 첫 요청이 아니라 서버 시작 때 실패시킨다. 상한은 V2 마이그레이션의 CHECK 제약과 맞물려 있어서, 늘리려면 마이그레이션도 함께 바꿔야 한다.
 *
 * @param selectableElements 가입 때 고를 수 있는 원소 (MVP: FIRE, FROST)
 */
@ConfigurationProperties("balance.student")
public record StudentBalance(
    int initialStardust,
    int maxStardust,
    int initialEnergy,
    int maxEnergy,
    Duration energyRegenInterval,
    List<Element> selectableElements) {

  /** V2__create_student.sql의 ck_student_energy, ck_student_stardust와 같은 값 */
  static final int DB_MAX_ENERGY = 100;

  static final int DB_MAX_STARDUST = 999_999;

  public StudentBalance {
    require(maxEnergy > 0 && maxEnergy <= DB_MAX_ENERGY, "max-energy는 1~" + DB_MAX_ENERGY);
    require(initialEnergy >= 0 && initialEnergy <= maxEnergy, "initial-energy는 0~max-energy");
    require(
        maxStardust > 0 && maxStardust <= DB_MAX_STARDUST, "max-stardust는 1~" + DB_MAX_STARDUST);
    require(
        initialStardust >= 0 && initialStardust <= maxStardust, "initial-stardust는 0~max-stardust");
    require(
        energyRegenInterval != null && energyRegenInterval.toMillis() >= 1,
        "energy-regen-interval은 1ms 이상");
    require(
        selectableElements != null && !selectableElements.isEmpty(),
        "selectable-elements가 비어 있습니다");
    selectableElements = List.copyOf(selectableElements);
  }

  public EnergyRule energyRule() {
    return new EnergyRule(maxEnergy, energyRegenInterval);
  }

  private static void require(boolean condition, String message) {
    if (!condition) {
      throw new IllegalStateException("game-balance.yml balance.student: " + message);
    }
  }
}
