package com.novarium.quest.dto;

import com.novarium.quest.domain.DailyQuest;
import com.novarium.quest.domain.QuestType;
import java.time.LocalDate;
import java.util.List;

/** 일일 퀘스트 API (docs/04) */
public final class QuestDtos {

  private QuestDtos() {}

  public record QuestView(Long id, QuestType type, int target, int progress, boolean claimed) {
    public static QuestView of(DailyQuest q) {
      return new QuestView(q.getId(), q.getType(), q.getTarget(), q.getProgress(), q.isClaimed());
    }
  }

  /** 퀘스트 하나를 받으면 주는 것 */
  public record Reward(int stardust, int credits) {}

  /**
   * @param day 04시 기준 '오늘'
   * @param bonusStardust 그날 퀘스트를 모두 받으면 추가로 주는 별가루
   */
  public record DailyResponse(
      LocalDate day,
      List<QuestView> quests,
      Reward reward,
      int bonusStardust,
      boolean allClaimed) {}

  /**
   * @param stardust 받은 뒤 별가루
   * @param credits 받은 뒤 학점
   * @param bonusStardust 이번 수령으로 그날 퀘스트를 모두 받아 함께 받은 보너스 (아니면 0)
   */
  public record ClaimResponse(QuestView quest, int stardust, int credits, int bonusStardust) {}
}
