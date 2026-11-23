package com.novarium.magic.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** 학생 한 명의 마법 하나 학습 진행도 (docs/03 §4.2). 필요량에 닿으면 습득 */
@Entity
@Table(name = "spell_progress")
@IdClass(SpellProgress.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SpellProgress {

  @Id
  @Column(name = "student_id")
  private Long studentId;

  @Id
  @Column(name = "spell_code")
  private String spellCode;

  @Column(nullable = false)
  private int progress;

  /** 습득한 시각. 아직이면 null */
  @Column(name = "learned_at")
  private Instant learnedAt;

  /** 같은 마법에 두 수업 결과가 동시에 들어와도 갱신이 사라지지 않게 */
  @Version private long version;

  public static SpellProgress start(Long studentId, String spellCode) {
    SpellProgress p = new SpellProgress();
    p.studentId = studentId;
    p.spellCode = spellCode;
    return p;
  }

  public boolean isLearned() {
    return learnedAt != null;
  }

  /**
   * 진행도를 더한다 (필요량에서 자름).
   *
   * @return 이번에 새로 습득했으면 true
   */
  public boolean add(int gain, int required, Instant now) {
    if (gain < 0) throw new IllegalArgumentException("진행도는 음수일 수 없습니다");
    if (isLearned()) return false;
    progress = Math.min(required, progress + gain);
    if (progress < required) return false;
    learnedAt = now;
    return true;
  }

  @NoArgsConstructor
  @AllArgsConstructor
  @EqualsAndHashCode
  public static class Key implements Serializable {
    private Long studentId;
    private String spellCode;
  }
}
