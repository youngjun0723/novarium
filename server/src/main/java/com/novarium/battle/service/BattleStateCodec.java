package com.novarium.battle.service;

import com.novarium.battle.domain.BattleSnapshot;
import com.novarium.battle.domain.BattleState;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** BattleState ↔ battle.state_json. 저장 모양은 {@link BattleSnapshot}이 정한다 */
@Component
public class BattleStateCodec {

  private final JsonMapper jsonMapper;

  public BattleStateCodec(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  public String write(BattleState state) {
    return jsonMapper.writeValueAsString(state.snapshot());
  }

  public BattleState read(String json) {
    return BattleState.restore(jsonMapper.readValue(json, BattleSnapshot.class));
  }
}
