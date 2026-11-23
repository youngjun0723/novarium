package com.novarium.inventory.service;

import com.novarium.inventory.domain.InventoryItem;
import com.novarium.inventory.repository.InventoryRepository;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 인벤토리 (최소판, M7-1에서 상점·아이템 테이블과 함께 확장) */
@Service
public class InventoryService {

  private final InventoryRepository inventoryRepository;

  public InventoryService(InventoryRepository inventoryRepository) {
    this.inventoryRepository = inventoryRepository;
  }

  /**
   * 아이템들을 넣는다. 부르는 쪽(전투 보상)의 트랜잭션에 반드시 참여한다(MANDATORY) — 따로 커밋되면 보상이 반만 들어갈 수 있다.
   *
   * @param itemCodes 같은 코드가 여러 번 있으면 그만큼
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public void addAll(Long studentId, List<String> itemCodes) {
    Map<String, Integer> counts = new TreeMap<>();
    itemCodes.forEach(code -> counts.merge(code, 1, Integer::sum));
    counts.forEach((code, n) -> {
      InventoryItem item =
          inventoryRepository
              .findById(new InventoryItem.Key(studentId, code))
              .orElseGet(() -> inventoryRepository.save(InventoryItem.empty(studentId, code)));
      item.add(n);
    });
  }
}
