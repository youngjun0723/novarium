package com.novarium.mission.domain;

import com.novarium.battle.domain.Field;
import com.novarium.common.event.GameEvent;
import com.novarium.common.event.GameEvent.BattleWon;
import com.novarium.common.event.GameEvent.ExamPassed;
import com.novarium.common.event.GameEvent.LessonFinished;
import com.novarium.common.event.GameEvent.MonsterDefeated;
import com.novarium.common.event.GameEvent.NpcTalked;
import com.novarium.common.event.GameEvent.PetHatched;
import com.novarium.common.event.GameEvent.SpellLearned;
import com.novarium.student.domain.Element;
import java.util.Objects;

/** 이벤트 하나가 미션 진행도를 1 올리는지 판정한다 (순수 함수, docs/03 §9.1) */
public final class MissionCondition {

  /** KILL: 출신 마을 들판 몬스터 */
  public static final String HOME_FIELD = "HOME_FIELD";

  /** LEARN: 주 원소가 아닌 원소의 1단계 마법 */
  public static final String OTHER_ELEMENT_TIER1 = "OTHER_ELEMENT_TIER1";

  /** WIN: 펫이 함께 싸운 전투 */
  public static final String WITH_PET = "WITH_PET";

  private MissionCondition() {}

  /**
   * @param target 미션 시드의 target (종류마다 뜻이 다름, {@link MissionType})
   * @param mainElement 학생의 주 원소
   * @throws IllegalStateException 시드에 알 수 없는 target이 들어간 경우 (조용히 안 세는 대신 바로 드러나게)
   */
  public static boolean counts(
      MissionType type, String target, GameEvent event, Element mainElement) {
    return switch (type) {
      case TALK -> event instanceof NpcTalked t && t.npcCode().equals(target);
      case LESSON -> event instanceof LessonFinished;
      case LEARN -> {
        require(target, OTHER_ELEMENT_TIER1, type);
        yield event instanceof SpellLearned s && s.tier() == 1 && s.element() != mainElement;
      }
      case KILL -> {
        require(target, HOME_FIELD, type);
        // 들판이 없는 전투(진급 시험 등)의 처치는 null 필드 → 세지 않는다 (메서드 참조 m.field()::equals는 null이면 NPE)
        yield event instanceof MonsterDefeated m
            && m.field() != null
            && Field.homeOf(mainElement).map(home -> home == m.field()).orElse(false);
      }
      case WIN -> {
        require(target, WITH_PET, type);
        yield event instanceof BattleWon w && w.withPet();
      }
      case HATCH -> event instanceof PetHatched;
      case EXAM -> event instanceof ExamPassed;
    };
  }

  /**
   * 수락 때 이미 채운 양 (사용자 결정 2026-11-24: 수락 후 이벤트만 세지만, "다른 원소 1단계"는 먼저 배워 둔 것을 인정한다).
   *
   * @param otherElementTier1Learned 주 원소가 아닌 1단계 마법을 익힌 수
   */
  public static int alreadySatisfied(
      MissionType type, String target, int count, int otherElementTier1Learned) {
    if (type != MissionType.LEARN || !OTHER_ELEMENT_TIER1.equals(target)) return 0;
    return Math.min(otherElementTier1Learned, count);
  }

  private static void require(String target, String expected, MissionType type) {
    if (!Objects.equals(target, expected)) {
      throw new IllegalStateException("알 수 없는 미션 target: " + type + "/" + target);
    }
  }
}
