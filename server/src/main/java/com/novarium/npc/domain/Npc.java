package com.novarium.npc.domain;

import java.util.Arrays;
import java.util.Optional;

/** 말을 걸 수 있는 NPC. 코드는 클라이언트 src/data/npcs.ts의 code와 같다 */
public enum Npc {
  /** 학교장 (메인 미션을 주고 보고받는다) */
  PRINCIPAL("principal"),
  /** 불 선생님 */
  DORKAN("dorkan"),
  /** 서리 선생님 */
  SEIRA("seira"),
  /** 돌봄소 조교 (M6-3) */
  PIPPIN("pippin"),
  /** 기숙사 가구점 (M7-5) */
  ROSALYN("rosalyn");

  private final String code;

  Npc(String code) {
    this.code = code;
  }

  public String code() {
    return code;
  }

  public static Optional<Npc> fromCode(String code) {
    return Arrays.stream(values()).filter(n -> n.code.equals(code)).findFirst();
  }
}
