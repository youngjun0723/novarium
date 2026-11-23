package com.novarium.inventory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 학생이 가진 아이템 한 종류와 개수. item 테이블(M7-1) 전까지는 코드로만 가리킨다 */
@Entity
@Table(name = "inventory")
@IdClass(InventoryItem.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventoryItem {

  /** V5 ck_inventory_quantity와 같은 값 */
  public static final int MAX_QUANTITY = 999;

  @Id
  @Column(name = "student_id")
  private Long studentId;

  @Id
  @Column(name = "item_code")
  private String itemCode;

  @Column(nullable = false)
  private int quantity;

  public static InventoryItem empty(Long studentId, String itemCode) {
    InventoryItem item = new InventoryItem();
    item.studentId = studentId;
    item.itemCode = itemCode;
    return item;
  }

  /** 상한을 넘는 만큼은 버린다 (가방이 가득 차서 전투 결과 반영이 실패하지 않게) */
  public void add(int amount) {
    if (amount < 0) throw new IllegalArgumentException("음수는 더할 수 없습니다");
    quantity = (int) Math.min((long) quantity + amount, MAX_QUANTITY);
  }

  @NoArgsConstructor
  @AllArgsConstructor
  @EqualsAndHashCode
  public static class Key implements Serializable {
    private Long studentId;
    private String itemCode;
  }
}
