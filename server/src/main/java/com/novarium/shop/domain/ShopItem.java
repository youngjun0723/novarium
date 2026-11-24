package com.novarium.shop.domain;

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
import org.hibernate.annotations.Immutable;

/** 상점 진열 한 줄 (V9 시드) */
@Entity
@Immutable
@Table(name = "shop_item")
@IdClass(ShopItem.Key.class)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShopItem {

  @Id
  @Column(name = "shop_code")
  private String shopCode;

  @Id
  @Column(name = "item_code")
  private String itemCode;

  @Column(name = "sort_order", nullable = false)
  private int sortOrder;

  @NoArgsConstructor
  @AllArgsConstructor
  @EqualsAndHashCode
  public static class Key implements Serializable {
    private String shopCode;
    private String itemCode;
  }
}
