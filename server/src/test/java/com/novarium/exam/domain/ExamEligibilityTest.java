package com.novarium.exam.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.novarium.exam.domain.ExamEligibility.Reason;
import com.novarium.mission.domain.MissionStatus;
import org.junit.jupiter.api.Test;

/** 진급 시험 응시 조건 (docs/03 §5.3): 1학년, Lv10, 메인 미션 "진급 시험" 진행 중 */
class ExamEligibilityTest {

  static final int CAP = 10;

  @Test
  void 조건을_모두_채우면_응시할_수_있다() {
    assertThat(ExamEligibility.check(1, 10, CAP, MissionStatus.IN_PROGRESS)).isEqualTo(Reason.OK);
  }

  @Test
  void 이미_2학년이면_YEAR() {
    assertThat(ExamEligibility.check(2, 12, CAP, MissionStatus.COMPLETED)).isEqualTo(Reason.YEAR);
  }

  @Test
  void Lv10_미만이면_LEVEL() {
    assertThat(ExamEligibility.check(1, 9, CAP, MissionStatus.IN_PROGRESS)).isEqualTo(Reason.LEVEL);
  }

  @Test
  void 미션을_받지_않았거나_잠겨_있으면_MISSION() {
    assertThat(ExamEligibility.check(1, 10, CAP, MissionStatus.AVAILABLE))
        .isEqualTo(Reason.MISSION);
    assertThat(ExamEligibility.check(1, 10, CAP, MissionStatus.LOCKED)).isEqualTo(Reason.MISSION);
  }

  @Test
  void 이미_통과해_보고만_남았으면_PASSED() {
    assertThat(ExamEligibility.check(1, 10, CAP, MissionStatus.REPORTABLE))
        .isEqualTo(Reason.PASSED);
  }

  @Test
  void 학년을_가장_먼저_본다() {
    // 2학년인데 미션 상태가 이상해도 "이미 진급함"이 가장 알기 쉬운 이유
    assertThat(ExamEligibility.check(2, 1, CAP, MissionStatus.LOCKED)).isEqualTo(Reason.YEAR);
  }
}
