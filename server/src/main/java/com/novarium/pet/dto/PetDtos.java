package com.novarium.pet.dto;

import com.novarium.pet.domain.Pet;
import com.novarium.pet.domain.PetRule;
import com.novarium.pet.domain.PetStage;
import com.novarium.pet.domain.PetStat;
import com.novarium.pet.domain.Species;
import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

/** 펫 API 요청·응답 (docs/04 펫) */
public final class PetDtos {

  private PetDtos() {}

  public record AdoptRequest(@NotNull Species species) {}

  public record TrainRequest(@NotNull PetStat stat) {}

  /** 전투에 데려갈 펫 (보낸 목록으로 통째로 바꾼다, 빈 목록 = 혼자) */
  public record PartyRequest(@NotNull List<@NotNull Long> petIds) {}

  /**
   * @param hunger now 시점 계산값 (docs/04: hunger는 계산값)
   * @param hatchAt 알이면 부화할 수 있는 시각, 부화했으면 null
   * @param secondsToHatch 알이면 서버 시계로 부화까지 남은 초(올림, 0 이상), 부화했으면 null — 기기 시계가 달라도 이 값부터 센다
   * @param stats 전투 능력치 변환값 (docs/03 §6.2)
   */
  public record PetResponse(
      Long id,
      Species species,
      Element element,
      PetStage stage,
      int hunger,
      int affection,
      int str,
      int agi,
      int mag,
      int level,
      int exp,
      int hp,
      StatBlock stats,
      boolean inParty,
      Instant obtainedAt,
      Instant hatchAt,
      Long secondsToHatch,
      int patsLeft) {

    public static PetResponse of(Pet pet, Instant now, PetRule rule) {
      return new PetResponse(
          pet.getId(),
          pet.getSpecies(),
          pet.getSpecies().element(),
          pet.getStage(),
          pet.hungerAt(now, rule),
          pet.getAffection(),
          pet.getStr(),
          pet.getAgi(),
          pet.getMag(),
          pet.getLevel(),
          pet.getExp(),
          pet.getHp(),
          pet.battleStats(rule),
          pet.isInParty(),
          pet.getObtainedAt(),
          pet.isHatched() ? null : pet.hatchAt(rule),
          pet.isHatched() ? null : secondsUntil(now, pet.hatchAt(rule)),
          pet.isHatched() ? pet.patsLeft(now, rule) : 0);
    }

    private static long secondsUntil(Instant now, Instant at) {
      long ms = Math.max(0, java.time.Duration.between(now, at).toMillis());
      return (ms + 999) / 1000;
    }
  }

  /**
   * 먹이·쓰다듬기 결과.
   *
   * @param grewUp 이번에 성체가 됐는지
   * @param foodLeft 먹이를 줬으면 남은 먹이 수, 아니면 null
   */
  public record CareResponse(PetResponse pet, boolean grewUp, Integer foodLeft) {}

  /**
   * 훈련 결과. 실패해도 기력은 쓴다.
   *
   * @param energy 학생의 남은 기력
   */
  public record TrainResponse(
      PetResponse pet, boolean success, PetStat stat, int gained, boolean grewUp, int energy) {}
}
