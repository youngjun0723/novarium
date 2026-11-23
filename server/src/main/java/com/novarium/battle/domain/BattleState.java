package com.novarium.battle.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 전투 한 판의 상태 (docs/03 §2.6: 서버만 가진다). 규칙은 {@link BattleEngine}에 있고 여기는 데이터만 둔다. battle.state_json
 * 저장·복원(스냅샷 레코드 + 복원 팩토리)은 M4-4에서 붙인다.
 *
 * <p>유닛 id = 목록 인덱스 = 아군 먼저, 그다음 적의 편성 순서.
 */
public final class BattleState {

  public static final int MAX_ALLIES = 3;
  public static final int MAX_ENEMIES = 3;

  public enum Status {
    ONGOING,
    WON,
    LOST,
    FLED
  }

  /** 승리 보상. 경험치는 살아 있는 아군 각각에게, 별가루·아이템은 학생에게 (적용은 서비스) */
  public record Rewards(int exp, int stardust, List<String> items) {
    public Rewards {
      items = List.copyOf(items);
    }
  }

  private final List<BattleUnit> units;
  private final boolean fleeable;
  private Status status = Status.ONGOING;
  private boolean started;
  private int turn;
  private Integer actorId;
  private Rewards rewards;

  private BattleState(List<BattleUnit> units, boolean fleeable) {
    this.units = List.copyOf(units);
    this.fleeable = fleeable;
  }

  /**
   * @param allies 학생 1(맨 앞) + 펫 최대 2
   * @param enemies 몬스터 1~3
   * @param fleeable 도망 가능 여부 (진급 시험·보스전은 false)
   */
  public static BattleState of(
      List<BattleUnit> allies, List<BattleUnit> enemies, boolean fleeable) {
    if (allies.isEmpty() || allies.size() > MAX_ALLIES) {
      throw new IllegalArgumentException("아군은 1~" + MAX_ALLIES + "명");
    }
    if (enemies.isEmpty() || enemies.size() > MAX_ENEMIES) {
      throw new IllegalArgumentException("적은 1~" + MAX_ENEMIES + "마리");
    }
    if (allies.getFirst().kind() != BattleUnit.Kind.STUDENT
        || allies.stream().skip(1).anyMatch(u -> u.kind() != BattleUnit.Kind.PET)) {
      throw new IllegalArgumentException("아군은 학생 1명(맨 앞) + 펫");
    }
    if (enemies.stream().anyMatch(u -> u.kind() != BattleUnit.Kind.MONSTER)) {
      throw new IllegalArgumentException("적은 몬스터만");
    }
    List<BattleUnit> all = new ArrayList<>(allies);
    all.addAll(enemies);
    // 모두 검사한 뒤에 id를 매긴다: 중간에 실패해도 앞 유닛에 id가 남아 다시 쓸 수 없게 되지 않도록
    for (BattleUnit u : all) {
      if (!u.isAlive()) throw new IllegalArgumentException("쓰러진 유닛은 전투에 나설 수 없습니다");
      if (u.id() != -1) throw new IllegalArgumentException("이미 다른 전투에 쓰인 유닛입니다");
    }
    for (int i = 0; i < all.size(); i++) all.get(i).assignId(i);
    return new BattleState(all, fleeable);
  }

  /** 저장용 값 (battle.state_json) */
  public BattleSnapshot snapshot() {
    return new BattleSnapshot(
        fleeable,
        status,
        started,
        turn,
        actorId,
        rewards,
        units.stream().map(BattleUnit::snapshot).toList());
  }

  /** 저장한 값에서 되살린다. of()와 달리 쓰러진 유닛·끝난 전투도 그대로 받는다 */
  public static BattleState restore(BattleSnapshot s) {
    List<BattleUnit> restored = new ArrayList<>();
    for (int i = 0; i < s.units().size(); i++) {
      BattleUnit u = BattleUnit.restore(s.units().get(i));
      u.assignId(i);
      restored.add(u);
    }
    BattleState state = new BattleState(restored, s.fleeable());
    state.status = Objects.requireNonNull(s.status());
    state.started = s.started();
    state.turn = s.turn();
    state.actorId = s.actorId();
    state.rewards = s.rewards();
    return state;
  }

  public List<BattleUnit> units() {
    return units;
  }

  /** 없는 id면 null */
  public BattleUnit unitOrNull(int id) {
    return id >= 0 && id < units.size() ? units.get(id) : null;
  }

  public BattleUnit unit(int id) {
    return Objects.requireNonNull(unitOrNull(id), "없는 유닛");
  }

  public BattleUnit student() {
    return units.getFirst();
  }

  public List<BattleUnit> alive(BattleUnit.Side side) {
    return units.stream().filter(u -> u.side() == side && u.isAlive()).toList();
  }

  public boolean fleeable() {
    return fleeable;
  }

  public Status status() {
    return status;
  }

  public boolean started() {
    return started;
  }

  /** 받아들인 명령 수. 클라이언트가 보낸 turn과 비교해 같은 명령의 중복 반영을 막는다 (docs/03 §2.6) */
  public int turn() {
    return turn;
  }

  /** 명령을 기다리는 아군 유닛 id. 진행 중이 아니면 null */
  public Integer actorId() {
    return actorId;
  }

  /** 승리했을 때만 */
  public Rewards rewards() {
    return rewards;
  }

  // --- BattleEngine 전용 ---

  void markStarted() {
    started = true;
  }

  void nextTurn() {
    turn++;
  }

  void setActorId(Integer actorId) {
    this.actorId = actorId;
  }

  void finish(Status status, Rewards rewards) {
    this.status = status;
    this.rewards = rewards;
    this.actorId = null;
  }
}
