package com.novarium.battle.controller;

import com.novarium.battle.dto.BattleCommandRequest;
import com.novarium.battle.dto.BattleResponse;
import com.novarium.battle.dto.StartBattleRequest;
import com.novarium.battle.service.BattleService;
import com.novarium.common.security.CurrentAccountId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/battles")
public class BattleController {

  private final BattleService battleService;

  public BattleController(BattleService battleService) {
    this.battleService = battleService;
  }

  /** 새 전투면 201, 진행 중이던 전투를 돌려주면 200 */
  @PostMapping
  public ResponseEntity<BattleResponse> start(
      @CurrentAccountId Long accountId, @Valid @RequestBody StartBattleRequest request) {
    BattleService.StartResult result = battleService.start(accountId, request.field());
    return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(result.battle());
  }

  @GetMapping("/current")
  public BattleResponse current(@CurrentAccountId Long accountId) {
    return battleService.current(accountId);
  }

  @PostMapping("/{battleId}/commands")
  public BattleResponse command(
      @CurrentAccountId Long accountId,
      @PathVariable Long battleId,
      @Valid @RequestBody BattleCommandRequest request) {
    return battleService.command(accountId, battleId, request);
  }
}
