package com.novarium.pet.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.battle.domain.Battle;
import com.novarium.battle.domain.BattleEngine;
import com.novarium.battle.domain.BattleRule;
import com.novarium.battle.domain.BattleState;
import com.novarium.battle.domain.BattleUnit;
import com.novarium.battle.domain.Field;
import com.novarium.battle.dto.BattleCommandRequest;
import com.novarium.battle.dto.BattleCommandRequest.ActionType;
import com.novarium.battle.dto.BattleResponse;
import com.novarium.battle.repository.BattleRepository;
import com.novarium.battle.service.BattleService;
import com.novarium.battle.service.BattleStateCodec;
import com.novarium.common.random.SeededRandom;
import com.novarium.inventory.domain.InventoryItem;
import com.novarium.inventory.repository.InventoryRepository;
import com.novarium.mission.domain.Mission;
import com.novarium.mission.domain.StudentMission;
import com.novarium.mission.repository.MissionRepository;
import com.novarium.mission.repository.StudentMissionRepository;
import com.novarium.pet.config.PetBalance;
import com.novarium.pet.domain.Pet;
import com.novarium.pet.domain.Species;
import com.novarium.pet.repository.PetRepository;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import com.novarium.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 펫 전투 동행 (docs/03 §2.1·§2.5·§6.4): 파티 편성, 전투에 데려가기, 결과 반영 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClock.Config.class)
class PetBattleTest {

  static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired MockMvc mockMvc;
  @Autowired MutableClock clock;
  @Autowired StudentRepository studentRepository;
  @Autowired PetRepository petRepository;
  @Autowired PetBalance petBalance;
  @Autowired GrowthBalance growthBalance;
  @Autowired BattleRepository battleRepository;
  @Autowired BattleStateCodec codec;
  @Autowired BattleService battleService;
  @Autowired MissionRepository missionRepository;
  @Autowired StudentMissionRepository studentMissionRepository;
  @Autowired TransactionTemplate tx;
  @Autowired InventoryRepository inventoryRepository;

  record Player(String token, Long studentId, Long accountId, String credentials) {}

  Player newPlayer(String element) throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials =
        "{\"email\":\"petbattle" + n + "@novarium.dev\",\"password\":\"password123\"}";
    mockMvc
        .perform(
            post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials))
        .andExpect(status().isCreated());
    String token = login(credentials);
    String created =
        body(
            mockMvc
                .perform(
                    post("/api/v1/students")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            "{\"name\":\"동행"
                                + n
                                + "\",\"mainElement\":\""
                                + element
                                + "\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
                .andExpect(status().isCreated()));
    long id = ((Number) JsonPath.read(created, "$.id")).longValue();
    Student s = studentRepository.findById(id).orElseThrow();
    return new Player(token, id, s.getAccountId(), credentials);
  }

  String login(String credentials) throws Exception {
    return JsonPath.read(
        body(
            mockMvc.perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(credentials))),
        "$.accessToken");
  }

  /** 시계를 크게 돌리면 access 토큰도 만료된다 (같은 Clock) */
  Player relogin(Player p) throws Exception {
    return new Player(login(p.credentials), p.studentId, p.accountId, p.credentials);
  }

  static String body(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  /** 부화한 펫을 바로 만들어 둔다 (부화 흐름은 PetFlowTest) */
  Pet hatchedPet(Player p, Species species, boolean inParty) {
    Instant now = clock.instant();
    Pet pet = Pet.adopt(p.studentId, species, now.minus(Duration.ofMinutes(10)), petBalance.pet());
    pet.hatch(now, petBalance.pet());
    pet.setInParty(inParty);
    return petRepository.saveAndFlush(pet);
  }

  ResultActions party(Player p, String ids) throws Exception {
    return mockMvc.perform(
        put("/api/v1/pets/party")
            .header("Authorization", "Bearer " + p.token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"petIds\":" + ids + "}"));
  }

  ResultActions fieldBattle(Player p, String field) throws Exception {
    return mockMvc.perform(
        post("/api/v1/battles")
            .header("Authorization", "Bearer " + p.token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"field\":\"" + field + "\"}"));
  }

  /**
   * 전투가 진행 중이면 먹이를 줄 수 없다 (M8-2 리뷰): 먹이는 HP를 채우지만, 전투가 끝날 때 전투 쪽 HP로 덮어써져 먹이만 사라진다. 쉼터·물약(전투 밖)과 같은
   * 규칙.
   */
  @Test
  void 진행_중인_전투가_있으면_먹이를_주지_않고_먹이도_그대로다() throws Exception {
    Player p = newPlayer("FIRE");
    Pet piko = hatchedPet(p, Species.PIKO, true);
    InventoryItem food = InventoryItem.empty(p.studentId, "PET_FOOD");
    food.add(3);
    inventoryRepository.saveAndFlush(food);
    fieldBattle(p, "ASHWIND_PLAINS").andExpect(status().isCreated());

    mockMvc
        .perform(
            post("/api/v1/pets/" + piko.getId() + "/feed")
                .header("Authorization", "Bearer " + p.token))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("BATTLE_ALREADY_ONGOING"));
    assertThat(
            inventoryRepository
                .findById(new InventoryItem.Key(p.studentId, "PET_FOOD"))
                .orElseThrow()
                .getQuantity())
        .isEqualTo(3);
  }

  /** 훈련 성공도 HP를 채우므로 전투 중에는 같은 이유로 막는다 (M8-3 리뷰) */
  @Test
  void 진행_중인_전투가_있으면_훈련도_하지_않고_기력도_그대로다() throws Exception {
    Player p = newPlayer("FIRE");
    Pet piko = hatchedPet(p, Species.PIKO, true);
    fieldBattle(p, "ASHWIND_PLAINS").andExpect(status().isCreated());
    int energy = studentRepository.findById(p.studentId).orElseThrow().getEnergy();

    mockMvc
        .perform(
            post("/api/v1/pets/" + piko.getId() + "/train")
                .header("Authorization", "Bearer " + p.token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stat\":\"STR\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("BATTLE_ALREADY_ONGOING"));
    assertThat(studentRepository.findById(p.studentId).orElseThrow().getEnergy()).isEqualTo(energy);
  }

  /**
   * 먹이는 학생 행의 version도 올린다 (M8-3 리뷰): 먹이의 '진행 중 전투 없음' 확인 직후 다른 탭에서 전투가 시작되면, 전투 시작도 학생 version을
   * 올리므로(OPTIMISTIC_FORCE_INCREMENT) 둘 중 늦은 쪽이 낙관적 락 충돌(409)로 실패한다 — 먹이만 사라지는 일이 없다
   */
  @Test
  void 먹이를_주면_학생_version이_올라_동시에_시작한_전투와_겹치지_않는다() throws Exception {
    Player p = newPlayer("FIRE");
    // 4시간 전에 부화해 배가 고픈 펫 (배도 HP도 가득이면 먹지 않으므로)
    Instant now = clock.instant();
    Pet hungry =
        Pet.adopt(p.studentId, Species.PIKO, now.minus(Duration.ofHours(5)), petBalance.pet());
    hungry.hatch(now.minus(Duration.ofHours(4)), petBalance.pet());
    hungry.setInParty(true);
    Pet piko = petRepository.saveAndFlush(hungry);
    InventoryItem food = InventoryItem.empty(p.studentId, "PET_FOOD");
    food.add(1);
    inventoryRepository.saveAndFlush(food);
    long before = studentRepository.findById(p.studentId).orElseThrow().getVersion();

    mockMvc
        .perform(
            post("/api/v1/pets/" + piko.getId() + "/feed")
                .header("Authorization", "Bearer " + p.token))
        .andExpect(status().isOk());
    assertThat(studentRepository.findById(p.studentId).orElseThrow().getVersion())
        .isEqualTo(before + 1);
  }

  @Test
  void 파티는_부화한_내_펫_최대_2마리로_통째로_바꾼다() throws Exception {
    Player p = newPlayer("FIRE");
    Pet piko = hatchedPet(p, Species.PIKO, false);
    Pet egg =
        petRepository.saveAndFlush(
            Pet.adopt(p.studentId, Species.MOCHI, clock.instant(), petBalance.pet()));
    Player other = newPlayer("FROST");
    Pet othersPet = hatchedPet(other, Species.MOCHI, false);

    party(p, "[" + egg.getId() + "]")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PET_NOT_HATCHED"));
    party(p, "[" + piko.getId() + "," + piko.getId() + "]")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PET_PARTY_INVALID"));
    party(p, "[1,2,3]")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PET_PARTY_INVALID"));
    party(p, "[" + othersPet.getId() + "]")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PET_NOT_FOUND"));

    party(p, "[" + piko.getId() + "]")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.species == 'PIKO')].inParty").value(true))
        .andExpect(jsonPath("$[?(@.species == 'MOCHI')].inParty").value(false));
    party(p, "[]").andExpect(status().isOk());
    assertThat(petRepository.findById(piko.getId()).orElseThrow().isInParty()).isFalse();
  }

  @Test
  void 파티_펫은_스킬을_가지고_전투에_함께하고_배고프면_이번_전투만_빠진다() throws Exception {
    Player p = newPlayer("FIRE");
    hatchedPet(p, Species.PIKO, true);

    String json = body(fieldBattle(p, "ASHWIND_PLAINS").andExpect(status().isCreated()));
    List<String> pets = JsonPath.read(json, "$.units[?(@.kind == 'PET')].code");
    assertThat(pets).containsExactly("PIKO");
    List<String> skills = JsonPath.read(json, "$.units[?(@.kind == 'PET')].spells[0].code");
    assertThat(skills).containsExactly("FLAME_CLAW");
    List<String> sides = JsonPath.read(json, "$.units[?(@.kind == 'PET')].side");
    assertThat(sides).containsExactly("ALLY");

    // 진행 중인 전투를 지우고, 17시간 뒤(배고픔 15 < 20) 다시
    tx.executeWithoutResult(t ->
        battleRepository.deleteAll(
            battleRepository.findAll().stream().filter(b -> b.isOwnedBy(p.studentId)).toList()));
    clock.advance(Duration.ofHours(17));
    Player again = relogin(p);
    String hungry = body(fieldBattle(again, "ASHWIND_PLAINS").andExpect(status().isCreated()));
    List<String> none = JsonPath.read(hungry, "$.units[?(@.kind == 'PET')].code");
    assertThat(none).as("배고픈 펫은 빠진다").isEmpty();
  }

  @Test
  void 진급_시험에도_파티_펫이_함께한다() throws Exception {
    Player p = newPlayer("FROST");
    hatchedPet(p, Species.MOCHI, true);
    tx.executeWithoutResult(t ->
        studentRepository.findById(p.studentId).orElseThrow().gainExp(3000, growthBalance.rule()));
    Instant now = clock.instant();
    for (Mission m : missionRepository.findAllByOrderBySeq()) {
      StudentMission row = StudentMission.accept(p.studentId, m, 0, now);
      if (!m.getCode().equals("M_EXAM")) {
        row.advance(m, m.getCount(), now);
        row.complete(m, now);
      }
      studentMissionRepository.saveAndFlush(row);
    }

    String json =
        body(
            mockMvc
                .perform(post("/api/v1/exams").header("Authorization", "Bearer " + p.token))
                .andExpect(status().isCreated()));
    List<String> allies = JsonPath.read(json, "$.units[?(@.side == 'ALLY')].kind");
    assertThat(allies).containsExactly("STUDENT", "PET");
    List<String> enemies = JsonPath.read(json, "$.units[?(@.side == 'ENEMY')].code");
    assertThat(enemies).as("시험 몬스터는 1마리").containsExactly("GLACIER_BEAR");
  }

  @Test
  void 이기면_살아_있던_펫이_같은_경험치와_애정을_받고_실전_훈련에_센다() throws Exception {
    Player p = newPlayer("FROST");
    Pet mochi = hatchedPet(p, Species.MOCHI, true);
    // 실전 훈련(펫과 함께 이기기) 수락 상태
    Instant now = clock.instant();
    for (Mission m : missionRepository.findAllByOrderBySeq()) {
      if (m.getSeq() > 6) break;
      StudentMission row = StudentMission.accept(p.studentId, m, 0, now);
      if (m.getSeq() < 6) {
        row.advance(m, m.getCount(), now);
        row.complete(m, now);
      }
      studentMissionRepository.saveAndFlush(row);
    }

    // 학생 차례에 한 대 치면 이기는 전투 (경험치 20 → 학생·펫 모두 Lv2)
    Student s = studentRepository.findById(p.studentId).orElseThrow();
    BattleUnit me =
        BattleUnit.student(
            s.getName(), Element.FROST, new StatBlock(60, 20, 8, 10, 6, 100), 60, 20, List.of());
    BattleUnit pet =
        BattleUnit.pet("MOCHI", Element.FROST, new StatBlock(46, 0, 6, 6, 5, 1), 30, List.of());
    BattleUnit hare =
        BattleUnit.monster(
            "SNOW_HARE",
            Element.FROST,
            new StatBlock(1, 0, 6, 5, 3, 1),
            List.of(),
            20,
            4,
            List.of());
    BattleState state = BattleState.of(List.of(me, pet), List.of(hare), true);
    SeededRandom rnd = new SeededRandom(1);
    new BattleEngine(BattleRule.defaults()).start(state, rnd);
    assertThat(state.actorId()).isZero();
    Battle battle = Battle.start(s.getId(), Battle.Kind.FIELD, Field.FROSTMIST_SHORE, 1L, now);
    battle.record(codec.write(state), rnd.state(), state.turn(), state.status(), now);
    battleRepository.saveAndFlush(battle);
    int hareId =
        state.units().stream()
            .filter(u -> u.kind() == BattleUnit.Kind.MONSTER)
            .findFirst()
            .orElseThrow()
            .id();

    BattleResponse result =
        battleService.command(
            p.accountId,
            battle.getId(),
            new BattleCommandRequest(0, 0, ActionType.ATTACK, null, null, hareId));

    assertThat(result.status()).isEqualTo(BattleState.Status.WON);
    assertThat(result.petLevelsGained()).containsEntry("MOCHI", 1);
    Pet after = petRepository.findById(mochi.getId()).orElseThrow();
    assertThat(after.getLevel()).isEqualTo(2);
    assertThat(after.getAffection()).isEqualTo(1);
    assertThat(after.getHp()).as("레벨업으로 가득").isEqualTo(after.battleStats(petBalance.pet()).maxHp());
    assertThat(
            studentMissionRepository
                .findById(new StudentMission.Key(p.studentId, "M_TRAINING"))
                .orElseThrow()
                .getProgress())
        .isEqualTo(1);
  }
}
