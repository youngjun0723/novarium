package com.novarium.battle.service;

import com.novarium.battle.domain.Battle;
import com.novarium.battle.domain.BattleAction;
import com.novarium.battle.domain.BattleEngine;
import com.novarium.battle.domain.BattleEvent;
import com.novarium.battle.domain.BattleState;
import com.novarium.battle.domain.BattleState.Status;
import com.novarium.battle.domain.BattleUnit;
import com.novarium.battle.domain.Encounter;
import com.novarium.battle.domain.EncounterTable;
import com.novarium.battle.domain.Field;
import com.novarium.battle.domain.Monster;
import com.novarium.battle.domain.SpellDefinition;
import com.novarium.battle.dto.BattleCommandRequest;
import com.novarium.battle.dto.BattleResponse;
import com.novarium.battle.repository.BattleRepository;
import com.novarium.battle.repository.EncounterRepository;
import com.novarium.battle.repository.MonsterRepository;
import com.novarium.battle.repository.SpellDefinitionRepository;
import com.novarium.common.event.GameEvent.BattleWon;
import com.novarium.common.event.GameEvent.ExamPassed;
import com.novarium.common.event.GameEvent.MonsterDefeated;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.DataIntegrity;
import com.novarium.common.exception.ErrorCode;
import com.novarium.common.random.RandomProvider;
import com.novarium.common.random.SeededRandom;
import com.novarium.inventory.service.InventoryService;
import com.novarium.item.domain.Item;
import com.novarium.item.domain.ItemType;
import com.novarium.item.repository.ItemRepository;
import com.novarium.magic.service.SpellBook;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.domain.GrowthRule;
import com.novarium.student.domain.StatBlock;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 전투 세션 (docs/03 §2.6, docs/04 전투 API). 판정은 {@link BattleEngine}이 하고, 여기서는 소유자 확인·턴 확인·상태 저장/복원·결과
 * 반영을 한 트랜잭션으로 묶는다.
 */
@Service
public class BattleService {

  private final StudentRepository studentRepository;
  private final BattleRepository battleRepository;
  private final EncounterRepository encounterRepository;
  private final MonsterRepository monsterRepository;
  private final SpellDefinitionRepository spellRepository;
  private final InventoryService inventoryService;
  private final SpellBook spellBook;
  private final BattleEngine engine;
  private final BattleStateCodec codec;
  private final RandomProvider random;
  private final StudentBalance studentBalance;
  private final GrowthRule growthRule;
  private final Clock clock;
  private final ApplicationEventPublisher publisher;
  private final PetCompanions petCompanions;
  private final ItemRepository itemRepository;

  @PersistenceContext private EntityManager entityManager;

  public BattleService(
      StudentRepository studentRepository,
      BattleRepository battleRepository,
      EncounterRepository encounterRepository,
      MonsterRepository monsterRepository,
      SpellDefinitionRepository spellRepository,
      InventoryService inventoryService,
      SpellBook spellBook,
      BattleEngine engine,
      BattleStateCodec codec,
      RandomProvider random,
      StudentBalance studentBalance,
      GrowthBalance growthBalance,
      Clock clock,
      ApplicationEventPublisher publisher,
      PetCompanions petCompanions,
      ItemRepository itemRepository) {
    this.studentRepository = studentRepository;
    this.battleRepository = battleRepository;
    this.encounterRepository = encounterRepository;
    this.monsterRepository = monsterRepository;
    this.spellRepository = spellRepository;
    this.inventoryService = inventoryService;
    this.spellBook = spellBook;
    this.engine = engine;
    this.codec = codec;
    this.random = random;
    this.studentBalance = studentBalance;
    this.growthRule = growthBalance.rule();
    this.clock = clock;
    this.publisher = publisher;
    this.petCompanions = petCompanions;
    this.itemRepository = itemRepository;
  }

  /**
   * @param created 새로 만들었으면 true, 진행 중이던 전투를 돌려주면 false
   */
  public record StartResult(BattleResponse battle, boolean created) {}

  /** 들판 전투 시작. 진행 중인 전투가 있으면 새로 만들지 않고 그것을 돌려준다 (새로고침해도 이어서) */
  @Transactional
  public StartResult start(Long accountId, Field field) {
    Student student = student(accountId);
    Optional<Battle> ongoing = battleRepository.findByOngoingStudentId(student.getId());
    if (ongoing.isPresent()) {
      Battle b = ongoing.get();
      return new StartResult(BattleResponse.of(b, codec.read(b.getStateJson()), List.of()), false);
    }

    // 조우는 서버가 정한다: 클라이언트는 들판만 알린다
    return open(student, Battle.Kind.FIELD, field, rnd -> encounter(field, rnd), true);
  }

  /**
   * 진급 시험 전투 시작 (docs/03 §5.3). 응시 조건은 부르는 쪽(ExamService)이 같은 트랜잭션에서 먼저 확인한다.
   *
   * <p>출신 마을 들판의 시험 몬스터 1마리와 단독으로, 도망 불가. 진행 중인 시험이 있으면 그것을 돌려주고, 들판 전투 중이면 409.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public Optional<StartResult> ongoingExam(Long accountId) {
    return battleRepository
        .findByOngoingStudentId(student(accountId).getId())
        .filter(b -> b.getKind() == Battle.Kind.EXAM)
        .map(b ->
            new StartResult(BattleResponse.of(b, codec.read(b.getStateJson()), List.of()), false));
  }

  /**
   * 새 진급 시험 전투. 진행 중인 시험이면 그것을, 들판 전투 중이면 409.
   *
   * <p>같은 학생의 시작 요청 두 개가 동시에 오면 늦은 쪽은 UNIQUE(ongoing_student_id)에 걸려 409 — 클라이언트는 GET
   * /battles/current로 이어 간다 (flush 실패 뒤의 세션은 다시 쓸 수 없어 여기서 재조회하지 않는다).
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public StartResult startExam(Long accountId) {
    Student student = student(accountId);
    Optional<Battle> ongoing = battleRepository.findByOngoingStudentId(student.getId());
    if (ongoing.isPresent()) {
      Battle b = ongoing.get();
      if (b.getKind() != Battle.Kind.EXAM) {
        throw new BusinessException(ErrorCode.BATTLE_ALREADY_ONGOING);
      }
      return new StartResult(BattleResponse.of(b, codec.read(b.getStateJson()), List.of()), false);
    }
    Field home =
        Field.homeOf(student.getMainElement())
            .orElseThrow(
                () -> new IllegalStateException("출신 마을이 없는 원소: " + student.getMainElement()));
    Monster examiner =
        monsterRepository
            .findByFieldAndExamTrue(home)
            .orElseThrow(() -> new IllegalStateException("시험 몬스터가 없는 들판: " + home));
    return open(student, Battle.Kind.EXAM, home, rnd -> List.of(monsterUnit(examiner)), false);
  }

  /** 전투를 만들어 첫 차례까지 진행하고 저장한다 (들판·시험 공통) */
  private StartResult open(
      Student student,
      Battle.Kind kind,
      Field field,
      Function<SeededRandom, List<BattleUnit>> enemies,
      boolean fleeable) {
    // 전투를 만들면 학생 행의 version도 올린다: 휴식·물약(전투 밖)이 '진행 중 전투 없음'을 확인한 직후 전투가 시작되면
    // 그 회복이 전투 종료 때 덮어써진다. 학생 행을 함께 '바꾼 것'으로 만들어 겹친 쪽이 낙관적 락 충돌(409)로 실패하게 한다
    entityManager.lock(student, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    long seed = newSeed();
    SeededRandom rnd = new SeededRandom(seed);
    Instant now = clock.instant();
    // 아군: 학생 + 파티 펫(배고프면 이번 전투만 빠짐). 들판·시험 모두 (사용자 결정 2026-11-24: 시험도 펫 동행)
    List<BattleUnit> allies = new ArrayList<>();
    allies.add(studentUnit(student));
    allies.addAll(petCompanions.party(student.getId(), now));
    BattleState state = BattleState.of(allies, enemies.apply(rnd), fleeable);
    List<BattleEvent> events = engine.start(state, rnd);

    Battle battle = Battle.start(student.getId(), kind, field, seed, now);
    battle.record(codec.write(state), rnd.state(), state.turn(), state.status(), now);
    try {
      battleRepository.saveAndFlush(battle);
    } catch (DataIntegrityViolationException e) {
      // 같은 학생의 시작 요청 두 개가 동시에 '진행 중 없음'을 통과한 경우 → UNIQUE(ongoing_student_id)가 막는다
      if (DataIntegrity.violates(e, "uk_battle_ongoing")) {
        throw new BusinessException(ErrorCode.BATTLE_ALREADY_ONGOING);
      }
      throw e;
    }
    if (state.status() == Status.ONGOING) {
      return new StartResult(BattleResponse.of(battle, state, events), true);
    }
    Outcome outcome = applyResult(student, battle, state);
    return new StartResult(
        BattleResponse.of(battle, state, events, outcome.levels(), outcome.petLevels()), true);
  }

  @Transactional(readOnly = true)
  public BattleResponse current(Long accountId) {
    Student student = student(accountId);
    Battle battle =
        battleRepository
            .findByOngoingStudentId(student.getId())
            .orElseThrow(() -> new BusinessException(ErrorCode.BATTLE_NOT_FOUND));
    return BattleResponse.of(battle, codec.read(battle.getStateJson()), List.of());
  }

  /**
   * 명령 하나를 처리한다. 전투 진행·학생 보상·인벤토리가 한 트랜잭션이라 어느 하나가 실패하면 전부 되돌아간다.
   *
   * <p>중복 방지 두 겹: ① turn이 다르면 409 (재시도·연타) ② 같은 turn이 동시에 오면 @Version 낙관적 락으로 나중 커밋이 실패 (409)
   */
  @Transactional
  public BattleResponse command(Long accountId, Long battleId, BattleCommandRequest request) {
    Student student = student(accountId);
    // 남의 전투도 '없음'과 같은 404: 다른 사람의 전투 id가 있는지조차 알려 주지 않는다
    Battle battle =
        battleRepository
            .findById(battleId)
            .filter(b -> b.isOwnedBy(student.getId()))
            .orElseThrow(() -> new BusinessException(ErrorCode.BATTLE_NOT_FOUND));
    if (request.turn() != battle.getTurn()) {
      throw new BusinessException(ErrorCode.BATTLE_TURN_MISMATCH);
    }
    if (battle.getStatus() != Status.ONGOING) {
      throw new BusinessException(ErrorCode.BATTLE_NOT_ONGOING);
    }

    BattleState state = codec.read(battle.getStateJson());
    SeededRandom rnd = new SeededRandom(battle.getRngState());
    BattleAction action =
        request.action() == BattleCommandRequest.ActionType.ITEM
            ? itemAction(student, request)
            : request.toAction();
    List<BattleEvent> events = engine.command(state, request.actor(), action, rnd);

    battle.record(codec.write(state), rnd.state(), state.turn(), state.status(), clock.instant());
    // 전투 행(@Version)을 먼저 flush: 같은 턴 명령이 동시에 와도 보상(인벤토리 INSERT)보다 먼저 버전 충돌로 걸러져
    // 409 CONCURRENT_UPDATE가 된다 (늦게 걸리면 인벤토리 PK 중복으로 500)
    battleRepository.saveAndFlush(battle);
    if (state.status() == Status.ONGOING) return BattleResponse.of(battle, state, events);
    Outcome outcome = applyResult(student, battle, state);
    return BattleResponse.of(battle, state, events, outcome.levels(), outcome.petLevels());
  }

  /**
   * 끝난 전투를 학생에게 반영한다 (docs/03 §2.5). 이기면 처치·승리 이벤트를 발행한다 — 미션 진행도가 같은 트랜잭션에서 오른다.
   *
   * @return 학생·동행 펫이 오른 레벨 수
   */
  private Outcome applyResult(Student student, Battle battle, BattleState state) {
    int levels = applyStudentResult(student, battle, state);
    // 펫은 보상을 받은 뒤의 학생 레벨을 넘지 못한다 → 학생 다음에
    Map<String, Integer> petLevels =
        petCompanions.applyResult(student.getId(), state, student.getLevel());
    return new Outcome(levels, petLevels);
  }

  /** 전투 결과로 오른 레벨 수 (학생, 동행 펫 종별) */
  private record Outcome(int levels, Map<String, Integer> petLevels) {}

  private int applyStudentResult(Student student, Battle battle, BattleState state) {
    BattleUnit me = state.student();
    return switch (state.status()) {
      case WON -> {
        student.setHpMp(me.hp(), me.mp(), growthRule);
        BattleState.Rewards rewards = state.rewards();
        student.gainStardust(rewards.stardust(), studentBalance.maxStardust());
        if (!rewards.items().isEmpty()) inventoryService.addAll(student.getId(), rewards.items());
        publishVictory(student, battle, state);
        // 레벨업하면 HP·MP가 차므로 HP 반영 뒤에
        yield student.gainExp(rewards.exp(), growthRule);
      }
      case LOST -> {
        // 패배 페널티 없음: HP 1로 마을에 돌아간다
        student.setHpMp(1, me.mp(), growthRule);
        yield 0;
      }
      case FLED -> {
        student.setHpMp(me.hp(), me.mp(), growthRule);
        yield 0;
      }
      case ONGOING -> throw new IllegalStateException("진행 중인 전투는 반영하지 않습니다");
    };
  }

  /** 이긴 전투: 쓰러뜨린 몬스터마다 MonsterDefeated, 그리고 BattleWon(펫 동행 여부) */
  private void publishVictory(Student student, Battle battle, BattleState state) {
    boolean withPet = false;
    for (BattleUnit unit : state.units()) {
      if (unit.kind() == BattleUnit.Kind.MONSTER) {
        // 시험 전투도 배경용으로 출신 들판을 저장하지만, 시험 몬스터 처치는 들판 처치로 세지 않는다 (field = null)
        Field field = battle.getKind() == Battle.Kind.EXAM ? null : battle.getField();
        publisher.publishEvent(new MonsterDefeated(student.getId(), unit.code(), field));
      } else if (unit.kind() == BattleUnit.Kind.PET && unit.isAlive()) {
        // "펫과 함께 이김"은 끝까지 살아 있던 펫만 (쓰러진 펫은 경험치·애정도 못 받는다)
        withPet = true;
      }
    }
    publisher.publishEvent(new BattleWon(student.getId(), withPet));
    if (battle.getKind() == Battle.Kind.EXAM) {
      publisher.publishEvent(new ExamPassed(student.getId()));
    }
  }

  /**
   * 전투 중 소모품 (docs/03 §2.3): 회복량은 서버의 아이템 데이터로 채우고, 같은 트랜잭션에서 1개 차감한다. 엔진이 명령을 거절하면(차례 아님 등) 차감도 함께
   * 롤백된다.
   */
  private BattleAction itemAction(Student student, BattleCommandRequest request) {
    if (request.target() == null) throw new BusinessException(ErrorCode.BATTLE_INVALID_TARGET);
    Item item =
        request.itemCode() == null
            ? null
            : itemRepository.findById(request.itemCode()).orElse(null);
    if (item == null || item.getType() != ItemType.CONSUMABLE) {
      throw new BusinessException(ErrorCode.ITEM_NOT_USABLE);
    }
    inventoryService.remove(student.getId(), item.getCode(), 1);
    return new BattleAction.UseItem(
        item.getCode(), item.getHealHp(), item.getHealMp(), request.target());
  }

  private Student student(Long accountId) {
    return studentRepository
        .findByAccountId(accountId)
        .orElseThrow(() -> new BusinessException(ErrorCode.STUDENT_NOT_FOUND));
  }

  private BattleUnit studentUnit(Student s) {
    // 장착한 지팡이의 마력까지 (M7-2). HP·MP 최대치는 지팡이와 무관
    String staff = s.getStaffItemCode();
    int staffMag =
        staff == null ? 0 : itemRepository.findById(staff).map(Item::getMagBonus).orElse(0);
    StatBlock stats = s.stats(growthRule, staffMag);
    return BattleUnit.student(
        s.getName(),
        s.getMainElement(),
        stats,
        // HP 0이면 1로(쓰러진 채 나설 수 없음), 밸런스 조정으로 최대치가 줄었으면 최대치로
        Math.clamp(s.getHp(), 1, stats.maxHp()),
        Math.min(s.getMp(), stats.maxMp()),
        // 수업으로 익힌 마법 + 입학 때 아는 주 원소 1단계 (M5-1)
        spellBook.battleSpells(s));
  }

  private List<BattleUnit> encounter(Field field, RandomProvider rnd) {
    List<Encounter> rows = encounterRepository.findByFieldOrderByMonsterCode(field);
    if (rows.isEmpty()) throw new IllegalStateException("조우표가 없는 들판: " + field);
    List<String> codes =
        EncounterTable.of(rows.stream().map(Encounter::toEntry).toList()).roll(rnd);
    Map<String, Monster> monsters = new HashMap<>();
    return codes.stream()
        .map(code ->
            monsterUnit(
                monsters.computeIfAbsent(
                    code,
                    c ->
                        monsterRepository
                            .findById(c)
                            .orElseThrow(() -> new IllegalStateException("없는 몬스터: " + c)))))
        .toList();
  }

  private BattleUnit monsterUnit(Monster m) {
    SpellDefinition spell =
        m.getSpellCode() == null ? null : spellRepository.findById(m.getSpellCode()).orElseThrow();
    return m.toBattleUnit(spell);
  }

  /** 전투 시드 (위 30비트 + 아래 31비트 = 61비트). 이후 판정은 이 시드의 SeededRandom이 맡아 재현할 수 있다 */
  private long newSeed() {
    return ((long) random.nextInt(1 << 30) << 32) | random.nextInt(Integer.MAX_VALUE);
  }
}
