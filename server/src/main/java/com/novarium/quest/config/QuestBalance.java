package com.novarium.quest.config;

import com.novarium.quest.domain.QuestType;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 일일 퀘스트 수치 (game-balance.yml balance.quest, docs/03 §9.2). 잘못된 값이면 서버 시작 때 실패한다 */
@ConfigurationProperties("balance.quest")
public record QuestBalance(
    int perDay,
    Map<QuestType, Integer> targets,
    int rewardStardust,
    int rewardCredits,
    int bonusStardust,
    int dayResetHour,
    String zone) {

  public QuestBalance {
    ZoneId.of(Objects.requireNonNull(zone, "zone"));
    Objects.requireNonNull(targets, "targets");
    if (perDay < 1 || perDay > QuestType.values().length) {
      throw new IllegalStateException("balance.quest.per-day는 1~" + QuestType.values().length);
    }
    for (QuestType t : QuestType.values()) {
      Integer target = targets.get(t);
      // V12 ck_daily_quest_progress: target >= 1
      if (target == null || target < 1) {
        throw new IllegalStateException("balance.quest.targets." + t + "는 1 이상이어야 합니다");
      }
    }
    if (rewardStardust < 0 || rewardCredits < 0 || bonusStardust < 0) {
      throw new IllegalStateException("balance.quest 보상은 음수일 수 없습니다");
    }
    if (dayResetHour < 0 || dayResetHour > 23) {
      throw new IllegalStateException("balance.quest.day-reset-hour는 0~23");
    }
    targets = Map.copyOf(targets);
  }

  public int target(QuestType type) {
    return targets.get(type);
  }

  /** now가 속한 '하루' (zone 기준 dayResetHour에 바뀜) */
  public LocalDate dayOf(Instant now) {
    return now.atZone(ZoneId.of(zone)).minusHours(dayResetHour).toLocalDate();
  }
}
