package com.novarium.magic.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.support.MutableClock;
import java.time.Duration;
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

/** 마법 목록·수업 API (docs/04 마법·수업, docs/03 §4.2). 시간은 MutableClock으로 앞으로 돌린다 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClock.Config.class)
class LessonControllerTest {

  static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired MockMvc mockMvc;
  @Autowired MutableClock clock;

  String newStudent(String element) throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials =
        "{\"email\":\"lesson" + n + "@novarium.dev\",\"password\":\"password123\"}";
    mockMvc
        .perform(
            post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials))
        .andExpect(status().isCreated());
    String token =
        JsonPath.read(
            mockMvc
                .perform(
                    post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials))
                .andReturn()
                .getResponse()
                .getContentAsString(),
            "$.accessToken");
    mockMvc
        .perform(
            post("/api/v1/students")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"수업"
                        + n
                        + "\",\"mainElement\":\""
                        + element
                        + "\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
        .andExpect(status().isCreated());
    return token;
  }

  ResultActions start(String token, String spellCode) throws Exception {
    return mockMvc.perform(
        post("/api/v1/lessons")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"spellCode\":\"" + spellCode + "\"}"));
  }

  long startOk(String token, String spellCode) throws Exception {
    String json =
        start(token, spellCode)
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return ((Number) JsonPath.read(json, "$.id")).longValue();
  }

  ResultActions submit(String token, long lessonId, double accuracy) throws Exception {
    return mockMvc.perform(
        post("/api/v1/lessons/" + lessonId + "/result")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"accuracy\":" + accuracy + "}"));
  }

  ResultActions spells(String token) throws Exception {
    return mockMvc.perform(get("/api/v1/magic/spells").header("Authorization", "Bearer " + token));
  }

  ResultActions me(String token) throws Exception {
    return mockMvc.perform(get("/api/v1/students/me").header("Authorization", "Bearer " + token));
  }

  @Test
  void 마법_목록은_배울_조건과_진행도를_알려_준다() throws Exception {
    String token = newStudent("FROST");

    spells(token)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(6))
        // 주 원소 1단계는 입학 때 이미 안다
        .andExpect(jsonPath("$[?(@.code == 'FROST_1')].learned").value(true))
        .andExpect(jsonPath("$[?(@.code == 'FIRE_1')].learned").value(false))
        .andExpect(jsonPath("$[?(@.code == 'FIRE_1')].available").value(true))
        .andExpect(jsonPath("$[?(@.code == 'FIRE_1')].progress").value(0))
        .andExpect(jsonPath("$[?(@.code == 'FIRE_1')].required").value(4))
        .andExpect(jsonPath("$[?(@.code == 'FIRE_1')].creditCost").value(1))
        .andExpect(jsonPath("$[?(@.code == 'FROST_2')].unavailableReason").value("LEVEL"))
        .andExpect(jsonPath("$[?(@.code == 'FIRE_3')].unavailableReason").value("YEAR"));
  }

  @Test
  void 수업을_시작하면_학점과_기력을_쓰고_진행_중_수업이_있으면_또_시작할_수_없다() throws Exception {
    String token = newStudent("FROST");

    start(token, "FIRE_1")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.spellCode").value("FIRE_1"))
        .andExpect(jsonPath("$.credits").value(2))
        .andExpect(jsonPath("$.energy").value(85));
    String conflict =
        start(token, "FIRE_1")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("LESSON_IN_PROGRESS"))
            // 새로고침 등으로 수업 번호를 잃어도 이어서 결과를 낼 수 있게 알려 준다
            .andExpect(jsonPath("$.details.lessonId").isNumber())
            .andExpect(jsonPath("$.details.expiresAt").isString())
            .andReturn()
            .getResponse()
            .getContentAsString();

    me(token).andExpect(jsonPath("$.credits").value(2)).andExpect(jsonPath("$.energy").value(85));
    long open = ((Number) JsonPath.read(conflict, "$.details.lessonId")).longValue();
    clock.advance(Duration.ofSeconds(5));
    submit(token, open, 0.8).andExpect(status().isOk());
  }

  @Test
  void 정확히_60초째에는_아직_진행_중이라_새_수업을_막고_결과도_받는다() throws Exception {
    String token = newStudent("FROST");
    long lesson = startOk(token, "FIRE_1");

    clock.advance(Duration.ofSeconds(60));
    start(token, "FIRE_1").andExpect(status().isConflict());
    submit(token, lesson, 0.8).andExpect(status().isOk()).andExpect(jsonPath("$.grade").value("A"));
  }

  @Test
  void 진행도는_필요량에서_자르고_실제로_오른_만큼만_알려_준다() throws Exception {
    String token = newStudent("FROST");
    long first = startOk(token, "FIRE_1");
    clock.advance(Duration.ofSeconds(5));
    submit(token, first, 0.95).andExpect(jsonPath("$.progress").value(3)); // S +3

    long second = startOk(token, "FIRE_1");
    clock.advance(Duration.ofSeconds(5));
    submit(token, second, 0.95) // S지만 4까지 1만 남음
        .andExpect(jsonPath("$.grade").value("S"))
        .andExpect(jsonPath("$.gained").value(1))
        .andExpect(jsonPath("$.progress").value(4));
  }

  @Test
  void 너무_빨리_낸_결과는_거부하고_기다렸다_내면_서버가_등급을_정한다_중복_제출은_409() throws Exception {
    String token = newStudent("FROST");
    long lesson = startOk(token, "FIRE_1");

    submit(token, lesson, 0.95)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LESSON_TOO_FAST"));

    clock.advance(Duration.ofSeconds(5));
    submit(token, lesson, 0.95)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.grade").value("S"))
        .andExpect(jsonPath("$.gained").value(3))
        .andExpect(jsonPath("$.progress").value(3))
        .andExpect(jsonPath("$.required").value(4))
        .andExpect(jsonPath("$.learned").value(false));

    submit(token, lesson, 0.95)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("LESSON_ALREADY_SUBMITTED"));
  }

  @Test
  void 시작하고_60초가_지나면_무효이고_비용은_돌려주지_않는다_새_수업은_시작할_수_있다() throws Exception {
    String token = newStudent("FROST");
    long lesson = startOk(token, "FIRE_1");

    clock.advance(Duration.ofSeconds(61));
    submit(token, lesson, 1.0)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("LESSON_EXPIRED"));

    me(token).andExpect(jsonPath("$.credits").value(2));
    startOk(token, "FIRE_1");
  }

  @Test
  void 진행도를_채우면_습득하고_전투에서_쓸_수_있다() throws Exception {
    String token = newStudent("FROST");

    long first = startOk(token, "FIRE_1");
    clock.advance(Duration.ofSeconds(5));
    submit(token, first, 0.95).andExpect(jsonPath("$.progress").value(3));

    long second = startOk(token, "FIRE_1");
    clock.advance(Duration.ofSeconds(20));
    submit(token, second, 0.6) // B (+1) → 4/4
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.grade").value("B"))
        .andExpect(jsonPath("$.progress").value(4))
        .andExpect(jsonPath("$.learned").value(true))
        .andExpect(jsonPath("$.newlyLearned").value(true));

    spells(token).andExpect(jsonPath("$[?(@.code == 'FIRE_1')].learned").value(true));
    start(token, "FIRE_1")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("SPELL_ALREADY_LEARNED"));

    String battle =
        mockMvc
            .perform(
                post("/api/v1/battles")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"field\":\"ASHWIND_PLAINS\"}"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    List<String> known = JsonPath.read(battle, "$.units[0].spells[*].code");
    assertThat(known).containsExactlyInAnyOrder("FIRE_1", "FROST_1");
  }

  @Test
  void 조건이_안_되거나_없는_마법_남의_수업() throws Exception {
    String token = newStudent("FROST");

    start(token, "FROST_2")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("SPELL_NOT_AVAILABLE"))
        .andExpect(jsonPath("$.details.reason").value("LEVEL"));
    start(token, "NO_SUCH")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("SPELL_NOT_FOUND"));

    long mine = startOk(token, "FIRE_1");
    clock.advance(Duration.ofSeconds(5));
    submit(newStudent("FIRE"), mine, 0.9)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("LESSON_NOT_FOUND"));
  }

  @Test
  void 학점이_모자라면_시작할_수_없다() throws Exception {
    String token = newStudent("FROST"); // 학점 3
    for (int i = 0; i < 3; i++) {
      startOk(token, "FIRE_1");
      clock.advance(Duration.ofSeconds(61)); // 버려진 수업은 만료돼 다음 수업을 막지 않는다
    }

    start(token, "FIRE_1")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("NOT_ENOUGH_CREDITS"));
    me(token).andExpect(jsonPath("$.credits").value(0));
  }

  @Test
  void 정확도는_0에서_1() throws Exception {
    String token = newStudent("FROST");
    long lesson = startOk(token, "FIRE_1");
    clock.advance(Duration.ofSeconds(5));

    submit(token, lesson, 1.5)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }
}
