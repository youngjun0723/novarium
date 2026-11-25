package com.novarium.dorm.repository;

import com.novarium.dorm.domain.DormRoom;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DormRoomRepository extends JpaRepository<DormRoom, Long> {

  Optional<DormRoom> findByStudentId(Long studentId);

  /**
   * 방이 없으면 만든다 (version 0). 처음 여는 요청 두 개가 동시에 와도 UNIQUE(student_id) + ON DUPLICATE KEY로 하나만 생긴다
   * (M7-1 인벤토리 upsert와 같은 패턴). MySQL 문법, H2는 MODE=MySQL
   */
  @Modifying
  @Query(
      value =
          "INSERT INTO dorm_room (student_id, version) VALUES (:studentId, 0)"
              + " ON DUPLICATE KEY UPDATE student_id = student_id",
      nativeQuery = true)
  int createIfAbsent(@Param("studentId") Long studentId);

  /**
   * 낙관적 락을 조건부 UPDATE 한 문장으로: 클라이언트가 읽었던 version일 때만 +1. 영향 행 수 0이면 그 사이 다른 저장이 있었다는 뜻(409). 같은
   * version으로 동시에 오면 DB가 같은 행의 UPDATE를 하나씩 처리하므로 한 쪽만 1을 받는다. 이 행 잠금은 커밋까지 유지돼 배치 교체도 차례로 된다.
   */
  @Modifying(clearAutomatically = true)
  @Query(
      "UPDATE DormRoom r SET r.version = r.version + 1"
          + " WHERE r.studentId = :studentId AND r.version = :version")
  int bumpVersion(@Param("studentId") Long studentId, @Param("version") long version);
}
