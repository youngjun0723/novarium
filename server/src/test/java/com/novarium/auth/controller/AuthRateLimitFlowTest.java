package com.novarium.auth.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 로그인·가입 횟수 제한이 API에서 동작하는가 (docs/04 §7, M8-2). 다른 테스트가 같은 IP(127.0.0.1)로 가입을 많이 하므로 test 프로필은 한도가
 * 넉넉하고, 여기서만 낮춘다. 요청마다 IP를 달리해 서로 섞이지 않게 한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(
    properties = {
      "novarium.auth.limit.login-max-failures=3",
      "novarium.auth.limit.ip-max-failures=10",
      "novarium.auth.limit.login-window=15m",
      "novarium.auth.limit.signup-max-per-ip=2",
      "novarium.auth.limit.signup-window=1h"
    })
class AuthRateLimitFlowTest {

  @Autowired MockMvc mockMvc;

  ResultActions call(String path, String ip, String email, String password) throws Exception {
    return mockMvc.perform(
        post("/api/v1/auth/" + path)
            .with(r -> {
              r.setRemoteAddr(ip);
              return r;
            })
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
  }

  @Test
  void 비밀번호를_3번_틀리면_맞는_비밀번호도_잠시_429() throws Exception {
    call("signup", "10.0.0.1", "limit@novarium.dev", "password123").andExpect(status().isCreated());
    for (int i = 0; i < 3; i++) {
      call("login", "10.0.0.2", "limit@novarium.dev", "wrong-pass")
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
    }
    call("login", "10.0.0.2", "limit@novarium.dev", "password123")
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"))
        .andExpect(jsonPath("$.details.retryAfterSeconds").isNumber())
        .andExpect(header().exists("Retry-After"));
    // 다른 IP(본인)는 막히지 않는다 — 공격자가 남의 계정을 잠글 수 없게
    call("login", "10.0.0.3", "limit@novarium.dev", "password123").andExpect(status().isOk());
  }

  @Test
  void 없는_계정도_똑같이_세고_똑같이_막는다() throws Exception {
    // 가입 여부를 응답으로 알 수 없게 (M2-1 '가입 여부 숨기기'와 같은 원칙)
    for (int i = 0; i < 3; i++) {
      call("login", "10.0.1.1", "nobody@novarium.dev", "wrong-pass")
          .andExpect(status().isUnauthorized());
    }
    call("login", "10.0.1.1", "nobody@novarium.dev", "wrong-pass")
        .andExpect(status().isTooManyRequests());
  }

  @Test
  void 가입은_IP당_한도를_넘으면_429() throws Exception {
    call("signup", "10.0.2.1", "s1@novarium.dev", "password123").andExpect(status().isCreated());
    call("signup", "10.0.2.1", "s2@novarium.dev", "password123").andExpect(status().isCreated());
    call("signup", "10.0.2.1", "s3@novarium.dev", "password123")
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("TOO_MANY_ATTEMPTS"));
    call("signup", "10.0.2.2", "s3@novarium.dev", "password123").andExpect(status().isCreated());
  }
}
