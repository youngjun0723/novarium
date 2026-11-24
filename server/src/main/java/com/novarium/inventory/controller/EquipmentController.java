package com.novarium.inventory.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.inventory.dto.EquipmentDtos.EquipRequest;
import com.novarium.inventory.dto.EquipmentDtos.UseResponse;
import com.novarium.inventory.service.EquipmentService;
import com.novarium.student.dto.StudentResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class EquipmentController {

  private final EquipmentService equipmentService;

  public EquipmentController(EquipmentService equipmentService) {
    this.equipmentService = equipmentService;
  }

  /** 지팡이 장착 {itemCode} (null이면 해제) → 내 학생 정보 */
  @PutMapping("/api/v1/students/me/equipment")
  public StudentResponse equip(
      @CurrentAccountId Long accountId, @RequestBody EquipRequest request) {
    return equipmentService.equip(accountId, request.itemCode());
  }

  /** 전투 밖 소모품 사용 (학생에게) */
  @PostMapping("/api/v1/inventory/{itemCode}/use")
  public UseResponse use(@CurrentAccountId Long accountId, @PathVariable String itemCode) {
    return equipmentService.use(accountId, itemCode);
  }
}
