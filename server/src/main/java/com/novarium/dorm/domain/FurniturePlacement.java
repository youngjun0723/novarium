package com.novarium.dorm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 방에 놓인 가구 하나 (V13). 저장은 방 단위로 통째로 바꾼다 (지우고 다시 넣기) */
@Entity
@Table(name = "furniture_placement")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FurniturePlacement {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "room_id", nullable = false)
  private Long roomId;

  @Column(name = "item_code", nullable = false)
  private String itemCode;

  @Column(nullable = false)
  private int x;

  @Column(nullable = false)
  private int y;

  @Column(nullable = false)
  private int rotation;

  public static FurniturePlacement of(Long roomId, Placement p) {
    FurniturePlacement f = new FurniturePlacement();
    f.roomId = roomId;
    f.itemCode = p.itemCode();
    f.x = p.x();
    f.y = p.y();
    f.rotation = p.rotation();
    return f;
  }

  public Placement toPlacement() {
    return new Placement(itemCode, x, y, rotation);
  }
}
