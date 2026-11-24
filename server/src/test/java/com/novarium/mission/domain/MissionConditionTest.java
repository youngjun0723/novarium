package com.novarium.mission.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.novarium.battle.domain.Field;
import com.novarium.common.event.GameEvent.BattleWon;
import com.novarium.common.event.GameEvent.ExamPassed;
import com.novarium.common.event.GameEvent.LessonFinished;
import com.novarium.common.event.GameEvent.MonsterDefeated;
import com.novarium.common.event.GameEvent.NpcTalked;
import com.novarium.common.event.GameEvent.PetHatched;
import com.novarium.common.event.GameEvent.SpellLearned;
import com.novarium.student.domain.Element;
import org.junit.jupiter.api.Test;

/** 어떤 이벤트가 어떤 미션의 진행도를 올리는가 (docs/03 §9.1) */
class MissionConditionTest {

  static final Long ME = 1L;

  @Test
  void 대화는_목표_NPC와_한_것만_센다() {
    assertThat(
            MissionCondition.counts(
                MissionType.TALK, "principal", new NpcTalked(ME, "principal"), Element.FIRE))
        .isTrue();
    assertThat(
            MissionCondition.counts(
                MissionType.TALK, "principal", new NpcTalked(ME, "dorkan"), Element.FIRE))
        .isFalse();
  }

  @Test
  void 수업은_등급과_마법에_상관없이_한_번_끝내면_센다() {
    assertThat(
            MissionCondition.counts(
                MissionType.LESSON, null, new LessonFinished(ME, "FROST_1"), Element.FIRE))
        .isTrue();
  }

  @Test
  void 다른_원소_1단계_습득만_센다() {
    String target = MissionCondition.OTHER_ELEMENT_TIER1;
    assertThat(
            MissionCondition.counts(
                MissionType.LEARN,
                target,
                new SpellLearned(ME, "FROST_1", Element.FROST, 1),
                Element.FIRE))
        .isTrue();
    assertThat(
            MissionCondition.counts(
                MissionType.LEARN,
                target,
                new SpellLearned(ME, "FIRE_2", Element.FIRE, 2),
                Element.FIRE))
        .as("주 원소")
        .isFalse();
    assertThat(
            MissionCondition.counts(
                MissionType.LEARN,
                target,
                new SpellLearned(ME, "FROST_2", Element.FROST, 2),
                Element.FIRE))
        .as("2단계")
        .isFalse();
  }

  @Test
  void 처치는_출신_마을_들판_몬스터만_센다() {
    String target = MissionCondition.HOME_FIELD;
    assertThat(
            MissionCondition.counts(
                MissionType.KILL,
                target,
                new MonsterDefeated(ME, "EMBER_NEWT", Field.ASHWIND_PLAINS),
                Element.FIRE))
        .isTrue();
    assertThat(
            MissionCondition.counts(
                MissionType.KILL,
                target,
                new MonsterDefeated(ME, "SNOW_HARE", Field.FROSTMIST_SHORE),
                Element.FIRE))
        .isFalse();
    assertThat(
            MissionCondition.counts(
                MissionType.KILL,
                target,
                new MonsterDefeated(ME, "SNOW_HARE", Field.FROSTMIST_SHORE),
                Element.FROST))
        .isTrue();
  }

  @Test
  void 실전_훈련은_펫과_함께_이긴_전투만_센다() {
    String target = MissionCondition.WITH_PET;
    assertThat(
            MissionCondition.counts(MissionType.WIN, target, new BattleWon(ME, true), Element.FIRE))
        .isTrue();
    assertThat(
            MissionCondition.counts(
                MissionType.WIN, target, new BattleWon(ME, false), Element.FIRE))
        .isFalse();
  }

  @Test
  void 부화와_시험_통과() {
    assertThat(MissionCondition.counts(MissionType.HATCH, null, new PetHatched(ME), Element.FIRE))
        .isTrue();
    assertThat(MissionCondition.counts(MissionType.EXAM, null, new ExamPassed(ME), Element.FIRE))
        .isTrue();
  }

  @Test
  void 종류가_다른_이벤트는_세지_않는다() {
    assertThat(
            MissionCondition.counts(
                MissionType.KILL,
                MissionCondition.HOME_FIELD,
                new BattleWon(ME, true),
                Element.FIRE))
        .isFalse();
    assertThat(
            MissionCondition.counts(
                MissionType.TALK, "principal", new LessonFinished(ME, "FIRE_1"), Element.FIRE))
        .isFalse();
  }

  @Test
  void 알_수_없는_목표는_시드_실수이므로_바로_실패한다() {
    assertThatThrownBy(() ->
            MissionCondition.counts(
                MissionType.KILL,
                "SOMEWHERE",
                new MonsterDefeated(ME, "EMBER_NEWT", Field.ASHWIND_PLAINS),
                Element.FIRE))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 들판이_없는_전투의_처치는_세지_않고_터지지도_않는다() {
    assertThat(
            MissionCondition.counts(
                MissionType.KILL,
                MissionCondition.HOME_FIELD,
                new MonsterDefeated(ME, "GLACIER_BEAR", null),
                Element.FROST))
        .isFalse();
  }

  @Test
  void 수락_때_미리_채우는_양은_다른_원소_1단계_목표에만_해당한다() {
    assertThat(
            MissionCondition.alreadySatisfied(
                MissionType.LEARN, MissionCondition.OTHER_ELEMENT_TIER1, 1, 2))
        .as("필요량에서 자른다")
        .isEqualTo(1);
    assertThat(MissionCondition.alreadySatisfied(MissionType.LEARN, "SOMETHING_ELSE", 1, 2))
        .isZero();
    assertThat(
            MissionCondition.alreadySatisfied(MissionType.KILL, MissionCondition.HOME_FIELD, 5, 2))
        .isZero();
  }

  @Test
  void 출신_마을_들판() {
    assertThat(Field.homeOf(Element.FIRE)).contains(Field.ASHWIND_PLAINS);
    assertThat(Field.homeOf(Element.FROST)).contains(Field.FROSTMIST_SHORE);
    assertThat(Field.homeOf(Element.NATURE)).as("MVP 밖 원소").isEmpty();
  }
}
