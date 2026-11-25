package com.novarium.common.exception;

import org.springframework.http.HttpStatus;

/** API 에러 코드. 응답의 code 필드에 이름이 그대로 나간다 (docs/04-기술설계.md §4). */
public enum ErrorCode {
  // 공통
  BAD_REQUEST(HttpStatus.BAD_REQUEST, "잘못된 요청입니다"),
  VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다"),
  UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "인증이 필요합니다"),
  NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없습니다"),
  METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다"),
  UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 형식입니다"),
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다"),
  CONCURRENT_UPDATE(HttpStatus.CONFLICT, "다른 요청이 먼저 처리됐습니다. 다시 불러와 주세요"),
  TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "시도가 너무 많습니다. 잠시 뒤에 다시 해 주세요"),

  // 인증
  INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다"),
  INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요"),
  DUPLICATE_EMAIL(HttpStatus.CONFLICT, "이미 가입된 이메일입니다"),

  // 학생
  STUDENT_NOT_FOUND(HttpStatus.NOT_FOUND, "아직 학생을 만들지 않았습니다"),
  STUDENT_ALREADY_EXISTS(HttpStatus.CONFLICT, "이미 학생이 있습니다 (계정당 한 명)"),
  NOT_ENOUGH_ENERGY(HttpStatus.BAD_REQUEST, "기력이 부족합니다"),
  NOT_ENOUGH_CREDITS(HttpStatus.BAD_REQUEST, "학점이 부족합니다"),

  // 마법·수업
  SPELL_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 마법입니다"),
  SPELL_NOT_AVAILABLE(HttpStatus.BAD_REQUEST, "아직 배울 수 없는 마법입니다"),
  SPELL_ALREADY_LEARNED(HttpStatus.CONFLICT, "이미 익힌 마법입니다"),
  LESSON_IN_PROGRESS(HttpStatus.CONFLICT, "진행 중인 수업이 있습니다"),
  LESSON_NOT_FOUND(HttpStatus.NOT_FOUND, "수업을 찾을 수 없습니다"),
  LESSON_TOO_FAST(HttpStatus.BAD_REQUEST, "너무 빨리 끝냈습니다. 룬을 끝까지 따라 그려 주세요"),
  LESSON_EXPIRED(HttpStatus.BAD_REQUEST, "수업 시간이 지났습니다. 다시 시작해 주세요"),
  LESSON_ALREADY_SUBMITTED(HttpStatus.CONFLICT, "이미 결과를 낸 수업입니다"),

  // 미션·NPC
  MISSION_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 미션입니다"),
  MISSION_LOCKED(HttpStatus.BAD_REQUEST, "앞 미션을 먼저 끝내 주세요"),
  MISSION_ALREADY_ACCEPTED(HttpStatus.CONFLICT, "이미 받은 미션입니다"),
  MISSION_NOT_ACCEPTED(HttpStatus.BAD_REQUEST, "아직 받지 않은 미션입니다"),
  MISSION_NOT_REPORTABLE(HttpStatus.BAD_REQUEST, "아직 미션 조건을 채우지 못했습니다"),
  MISSION_ALREADY_COMPLETED(HttpStatus.CONFLICT, "이미 보상을 받은 미션입니다"),
  NPC_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 NPC입니다"),

  // 펫
  PET_NOT_FOUND(HttpStatus.NOT_FOUND, "펫을 찾을 수 없습니다"),
  PET_LIMIT(HttpStatus.CONFLICT, "더 이상 펫을 받을 수 없습니다"),
  PET_SPECIES_OWNED(HttpStatus.CONFLICT, "이미 같은 종의 펫이 있습니다"),
  PET_NOT_HATCHED(HttpStatus.BAD_REQUEST, "아직 알입니다. 먼저 부화시켜 주세요"),
  PET_ALREADY_HATCHED(HttpStatus.CONFLICT, "이미 부화했습니다"),
  PET_NOT_READY(HttpStatus.BAD_REQUEST, "아직 부화할 때가 아닙니다"),
  PET_PARTY_INVALID(HttpStatus.BAD_REQUEST, "파티는 서로 다른 부화한 펫 최대 2마리입니다"),
  PET_FULL(HttpStatus.BAD_REQUEST, "배가 불러서 더 먹지 않습니다"),
  PET_TOO_HUNGRY(HttpStatus.BAD_REQUEST, "배가 고파서 훈련할 수 없습니다. 먼저 먹이를 주세요"),
  PET_DAILY_LIMIT(HttpStatus.BAD_REQUEST, "오늘은 더 쓰다듬을 수 없습니다"),
  NOT_ENOUGH_ITEMS(HttpStatus.BAD_REQUEST, "아이템이 부족합니다"),

  // 상점·인벤토리
  SHOP_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 상점입니다"),
  ITEM_NOT_SOLD(HttpStatus.NOT_FOUND, "이 상점에서 팔지 않는 물건입니다"),
  NOT_ENOUGH_STARDUST(HttpStatus.BAD_REQUEST, "별가루가 부족합니다"),
  INVENTORY_FULL(HttpStatus.BAD_REQUEST, "가방에 더 넣을 수 없습니다 (아이템당 999개)"),

  // 장비·소모품
  ITEM_NOT_OWNED(HttpStatus.BAD_REQUEST, "가지고 있지 않은 아이템입니다"),
  ITEM_NOT_EQUIPPABLE(HttpStatus.BAD_REQUEST, "장착할 수 없는 아이템입니다"),
  EQUIP_REQUIREMENT(HttpStatus.BAD_REQUEST, "아직 장착할 수 없습니다"),
  ITEM_NOT_USABLE(HttpStatus.BAD_REQUEST, "쓸 수 없는 아이템입니다"),
  ITEM_NO_EFFECT(HttpStatus.BAD_REQUEST, "지금 써도 효과가 없습니다"),

  // 온실 쉼터
  REST_DAILY_LIMIT(HttpStatus.BAD_REQUEST, "오늘은 더 쉴 수 없습니다"),
  REST_NOT_NEEDED(HttpStatus.BAD_REQUEST, "이미 기운이 가득합니다"),

  // 기숙사
  NOT_FURNITURE(HttpStatus.BAD_REQUEST, "가구가 아닙니다"),
  OUT_OF_BOUNDS(HttpStatus.BAD_REQUEST, "가구가 방 밖으로 나갑니다"),
  OVERLAP(HttpStatus.BAD_REQUEST, "가구가 겹칩니다"),

  // 일일 퀘스트
  QUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 퀘스트입니다"),
  QUEST_EXPIRED(HttpStatus.BAD_REQUEST, "지난 날의 퀘스트입니다"),
  QUEST_NOT_COMPLETED(HttpStatus.BAD_REQUEST, "아직 퀘스트를 끝내지 못했습니다"),
  QUEST_ALREADY_CLAIMED(HttpStatus.CONFLICT, "이미 보상을 받은 퀘스트입니다"),

  // 진급 시험
  EXAM_NOT_AVAILABLE(HttpStatus.BAD_REQUEST, "아직 진급 시험을 볼 수 없습니다"),

  // 전투
  BATTLE_NOT_FOUND(HttpStatus.NOT_FOUND, "진행 중인 전투가 없습니다"),
  BATTLE_TURN_MISMATCH(HttpStatus.CONFLICT, "이미 처리된 명령입니다. 전투 상태를 다시 불러와 주세요"),
  BATTLE_ALREADY_ONGOING(HttpStatus.CONFLICT, "이미 진행 중인 전투가 있습니다"),
  BATTLE_NOT_ONGOING(HttpStatus.CONFLICT, "이미 끝난 전투입니다"),
  BATTLE_NOT_YOUR_TURN(HttpStatus.BAD_REQUEST, "지금은 그 유닛의 차례가 아닙니다"),
  BATTLE_INVALID_TARGET(HttpStatus.BAD_REQUEST, "그 대상에게는 할 수 없습니다"),
  BATTLE_UNKNOWN_SPELL(HttpStatus.BAD_REQUEST, "쓸 수 없는 마법입니다"),
  BATTLE_SPELL_COOLDOWN(HttpStatus.BAD_REQUEST, "아직 다시 쓸 수 없습니다"),
  BATTLE_NOT_ENOUGH_MP(HttpStatus.BAD_REQUEST, "마력이 부족합니다"),
  BATTLE_CANNOT_FLEE(HttpStatus.BAD_REQUEST, "도망칠 수 없습니다");

  private final HttpStatus status;
  private final String message;

  ErrorCode(HttpStatus status, String message) {
    this.status = status;
    this.message = message;
  }

  public HttpStatus status() {
    return status;
  }

  public String message() {
    return message;
  }
}
