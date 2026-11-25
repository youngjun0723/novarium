package com.novarium.common.event;

import com.novarium.battle.domain.Field;
import com.novarium.student.domain.Element;

/**
 * 도메인 이벤트 (docs/03 §9.1). 전투·수업·대화 같은 도메인이 "무슨 일이 있었다"만 알리고, 미션처럼 그 사실이 필요한 쪽이 듣는다. 발행하는 쪽은 미션을
 * 모른다.
 *
 * <p>리스너는 발행한 트랜잭션 안에서 동기로 돈다 ({@code @EventListener}). 그래서 보상과 미션 진행도는 함께 커밋되거나 함께 롤백된다.
 *
 * <p>sealed: 이벤트 종류가 여기 다 모여 있어 switch가 빠짐없이 처리하는지 컴파일러가 확인한다.
 */
public sealed interface GameEvent {

  Long studentId();

  /** NPC와 대화했다 (POST /npcs/{code}/talk) */
  record NpcTalked(Long studentId, String npcCode) implements GameEvent {}

  /** 수업 결과를 냈다 (등급 상관없이) */
  record LessonFinished(Long studentId, String spellCode) implements GameEvent {}

  /** 수업으로 마법을 새로 익혔다 (입학 때 아는 주 원소 1단계는 발행하지 않는다) */
  record SpellLearned(Long studentId, String spellCode, Element element, int tier)
      implements GameEvent {}

  /** 이긴 전투에서 몬스터 한 마리를 쓰러뜨렸다 (마리마다 하나). field는 들판 처치로 세지 않는 전투(진급 시험)면 null */
  record MonsterDefeated(Long studentId, String monsterCode, Field field) implements GameEvent {}

  /** 전투에서 이겼다 */
  record BattleWon(Long studentId, boolean withPet) implements GameEvent {}

  /** 펫 알이 부화했다 (발행은 M6 펫에서) */
  record PetHatched(Long studentId) implements GameEvent {}

  /** 진급 시험 전투에서 이겼다 (BattleService, kind = EXAM) */
  record ExamPassed(Long studentId) implements GameEvent {}

  /** 펫에게 먹이를 줬다 (PetService.feed, 먹이를 실제로 쓴 경우만) — 일일 퀘스트 (M7-4a) */
  record PetFed(Long studentId) implements GameEvent {}

  /** 온실 쉼터에서 쉬었다 (RestService.rest, 실제로 회복한 경우만) — 일일 퀘스트 (M7-4a) */
  record Rested(Long studentId) implements GameEvent {}
}
