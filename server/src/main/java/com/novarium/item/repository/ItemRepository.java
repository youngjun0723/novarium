package com.novarium.item.repository;

import com.novarium.item.domain.Item;
import com.novarium.item.domain.ItemType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, String> {

  List<Item> findByType(ItemType type);
}
