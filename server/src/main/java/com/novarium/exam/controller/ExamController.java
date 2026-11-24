package com.novarium.exam.controller;

import com.novarium.battle.dto.BattleResponse;
import com.novarium.battle.service.BattleService.StartResult;
import com.novarium.common.security.CurrentAccountId;
import com.novarium.exam.service.ExamService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/exams")
public class ExamController {

  private final ExamService examService;

  public ExamController(ExamService examService) {
    this.examService = examService;
  }

  /** 진급 시험 전투 시작. 새 전투면 201, 진행 중이던 시험이면 200 (들판 전투와 같은 응답 형식) */
  @PostMapping
  public ResponseEntity<BattleResponse> start(@CurrentAccountId Long accountId) {
    StartResult result = examService.start(accountId);
    return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(result.battle());
  }
}
