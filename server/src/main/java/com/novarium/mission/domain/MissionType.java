package com.novarium.mission.domain;

/** 미션 완료 조건의 종류 (docs/03 §9.1). V7 ck_mission_type과 같은 목록 */
public enum MissionType {
  /** NPC와 대화 (target = NPC 코드) */
  TALK,
  /** 수업 결과 내기 */
  LESSON,
  /** 마법 습득 (target = OTHER_ELEMENT_TIER1) */
  LEARN,
  /** 몬스터 처치 (target = HOME_FIELD) */
  KILL,
  /** 전투 승리 (target = WITH_PET) */
  WIN,
  /** 펫 부화 */
  HATCH,
  /** 진급 시험 통과 */
  EXAM
}
