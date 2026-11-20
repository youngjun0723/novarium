package com.novarium.auth.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 인증 API 통합 테스트. test 프로필은 리프레시 재사용 유예 시간이 0초라서, 옛 토큰을 바로 다시 쓰면 탈취 대응(계정 토큰 전부 폐기)이 실행된다. */
@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

  @Autowired MockMvc mockMvc;
  @Autowired JwtEncoder jwtEncoder;

  ResultActions postJson(String path, String body) throws Exception {
    return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
  }

  static String credentials(String email, String password) {
    return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
  }

  static String refreshBody(String token) {
    return "{\"refreshToken\":\"" + token + "\"}";
  }

  String signupAndLogin(String email) throws Exception {
    postJson("/api/v1/auth/signup", credentials(email, "password123"))
        .andExpect(status().isCreated());
    return postJson("/api/v1/auth/login", credentials(email, "password123"))
        .andExpect(status().isOk())
        .andReturn()
        .getResponse()
        .getContentAsString();
  }

  @Test
  void 가입_로그인_재발급_후_access_토큰으로_인증된다() throws Exception {
    postJson("/api/v1/auth/signup", credentials("flow@novarium.dev", "password123"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.email").value("flow@novarium.dev"))
        .andExpect(jsonPath("$.password").doesNotExist())
        .andExpect(jsonPath("$.passwordHash").doesNotExist());

    String login =
        postJson("/api/v1/auth/login", credentials("flow@novarium.dev", "password123"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.expiresIn").value(1800))
            .andReturn()
            .getResponse()
            .getContentAsString();
    String refresh = JsonPath.read(login, "$.refreshToken");

    String renewed =
        postJson("/api/v1/auth/refresh", refreshBody(refresh))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    String access = JsonPath.read(renewed, "$.accessToken");
    String renewedRefresh = JsonPath.read(renewed, "$.refreshToken");

    // 인증은 통과한다 (이 계정은 아직 학생을 만들지 않아서 404 STUDENT_NOT_FOUND)
    mockMvc
        .perform(get("/api/v1/students/me").header("Authorization", "Bearer " + access))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("STUDENT_NOT_FOUND"));

    // 회전된 이전 리프레시 토큰은 다시 쓸 수 없다
    postJson("/api/v1/auth/refresh", refreshBody(refresh))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

    // 유예 시간이 지난 옛 토큰 재사용 = 탈취 의심 → 그 계정의 토큰이 모두 폐기돼 새 토큰도 막힌다
    // (실패 응답이어도 "모두 폐기"가 롤백되지 않았는지 실제 DB로 확인)
    postJson("/api/v1/auth/refresh", refreshBody(renewedRefresh))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
  }

  @Test
  void 만료된_access_토큰_헤더가_붙어_있어도_재발급은_된다() throws Exception {
    String refresh = JsonPath.read(signupAndLogin("expired@novarium.dev"), "$.refreshToken");
    Instant past = Instant.now().minusSeconds(3600);
    String expiredAccess =
        jwtEncoder
            .encode(
                JwtEncoderParameters.from(
                    JwsHeader.with(MacAlgorithm.HS256).build(),
                    JwtClaimsSet.builder()
                        .issuer("novarium")
                        .subject("1")
                        .issuedAt(past.minusSeconds(1800))
                        .expiresAt(past)
                        .build()))
            .getTokenValue();

    mockMvc
        .perform(
            post("/api/v1/auth/refresh")
                .header("Authorization", "Bearer " + expiredAccess)
                .contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(refresh)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty());
  }

  @Test
  void 중복_이메일은_409_DUPLICATE_EMAIL() throws Exception {
    postJson("/api/v1/auth/signup", credentials("dup@novarium.dev", "password123"))
        .andExpect(status().isCreated());

    postJson("/api/v1/auth/signup", credentials("DUP@novarium.dev", "password456"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("DUPLICATE_EMAIL"))
        .andExpect(jsonPath("$.message").isNotEmpty());
  }

  @Test
  void 이메일_앞뒤_공백은_지우고_가입된다() throws Exception {
    postJson("/api/v1/auth/signup", credentials("  Trim@Novarium.dev ", "password123"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.email").value("trim@novarium.dev"));
  }

  @Test
  void 잘못된_비밀번호는_401_INVALID_CREDENTIALS() throws Exception {
    postJson("/api/v1/auth/signup", credentials("wrong@novarium.dev", "password123"))
        .andExpect(status().isCreated());

    postJson("/api/v1/auth/login", credentials("wrong@novarium.dev", "password999"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
  }

  @Test
  void 형식이_틀린_입력은_400_VALIDATION_FAILED와_필드별_사유() throws Exception {
    postJson("/api/v1/auth/signup", credentials("not-an-email", "short"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.details.email").exists())
        .andExpect(jsonPath("$.details.password").exists());
  }

  @Test
  void 긴_한글_비밀번호는_500이_아니라_400_VALIDATION_FAILED() throws Exception {
    postJson("/api/v1/auth/signup", credentials("korean@novarium.dev", "가".repeat(26)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.details.password").exists());
  }

  @Test
  void 지원하지_않는_메서드는_401이_아니라_405() throws Exception {
    mockMvc
        .perform(get("/api/v1/auth/login"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
  }

  @Test
  void 위조된_access_토큰은_401_UNAUTHORIZED() throws Exception {
    mockMvc
        .perform(get("/api/v1/students/me").header("Authorization", "Bearer not.a.jwt"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
  }
}
