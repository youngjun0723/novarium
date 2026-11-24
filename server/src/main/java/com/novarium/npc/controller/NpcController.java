package com.novarium.npc.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.npc.service.NpcService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/npcs")
public class NpcController {

  private final NpcService npcService;

  public NpcController(NpcService npcService) {
    this.npcService = npcService;
  }

  /** 대화 기록 (대화형 미션 진행). 본문 없음 */
  @PostMapping("/{code}/talk")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void talk(@CurrentAccountId Long accountId, @PathVariable String code) {
    npcService.talk(accountId, code);
  }
}
