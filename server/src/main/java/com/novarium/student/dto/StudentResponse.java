package com.novarium.student.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import java.time.Instant;

/**
 * 내 학생 정보. energy는 조회 시점 기준으로 계산한 값이다.
 *
 * @param nextEnergyAt 다음 1이 회복되는 시각 (가득 찼으면 null). 클라이언트 타이머용
 * @param stats 장착한 지팡이의 마력까지 더한 능력치
 * @param staffItemCode 장착한 지팡이 (없으면 생략)
 */
public record StudentResponse(
    Long id,
    String name,
    Element mainElement,
    AppearanceDto appearance,
    int stardust,
    int energy,
    int maxEnergy,
    Instant nextEnergyAt,
    int level,
    int exp,
    Integer expToNext,
    int year,
    int credits,
    int hp,
    int mp,
    StatBlock stats,
    @JsonInclude(JsonInclude.Include.NON_NULL) String staffItemCode) {}
