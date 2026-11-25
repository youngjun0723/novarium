package com.novarium.dorm.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.dorm.dto.DormDtos.RoomResponse;
import com.novarium.dorm.dto.DormDtos.SaveRequest;
import com.novarium.dorm.service.DormService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dorm/room")
public class DormController {

  private final DormService dormService;

  public DormController(DormService dormService) {
    this.dormService = dormService;
  }

  /** 내 방: 크기, version, 놓인 가구, 가진 가구(놓은 수 포함) */
  @GetMapping
  public RoomResponse room(@CurrentAccountId Long accountId) {
    return dormService.room(accountId);
  }

  /** 배치 전체 저장. 읽었던 version을 함께 보낸다 (다르면 409 CONCURRENT_UPDATE) */
  @PutMapping
  public RoomResponse save(
      @CurrentAccountId Long accountId, @Valid @RequestBody SaveRequest request) {
    return dormService.save(accountId, request.version(), request.toPlacements());
  }
}
