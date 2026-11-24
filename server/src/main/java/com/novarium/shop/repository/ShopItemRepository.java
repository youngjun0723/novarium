package com.novarium.shop.repository;

import com.novarium.shop.domain.ShopItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopItemRepository extends JpaRepository<ShopItem, ShopItem.Key> {

  List<ShopItem> findByShopCodeOrderBySortOrder(String shopCode);
}
