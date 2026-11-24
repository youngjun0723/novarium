package com.novarium.mission.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.mission.dto.MissionDtos.MissionResponse;
import com.novarium.mission.dto.MissionDtos.ReportResponse;
import com.novarium.mission.service.MissionService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/missions")
public class MissionController {

  private final MissionService missionService;

  public MissionController(MissionService missionService) {
    this.missionService = missionService;
  }

  @GetMapping
  public List<MissionResponse> list(@CurrentAccountId Long accountId) {
    return missionService.list(accountId);
  }

  @PostMapping("/{code}/accept")
  public MissionResponse accept(@CurrentAccountId Long accountId, @PathVariable String code) {
    return missionService.accept(accountId, code);
  }

  @PostMapping("/{code}/report")
  public ReportResponse report(@CurrentAccountId Long accountId, @PathVariable String code) {
    return missionService.report(accountId, code);
  }
}
