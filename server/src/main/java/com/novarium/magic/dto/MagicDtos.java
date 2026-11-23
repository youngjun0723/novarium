package com.novarium.magic.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.novarium.battle.domain.Spell;
import com.novarium.magic.domain.Grade;
import com.novarium.magic.domain.SpellEligibility;
import com.novarium.student.domain.Element;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** 마법·수업 API 요청·응답 (docs/04 마법·수업) */
public final class MagicDtos {

  private MagicDtos() {}

  /**
   * 마법 목록 한 줄.
   *
   * @param available 지금 수업을 시작할 수 있는지 (조건 충족 + 아직 못 익힘)
   * @param unavailableReason 배울 수 없는 이유 (YEAR·LEVEL·PREREQUISITE). 익혔거나 배울 수 있으면 없음
   */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record SpellResponse(
      String code,
      String name,
      Element element,
      int tier,
      Spell.Target target,
      int power,
      int mpCost,
      int reqYear,
      int reqLevel,
      String reqSpellCode,
      int progress,
      int required,
      boolean learned,
      boolean available,
      SpellEligibility.Reason unavailableReason,
      int creditCost,
      int energyCost) {}

  public record StartLessonRequest(@NotBlank String spellCode) {}

  /**
   * @param expiresAt 이때까지 결과를 내야 한다 (서버 시계 기준)
   */
  public record LessonStartResponse(
      Long id, String spellCode, Instant startedAt, Instant expiresAt, int credits, int energy) {}

  /** 클라이언트는 정확도만 보낸다. 시간은 서버가 잰다 */
  public record LessonResultRequest(
      @NotNull @DecimalMin("0.0") @DecimalMax("1.0") Double accuracy) {}

  /**
   * @param newlyLearned 이번 수업으로 습득했으면 true (연출용)
   */
  public record LessonResultResponse(
      Grade grade, int gained, int progress, int required, boolean learned, boolean newlyLearned) {}
}
