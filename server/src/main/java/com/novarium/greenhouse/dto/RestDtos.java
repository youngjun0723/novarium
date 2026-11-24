package com.novarium.greenhouse.dto;

/** 온실 쉼터 API (docs/04) */
public final class RestDtos {

  private RestDtos() {}

  public record RestInfo(int restsLeft, int energyCost) {}

  /** 쉰 뒤: HP·MP(가득), 남은 기력, 오늘 남은 휴식 */
  public record RestResponse(int hp, int mp, int energy, int restsLeft) {}
}
