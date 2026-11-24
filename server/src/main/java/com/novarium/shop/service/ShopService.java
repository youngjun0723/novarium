package com.novarium.shop.service;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.inventory.domain.InventoryItem;
import com.novarium.inventory.service.InventoryService;
import com.novarium.item.domain.Item;
import com.novarium.item.repository.ItemRepository;
import com.novarium.shop.domain.ShopItem;
import com.novarium.shop.dto.ShopDtos.ItemResponse;
import com.novarium.shop.dto.ShopDtos.PurchaseResponse;
import com.novarium.shop.repository.ShopItemRepository;
import com.novarium.shop.repository.ShopRepository;
import com.novarium.student.repository.StudentRepository;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 상점 (docs/03 §7.2). 구매 = 별가루 조건부 차감 + 인벤토리 upsert를 한 트랜잭션으로.
 *
 * <p>별가루는 엔티티를 읽고-빼고-쓰지 않고 한 문장 UPDATE(WHERE stardust >= 가격)로 줄인다: 같은 학생의 구매가 동시에 와도 DB가 행 단위로 하나씩
 * 처리하므로 잔액이 음수가 되거나 한쪽 차감이 사라지지 않는다. 그래서 이 트랜잭션에서는 Student 엔티티를 읽지 않는다.
 */
@Service
public class ShopService {

  private final StudentRepository studentRepository;
  private final ShopRepository shopRepository;
  private final ShopItemRepository shopItemRepository;
  private final ItemRepository itemRepository;
  private final InventoryService inventoryService;

  public ShopService(
      StudentRepository studentRepository,
      ShopRepository shopRepository,
      ShopItemRepository shopItemRepository,
      ItemRepository itemRepository,
      InventoryService inventoryService) {
    this.studentRepository = studentRepository;
    this.shopRepository = shopRepository;
    this.shopItemRepository = shopItemRepository;
    this.itemRepository = itemRepository;
    this.inventoryService = inventoryService;
  }

  /** 진열 순서대로 */
  @Transactional(readOnly = true)
  public List<ItemResponse> items(String shopCode) {
    if (!shopRepository.existsById(shopCode)) throw new BusinessException(ErrorCode.SHOP_NOT_FOUND);
    List<String> codes =
        shopItemRepository.findByShopCodeOrderBySortOrder(shopCode).stream()
            .map(ShopItem::getItemCode)
            .toList();
    // 한 번에 조회하고 진열 순서로 다시 맞춘다 (아이템마다 쿼리하지 않게)
    Map<String, Item> items =
        itemRepository.findAllById(codes).stream()
            .collect(java.util.stream.Collectors.toMap(Item::getCode, i -> i));
    return codes.stream().map(items::get).map(ItemResponse::of).toList();
  }

  /**
   * 구매. 확인(상점·진열·가방 공간) → 별가루 조건부 차감 → 인벤토리 증가. 어디서 실패하든 전부 롤백된다.
   *
   * @param quantity 1~99 (요청 검증)
   */
  @Transactional
  public PurchaseResponse purchase(Long accountId, String shopCode, String itemCode, int quantity) {
    Long studentId =
        studentRepository
            .findIdByAccountId(accountId)
            .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
    if (!shopRepository.existsById(shopCode)) throw new BusinessException(ErrorCode.SHOP_NOT_FOUND);
    if (!shopItemRepository.existsById(new ShopItem.Key(shopCode, itemCode))) {
      throw new BusinessException(ErrorCode.ITEM_NOT_SOLD);
    }
    Item item = itemRepository.findById(itemCode).orElseThrow();
    // 상한을 넘으면 넘친 만큼 버려지므로 돈을 받기 전에 막는다
    if (inventoryService.quantity(studentId, itemCode) + quantity > InventoryItem.MAX_QUANTITY) {
      throw new BusinessException(
          ErrorCode.INVENTORY_FULL, Map.of("max", InventoryItem.MAX_QUANTITY));
    }

    int cost = item.getPrice() * quantity;
    if (studentRepository.spendStardust(studentId, cost) == 0) {
      throw new BusinessException(ErrorCode.NOT_ENOUGH_STARDUST, Map.of("cost", cost));
    }
    // 미리 확인했어도 동시 요청이 끼어들 수 있어, 상한은 DB가 증가 문장 안에서 최종 판정한다 (넘으면 차감까지 롤백)
    int owned = inventoryService.addWithinCap(studentId, itemCode, quantity);
    int stardust = studentRepository.findStardustById(studentId).orElseThrow();
    return new PurchaseResponse(itemCode, quantity, owned, stardust);
  }
}
