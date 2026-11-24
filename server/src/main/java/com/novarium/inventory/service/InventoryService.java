package com.novarium.inventory.service;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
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
   * 아이템을 쓴다 (펫 먹이 등). 부르는 쪽 트랜잭션에 참여 — 펫 상태 변경이 실패하면 차감도 롤백된다. 없거나 모자라면 400 NOT_ENOUGH_ITEMS.
   *
   * @return 남은 개수
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public int remove(Long studentId, String itemCode, int amount) {
    if (amount < 1) throw new IllegalArgumentException("1개 이상 써야 합니다");
    // 조건부 UPDATE로 원자적으로 차감 (동시에 두 펫에게 먹여도 마지막 1개를 두 번 쓰지 못한다)
    if (inventoryRepository.decrement(studentId, itemCode, amount) == 0) {
      int have = inventoryRepository.quantityOf(studentId, itemCode).orElse(0);
      throw new BusinessException(
          ErrorCode.NOT_ENOUGH_ITEMS, Map.of("itemCode", itemCode, "quantity", have));
    }
    return inventoryRepository.quantityOf(studentId, itemCode).orElseThrow();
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
