package com.novarium.mission.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.io.Serializable;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학생이 수락한 미션 하나. 행은 수락할 때 생긴다 (잠김·수락 가능은 행 없이 계산).
 *
 * <p>진행도는 수락한 뒤의 이벤트만 센다 (사용자 결정 2026-11-24).
 */
@Entity
@Table(name = "student_mission")
@IdClass(StudentMission.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudentMission {

  /** 저장되는 상태. V7 ck_student_mission_status와 같은 목록 */
  public enum State {
    IN_PROGRESS,
    COMPLETED
  }

  @Id
  @Column(name = "student_id")
  private Long studentId;

  @Id
  @Column(name = "mission_code")
  private String missionCode;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private State state;

  @Column(nullable = false)
  private int progress;

  @Column(name = "accepted_at", nullable = false)
  private Instant acceptedAt;

  @Column(name = "completed_at")
  private Instant completedAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  /** 낙관적 락: 보고 두 번이 동시에 와도 보상은 한 번 */
  @Version private Long version;

  /**
   * @param initialProgress 수락할 때 이미 채운 양 (예: 다른 원소 1단계를 먼저 배워 둔 경우). 필요량에서 자른다
   */
  public static StudentMission accept(
      Long studentId, Mission mission, int initialProgress, Instant now) {
    StudentMission sm = new StudentMission();
    sm.studentId = studentId;
    sm.missionCode = mission.getCode();
    sm.state = State.IN_PROGRESS;
    sm.progress = Math.clamp(initialProgress, 0, mission.getCount());
    sm.acceptedAt = now;
    sm.updatedAt = now;
    return sm;
  }

  /**
   * 진행도를 올린다. 필요량에서 멈추고, 끝난 미션은 그대로.
   *
   * @return 실제로 바뀌었으면 true
   */
  public boolean advance(Mission mission, int amount, Instant now) {
    if (amount < 0) throw new IllegalArgumentException("진행도는 줄지 않습니다");
    if (state != State.IN_PROGRESS || progress >= mission.getCount()) return false;
    progress = (int) Math.min((long) progress + amount, mission.getCount());
    updatedAt = now;
    return true;
  }

  public MissionStatus status(Mission mission) {
    if (state == State.COMPLETED) return MissionStatus.COMPLETED;
    return progress >= mission.getCount() ? MissionStatus.REPORTABLE : MissionStatus.IN_PROGRESS;
  }

  /** 보고 (보상 지급은 서비스가). 보고할 수 있는 상태가 아니면 프로그래밍 오류 — 서비스가 먼저 확인한다 */
  public void complete(Mission mission, Instant now) {
    if (status(mission) != MissionStatus.REPORTABLE) {
      throw new IllegalStateException("보고할 수 없는 미션: " + missionCode + " " + status(mission));
    }
    state = State.COMPLETED;
    completedAt = now;
    updatedAt = now;
  }

  @NoArgsConstructor
  @AllArgsConstructor
  @EqualsAndHashCode
  public static class Key implements Serializable {
    private Long studentId;
    private String missionCode;
  }
}
