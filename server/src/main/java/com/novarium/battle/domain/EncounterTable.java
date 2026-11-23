package com.novarium.battle.domain;

import com.novarium.common.random.RandomProvider;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 들판 조우표 (docs/03 §3.1). 조우는 서버가 정한다: 가중치로 몬스터 한 종을 고르고, 그 종의 마릿수 범위에서 뽑는다.
 *
 * <p>같은 난수열 → 같은 결과가 되려면 목록 순서가 고정이어야 하므로 DB에서 읽을 때 정렬해서 넘긴다.
 */
public final class EncounterTable {

  public record Entry(String monsterCode, int weight, int minCount, int maxCount) {
    public Entry {
      Objects.requireNonNull(monsterCode);
      if (weight < 1 || minCount < 1 || maxCount < minCount || maxCount > BattleState.MAX_ENEMIES) {
        throw new IllegalArgumentException("조우표 값이 올바르지 않습니다: " + monsterCode);
      }
    }
  }

  private final List<Entry> entries;
  private final int totalWeight;

  private EncounterTable(List<Entry> entries) {
    this.entries = entries;
    this.totalWeight = entries.stream().mapToInt(Entry::weight).sum();
  }

  public static EncounterTable of(List<Entry> entries) {
    if (entries.isEmpty()) throw new IllegalArgumentException("조우표가 비었습니다");
    if (entries.stream().map(Entry::monsterCode).distinct().count() != entries.size()) {
      throw new IllegalArgumentException("같은 몬스터가 두 번 있습니다");
    }
    return new EncounterTable(List.copyOf(entries));
  }

  public int totalWeight() {
    return totalWeight;
  }

  /**
   * @return 나온 몬스터 코드 (같은 종 n마리)
   */
  public List<String> roll(RandomProvider rnd) {
    int r = rnd.nextInt(totalWeight);
    for (Entry e : entries) {
      if (r < e.weight()) {
        int count = rnd.between(e.minCount(), e.maxCount());
        return Collections.nCopies(count, e.monsterCode());
      }
      r -= e.weight();
    }
    throw new IllegalStateException("가중치 합 계산 오류");
  }
}
