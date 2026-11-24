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

  /**
   * 원자적 증가 (없으면 initial로 만들고 있으면 더한다, 상한 max에서 자름 — 전투 드랍·미션 보상용). initial = min(amount, max)는 부르는
   * 쪽이 계산한다 (H2가 VALUES 안 LEAST(?, ?)의 타입을 추론하지 못함). 같은 새 아이템을 동시에 두 번 받아도 PK 충돌 없이 둘 다 반영된다 — 읽고
   * 없으면 INSERT하는 방식은 둘 다 '없음'을 보고 INSERT해 충돌한다. MySQL 문법(H2는 MODE=MySQL로 같은 문장을 쓴다).
   */
  @Modifying(flushAutomatically = true)
  @Query(
      value =
          "INSERT INTO inventory (student_id, item_code, quantity) VALUES (:studentId, :itemCode, :initial)"
              + " ON DUPLICATE KEY UPDATE quantity = LEAST(quantity + :amount, :max)",
      nativeQuery = true)
  int upsertAdd(
      @Param("studentId") Long studentId,
      @Param("itemCode") String itemCode,
      @Param("initial") int initial,
      @Param("amount") int amount,
      @Param("max") int max);

  /**
   * 자르지 않는 원자적 증가 (구매용). 상한을 넘으면 V5의 CHECK(ck_inventory_quantity)가 막는다 — 확인과 증가 사이에 다른 요청이 끼어들어도 돈을
   * 받고 물건을 버리는 일이 없다 (판정을 DB가 한 문장 안에서 한다).
   */
  @Modifying(flushAutomatically = true)
  @Query(
      value =
          "INSERT INTO inventory (student_id, item_code, quantity) VALUES (:studentId, :itemCode, :amount)"
              + " ON DUPLICATE KEY UPDATE quantity = quantity + :amount",
      nativeQuery = true)
  int upsertAddStrict(
      @Param("studentId") Long studentId,
      @Param("itemCode") String itemCode,
      @Param("amount") int amount);

  @Query(
      "SELECT i.quantity FROM InventoryItem i"
          + " WHERE i.studentId = :studentId AND i.itemCode = :itemCode")
  Optional<Integer> quantityOf(
      @Param("studentId") Long studentId, @Param("itemCode") String itemCode);
}
