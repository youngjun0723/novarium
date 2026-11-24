package com.novarium.inventory.service;

import com.novarium.battle.repository.BattleRepository;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.inventory.dto.EquipmentDtos.UseResponse;
import com.novarium.item.domain.Item;
import com.novarium.item.domain.ItemType;
import com.novarium.item.repository.ItemRepository;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.StatBlock;
import com.novarium.student.domain.Student;
import com.novarium.student.dto.StudentResponse;
import com.novarium.student.repository.StudentRepository;
import com.novarium.student.service.StudentService;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 장비·소모품 (docs/03 §7.1). 지팡이는 가진 것만, 레벨·학년 조건을 채워야 장착한다(장착해도 가방에 남는다). 전투 밖 물약은 학생에게.
 *
 * <p>inventory 패키지에 둔 이유: 보유 확인·차감이 필요한데 student 쪽에 두면 student ↔ inventory 순환 의존이 생긴다.
 */
@Service
public class EquipmentService {

  private final StudentRepository studentRepository;
  private final ItemRepository itemRepository;
  private final InventoryService inventoryService;
  private final StudentService studentService;
  private final GrowthRule growthRule;
  private final BattleRepository battleRepository;

  public EquipmentService(
      StudentRepository studentRepository,
      ItemRepository itemRepository,
      InventoryService inventoryService,
      StudentService studentService,
      GrowthBalance growthBalance,
      BattleRepository battleRepository) {
    this.studentRepository = studentRepository;
    this.itemRepository = itemRepository;
    this.inventoryService = inventoryService;
    this.studentService = studentService;
    this.growthRule = growthBalance.rule();
    this.battleRepository = battleRepository;
  }

  /**
   * 지팡이 장착 (null이면 해제). 확인 순서: 지팡이인가 → 가졌는가 → 레벨 → 학년.
   *
   * @return 바뀐 학생 정보 (능력치에 지팡이 마력 반영)
   */
  @Transactional
  public StudentResponse equip(Long accountId, String itemCode) {
    Student student = student(accountId);
    if (itemCode == null) {
      student.unequipStaff();
      return studentService.getMine(accountId);
    }
    Item item =
        itemRepository
            .findById(itemCode)
            .orElseThrow(() -> new BusinessException(ErrorCode.ITEM_NOT_EQUIPPABLE));
    if (item.getType() != ItemType.STAFF)
      throw new BusinessException(ErrorCode.ITEM_NOT_EQUIPPABLE);
    if (inventoryService.quantity(student.getId(), itemCode) < 1) {
      throw new BusinessException(ErrorCode.ITEM_NOT_OWNED);
    }
    if (student.getLevel() < item.getReqLevel()) {
      throw new BusinessException(
          ErrorCode.EQUIP_REQUIREMENT, Map.of("reason", "LEVEL", "reqLevel", item.getReqLevel()));
    }
    if (student.getYear() < item.getReqYear()) {
      throw new BusinessException(
          ErrorCode.EQUIP_REQUIREMENT, Map.of("reason", "YEAR", "reqYear", item.getReqYear()));
    }
    student.equipStaff(itemCode);
    return studentService.getMine(accountId);
  }

  /** 전투 밖 소모품 사용 (학생에게). 확인 순서: 소모품인가 → 가졌는가 → 효과가 있는가(가득이면 거절, 물약을 버리지 않게) → 원자적 차감 → 회복. */
  @Transactional
  public UseResponse use(Long accountId, String itemCode) {
    Student student = student(accountId);
    // 전투가 끝날 때 전투 쪽 HP·MP로 덮어쓰므로, 진행 중에 전투 밖에서 회복하면 물약만 사라진다 → 전투 안에서 쓰게 한다
    if (battleRepository.findByOngoingStudentId(student.getId()).isPresent()) {
      throw new BusinessException(ErrorCode.BATTLE_ALREADY_ONGOING);
    }
    Item item = itemRepository.findById(itemCode).orElse(null);
    if (item == null || item.getType() != ItemType.CONSUMABLE) {
      throw new BusinessException(ErrorCode.ITEM_NOT_USABLE);
    }
    if (inventoryService.quantity(student.getId(), itemCode) < 1) {
      throw new BusinessException(
          ErrorCode.NOT_ENOUGH_ITEMS, Map.of("itemCode", itemCode, "quantity", 0));
    }
    StatBlock max = student.stats(growthRule);
    boolean hpHelps = item.getHealHp() > 0 && student.getHp() < max.maxHp();
    boolean mpHelps = item.getHealMp() > 0 && student.getMp() < max.maxMp();
    if (!hpHelps && !mpHelps) throw new BusinessException(ErrorCode.ITEM_NO_EFFECT);

    int left = inventoryService.remove(student.getId(), itemCode, 1);
    int hpBefore = student.getHp();
    int mpBefore = student.getMp();
    student.changeHpMp(item.getHealHp(), item.getHealMp(), growthRule);
    return new UseResponse(
        itemCode,
        left,
        student.getHp(),
        student.getMp(),
        student.getHp() - hpBefore,
        student.getMp() - mpBefore);
  }

  private Student student(Long accountId) {
    return studentRepository
        .findByAccountId(accountId)
        .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
  }
}
