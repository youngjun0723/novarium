package com.novarium.quest.domain;

import com.novarium.common.event.GameEvent;
import com.novarium.common.event.GameEvent.BattleWon;
import com.novarium.common.event.GameEvent.LessonFinished;
import com.novarium.common.event.GameEvent.PetFed;
import com.novarium.common.event.GameEvent.Rested;

/**
 * 일일 퀘스트 풀 (docs/03 §9.2). 목표 횟수는 game-balance.yml balance.quest.targets. 순서는 화면에 보이는 순서이자 V12
 * ck_daily_quest_type의 목록.
 */
public enum QuestType {
  BATTLE_WIN,
  LESSON,
  PET_FEED,
  REST;

  /** 이 이벤트가 이 퀘스트의 진행도 1인가 */
  public boolean counts(GameEvent event) {
    return switch (this) {
      case BATTLE_WIN -> event instanceof BattleWon;
      case LESSON -> event instanceof LessonFinished;
      case PET_FEED -> event instanceof PetFed;
      case REST -> event instanceof Rested;
    };
  }
}
