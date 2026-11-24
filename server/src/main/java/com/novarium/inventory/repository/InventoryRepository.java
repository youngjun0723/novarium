package com.novarium.inventory.repository;

import com.novarium.inventory.domain.InventoryItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryRepository extends JpaRepository<InventoryItem, InventoryItem.Key> {

  List<InventoryItem> findByStudentIdOrderByItemCode(Long studentId);

  /**
   * 조건부 차감: 충분할 때만 한 문장으로 줄인다. DB가 같은 행의 UPDATE를 하나씩 처리하므로, 동시에 두 요청이 와도 마지막 1개를 두 번 쓰지 못한다 (읽고 →
   * 빼고 → 쓰기를 따로 하면 둘 다 1을 읽고 0을 쓴다).
   *
   * @return 바뀐 행 수 (0이면 없거나 모자람)
   */
  @Modifying(flushAutomatically = true)
  @Query(
      "UPDATE InventoryItem i SET i.quantity = i.quantity - :amount"
          + " WHERE i.studentId = :studentId AND i.itemCode = :itemCode AND i.quantity >= :amount")
  int decrement(
      @Param("studentId") Long studentId,
      @Param("itemCode") String itemCode,
      @Param("amount") int amount);

  @Query(
      "SELECT i.quantity FROM InventoryItem i"
          + " WHERE i.studentId = :studentId AND i.itemCode = :itemCode")
  Optional<Integer> quantityOf(
      @Param("studentId") Long studentId, @Param("itemCode") String itemCode);
}
