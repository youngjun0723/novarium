package com.novarium.battle.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.battle.repository.BattleRepository;
import com.novarium.inventory.repository.InventoryRepository;
import com.novarium.student.repository.StudentRepository;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 전투 세션 API (docs/04-기술설계.md 전투, docs/03 §2.6). 몬스터 구성·난수는 서버가 정하므로 결과에 기대지 않는 흐름 위주로 확인한다. */
@SpringBootTest
@AutoConfigureMockMvc
class BattleControllerTest {

  static final AtomicInteger SEQ = new AtomicInteger();
  static final List<String> FROST_MONSTERS = List.of("SNOW_HARE", "ICICLE_BAT", "FROST_WOLF");

  @Autowired MockMvc mockMvc;
  @Autowired BattleRepository battleRepository;
  @Autowired StudentRepository studentRepository;
  @Autowired InventoryRepository inventoryRepository;

  /** 가입 → 로그인 → 서리 학생 생성, access 토큰 */
  String newStudent() throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials =
        "{\"email\":\"battle" + n + "@novarium.dev\",\"password\":\"password123\"}";
    mockMvc
        .perform(
            post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials))
        .andExpect(status().isCreated());
    String login =
        mockMvc
            .perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(credentials))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String token = JsonPath.read(login, "$.accessToken");
    mockMvc
        .perform(
            post("/api/v1/students")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"서리"
                        + n
                        + "\",\"mainElement\":\"FROST\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
        .andExpect(status().isCreated());
    return token;
  }

  ResultActions start(String token) throws Exception {
    return mockMvc.perform(
        post("/api/v1/battles")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"field\":\"FROSTMIST_SHORE\"}"));
  }

  ResultActions command(String token, long battleId, String body) throws Exception {
    return mockMvc.perform(
        post("/api/v1/battles/" + battleId + "/commands")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  static String body(ResultActions result) throws Exception {
    return result.andReturn().getResponse().getContentAsString();
  }

  static long id(String json) {
    return ((Number) JsonPath.read(json, "$.id")).longValue();
  }

  static String wait(int turn, int actor) {
    return "{\"turn\":" + turn + ",\"actor\":" + actor + ",\"action\":\"WAIT\"}";
  }

  @Test
  void 전투를_시작하면_서버가_정한_그_들판_몬스터와_내_차례를_준다() throws Exception {
    String token = newStudent();

    String json =
        body(
            start(token)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ONGOING"))
                // 어느 들판의 전투인지(배경·패배 시 돌아갈 마을), 도망 가능 여부(메뉴)
                .andExpect(jsonPath("$.field").value("FROSTMIST_SHORE"))
                .andExpect(jsonPath("$.fleeable").value(true))
                .andExpect(jsonPath("$.turn").value(0))
                .andExpect(jsonPath("$.actorId").value(0))
                .andExpect(jsonPath("$.units[0].kind").value("STUDENT"))
                .andExpect(jsonPath("$.units[0].maxHp").value(60))
                // 입학 때 주 원소 1단계 마법은 안다 (M5-1 전까지의 규칙)
                .andExpect(jsonPath("$.units[0].spells[0].code").value("FROST_1"))
                .andExpect(jsonPath("$.units[1].side").value("ENEMY")));

    List<String> enemies = JsonPath.read(json, "$.units[?(@.side == 'ENEMY')].code");
    assertThat(enemies).isNotEmpty().hasSizeLessThanOrEqualTo(3);
    assertThat(FROST_MONSTERS).containsAll(enemies);
    assertThat(enemies).as("조우는 한 종 n마리").containsOnly(enemies.getFirst());
  }

  @Test
  void 진행_중인_전투가_있으면_새로_만들지_않고_그것을_돌려준다() throws Exception {
    String token = newStudent();
    long first = id(body(start(token).andExpect(status().isCreated())));

    start(token).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(first));
    mockMvc
        .perform(get("/api/v1/battles/current").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(first))
        .andExpect(jsonPath("$.events").isEmpty());
  }

  @Test
  void 진행_중인_전투가_없으면_404() throws Exception {
    String token = newStudent();

    mockMvc
        .perform(get("/api/v1/battles/current").header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("BATTLE_NOT_FOUND"));
  }

  @Test
  void 남의_전투에는_명령할_수_없고_존재도_알려_주지_않는다() throws Exception {
    long mine = id(body(start(newStudent())));
    String stranger = newStudent();

    command(stranger, mine, wait(0, 0))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("BATTLE_NOT_FOUND"));
    command(stranger, 999_999, wait(0, 0)).andExpect(status().isNotFound());
  }

  @Test
  void 숫자가_아닌_전투_id는_500이_아니라_400() throws Exception {
    String token = newStudent();

    mockMvc
        .perform(
            post("/api/v1/battles/abc/commands")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(wait(0, 0)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  void 내_차례가_아닌_유닛의_명령은_400() throws Exception {
    String token = newStudent();
    long battle = id(body(start(token)));

    command(token, battle, wait(0, 1))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BATTLE_NOT_YOUR_TURN"));
  }

  @Test
  void turn이_다르면_409이고_같은_명령이_두_번_와도_한_번만_반영된다() throws Exception {
    String token = newStudent();
    long battle = id(body(start(token)));

    command(token, battle, wait(0, 0))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.turn").value(1))
        .andExpect(jsonPath("$.events[0].type").value("WAITED"));
    // 재시도·연타로 같은 명령이 또 오면
    command(token, battle, wait(0, 0))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("BATTLE_TURN_MISMATCH"));

    assertThat(battleRepository.findById(battle).orElseThrow().getTurn()).isEqualTo(1);
  }

  @Test
  void 아이템_명령은_인벤토리_사용이_생기기_전까지_400() throws Exception {
    String token = newStudent();
    long battle = id(body(start(token)));

    command(
            token,
            battle,
            "{\"turn\":0,\"actor\":0,\"action\":\"ITEM\",\"itemCode\":\"HP_POTION\",\"target\":0}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("BATTLE_ITEM_UNAVAILABLE"));
  }

  @Test
  void 없는_들판이나_빠진_필드는_400() throws Exception {
    String token = newStudent();

    mockMvc
        .perform(
            post("/api/v1/battles")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"field\":\"MOON\"}"))
        .andExpect(status().isBadRequest());
    long battle = id(body(start(token)));
    command(token, battle, "{\"actor\":0,\"action\":\"WAIT\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  void 끝까지_싸우면_결과가_학생에게_반영되고_끝난_전투는_명령을_거부하고_새_전투를_시작할_수_있다() throws Exception {
    String token = newStudent();
    String json = body(start(token));
    long battle = id(json);
    Long studentId = battleRepository.findById(battle).orElseThrow().getStudentId();

    for (int i = 0; "ONGOING".equals(JsonPath.read(json, "$.status")); i++) {
      assertThat(i).as("전투가 끝나야 한다").isLessThan(100);
      int turn = JsonPath.read(json, "$.turn");
      int actor = JsonPath.read(json, "$.actorId");
      List<Integer> targets =
          JsonPath.read(json, "$.units[?(@.side == 'ENEMY' && @.alive == true)].id");
      json =
          body(
              command(
                      token,
                      battle,
                      "{\"turn\":"
                          + turn
                          + ",\"actor\":"
                          + actor
                          + ",\"action\":\"ATTACK\",\"target\":"
                          + targets.getFirst()
                          + "}")
                  .andExpect(status().isOk()));
    }

    String result = JsonPath.read(json, "$.status");
    var student = studentRepository.findById(studentId).orElseThrow();
    if (result.equals("WON")) {
      Map<String, Object> rewards = JsonPath.read(json, "$.rewards");
      // Lv1→2는 20 필요, 얼음안개 조우의 경험치 합은 최대 18 → 레벨업 없이 그대로 쌓인다
      assertThat(student.getExp()).isEqualTo(rewards.get("exp"));
      assertThat(student.getStardust()).isEqualTo(100 + (int) rewards.get("stardust"));
      List<String> items = JsonPath.read(json, "$.rewards.items");
      int owned =
          inventoryRepository.findByStudentIdOrderByItemCode(studentId).stream()
              .mapToInt(inv -> inv.getQuantity())
              .sum();
      assertThat(owned).isEqualTo(items.size());
      int studentHp = JsonPath.read(json, "$.units[0].hp");
      assertThat(student.getHp()).as("전투에서 남은 HP 그대로").isEqualTo(studentHp);
    } else {
      assertThat(result).isEqualTo("LOST");
      assertThat(student.getHp()).as("패배하면 HP 1로 돌아간다").isEqualTo(1);
      assertThat(student.getExp()).isZero();
      assertThat(student.getStardust()).isEqualTo(100);
    }

    int finalTurn = JsonPath.read(json, "$.turn");
    command(token, battle, wait(finalTurn, 0))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("BATTLE_NOT_ONGOING"));
    mockMvc
        .perform(get("/api/v1/battles/current").header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound());
    long next = id(body(start(token).andExpect(status().isCreated())));
    assertThat(next).isNotEqualTo(battle);
  }
}
