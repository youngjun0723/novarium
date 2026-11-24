package com.novarium.greenhouse.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.repository.StudentRepository;
import com.novarium.support.MutableClock;
import java.time.Duration;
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

/** 온실 쉼터 (docs/03 §10, docs/04 POST /students/me/rest) */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClock.Config.class)
class RestFlowTest {

  static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired MockMvc mockMvc;
  @Autowired MutableClock clock;
  @Autowired StudentRepository studentRepository;
  @Autowired GrowthBalance growthBalance;
  @Autowired TransactionTemplate tx;

  record Player(String token, Long studentId, String credentials) {}

  Player newPlayer() throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials = "{\"email\":\"rest" + n + "@novarium.dev\",\"password\":\"password123\"}";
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
                            "{\"name\":\"쉼터"
                                + n
                                + "\",\"mainElement\":\"FIRE\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
                .andExpect(status().isCreated()));
    return new Player(token, ((Number) JsonPath.read(created, "$.id")).longValue(), credentials);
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

  static String body(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  void hurt(Player p) {
    tx.executeWithoutResult(t ->
        studentRepository.findById(p.studentId).orElseThrow().setHpMp(1, 0, growthBalance.rule()));
  }

  ResultActions rest(String token) throws Exception {
    return mockMvc.perform(
        post("/api/v1/students/me/rest").header("Authorization", "Bearer " + token));
  }

  @Test
  void 쉬면_기력_10으로_HP_MP가_가득_차고_남은_횟수가_준다() throws Exception {
    Player p = newPlayer();
    mockMvc
        .perform(get("/api/v1/students/me/rest").header("Authorization", "Bearer " + p.token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.restsLeft").value(5))
        .andExpect(jsonPath("$.energyCost").value(10));

    rest(p.token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REST_NOT_NEEDED"));

    hurt(p);
    String json =
        body(
            rest(p.token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.energy").value(90))
                .andExpect(jsonPath("$.restsLeft").value(4)));
    String me =
        body(
            mockMvc.perform(
                get("/api/v1/students/me").header("Authorization", "Bearer " + p.token)));
    assertThat((int) JsonPath.read(json, "$.hp"))
        .isEqualTo((int) JsonPath.read(me, "$.stats.maxHp"));
    assertThat((int) JsonPath.read(json, "$.mp"))
        .isEqualTo((int) JsonPath.read(me, "$.stats.maxMp"));
  }

  @Test
  void 하루_5번을_다_쓰면_거절하고_04시가_지나면_다시_쉴_수_있다() throws Exception {
    Player p = newPlayer();
    for (int i = 0; i < 5; i++) {
      hurt(p);
      rest(p.token).andExpect(status().isOk());
    }
    hurt(p);
    rest(p.token)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("REST_DAILY_LIMIT"));

    clock.advance(Duration.ofDays(1));
    String token = login(p.credentials); // 시계를 돌리면 access 토큰도 만료된다
    rest(token).andExpect(status().isOk()).andExpect(jsonPath("$.restsLeft").value(4));
  }

  @Test
  void 전투_중에는_쉴_수_없다() throws Exception {
    Player p = newPlayer(); // HP 가득으로 시작해야 첫 공격에 지지 않는다 (전투 확인이 '가득' 확인보다 먼저)
    mockMvc
        .perform(
            post("/api/v1/battles")
                .header("Authorization", "Bearer " + p.token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"field\":\"ASHWIND_PLAINS\"}"))
        .andExpect(status().isCreated());

    rest(p.token)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("BATTLE_ALREADY_ONGOING"));
  }

  @Test
  void 전투를_시작하면_학생_버전이_올라_동시에_들어온_휴식과_겹치지_않는다() throws Exception {
    // 휴식이 '진행 중 전투 없음'을 확인한 뒤 전투가 시작되면 회복이 덮어써진다.
    // 전투 시작이 학생 행의 version을 올리면, 겹친 휴식은 커밋 때 낙관적 락 충돌(409)로 실패한다
    Player p = newPlayer();
    long before = studentRepository.findById(p.studentId).orElseThrow().getVersion();
    mockMvc
        .perform(
            post("/api/v1/battles")
                .header("Authorization", "Bearer " + p.token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"field\":\"ASHWIND_PLAINS\"}"))
        .andExpect(status().isCreated());
    assertThat(studentRepository.findById(p.studentId).orElseThrow().getVersion())
        .isGreaterThan(before);
  }
}
