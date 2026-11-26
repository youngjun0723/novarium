package com.novarium.auth.controller;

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

/**
 * 서버 로그아웃 (M9-1): 이 기기의 리프레시 토큰만 폐기한다. 리프레시 토큰 자체가 자격 증명이라 access 토큰 없이 부른다(만료된 access로도 로그아웃할 수
 * 있게). test 프로필은 재사용 유예가 0초다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LogoutFlowTest {

  @Autowired MockMvc mockMvc;

  ResultActions postJson(String path, String body) throws Exception {
    return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
  }

  static String refreshBody(String token) {
    return "{\"refreshToken\":\"" + token + "\"}";
  }

  String login(String email) throws Exception {
    String body = "{\"email\":\"" + email + "\",\"password\":\"password123\"}";
    String tokens =
        postJson("/api/v1/auth/login", body)
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return JsonPath.read(tokens, "$.refreshToken");
  }

  String signupAndLogin(String email) throws Exception {
    postJson("/api/v1/auth/signup", "{\"email\":\"" + email + "\",\"password\":\"password123\"}")
        .andExpect(status().isCreated());
    return login(email);
  }

  @Test
  void 로그아웃하면_그_리프레시_토큰으로는_재발급되지_않고_다른_기기는_그대로다() throws Exception {
    String laptop = signupAndLogin("logout@novarium.dev");
    String phone = login("logout@novarium.dev");

    postJson("/api/v1/auth/logout", refreshBody(laptop)).andExpect(status().isNoContent());

    postJson("/api/v1/auth/refresh", refreshBody(phone)).andExpect(status().isOk());
    postJson("/api/v1/auth/refresh", refreshBody(laptop))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
  }

  /**
   * 로그아웃한 토큰이 (유예 시간이 지나) 재발급에 다시 오면 회전된 옛 토큰과 같이 '탈취'로 보고 계정의 세션을 모두 끊는다. 정상 클라이언트는 로그아웃 때 토큰을
   * 지우므로, 다시 나타났다면 누군가 사본을 갖고 있다는 뜻이다. (test 프로필은 유예 0초)
   */
  @Test
  void 로그아웃한_토큰을_나중에_다시_쓰면_탈취로_보고_모든_세션을_끊는다() throws Exception {
    String laptop = signupAndLogin("logout-stolen@novarium.dev");
    String phone = login("logout-stolen@novarium.dev");
    postJson("/api/v1/auth/logout", refreshBody(laptop)).andExpect(status().isNoContent());

    postJson("/api/v1/auth/refresh", refreshBody(laptop)).andExpect(status().isUnauthorized());

    postJson("/api/v1/auth/refresh", refreshBody(phone)).andExpect(status().isUnauthorized());
  }

  /** 두 번 눌러도, 모르는 토큰이어도 같은 204 — 여러 번 불러도 결과가 같고, 토큰이 있는지 없는지 알려 주지 않는다 */
  @Test
  void 이미_로그아웃했거나_모르는_토큰이어도_204() throws Exception {
    String refresh = signupAndLogin("logout-twice@novarium.dev");
    postJson("/api/v1/auth/logout", refreshBody(refresh)).andExpect(status().isNoContent());
    postJson("/api/v1/auth/logout", refreshBody(refresh)).andExpect(status().isNoContent());
    postJson("/api/v1/auth/logout", refreshBody("no-such-token")).andExpect(status().isNoContent());
  }

  /**
   * 이미 회전된 옛 토큰으로 로그아웃해도 '탈취'로 보고 모든 세션을 끊지 않는다. 재발급 응답을 못 받은 클라이언트가 들고 있던 옛 토큰으로 로그아웃하는 건 흔한 일이고,
   * 로그아웃은 토큰을 새로 주지 않으니 공격자에게 이득도 없다.
   */
  @Test
  void 회전된_옛_토큰으로_로그아웃해도_새_토큰은_살아_있다() throws Exception {
    String old = signupAndLogin("logout-old@novarium.dev");
    String renewed =
        JsonPath.read(
            postJson("/api/v1/auth/refresh", refreshBody(old))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(),
            "$.refreshToken");

    postJson("/api/v1/auth/logout", refreshBody(old)).andExpect(status().isNoContent());

    postJson("/api/v1/auth/refresh", refreshBody(renewed)).andExpect(status().isOk());
  }

  @Test
  void 만료된_access_토큰이_붙어_있어도_로그아웃된다() throws Exception {
    String refresh = signupAndLogin("logout-bearer@novarium.dev");
    mockMvc
        .perform(
            post("/api/v1/auth/logout")
                .header("Authorization", "Bearer expired.or.garbage")
                .contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(refresh)))
        .andExpect(status().isNoContent());
    postJson("/api/v1/auth/refresh", refreshBody(refresh)).andExpect(status().isUnauthorized());
  }

  @Test
  void 토큰이_비어_있으면_400() throws Exception {
    postJson("/api/v1/auth/logout", refreshBody(""))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }
}
