package com.novarium.inventory.service;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.DataIntegrity;
import com.novarium.common.exception.ErrorCode;
import com.novarium.inventory.domain.InventoryItem;
import com.novarium.inventory.dto.InventoryResponse;
import com.novarium.inventory.repository.InventoryRepository;
import com.novarium.item.domain.Item;
import com.novarium.item.repository.ItemRepository;
import com.novarium.student.repository.StudentRepository;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 인벤토리 (docs/03 §7). 증가·차감은 모두 원자적 SQL(upsert·조건부 UPDATE)로 — 동시 요청에도 개수가 틀어지지 않게 */
@Service
public class InventoryService {

  private final InventoryRepository inventoryRepository;
  private final ItemRepository itemRepository;
  private final StudentRepository studentRepository;

  public InventoryService(
      InventoryRepository inventoryRepository,
      ItemRepository itemRepository,
      StudentRepository studentRepository) {
    this.inventoryRepository = inventoryRepository;
    this.itemRepository = itemRepository;
    this.studentRepository = studentRepository;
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
    counts.forEach((code, n) -> add(studentId, code, n));
  }

  /**
   * 원자적 증가 (upsert, 상한 999에서 자름). 부르는 쪽 트랜잭션에 참여한다.
   *
   * @return 넣은 뒤 개수
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public int add(Long studentId, String itemCode, int amount) {
    if (amount < 1) throw new IllegalArgumentException("1개 이상 넣어야 합니다");
    int max = InventoryItem.MAX_QUANTITY;
    inventoryRepository.upsertAdd(studentId, itemCode, Math.min(amount, max), amount, max);
    return quantity(studentId, itemCode);
  }

  /**
   * 상한을 넘기면 거절하는 원자적 증가 (상점 구매). 넘으면 400 INVENTORY_FULL — 부르는 쪽 트랜잭션(별가루 차감 포함)이 롤백된다.
   *
   * @return 넣은 뒤 개수
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public int addWithinCap(Long studentId, String itemCode, int amount) {
    if (amount < 1) throw new IllegalArgumentException("1개 이상 넣어야 합니다");
    try {
      inventoryRepository.upsertAddStrict(studentId, itemCode, amount);
    } catch (DataIntegrityViolationException e) {
      if (DataIntegrity.violates(e, "ck_inventory_quantity")) {
        throw new BusinessException(
            ErrorCode.INVENTORY_FULL, Map.of("max", InventoryItem.MAX_QUANTITY));
      }
      throw e;
    }
    return quantity(studentId, itemCode);
  }

  /** 지금 가진 개수 (없으면 0) */
  @Transactional(readOnly = true)
  public int quantity(Long studentId, String itemCode) {
    return inventoryRepository.quantityOf(studentId, itemCode).orElse(0);
  }

  /** 내 인벤토리: 0개는 빼고 아이템 코드 순, 이름·종류 포함 */
  @Transactional(readOnly = true)
  public List<InventoryResponse> list(Long accountId) {
    Long studentId =
        studentRepository
            .findIdByAccountId(accountId)
            .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
    List<InventoryItem> rows =
        inventoryRepository.findByStudentIdOrderByItemCode(studentId).stream()
            .filter(row -> row.getQuantity() > 0)
            .toList();
    // 한 번에 조회 (FK가 있어 빠진 아이템은 없다)
    Map<String, Item> items =
        itemRepository.findAllById(rows.stream().map(InventoryItem::getItemCode).toList()).stream()
            .collect(java.util.stream.Collectors.toMap(Item::getCode, i -> i));
    return rows.stream()
        .map(row -> {
          Item item = items.get(row.getItemCode());
          return new InventoryResponse(
              row.getItemCode(), item.getName(), item.getType(), row.getQuantity());
        })
        .toList();
  }
}
