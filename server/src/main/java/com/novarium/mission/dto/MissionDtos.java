package com.novarium.mission.dto;

import com.novarium.mission.domain.Mission;
import com.novarium.mission.domain.MissionStatus;
import com.novarium.mission.domain.MissionType;
import java.util.List;

/** 미션 API 응답 (docs/04 미션) */
public final class MissionDtos {

  private MissionDtos() {}

  public record RewardItemResponse(String itemCode, int quantity) {}

  public record RewardResponse(
      int exp, int stardust, int credits, boolean promote, List<RewardItemResponse> items) {

    public static RewardResponse of(Mission m) {
      return new RewardResponse(
          m.getRewardExp(),
          m.getRewardStardust(),
          m.getRewardCredits(),
          m.isRewardPromote(),
          m.getRewardItems().stream()
              .map(i -> new RewardItemResponse(i.itemCode(), i.quantity()))
              .toList());
    }
  }

  /**
   * @param progress 수락 전에는 0
   * @param target 조건 대상 (뜻은 type마다 다름: TALK=NPC 코드, KILL=HOME_FIELD 등)
   */
  public record MissionResponse(
      String code,
      int seq,
      String npcCode,
      MissionType type,
      String target,
      MissionStatus status,
      int progress,
      int count,
      RewardResponse reward) {}

  /** 보고 결과: 받은 보상과 바뀐 학생 수치 */
  public record ReportResponse(
      MissionResponse mission,
      int levelsGained,
      int level,
      int exp,
      int schoolYear,
      int stardust,
      int credits) {}
}
