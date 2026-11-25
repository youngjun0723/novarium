package com.novarium.quest.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.novarium.battle.domain.Field;
import com.novarium.common.event.GameEvent.BattleWon;
import com.novarium.common.event.GameEvent.LessonFinished;
import com.novarium.common.event.GameEvent.MonsterDefeated;
import com.novarium.common.event.GameEvent.PetFed;
import com.novarium.common.event.GameEvent.Rested;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 일일 퀘스트 고르기·집계 (docs/03 §9.2) */
class DailyQuestsTest {

  static final LocalDate DAY = LocalDate.of(2026, 11, 25);

  @Test
  void 같은_학생_같은_날이면_언제_물어도_같은_3개() {
    assertThat(DailyQuests.pick(7L, DAY, 3)).isEqualTo(DailyQuests.pick(7L, DAY, 3));
  }

  @Test
  void 풀에서_서로_다른_3개를_풀_순서대로_고른다() {
    for (long id = 1; id <= 50; id++) {
      List<QuestType> picked = DailyQuests.pick(id, DAY, 3);
      assertThat(picked).hasSize(3).doesNotHaveDuplicates();
      assertThat(picked).isSortedAccordingTo(Enum::compareTo);
    }
  }

  @Test
  void 날마다_학생마다_조합이_달라진다() {
    Set<List<QuestType>> byDay = new HashSet<>();
    for (int d = 0; d < 30; d++) byDay.add(DailyQuests.pick(7L, DAY.plusDays(d), 3));
    assertThat(byDay).hasSizeGreaterThan(1);

    Set<List<QuestType>> byStudent = new HashSet<>();
    for (long id = 1; id <= 30; id++) byStudent.add(DailyQuests.pick(id, DAY, 3));
    assertThat(byStudent).hasSizeGreaterThan(1);
  }

  @Test
  void 풀_4종이_모두_나온다() {
    Set<QuestType> seen = new HashSet<>();
    for (long id = 1; id <= 50; id++) seen.addAll(DailyQuests.pick(id, DAY, 3));
    assertThat(seen).containsExactlyInAnyOrder(QuestType.values());
  }

  @Test
  void 이벤트가_어느_퀘스트에_세지는지() {
    assertThat(QuestType.BATTLE_WIN.counts(new BattleWon(1L, false))).isTrue();
    assertThat(QuestType.LESSON.counts(new LessonFinished(1L, "FIRE_1"))).isTrue();
    assertThat(QuestType.PET_FEED.counts(new PetFed(1L))).isTrue();
    assertThat(QuestType.REST.counts(new Rested(1L))).isTrue();
    // 처치 이벤트는 '전투 승리'가 아니다 (승리는 BattleWon 한 번)
    assertThat(QuestType.BATTLE_WIN.counts(new MonsterDefeated(1L, "X", Field.ASHWIND_PLAINS)))
        .isFalse();
    assertThat(QuestType.REST.counts(new PetFed(1L))).isFalse();
  }
}
