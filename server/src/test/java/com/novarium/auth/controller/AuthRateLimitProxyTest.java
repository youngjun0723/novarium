package com.novarium.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;

/**
 * 리버스 프록시 뒤에서도 횟수 제한이 사용자별로 동작하는가 (M8-3 리뷰). 프록시 뒤에서는 원격 주소가 모두 프록시라, 그대로 세면 누군가 20번 틀릴 때 모두가 막힌다.
 * 내부망(127.0.0.1·10.x 등)에서 온 요청의 X-Forwarded-For만 믿는다(server.forward-headers-strategy=native). 이 처리는
 * 실제 톰캣에서 일어나므로 MockMvc가 아니라 실제 포트로 확인한다.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "novarium.auth.limit.login-max-failures=2",
      "novarium.auth.limit.ip-max-failures=4",
      "novarium.auth.limit.login-window=15m",
      "novarium.auth.limit.signup-max-per-ip=100",
      "novarium.auth.limit.signup-window=1h"
    })
class AuthRateLimitProxyTest {

  @LocalServerPort int port;

  final HttpClient http = HttpClient.newHttpClient();

  HttpResponse<String> login(String forwardedFor) throws Exception {
    HttpRequest.Builder b =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/auth/login"))
            .header("Content-Type", "application/json")
            .POST(
                BodyPublishers.ofString(
                    "{\"email\":\"proxy@novarium.dev\",\"password\":\"wrong-pass\"}"));
    if (forwardedFor != null) b.header("X-Forwarded-For", forwardedFor);
    return http.send(b.build(), BodyHandlers.ofString());
  }

  @Test
  void 프록시가_전달한_실제_사용자_IP로_따로_센다() throws Exception {
    assertThat(login("203.0.113.7").statusCode()).isEqualTo(401);
    assertThat(login("203.0.113.7").statusCode()).isEqualTo(401);
    HttpResponse<String> blocked = login("203.0.113.7");
    assertThat(blocked.statusCode()).isEqualTo(429);
    assertThat(blocked.headers().firstValue("Retry-After")).isPresent();
    // 같은 프록시를 거친 다른 사용자는 막히지 않는다
    assertThat(login("203.0.113.8").statusCode()).isEqualTo(401);
  }
}
