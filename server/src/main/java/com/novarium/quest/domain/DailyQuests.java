package com.novarium.quest.domain;

import com.novarium.common.random.SeededRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 오늘의 퀘스트 고르기 (docs/03 §9.2). (학생, 날짜)만으로 정해지는 시드 난수라 하루 동안 언제 물어도 같다 — 펫을 입양하는 등 학생 상태가 바뀌어도 목록이
 * 바뀌지 않는다 (2026-11-25 결정: 펫 먹이도 펫 유무와 상관없이 나온다).
 *
 * <p>RandomProvider를 주입하지 않는 이유: 결과가 (학생, 날짜)의 함수여야 해서 시드를 여기서 정한다. 입력만 고정하면 테스트도 고정되고, 바꿀 수 있으면
 * 오히려 하루 중 목록이 달라질 수 있다 — docs/03 §9.2에 기록한 의도된 예외.
 */
public final class DailyQuests {

  private DailyQuests() {}

  /** 풀에서 서로 다른 count개 (풀 순서대로) */
  public static List<QuestType> pick(long studentId, LocalDate day, int count) {
    QuestType[] pool = QuestType.values();
    if (count < 1 || count > pool.length) {
      throw new IllegalArgumentException("퀘스트 수는 1~" + pool.length);
    }
    // 학생 id와 날짜를 섞은 시드 (SplitMix64가 비트를 고르게 흩어 준다)
    SeededRandom random = new SeededRandom(studentId * 0x9E3779B97F4A7C15L ^ day.toEpochDay());
    List<QuestType> shuffled = new ArrayList<>(Arrays.asList(pool));
    for (int i = shuffled.size() - 1; i > 0; i--) {
      int j = random.nextInt(i + 1);
      QuestType t = shuffled.get(i);
      shuffled.set(i, shuffled.get(j));
      shuffled.set(j, t);
    }
    return shuffled.subList(0, count).stream().sorted().toList();
  }
}
