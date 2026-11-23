package com.novarium.magic.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 수업 한 번 (docs/03 §4.2 치트 방지). 시작 시각을 서버가 기록하고, 결과는 한 번만 받는다. 동시에 두 번 제출해도 @Version으로 하나만 커밋된다. */
@Entity
@Table(name = "lesson_session")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LessonSession {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "student_id", nullable = false)
  private Long studentId;

  @Column(name = "spell_code", nullable = false)
  private String spellCode;

  @Column(name = "started_at", nullable = false)
  private Instant startedAt;

  @Column(name = "submitted_at")
  private Instant submittedAt;

  @Enumerated(EnumType.STRING)
  private Grade grade;

  /** 클라이언트가 보낸 정확도 (기록·분석용) */
  private Double accuracy;

  @Version private long version;

  public static LessonSession start(Long studentId, String spellCode, Instant now) {
    LessonSession s = new LessonSession();
    s.studentId = studentId;
    s.spellCode = spellCode;
    s.startedAt = now;
    return s;
  }

  public boolean isOwnedBy(Long studentId) {
    return this.studentId.equals(studentId);
  }

  public boolean isSubmitted() {
    return submittedAt != null;
  }

  public void submit(Grade grade, double accuracy, Instant now) {
    if (isSubmitted()) throw new IllegalStateException("이미 제출한 수업");
    this.grade = grade;
    this.accuracy = accuracy;
    this.submittedAt = now;
  }
}
