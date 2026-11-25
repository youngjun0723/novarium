package com.novarium.dorm.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.dorm.domain.Placement;
import com.novarium.dorm.repository.DormRoomRepository;
import com.novarium.dorm.service.DormService;
import com.novarium.student.repository.StudentRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 기숙사 방 (docs/04 기숙사, docs/03 §8). 배치는 통째로 저장하고, 방의 version으로 동시 저장을 막는다 */
@SpringBootTest
@AutoConfigureMockMvc
class DormFlowTest {

  static final AtomicInteger SEQ = new AtomicInteger();
  static final String SHOP = "ROSALYN_FURNITURE";

  @Autowired MockMvc mockMvc;
  @Autowired DormService dormService;
  @Autowired StudentRepository studentRepository;
  @Autowired DormRoomRepository rooms;
  @Autowired TransactionTemplate tx;

  record Player(String token, Long studentId, Long accountId) {}

  Player newPlayer() throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials = "{\"email\":\"dorm" + n + "@novarium.dev\",\"password\":\"password123\"}";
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
                            "{\"name\":\"기숙"
                                + n
                                + "\",\"mainElement\":\"FIRE\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
                .andExpect(status().isCreated()));
    long id = ((Number) JsonPath.read(created, "$.id")).longValue();
    return new Player(token, id, studentRepository.findById(id).orElseThrow().getAccountId());
  }

  static String body(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  void buy(Player p, String item) throws Exception {
    mockMvc
        .perform(
            post("/api/v1/shops/" + SHOP + "/purchase")
                .header("Authorization", "Bearer " + p.token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"itemCode\":\"" + item + "\",\"quantity\":1}"))
        .andExpect(status().isOk());
  }

  ResultActions room(Player p) throws Exception {
    return mockMvc.perform(get("/api/v1/dorm/room").header("Authorization", "Bearer " + p.token));
  }

  ResultActions save(Player p, long version, String placements) throws Exception {
    return mockMvc.perform(
        put("/api/v1/dorm/room")
            .header("Authorization", "Bearer " + p.token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"version\":" + version + ",\"placements\":[" + placements + "]}"));
  }

  static String at(String item, int x, int y, int rotation) {
    return "{\"itemCode\":\""
        + item
        + "\",\"x\":"
        + x
        + ",\"y\":"
        + y
        + ",\"rotation\":"
        + rotation
        + "}";
  }

  @Test
  void 처음_보는_방은_비어_있고_크기와_version_0을_준다() throws Exception {
    Player p = newPlayer();
    room(p)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.width").value(10))
        .andExpect(jsonPath("$.height").value(6))
        .andExpect(jsonPath("$.version").value(0))
        .andExpect(jsonPath("$.placements.length()").value(0))
        .andExpect(jsonPath("$.furniture.length()").value(0));
  }

  @Test
  void 산_가구를_놓으면_저장되고_version이_오르며_가방에도_남는다() throws Exception {
    Player p = newPlayer(); // 별가루 100: 의자 30 + 러그 60
    buy(p, "CHAIR");
    buy(p, "RUG");
    room(p)
        .andExpect(jsonPath("$.furniture.length()").value(2))
        .andExpect(jsonPath("$.furniture[?(@.itemCode=='RUG')].width").value(2))
        .andExpect(jsonPath("$.furniture[?(@.itemCode=='RUG')].owned").value(1));

    save(p, 0, at("RUG", 0, 0, 0) + "," + at("CHAIR", 2, 0, 90))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(1))
        .andExpect(jsonPath("$.placements.length()").value(2))
        .andExpect(jsonPath("$.placements[0].itemCode").value("RUG"))
        .andExpect(jsonPath("$.placements[0].width").value(2))
        .andExpect(jsonPath("$.placements[1].rotation").value(90));

    room(p)
        .andExpect(jsonPath("$.version").value(1))
        .andExpect(jsonPath("$.placements[1].itemCode").value("CHAIR"))
        .andExpect(jsonPath("$.placements[1].x").value(2))
        .andExpect(jsonPath("$.furniture[?(@.itemCode=='CHAIR')].placed").value(1));
    mockMvc
        .perform(get("/api/v1/inventory").header("Authorization", "Bearer " + p.token))
        .andExpect(jsonPath("$[?(@.itemCode=='CHAIR')].quantity").value(1));

    // 통째로 바꾸기: 빈 목록이면 다 치운다
    save(p, 1, "").andExpect(status().isOk()).andExpect(jsonPath("$.placements.length()").value(0));
  }

  @Test
  void 배치가_같아도_저장하면_version이_오른다() throws Exception {
    Player p = newPlayer();
    save(p, 0, "").andExpect(jsonPath("$.version").value(1));
    save(p, 1, "").andExpect(jsonPath("$.version").value(2));
  }

  @Test
  void 옛_version으로_저장하면_409이고_배치는_그대로() throws Exception {
    Player p = newPlayer();
    buy(p, "CHAIR");
    save(p, 0, at("CHAIR", 0, 0, 0)).andExpect(status().isOk());
    // 다른 탭이 version 0을 들고 있다가 저장
    save(p, 0, "")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
    room(p)
        .andExpect(jsonPath("$.version").value(1))
        .andExpect(jsonPath("$.placements.length()").value(1));
  }

  @Test
  void 검증에_걸리면_400이고_아무것도_바뀌지_않는다() throws Exception {
    Player p = newPlayer();
    buy(p, "CHAIR");
    save(p, 0, at("SOFA", 0, 0, 0))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ITEM_NOT_OWNED"))
        .andExpect(jsonPath("$.details.itemCode").value("SOFA"));
    save(p, 0, at("CHAIR", 10, 0, 0))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("OUT_OF_BOUNDS"));
    save(p, 0, at("CHAIR", 0, 0, 0) + "," + at("CHAIR", 0, 0, 0))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("OVERLAP"));
    save(p, 0, at("HP_POTION", 0, 0, 0))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("NOT_FURNITURE"));
    room(p).andExpect(jsonPath("$.version").value(0));
  }

  @Test
  void 요청_형식이_틀리면_400() throws Exception {
    Player p = newPlayer();
    mockMvc
        .perform(
            put("/api/v1/dorm/room")
                .header("Authorization", "Bearer " + p.token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"placements\":[]}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    String many = String.join(",", java.util.Collections.nCopies(61, at("CHAIR", 0, 0, 0)));
    save(p, 0, many)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
  }

  @Test
  void 방은_학생마다_따로다() throws Exception {
    Player a = newPlayer();
    Player b = newPlayer();
    buy(a, "CHAIR");
    save(a, 0, at("CHAIR", 0, 0, 0)).andExpect(status().isOk());
    room(b)
        .andExpect(jsonPath("$.version").value(0))
        .andExpect(jsonPath("$.placements.length()").value(0));
  }

  @Test
  void 로살린_가구점은_공용_가구와_나무_폭풍_깃발을_판다() throws Exception {
    Player p = newPlayer();
    mockMvc
        .perform(
            get("/api/v1/shops/" + SHOP + "/items").header("Authorization", "Bearer " + p.token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(14))
        .andExpect(jsonPath("$[0].code").value("BED"))
        .andExpect(jsonPath("$[0].width").value(1))
        .andExpect(jsonPath("$[0].height").value(2));
    mockMvc
        .perform(post("/api/v1/npcs/rosalyn/talk").header("Authorization", "Bearer " + p.token))
        .andExpect(status().isNoContent());
  }

  /**
   * 동시 저장의 승패를 정하는 조건부 UPDATE 자체를 확인한다. 위 HTTP 경로는 먼저 version을 비교해서, 두 요청이 실제로 엇갈리지 않으면 이 조건이 없어도
   * 통과한다 (뮤테이션으로 확인) — 엇갈린 순간(둘 다 0을 읽은 뒤)에 막는 건 이 문장이다.
   */
  @Test
  void version_조건부_UPDATE는_읽었던_version일_때만_한_번_오른다() throws Exception {
    Player p = newPlayer();
    room(p);
    Integer first = tx.execute(s -> rooms.bumpVersion(p.studentId, 0));
    Integer second = tx.execute(s -> rooms.bumpVersion(p.studentId, 0));
    assertThat(first).isEqualTo(1);
    assertThat(second).as("이미 1이 됐으니 0을 읽은 쪽은 진다").isZero();
    room(p).andExpect(jsonPath("$.version").value(1));
  }

  List<Throwable> concurrently(Callable<?> a, Callable<?> b) throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<?>> futures = new ArrayList<>();
    for (Callable<?> c : List.of(a, b)) {
      futures.add(
          pool.submit(() -> {
            start.await();
            return c.call();
          }));
    }
    start.countDown();
    List<Throwable> errors = new ArrayList<>();
    for (Future<?> f : futures) {
      try {
        f.get(10, TimeUnit.SECONDS);
      } catch (ExecutionException e) {
        errors.add(e.getCause());
      }
    }
    pool.shutdown();
    return errors;
  }

  @Test
  void 같은_version으로_동시에_저장하면_한_쪽만_성공한다() throws Exception {
    Player p = newPlayer();
    buy(p, "CHAIR");
    room(p); // 방 행을 만들어 둔다 (version 0)
    List<Throwable> errors =
        concurrently(
            () -> dormService.save(p.accountId, 0, List.of(new Placement("CHAIR", 0, 0, 0))),
            () -> dormService.save(p.accountId, 0, List.of(new Placement("CHAIR", 5, 5, 0))));

    assertThat(errors).hasSize(1);
    assertThat(errors.getFirst())
        .satisfiesAnyOf(
            e -> assertThat(e).isInstanceOf(ObjectOptimisticLockingFailureException.class),
            e ->
                assertThat(e)
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode")
                    .isEqualTo(ErrorCode.CONCURRENT_UPDATE));
    room(p)
        .andExpect(jsonPath("$.version").value(1))
        .andExpect(jsonPath("$.placements.length()").value(1));
  }
}
