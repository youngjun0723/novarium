package com.novarium.exam.domain;

import com.novarium.mission.domain.MissionStatus;

/** 진급 시험 응시 조건 (docs/03 §5.3, 순수 함수). 1학년 → 2학년 시험만 (3학년 이상은 후속) */
public final class ExamEligibility {

  /** OK가 아니면 400 EXAM_NOT_AVAILABLE의 details.reason */
  public enum Reason {
    OK,
    /** 이미 2학년 */
    YEAR,
    /** 1학년 레벨 상한(Lv10)에 아직 못 닿음 */
    LEVEL,
    /** 메인 미션 "진급 시험"을 받지 않았음 (또는 아직 잠김) */
    MISSION,
    /** 이미 시험을 통과했고 보고만 남음 */
    PASSED
  }

  private ExamEligibility() {}

  /**
   * @param firstYearCap 1학년 레벨 상한 (game-balance.yml balance.growth.first-year-cap)
   * @param examMission 메인 미션 M_EXAM의 상태
   */
  public static Reason check(int year, int level, int firstYearCap, MissionStatus examMission) {
    if (year >= 2) return Reason.YEAR;
    if (level < firstYearCap) return Reason.LEVEL;
    return switch (examMission) {
      case IN_PROGRESS -> Reason.OK;
      case REPORTABLE -> Reason.PASSED;
      // 1학년인데 완료는 데이터가 깨진 경우지만, 다시 볼 이유가 없으니 PASSED로 거절
      case COMPLETED -> Reason.PASSED;
      case LOCKED, AVAILABLE -> Reason.MISSION;
    };
  }
}
