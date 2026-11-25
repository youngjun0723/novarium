package com.novarium.student.repository;

import com.novarium.student.domain.Student;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long> {

  boolean existsByAccountId(Long accountId);

  Optional<Student> findByAccountId(Long accountId);

  /**
   * 학생 행을 잠그고 읽는다 (SELECT … FOR UPDATE). 학생 행과 다른 행을 함께 바꾸는 요청이 잠금 순서를 "학생 → 나머지"로 맞춰 교착을 피하게 (일일
   * 퀘스트 받기 — 전투 보상은 학생 행을 먼저 flush한 뒤 퀘스트 행을 upsert한다).
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("SELECT s FROM Student s WHERE s.accountId = :accountId")
  Optional<Student> findByAccountIdForUpdate(@Param("accountId") Long accountId);

  /** 엔티티를 읽지 않고 id만 (조건부 UPDATE를 쓰는 트랜잭션에서 낡은 엔티티가 영속성 컨텍스트에 남지 않게) */
  @Query("SELECT s.id FROM Student s WHERE s.accountId = :accountId")
  Optional<Long> findIdByAccountId(@Param("accountId") Long accountId);

  @Query("SELECT s.stardust FROM Student s WHERE s.id = :id")
  Optional<Integer> findStardustById(@Param("id") Long id);

  /**
   * 별가루 조건부 차감 (상점 구매). 충분할 때만 한 문장으로 줄이고 version도 올린다 — 다른 곳(전투 보상 등)의 @Version 낙관적 락이 이 변경을 놓치지
   * 않게.
   *
   * @return 바뀐 행 수 (0이면 잔액 부족)
   */
  @Modifying(flushAutomatically = true)
  @Query(
      "UPDATE Student s SET s.stardust = s.stardust - :cost, s.version = s.version + 1"
          + " WHERE s.id = :id AND s.stardust >= :cost")
  int spendStardust(@Param("id") Long id, @Param("cost") int cost);
}
