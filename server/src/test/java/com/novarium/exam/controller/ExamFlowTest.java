package com.novarium.exam.controller;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.novarium.common.random.SeededRandom;
import com.novarium.mission.domain.Mission;
import com.novarium.mission.domain.StudentMission;
import com.novarium.mission.repository.MissionRepository;
import com.novarium.mission.repository.StudentMissionRepository;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 진급 시험 (docs/03 §5.3, docs/04 POST /exams). 응시 조건, 시험 전투(단독·도망 불가), 통과 → M_EXAM 보고 → 2학년, 패배 후
 * 재도전.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExamFlowTest {

  static final AtomicInteger SEQ = new AtomicInteger();

  /** Lv1→10에 필요한 경험치 합은 2217. 3000이면 Lv10에서 783이 쌓이고, 진급하면 Lv11(632 필요)이 된다 */
  static final int EXP_TO_CAP_WITH_SURPLUS = 3000;

  @Autowired MockMvc mockMvc;
  @Autowired StudentRepository studentRepository;
  @Autowired MissionRepository missionRepository;
  @Autowired StudentMissionRepository studentMissionRepository;
  @Autowired BattleRepository battleRepository;
  @Autowired BattleStateCodec codec;
  @Autowired BattleService battleService;
  @Autowired GrowthBalance growthBalance;
  @Autowired TransactionTemplate tx;

  record Player(String token, Long studentId, Long accountId) {}

  Player newPlayer(String element) throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials = "{\"email\":\"exam" + n + "@novarium.dev\",\"password\":\"password123\"}";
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
                            "{\"name\":\"시험"
                                + n
                                + "\",\"mainElement\":\""
                                + element
                                + "\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
                .andExpect(status().isCreated()));
    long id = ((Number) JsonPath.read(created, "$.id")).longValue();
    Student s = studentRepository.findById(id).orElseThrow();
    return new Player(token, id, s.getAccountId());
  }

  static String body(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  ResultActions exam(Player p) throws Exception {
    return mockMvc.perform(post("/api/v1/exams").header("Authorization", "Bearer " + p.token));
  }

  void reachFirstYearCap(Player p) {
    tx.executeWithoutResult(s -> {
      Student student = studentRepository.findById(p.studentId).orElseThrow();
      student.gainExp(EXP_TO_CAP_WITH_SURPLUS, growthBalance.rule());
    });
    assertThat(studentRepository.findById(p.studentId).orElseThrow().getLevel()).isEqualTo(10);
  }

  /** 미션 1~6을 끝내고 M_EXAM을 수락한 상태로 만든다 */
  void acceptExamMission(Player p) {
    Instant now = Instant.now();
    for (Mission m : missionRepository.findAllByOrderBySeq()) {
      StudentMission row = StudentMission.accept(p.studentId, m, 0, now);
      if (!m.getCode().equals("M_EXAM")) {
        row.advance(m, m.getCount(), now);
        row.complete(m, now);
      }
      studentMissionRepository.saveAndFlush(row);
    }
  }

  /** 시험 전투를 직접 만들어 저장한다: status가 ONGOING이면 한 대 치면 이기는 상태, LOST면 진 전투 */
  Battle examBattle(Player p, BattleState.Status status) {
    Student s = studentRepository.findById(p.studentId).orElseThrow();
    BattleUnit me =
        BattleUnit.student(
            s.getName(),
            s.getMainElement(),
            new StatBlock(60, 20, 8, 10, 6, 100),
            60,
            20,
            List.of());
    BattleUnit examiner =
        BattleUnit.monster(
            "CINDER_GOLEM",
            Element.FIRE,
            new StatBlock(1, 0, 6, 5, 3, 1),
            List.of(),
            6,
            4,
            List.of());
    BattleState state = BattleState.of(List.of(me), List.of(examiner), false);
    SeededRandom rnd = new SeededRandom(1);
    new BattleEngine(BattleRule.defaults()).start(state, rnd);
    Instant now = Instant.now();
    Battle battle = Battle.start(s.getId(), Battle.Kind.EXAM, Field.ASHWIND_PLAINS, 1L, now);
    battle.record(codec.write(state), rnd.state(), state.turn(), status, now);
    return battleRepository.saveAndFlush(battle);
  }

  @Test
  void 레벨이나_미션_조건이_안_되면_400과_이유() throws Exception {
    Player p = newPlayer("FIRE");
    exam(p)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("EXAM_NOT_AVAILABLE"))
        .andExpect(jsonPath("$.details.reason").value("LEVEL"));

    reachFirstYearCap(p);
    exam(p).andExpect(jsonPath("$.details.reason").value("MISSION"));
  }

  @Test
  void 출신_마을_들판의_시험_몬스터와_단독으로_싸우고_도망칠_수_없다() throws Exception {
    Player p = newPlayer("FIRE");
    reachFirstYearCap(p);
    acceptExamMission(p);

    String json =
        body(
            exam(p)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.field").value("ASHWIND_PLAINS"))
                .andExpect(jsonPath("$.fleeable").value(false))
                .andExpect(jsonPath("$.status").value("ONGOING")));
    List<String> enemies = JsonPath.read(json, "$.units[?(@.side == 'ENEMY')].code");
    assertThat(enemies).containsExactly("CINDER_GOLEM");
    List<String> allies = JsonPath.read(json, "$.units[?(@.side == 'ALLY')].kind");
    assertThat(allies).containsExactly("STUDENT");
    long battleId = ((Number) JsonPath.read(json, "$.id")).longValue();
    assertThat(battleRepository.findById(battleId).orElseThrow().getKind())
        .isEqualTo(Battle.Kind.EXAM);

    // 새로고침해도 같은 시험을 이어 간다
    exam(p).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(battleId));

    int turn = JsonPath.read(json, "$.turn");
    int actor = JsonPath.read(json, "$.actorId");
    mockMvc
        .perform(
            post("/api/v1/battles/" + battleId + "/commands")
                .header("Authorization", "Bearer " + p.token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"turn\":" + turn + ",\"actor\":" + actor + ",\"action\":\"FLEE\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BATTLE_CANNOT_FLEE"));
  }

  @Test
  void 서리_학생은_얼음안개_물가의_시험_몬스터() throws Exception {
    Player p = newPlayer("FROST");
    reachFirstYearCap(p);
    acceptExamMission(p);

    String json = body(exam(p).andExpect(status().isCreated()));
    List<String> enemies = JsonPath.read(json, "$.units[?(@.side == 'ENEMY')].code");
    assertThat(enemies).containsExactly("GLACIER_BEAR");
  }

  @Test
  void 들판_전투_중에는_시험을_시작할_수_없다() throws Exception {
    Player p = newPlayer("FROST");
    reachFirstYearCap(p);
    acceptExamMission(p);
    mockMvc
        .perform(
            post("/api/v1/battles")
                .header("Authorization", "Bearer " + p.token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"field\":\"FROSTMIST_SHORE\"}"))
        .andExpect(status().isCreated());

    exam(p)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("BATTLE_ALREADY_ONGOING"));
  }

  @Test
  void 시험에_이기면_보고할_수_있고_보고하면_2학년이_되어_쌓인_경험치로_레벨이_오른다() throws Exception {
    Player p = newPlayer("FIRE");
    reachFirstYearCap(p);
    acceptExamMission(p);
    Battle battle = examBattle(p, BattleState.Status.ONGOING);

    battleService.command(
        p.accountId,
        battle.getId(),
        new BattleCommandRequest(0, 0, ActionType.ATTACK, null, null, 1));
    assertThat(battleRepository.findById(battle.getId()).orElseThrow().getStatus())
        .isEqualTo(BattleState.Status.WON);
    Student afterWin = studentRepository.findById(p.studentId).orElseThrow();
    assertThat(afterWin.getLevel()).as("1학년 상한에서 멈춤").isEqualTo(10);
    assertThat(afterWin.getYear()).as("진급은 보고할 때").isEqualTo(1);

    exam(p).andExpect(jsonPath("$.details.reason").value("PASSED"));

    mockMvc
        .perform(
            post("/api/v1/missions/M_EXAM/report").header("Authorization", "Bearer " + p.token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.schoolYear").value(2))
        .andExpect(jsonPath("$.level").value(11))
        .andExpect(jsonPath("$.levelsGained").value(1));

    exam(p).andExpect(jsonPath("$.details.reason").value("YEAR"));
  }

  @Test
  void 시험_몬스터_처치는_들판_정찰에_세지_않는다() throws Exception {
    Player p = newPlayer("FIRE");
    Instant now = Instant.now();
    for (String code : List.of("M_WELCOME", "M_FIRST_LESSON")) {
      Mission m = missionRepository.findById(code).orElseThrow();
      StudentMission row = StudentMission.accept(p.studentId, m, m.getCount(), now);
      row.complete(m, now);
      studentMissionRepository.saveAndFlush(row);
    }
    Mission scout = missionRepository.findById("M_SCOUT").orElseThrow();
    studentMissionRepository.saveAndFlush(StudentMission.accept(p.studentId, scout, 0, now));
    Battle battle = examBattle(p, BattleState.Status.ONGOING);

    battleService.command(
        p.accountId,
        battle.getId(),
        new BattleCommandRequest(0, 0, ActionType.ATTACK, null, null, 1));

    assertThat(
            studentMissionRepository
                .findById(new StudentMission.Key(p.studentId, "M_SCOUT"))
                .orElseThrow()
                .getProgress())
        .isZero();
  }

  @Test
  void 진행_중인_시험은_응시_조건과_상관없이_이어_간다() throws Exception {
    Player p = newPlayer("FIRE"); // Lv1, 미션 없음 → 새로 시작은 거절되는 학생
    Battle battle = examBattle(p, BattleState.Status.ONGOING);

    exam(p).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(battle.getId()));
  }

  @Test
  void 시험에_져도_다시_도전할_수_있다() throws Exception {
    Player p = newPlayer("FIRE");
    reachFirstYearCap(p);
    acceptExamMission(p);
    examBattle(p, BattleState.Status.LOST);

    exam(p).andExpect(status().isCreated());
  }
}
