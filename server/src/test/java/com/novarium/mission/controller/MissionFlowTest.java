package com.novarium.mission.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.novarium.battle.repository.BattleRepository;
import com.novarium.battle.service.BattleService;
import com.novarium.battle.service.BattleStateCodec;
import com.novarium.common.event.GameEvent.NpcTalked;
import com.novarium.common.random.SeededRandom;
import com.novarium.inventory.repository.InventoryRepository;
import com.novarium.magic.domain.SpellProgress;
import com.novarium.magic.repository.SpellProgressRepository;
import com.novarium.mission.domain.Mission;
import com.novarium.mission.domain.StudentMission;
import com.novarium.mission.repository.MissionRepository;
import com.novarium.mission.repository.StudentMissionRepository;
import com.novarium.mission.service.MissionService;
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
import org.springframework.transaction.IllegalTransactionStateException;

/**
 * 메인 미션 API와 도메인 이벤트 집계 (docs/04 미션, docs/03 §9.1). 대화·수업·전투가 실제 API·서비스로 이벤트를 발행하고, 미션 진행도가 같은
 * 트랜잭션에서 오르는지 끝까지 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClock.Config.class)
class MissionFlowTest {

  static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired MockMvc mockMvc;
  @Autowired MutableClock clock;
  @Autowired StudentRepository studentRepository;
  @Autowired InventoryRepository inventoryRepository;
  @Autowired MissionRepository missionRepository;
  @Autowired StudentMissionRepository studentMissionRepository;
  @Autowired SpellProgressRepository progressRepository;
  @Autowired BattleRepository battleRepository;
  @Autowired BattleStateCodec codec;
  @Autowired BattleService battleService;
  @Autowired MissionService missionService;

  record Player(String token, Student student) {}

  Player newPlayer(String element) throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials =
        "{\"email\":\"mission" + n + "@novarium.dev\",\"password\":\"password123\"}";
    mockMvc
        .perform(
            post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials))
        .andExpect(status().isCreated());
    String token =
        JsonPath.read(
            body(
                mockMvc.perform(
                    post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials))),
            "$.accessToken");
    String created =
        body(
            mockMvc
                .perform(
                    post("/api/v1/students")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            "{\"name\":\"미션"
                                + n
                                + "\",\"mainElement\":\""
                                + element
                                + "\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
                .andExpect(status().isCreated()));
    long id = ((Number) JsonPath.read(created, "$.id")).longValue();
    return new Player(token, studentRepository.findById(id).orElseThrow());
  }

  static String body(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  ResultActions list(Player p) throws Exception {
    return mockMvc.perform(get("/api/v1/missions").header("Authorization", "Bearer " + p.token));
  }

  ResultActions accept(Player p, String code) throws Exception {
    return mockMvc.perform(
        post("/api/v1/missions/" + code + "/accept").header("Authorization", "Bearer " + p.token));
  }

  ResultActions report(Player p, String code) throws Exception {
    return mockMvc.perform(
        post("/api/v1/missions/" + code + "/report").header("Authorization", "Bearer " + p.token));
  }

  ResultActions talk(Player p, String npc) throws Exception {
    return mockMvc.perform(
        post("/api/v1/npcs/" + npc + "/talk").header("Authorization", "Bearer " + p.token));
  }

  /** 앞 미션들을 끝낸 것으로 저장해 둔다 (체인 중간부터 시험하려고) */
  void completeUpTo(Player p, String... codes) {
    for (String code : codes) {
      Mission m = missionRepository.findById(code).orElseThrow();
      StudentMission row =
          StudentMission.accept(p.student.getId(), m, m.getCount(), clock.instant());
      row.complete(m, clock.instant());
      studentMissionRepository.saveAndFlush(row);
    }
  }

  int quantity(Player p, String itemCode) {
    return inventoryRepository.findByStudentIdOrderByItemCode(p.student.getId()).stream()
        .filter(i -> i.getItemCode().equals(itemCode))
        .mapToInt(i -> i.getQuantity())
        .sum();
  }

  /** 학생 차례에 한 대 치면 이기는 전투 (몬스터 1마리) */
  Battle oneHitFromVictory(Player p, Field field, String monsterCode) {
    Student s = studentRepository.findById(p.student.getId()).orElseThrow();
    BattleUnit me =
        BattleUnit.student(
            s.getName(),
            s.getMainElement(),
            new StatBlock(60, 20, 8, 10, 6, 100),
            s.getHp(),
            s.getMp(),
            List.of());
    BattleUnit monster =
        BattleUnit.monster(
            monsterCode,
            Element.FROST,
            new StatBlock(1, 0, 6, 5, 3, 1),
            List.of(),
            6,
            4,
            List.of());
    BattleState state = BattleState.of(List.of(me), List.of(monster), true);
    SeededRandom rnd = new SeededRandom(1);
    new BattleEngine(BattleRule.defaults()).start(state, rnd);
    Instant now = clock.instant();
    Battle battle = Battle.start(s.getId(), Battle.Kind.FIELD, field, 1L, now);
    battle.record(codec.write(state), rnd.state(), state.turn(), state.status(), now);
    return battleRepository.saveAndFlush(battle);
  }

  void winBattle(Player p, Field field, String monsterCode) {
    Battle battle = oneHitFromVictory(p, field, monsterCode);
    battleService.command(
        p.student.getAccountId(),
        battle.getId(),
        new BattleCommandRequest(0, 0, ActionType.ATTACK, null, null, 1));
    assertThat(battleRepository.findById(battle.getId()).orElseThrow().getStatus())
        .isEqualTo(BattleState.Status.WON);
  }

  /** 수업 한 번: 시작 → 5초 뒤 제출 */
  void takeLesson(Player p, String spellCode, double accuracy) throws Exception {
    String started =
        body(
            mockMvc
                .perform(
                    post("/api/v1/lessons")
                        .header("Authorization", "Bearer " + p.token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"spellCode\":\"" + spellCode + "\"}"))
                .andExpect(status().isCreated()));
    long lessonId = ((Number) JsonPath.read(started, "$.id")).longValue();
    clock.advance(Duration.ofSeconds(5));
    mockMvc
        .perform(
            post("/api/v1/lessons/" + lessonId + "/result")
                .header("Authorization", "Bearer " + p.token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"accuracy\":" + accuracy + "}"))
        .andExpect(status().isOk());
  }

  @Test
  void 처음에는_첫_미션만_수락할_수_있다() throws Exception {
    Player p = newPlayer("FIRE");

    list(p)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(7))
        .andExpect(jsonPath("$[0].code").value("M_WELCOME"))
        .andExpect(jsonPath("$[0].status").value("AVAILABLE"))
        .andExpect(jsonPath("$[0].npcCode").value("principal"))
        .andExpect(jsonPath("$[0].reward.credits").value(3))
        .andExpect(jsonPath("$[0].reward.items[0].itemCode").value("HP_POTION"))
        .andExpect(jsonPath("$[0].reward.items[0].quantity").value(3))
        .andExpect(jsonPath("$[1].status").value("LOCKED"))
        .andExpect(jsonPath("$[6].status").value("LOCKED"))
        .andExpect(jsonPath("$[6].reward.promote").value(true));
  }

  @Test
  void 입학_인사_수락_전_대화는_세지_않고_수락_후_학교장과_대화하면_보고해서_보상을_한_번만_받는다() throws Exception {
    Player p = newPlayer("FIRE");
    talk(p, "principal").andExpect(status().isNoContent());

    accept(p, "M_WELCOME")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
        .andExpect(jsonPath("$.progress").value(0));
    talk(p, "dorkan").andExpect(status().isNoContent());
    list(p).andExpect(jsonPath("$[0].status").value("IN_PROGRESS"));

    talk(p, "principal").andExpect(status().isNoContent());
    list(p)
        .andExpect(jsonPath("$[0].status").value("REPORTABLE"))
        .andExpect(jsonPath("$[0].progress").value(1));

    report(p, "M_WELCOME")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mission.status").value("COMPLETED"))
        .andExpect(jsonPath("$.credits").value(6)) // 입학 3 + 보상 3
        .andExpect(jsonPath("$.levelsGained").value(0));
    assertThat(quantity(p, "HP_POTION")).isEqualTo(3);

    report(p, "M_WELCOME")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("MISSION_ALREADY_COMPLETED"));
    assertThat(quantity(p, "HP_POTION")).as("두 번 받지 않는다").isEqualTo(3);
    assertThat(studentRepository.findById(p.student.getId()).orElseThrow().getCredits())
        .isEqualTo(6);
    list(p).andExpect(jsonPath("$[1].status").value("AVAILABLE"));
  }

  @Test
  void 수락_보고_규칙_위반은_거절한다() throws Exception {
    Player p = newPlayer("FROST");

    accept(p, "M_SCOUT")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MISSION_LOCKED"));
    accept(p, "M_NOPE")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("MISSION_NOT_FOUND"));
    report(p, "M_WELCOME")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MISSION_NOT_ACCEPTED"));

    accept(p, "M_WELCOME").andExpect(status().isOk());
    accept(p, "M_WELCOME")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("MISSION_ALREADY_ACCEPTED"));
    report(p, "M_WELCOME")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("MISSION_NOT_REPORTABLE"));

    talk(p, "nobody")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("NPC_NOT_FOUND"));
    // 클라이언트 src/data/npcs.ts의 NPC는 모두 서버에도 있다
    for (String npc : java.util.List.of("principal", "dorkan", "seira", "pippin", "rosalyn")) {
      talk(p, npc).andExpect(status().isNoContent());
    }
  }

  @Test
  void 인증_없이는_401() throws Exception {
    mockMvc.perform(get("/api/v1/missions")).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/v1/npcs/principal/talk")).andExpect(status().isUnauthorized());
  }

  @Test
  void 첫_수업은_등급과_상관없이_수업_한_번으로_채우고_보상_경험치로_레벨이_오른다() throws Exception {
    Player p = newPlayer("FIRE");
    completeUpTo(p, "M_WELCOME");
    accept(p, "M_FIRST_LESSON").andExpect(status().isOk());

    takeLesson(p, "FROST_1", 0.1); // C 등급
    list(p).andExpect(jsonPath("$[1].status").value("REPORTABLE"));

    report(p, "M_FIRST_LESSON")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.levelsGained").value(1)) // Lv1→2는 경험치 20
        .andExpect(jsonPath("$.level").value(2))
        .andExpect(jsonPath("$.exp").value(0));
    assertThat(quantity(p, "STAFF_APPRENTICE")).isEqualTo(1);
  }

  @Test
  void 들판_정찰은_이긴_전투에서_쓰러뜨린_출신_마을_들판_몬스터만_센다() throws Exception {
    Player p = newPlayer("FROST");
    completeUpTo(p, "M_WELCOME", "M_FIRST_LESSON");
    accept(p, "M_SCOUT").andExpect(status().isOk());

    winBattle(p, Field.FROSTMIST_SHORE, "SNOW_HARE");
    list(p).andExpect(jsonPath("$[2].progress").value(1));

    winBattle(p, Field.ASHWIND_PLAINS, "EMBER_NEWT");
    list(p)
        .andExpect(jsonPath("$[2].progress").value(1))
        .andExpect(jsonPath("$[2].status").value("IN_PROGRESS"));
  }

  @Test
  void 다른_원소_배우기는_수락_뒤_수업으로_익히면_채워진다() throws Exception {
    Player p = newPlayer("FIRE");
    completeUpTo(p, "M_WELCOME", "M_FIRST_LESSON", "M_SCOUT");
    accept(p, "M_OTHER_ELEMENT").andExpect(jsonPath("$.status").value("IN_PROGRESS"));

    // S 등급(정확도 0.9 이상 + 10초 이하) = 진행도 3, 1단계는 4가 필요 → 두 번
    takeLesson(p, "FROST_1", 0.95);
    list(p).andExpect(jsonPath("$[3].status").value("IN_PROGRESS"));
    takeLesson(p, "FROST_1", 0.95);
    list(p).andExpect(jsonPath("$[3].status").value("REPORTABLE"));

    report(p, "M_OTHER_ELEMENT").andExpect(status().isOk());
    assertThat(quantity(p, "MP_POTION")).isEqualTo(2);
  }

  @Test
  void 다른_원소를_먼저_배워_뒀으면_수락하자마자_보고할_수_있다() throws Exception {
    Player p = newPlayer("FIRE");
    SpellProgress learned = SpellProgress.start(p.student.getId(), "FROST_1");
    learned.add(4, 4, clock.instant());
    progressRepository.saveAndFlush(learned);
    completeUpTo(p, "M_WELCOME", "M_FIRST_LESSON", "M_SCOUT");

    accept(p, "M_OTHER_ELEMENT")
        .andExpect(jsonPath("$.status").value("REPORTABLE"))
        .andExpect(jsonPath("$.progress").value(1));
  }

  @Test
  void 진급_시험_보고는_2학년으로_올리고_학점을_준다() throws Exception {
    Player p = newPlayer("FROST");
    completeUpTo(
        p, "M_WELCOME", "M_FIRST_LESSON", "M_SCOUT", "M_OTHER_ELEMENT", "M_PET", "M_TRAINING");
    Mission exam = missionRepository.findById("M_EXAM").orElseThrow();
    studentMissionRepository.saveAndFlush(
        StudentMission.accept(p.student.getId(), exam, 1, clock.instant()));

    report(p, "M_EXAM")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.schoolYear").value(2))
        .andExpect(jsonPath("$.credits").value(8)); // 입학 3 + 보상 5
  }

  @Test
  void 미션_리스너는_발행한_트랜잭션_밖에서는_돌지_않는다() {
    // 따로 커밋되면 보상은 롤백됐는데 진행도만 남을 수 있어서 MANDATORY
    assertThatThrownBy(() -> missionService.on(new NpcTalked(1L, "principal")))
        .isInstanceOf(IllegalTransactionStateException.class);
  }
}
