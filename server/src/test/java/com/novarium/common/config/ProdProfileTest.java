package com.novarium.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 운영 프로필(prod, docker-compose.yml)에서는 API 문서를 닫는다 (docs/04 §7, M8-4). 엔드포인트 목록·DTO 구조를 공격자에게 알려 줄
 * 필요가 없다. DB는 MySQL 대신 H2로 바꿔 끼워 프로필의 나머지 설정만 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"prod", "test"})
@TestPropertySource(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:prodprofile;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
      "spring.datasource.username=sa",
      "spring.datasource.password="
    })
class ProdProfileTest {

  @Autowired MockMvc mockMvc;
  @Autowired DataSource dataSource;

  @Test
  void 운영_프로필에서는_API_문서가_열리지_않는다() throws Exception {
    mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
    mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isNotFound());
  }

  @Test
  void 헬스_체크는_운영_프로필에서도_열려_있다() throws Exception {
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
  }

  /**
   * MySQL 기본(REPEATABLE READ)이 아니라 READ COMMITTED로 연다 (M8-4 리뷰). REPEATABLE READ에서는 트랜잭션의 첫 읽기 스냅숏이
   * 끝까지 가서, "없으면 upsert 후 다시 읽기"(기숙사 방·일일 퀘스트)가 다른 요청이 막 넣은 행을 못 보고 500·빈 목록이 됐다 (compose에서 첫 조회 4개
   * 동시 → 36번 중 27번 재현). 모든 테스트가 돈 H2와 같은 격리 수준이다.
   */
  @Test
  void 운영_프로필은_READ_COMMITTED로_연결한다() throws Exception {
    try (Connection c = dataSource.getConnection()) {
      assertThat(c.getTransactionIsolation()).isEqualTo(Connection.TRANSACTION_READ_COMMITTED);
    }
    assertThat(((HikariDataSource) dataSource).getTransactionIsolation())
        .isEqualTo("TRANSACTION_READ_COMMITTED");
  }
}
