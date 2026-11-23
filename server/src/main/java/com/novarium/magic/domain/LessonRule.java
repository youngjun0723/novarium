package com.novarium.magic.domain;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/**
 * 강의실 수업 규칙 (docs/03-시스템설계.md §4.2). 시간은 클라이언트가 보낸 값이 아니라 서버가 잰 시작~제출 간격이다 (조작 불가).
 *
 * @param creditCost 단계(1~3)별 학점 비용
 * @param requiredProgress 단계별 습득에 필요한 진행도
 * @param sAccuracy S 등급 정확도 하한 (그리고 sMaxTime 이하)
 * @param mainElementBonus 주 원소 마법이면 진행도 추가 (C 제외)
 * @param minTime 이보다 빨리 낸 결과는 거부 (자동 입력 방지)
 * @param maxTime 이보다 늦으면 수업 만료
 */
public record LessonRule(
    int energyCost,
    List<Integer> creditCost,
    List<Integer> requiredProgress,
    double sAccuracy,
    Duration sMaxTime,
    double aAccuracy,
    double bAccuracy,
    int sGain,
    int aGain,
    int bGain,
    int mainElementBonus,
    Duration minTime,
    Duration maxTime) {

  public static final int TIERS = 3;

  public enum Timing {
    OK,
    TOO_FAST,
    EXPIRED
  }

  public LessonRule {
    creditCost = List.copyOf(creditCost);
    requiredProgress = List.copyOf(requiredProgress);
    Objects.requireNonNull(sMaxTime);
    Objects.requireNonNull(minTime);
    Objects.requireNonNull(maxTime);
    boolean valid =
        // 비용이 0이면 학생 행이 안 바뀌어 @Version이 동시 시작을 막지 못한다 → 1 이상
        energyCost >= 1
            && creditCost.size() == TIERS
            && requiredProgress.size() == TIERS
            && creditCost.stream().allMatch(c -> c >= 1)
            && requiredProgress.stream().allMatch(p -> p >= 1)
            && 0 < bAccuracy
            && bAccuracy < aAccuracy
            && aAccuracy < sAccuracy
            && sAccuracy <= 1
            && sGain >= aGain
            && aGain >= bGain
            && bGain >= 0
            && mainElementBonus >= 0
            && !minTime.isNegative()
            && minTime.compareTo(maxTime) < 0
            && sMaxTime.compareTo(maxTime) <= 0;
    if (!valid) throw new IllegalArgumentException("수업 규칙이 올바르지 않습니다");
  }

  /** docs/03 §4.2 기본값 */
  public static LessonRule defaults() {
    return new LessonRule(
        15,
        List.of(1, 2, 3),
        List.of(4, 8, 12),
        0.9,
        Duration.ofSeconds(10),
        0.75,
        0.5,
        3,
        2,
        1,
        1,
        Duration.ofSeconds(3),
        Duration.ofSeconds(60));
  }

  public int creditCost(int tier) {
    return creditCost.get(tier - 1);
  }

  public int requiredProgress(int tier) {
    return requiredProgress.get(tier - 1);
  }

  public Grade grade(double accuracy, Duration elapsed) {
    if (accuracy >= sAccuracy && elapsed.compareTo(sMaxTime) <= 0) return Grade.S;
    if (accuracy >= aAccuracy) return Grade.A;
    if (accuracy >= bAccuracy) return Grade.B;
    return Grade.C;
  }

  /** 등급별 진행도 증가. 주 원소면 보너스, 단 C는 0 (비용만 소모) */
  public int gain(Grade grade, boolean mainElement) {
    int base =
        switch (grade) {
          case S -> sGain;
          case A -> aGain;
          case B -> bGain;
          case C -> 0;
        };
    return base == 0 || grade == Grade.C ? 0 : base + (mainElement ? mainElementBonus : 0);
  }

  public Timing timing(Duration elapsed) {
    if (elapsed.compareTo(minTime) < 0) return Timing.TOO_FAST;
    if (elapsed.compareTo(maxTime) > 0) return Timing.EXPIRED;
    return Timing.OK;
  }
}
