package com.novarium.quest.repository;

import com.novarium.quest.domain.DailyQuest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DailyQuestRepository extends JpaRepository<DailyQuest, Long> {

  /**
   * 그날 그 종류의 행이 없으면 만들고(진행도 initial), 있으면 진행도를 amount만큼 올린다 (목표에서 멈춤). 읽고-쓰기 대신 한 문장이라 같은 순간 첫 이벤트
   * 두 개가 와도 PK 충돌 없이 둘 다 센다 (M7-1 인벤토리 upsert와 같은 방식). amount 0이면 행만 보장한다.
   */
  @Modifying(flushAutomatically = true)
  @Query(
      value =
          "INSERT INTO daily_quest (student_id, quest_date, type, target, progress, claimed)"
              + " VALUES (:studentId, :day, :type, :target, :initial, FALSE)"
              + " ON DUPLICATE KEY UPDATE progress ="
              + " CASE WHEN progress + :amount > target THEN target ELSE progress + :amount END",
      nativeQuery = true)
  int upsertProgress(
      @Param("studentId") Long studentId,
      @Param("day") LocalDate day,
      @Param("type") String type,
      @Param("target") int target,
      @Param("initial") int initial,
      @Param("amount") int amount);

  List<DailyQuest> findByStudentIdAndQuestDate(Long studentId, LocalDate questDate);

  /** 완료했고 아직 안 받은 경우에만 받음으로 바꾼다. 영향 행 수 0 = 다른 요청이 먼저 받았다 */
  @Modifying(flushAutomatically = true)
  @Query(
      "UPDATE DailyQuest q SET q.claimed = true, q.claimedAt = :now"
          + " WHERE q.id = :id AND q.claimed = false AND q.progress >= q.target")
  int markClaimed(@Param("id") Long id, @Param("now") Instant now);

  @Query(
      "SELECT COUNT(q) FROM DailyQuest q"
          + " WHERE q.studentId = :studentId AND q.questDate = :day AND q.claimed = true")
  long countClaimed(@Param("studentId") Long studentId, @Param("day") LocalDate day);
}
