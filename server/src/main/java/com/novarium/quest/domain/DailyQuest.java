package com.novarium.quest.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학생의 그날 퀘스트 하나 (V12). 행은 한 문장짜리 쿼리로만 만들고 바꾼다 (진행도 upsert, 조건부 받기) — 동시 이벤트·동시 수령을 DB가 판정하게. 그래서
 * 엔티티는 읽기 전용으로 쓴다.
 */
@Entity
@Table(name = "daily_quest")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DailyQuest {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "student_id", nullable = false)
  private Long studentId;

  @Column(name = "quest_date", nullable = false)
  private LocalDate questDate;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private QuestType type;

  @Column(nullable = false)
  private int target;

  @Column(nullable = false)
  private int progress;

  @Column(nullable = false)
  private boolean claimed;

  @Column(name = "claimed_at")
  private Instant claimedAt;

  public boolean isCompleted() {
    return progress >= target;
  }
}
