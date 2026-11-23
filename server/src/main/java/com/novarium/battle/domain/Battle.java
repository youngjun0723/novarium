package com.novarium.battle.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 전투 한 판의 저장 행 (docs/03 §2.6). 규칙은 {@link BattleEngine}, 상태는 state_json({@link BattleSnapshot})에 있고
 * 이 엔티티는 소유자·진행 여부·턴·낙관적 락만 다룬다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Battle {

  public enum Kind {
    FIELD,
    EXAM
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "student_id", nullable = false)
  private Long studentId;

  /** 진행 중일 때만 studentId. UNIQUE라서 학생당 진행 중 전투는 DB에서도 1개 */
  @Column(name = "ongoing_student_id")
  private Long ongoingStudentId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private Kind kind;

  @Enumerated(EnumType.STRING)
  private Field field;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private BattleState.Status status;

  /**
   * DB는 LONGTEXT. String 그대로 매핑한다: Hibernate 검증은 VARCHAR 계열(VARCHAR·LONGVARCHAR)을 같은 타입으로 본다.
   * (@Lob·LONG32VARCHAR는 H2에서 CLOB을 기대해 검증 실패) MySQL 프로필이 생기면 기동 확인 필요
   */
  @Column(name = "state_json", nullable = false)
  private String stateJson;

  /** 처음 시드 (버그 리포트 재생용) */
  @Column(nullable = false)
  private long seed;

  /** 다음 명령이 이어서 쓸 난수 상태 */
  @Column(name = "rng_state", nullable = false)
  private long rngState;

  /** 받아들인 명령 수. 클라이언트가 보낸 turn과 다르면 409 (중복 명령 방지) */
  @Column(nullable = false)
  private int turn;

  /** 낙관적 락: 같은 턴의 명령이 동시에 와도 하나만 커밋된다 */
  @Version private long version;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "finished_at")
  private Instant finishedAt;

  /** 새 전투. 상태는 바로 {@link #record}로 채운다 */
  public static Battle start(Long studentId, Kind kind, Field field, long seed, Instant now) {
    Battle b = new Battle();
    b.studentId = studentId;
    b.ongoingStudentId = studentId;
    b.kind = kind;
    b.field = field;
    b.status = BattleState.Status.ONGOING;
    b.seed = seed;
    b.rngState = seed;
    b.createdAt = now;
    return b;
  }

  /** 엔진이 진행한 결과를 저장한다. 끝났으면 진행 중 표시를 지워 새 전투를 시작할 수 있게 한다 */
  public void record(
      String stateJson, long rngState, int turn, BattleState.Status status, Instant now) {
    this.stateJson = stateJson;
    this.rngState = rngState;
    this.turn = turn;
    this.status = status;
    if (status != BattleState.Status.ONGOING) {
      this.ongoingStudentId = null;
      this.finishedAt = now;
    }
  }

  public boolean isOwnedBy(Long studentId) {
    return this.studentId.equals(studentId);
  }
}
