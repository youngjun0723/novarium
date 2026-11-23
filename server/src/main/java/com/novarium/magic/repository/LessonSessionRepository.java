package com.novarium.magic.repository;

import com.novarium.magic.domain.LessonSession;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LessonSessionRepository extends JpaRepository<LessonSession, Long> {

  /**
   * 아직 결과를 내지 않았고 만료되지 않은 수업. 만료 판정(경과 &gt; 최대 시간)과 맞추려고 경계를 포함한다(시작 시각 &ge; 지금 − 최대 시간): 정확히 최대
   * 시간째인 수업은 아직 결과를 받으므로 진행 중이다.
   */
  Optional<LessonSession>
      findFirstByStudentIdAndSubmittedAtIsNullAndStartedAtGreaterThanEqualOrderByStartedAtDesc(
          Long studentId, Instant since);
}
