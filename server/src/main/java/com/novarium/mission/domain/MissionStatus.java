package com.novarium.mission.domain;

/** 학생에게 보이는 미션 상태. DB에는 IN_PROGRESS·COMPLETED만 저장하고 나머지는 계산한다 */
public enum MissionStatus {
  /** 앞 미션을 아직 끝내지 않았다 */
  LOCKED,
  /** 수락할 수 있다 */
  AVAILABLE,
  /** 수락했고 조건을 채우는 중 */
  IN_PROGRESS,
  /** 조건을 채웠다. NPC에게 보고하면 보상 */
  REPORTABLE,
  /** 보상까지 받았다 */
  COMPLETED
}
