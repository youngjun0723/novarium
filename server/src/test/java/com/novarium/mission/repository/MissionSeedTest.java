package com.novarium.mission.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.novarium.common.event.GameEvent.BattleWon;
import com.novarium.mission.domain.Mission;
import com.novarium.mission.domain.MissionCondition;
import com.novarium.mission.domain.MissionType;
import com.novarium.student.domain.Element;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** Flyway 시드(V7)가 docs/03-시스템설계.md §9.1 표와 같은지 확인한다. 문서를 고치면 이 표도 같이 고친다. */
@SpringBootTest
@Transactional
class MissionSeedTest {

  @Autowired MissionRepository missions;

  @ParameterizedTest(name = "{1} {0}")
  @CsvSource(
      nullValues = "-",
      value = {
        // code, seq, type, target, count, exp, stardust, credits, promote, items
        "M_WELCOME,       1, TALK,   principal,           1,  0,   0, 3, false, HP_POTION:3",
        "M_FIRST_LESSON,  2, LESSON, -,                   1, 20,   0, 0, false, STAFF_APPRENTICE:1",
        "M_SCOUT,         3, KILL,   HOME_FIELD,          5,  0,  50, 3, false, -",
        "M_OTHER_ELEMENT, 4, LEARN,  OTHER_ELEMENT_TIER1, 1,  0,   0, 3, false, MP_POTION:2",
        "M_PET,           5, HATCH,  -,                   1, 30,   0, 0, false, PET_FOOD:3",
        "M_TRAINING,      6, WIN,    WITH_PET,           10,  0, 100, 3, false, -",
        "M_EXAM,          7, EXAM,   -,                   1,  0,   0, 5, true,  -"
      })
  void 메인_미션_7개(
      String code,
      int seq,
      MissionType type,
      String target,
      int count,
      int exp,
      int stardust,
      int credits,
      boolean promote,
      String items) {
    Mission m = missions.findById(code).orElseThrow();

    assertThat(m.getSeq()).isEqualTo(seq);
    assertThat(m.getNpcCode()).isEqualTo("principal");
    assertThat(m.getType()).isEqualTo(type);
    assertThat(m.getTarget()).isEqualTo(target);
    assertThat(m.getCount()).isEqualTo(count);
    assertThat(m.getRewardExp()).isEqualTo(exp);
    assertThat(m.getRewardStardust()).isEqualTo(stardust);
    assertThat(m.getRewardCredits()).isEqualTo(credits);
    assertThat(m.isRewardPromote()).isEqualTo(promote);
    List<String> expected = items == null ? List.of() : Arrays.asList(items.split(";"));
    assertThat(m.getRewardItems())
        .extracting(i -> i.itemCode() + ":" + i.quantity())
        .containsExactlyElementsOf(expected);
  }

  @Test
  void 미션은_7개이고_seq_순서로_읽힌다() {
    assertThat(missions.findAllByOrderBySeq())
        .extracting(Mission::getCode)
        .containsExactly(
            "M_WELCOME",
            "M_FIRST_LESSON",
            "M_SCOUT",
            "M_OTHER_ELEMENT",
            "M_PET",
            "M_TRAINING",
            "M_EXAM");
  }

  @Test
  void 시드의_target은_모두_판정기가_아는_값이다() {
    // 알 수 없는 target이면 counts가 IllegalStateException을 던진다
    for (Mission m : missions.findAll()) {
      assertThatCode(() ->
              MissionCondition.counts(
                  m.getType(), m.getTarget(), new BattleWon(1L, true), Element.FIRE))
          .as(m.getCode())
          .doesNotThrowAnyException();
    }
  }
}
