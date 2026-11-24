package com.novarium.pet.controller;

import com.novarium.common.security.CurrentAccountId;
import com.novarium.pet.dto.PetDtos.AdoptRequest;
import com.novarium.pet.dto.PetDtos.CareResponse;
import com.novarium.pet.dto.PetDtos.PartyRequest;
import com.novarium.pet.dto.PetDtos.PetResponse;
import com.novarium.pet.dto.PetDtos.TrainRequest;
import com.novarium.pet.dto.PetDtos.TrainResponse;
import com.novarium.pet.service.PetService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pets")
public class PetController {

  private final PetService petService;

  public PetController(PetService petService) {
    this.petService = petService;
  }

  @GetMapping
  public List<PetResponse> list(@CurrentAccountId Long accountId) {
    return petService.list(accountId);
  }

  /** 돌봄소에서 알 받기 */
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public PetResponse adopt(
      @CurrentAccountId Long accountId, @Valid @RequestBody AdoptRequest request) {
    return petService.adopt(accountId, request.species());
  }

  /** 전투 동행 편성: 보낸 목록으로 통째로 바꾼다 (최대 2마리) */
  @PutMapping("/party")
  public List<PetResponse> party(
      @CurrentAccountId Long accountId, @Valid @RequestBody PartyRequest request) {
    return petService.setParty(accountId, request.petIds());
  }

  @PostMapping("/{petId}/hatch")
  public PetResponse hatch(@CurrentAccountId Long accountId, @PathVariable Long petId) {
    return petService.hatch(accountId, petId);
  }

  /** 먹이 1개 (MVP는 펫 먹이 1종이라 본문 없음) */
  @PostMapping("/{petId}/feed")
  public CareResponse feed(@CurrentAccountId Long accountId, @PathVariable Long petId) {
    return petService.feed(accountId, petId);
  }

  @PostMapping("/{petId}/pet")
  public CareResponse pat(@CurrentAccountId Long accountId, @PathVariable Long petId) {
    return petService.pat(accountId, petId);
  }

  @PostMapping("/{petId}/train")
  public TrainResponse train(
      @CurrentAccountId Long accountId,
      @PathVariable Long petId,
      @Valid @RequestBody TrainRequest request) {
    return petService.train(accountId, petId, request.stat());
  }
}
