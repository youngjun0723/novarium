package com.novarium.quest.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.quest.dto.QuestDtos.ClaimResponse;
import com.novarium.quest.dto.QuestDtos.DailyResponse;
import com.novarium.quest.service.QuestService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/quests/daily")
public class QuestController {

  private final QuestService questService;

  public QuestController(QuestService questService) {
    this.questService = questService;
  }

  /** 오늘(04시 KST 기준)의 퀘스트 3개 + 진행도·받음 여부 + 보상 */
  @GetMapping
  public DailyResponse daily(@CurrentAccountId Long accountId) {
    return questService.daily(accountId);
  }

  @PostMapping("/{id}/claim")
  public ClaimResponse claim(@CurrentAccountId Long accountId, @PathVariable Long id) {
    return questService.claim(accountId, id);
  }
}
