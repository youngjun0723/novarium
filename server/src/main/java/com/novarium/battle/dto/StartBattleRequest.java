package com.novarium.battle.dto;

import com.novarium.battle.domain.Field;
import jakarta.validation.constraints.NotNull;

/** 전투 시작: 클라이언트는 어느 들판에서 몬스터와 닿았는지만 알린다. 몬스터 구성은 서버가 조우표로 정한다 */
public record StartBattleRequest(@NotNull Field field) {}
