package com.novarium.inventory.repository;

import com.novarium.inventory.domain.InventoryItem;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryRepository extends JpaRepository<InventoryItem, InventoryItem.Key> {

  List<InventoryItem> findByStudentIdOrderByItemCode(Long studentId);
}
