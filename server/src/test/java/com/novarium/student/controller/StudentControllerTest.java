package com.novarium.student.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class StudentControllerTest {

  @Autowired MockMvc mockMvc;

  String accessTokenFor(String email) throws Exception {
    String credentials = "{\"email\":\"" + email + "\",\"password\":\"password123\"}";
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
    return JsonPath.read(login, "$.accessToken");
  }

  ResultActions createStudent(String token, String body) throws Exception {
    return mockMvc.perform(
        post("/api/v1/students")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  static String studentBody(String name, String element) {
    return "{\"name\":\""
        + name
        + "\",\"mainElement\":\""
        + element
        + "\",\"appearance\":{\"skin\":1,\"hair\":2,\"outfit\":3}}";
  }

  @Test
  void 학생을_만들고_내_정보를_조회한다() throws Exception {
    String token = accessTokenFor("student@novarium.dev");

    createStudent(token, studentBody("루미", "FIRE"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name").value("루미"))
        .andExpect(jsonPath("$.mainElement").value("FIRE"))
        .andExpect(jsonPath("$.stardust").value(100))
        .andExpect(jsonPath("$.energy").value(100))
        .andExpect(jsonPath("$.accountId").doesNotExist());

    mockMvc
        .perform(get("/api/v1/students/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("루미"))
        .andExpect(jsonPath("$.appearance.outfit").value(3))
        .andExpect(jsonPath("$.maxEnergy").value(100))
        .andExpect(jsonPath("$.level").value(1))
        .andExpect(jsonPath("$.year").value(1))
        .andExpect(jsonPath("$.stats.maxHp").value(60))
        .andExpect(jsonPath("$.hp").value(60));
  }

  @Test
  void 같은_계정으로_두_번_만들면_409() throws Exception {
    String token = accessTokenFor("twice@novarium.dev");
    createStudent(token, studentBody("루미", "FIRE")).andExpect(status().isCreated());

    createStudent(token, studentBody("노바", "FROST"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("STUDENT_ALREADY_EXISTS"));
  }

  @Test
  void 아직_학생이_없으면_내_정보는_404_STUDENT_NOT_FOUND() throws Exception {
    String token = accessTokenFor("nobody@novarium.dev");

    mockMvc
        .perform(get("/api/v1/students/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("STUDENT_NOT_FOUND"));
  }

  @Test
  void 이름_외형_원소가_규칙에_안_맞으면_400() throws Exception {
    String token = accessTokenFor("invalid@novarium.dev");

    createStudent(
            token,
            "{\"name\":\"A\",\"mainElement\":\"FIRE\",\"appearance\":{\"skin\":9,\"hair\":0,\"outfit\":0}}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.details.name").exists())
        .andExpect(jsonPath("$.details['appearance.skin']").exists());

    createStudent(token, studentBody("루미", "STORM"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.details.mainElement").exists());

    createStudent(token, studentBody("루미", "WATER"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  void 자모가_분리된_NFD_한글_이름도_정규화해서_받는다() throws Exception {
    String token = accessTokenFor("nfd@novarium.dev");
    String nfdName = "루미"; // "루미"를 초성·중성 자모로 분리한 형태

    createStudent(token, studentBody(nfdName, "FROST"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name").value("루미"));
  }

  @Test
  void 토큰이_없으면_401() throws Exception {
    mockMvc
        .perform(
            post("/api/v1/students")
                .contentType(MediaType.APPLICATION_JSON)
                .content(studentBody("루미", "FIRE")))
        .andExpect(status().isUnauthorized());
  }
}
