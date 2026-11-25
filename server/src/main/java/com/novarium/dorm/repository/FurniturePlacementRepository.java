package com.novarium.dorm.repository;

import com.novarium.dorm.domain.FurniturePlacement;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FurniturePlacementRepository extends JpaRepository<FurniturePlacement, Long> {

  /** 저장한 순서대로 (IDENTITY id가 넣은 순서) */
  List<FurniturePlacement> findByRoomIdOrderById(Long roomId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query("DELETE FROM FurniturePlacement f WHERE f.roomId = :roomId")
  int deleteByRoom(@Param("roomId") Long roomId);
}
