package com.novarium.shop.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import com.novarium.inventory.domain.InventoryItem;
import com.novarium.inventory.repository.InventoryRepository;
import com.novarium.shop.service.ShopService;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 상점·인벤토리 (docs/04 상점, docs/03 §7.2). 구매는 별가루 차감 + 인벤토리 증가가 한 트랜잭션 */
@SpringBootTest
@AutoConfigureMockMvc
class ShopFlowTest {

  static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired MockMvc mockMvc;
  @Autowired ShopService shopService;
  @Autowired StudentRepository studentRepository;
  @Autowired InventoryRepository inventoryRepository;

  record Player(String token, Long studentId, Long accountId) {}

  Player newPlayer() throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials = "{\"email\":\"shop" + n + "@novarium.dev\",\"password\":\"password123\"}";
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
                            "{\"name\":\"상점"
                                + n
                                + "\",\"mainElement\":\"FIRE\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
                .andExpect(status().isCreated()));
    long id = ((Number) JsonPath.read(created, "$.id")).longValue();
    return new Player(token, id, studentRepository.findById(id).orElseThrow().getAccountId());
  }

  static String body(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  ResultActions buy(Player p, String shop, String item, int quantity) throws Exception {
    return mockMvc.perform(
        post("/api/v1/shops/" + shop + "/purchase")
            .header("Authorization", "Bearer " + p.token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"itemCode\":\"" + item + "\",\"quantity\":" + quantity + "}"));
  }

  int stardust(Player p) {
    return studentRepository.findById(p.studentId).orElseThrow().getStardust();
  }

  int owned(Player p, String item) {
    return inventoryRepository
        .findById(new InventoryItem.Key(p.studentId, item))
        .map(InventoryItem::getQuantity)
        .orElse(0);
  }

  @Test
  void 상점_목록은_진열_순서로_가격과_효과를_보여_준다() throws Exception {
    Player p = newPlayer();
    mockMvc
        .perform(
            get("/api/v1/shops/EMBER_FORGE/items").header("Authorization", "Bearer " + p.token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(6))
        .andExpect(jsonPath("$[0].code").value("STAFF_APPRENTICE"))
        .andExpect(jsonPath("$[0].price").value(80))
        .andExpect(jsonPath("$[0].magBonus").value(3))
        .andExpect(jsonPath("$[3].code").value("HP_POTION"))
        .andExpect(jsonPath("$[3].healHp").value(50));
    mockMvc
        .perform(get("/api/v1/shops/NOPE/items").header("Authorization", "Bearer " + p.token))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("SHOP_NOT_FOUND"));
  }

  @Test
  void 사면_별가루가_줄고_인벤토리가_늘어난다() throws Exception {
    Player p = newPlayer(); // 별가루 100
    buy(p, "EMBER_FORGE", "HP_POTION", 2)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.itemCode").value("HP_POTION"))
        .andExpect(jsonPath("$.quantity").value(2))
        .andExpect(jsonPath("$.owned").value(2))
        .andExpect(jsonPath("$.stardust").value(60));
    buy(p, "NURSERY", "PET_FOOD", 1).andExpect(jsonPath("$.stardust").value(45));

    mockMvc
        .perform(get("/api/v1/inventory").header("Authorization", "Bearer " + p.token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.itemCode == 'HP_POTION')].quantity").value(2))
        .andExpect(jsonPath("$[?(@.itemCode == 'HP_POTION')].name").value("체력 물약"))
        .andExpect(jsonPath("$[?(@.itemCode == 'PET_FOOD')].type").value("FOOD"));
  }

  @Test
  void 잔액이_모자라면_아무것도_바뀌지_않는다() throws Exception {
    Player p = newPlayer();
    buy(p, "EMBER_FORGE", "STAFF_OAK", 1)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("NOT_ENOUGH_STARDUST"));
    assertThat(stardust(p)).isEqualTo(100);
    assertThat(owned(p, "STAFF_OAK")).isZero();
  }

  @Test
  void 그_상점에_없는_물건_잘못된_수량_가득_찬_가방은_거절한다() throws Exception {
    Player p = newPlayer();
    buy(p, "EMBER_FORGE", "PET_FOOD", 1)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("ITEM_NOT_SOLD"));
    buy(p, "EMBER_FORGE", "HP_POTION", 0).andExpect(status().isBadRequest());
    buy(p, "EMBER_FORGE", "HP_POTION", 100).andExpect(status().isBadRequest());

    InventoryItem full = InventoryItem.empty(p.studentId, "HP_POTION");
    full.add(InventoryItem.MAX_QUANTITY);
    inventoryRepository.saveAndFlush(full);
    buy(p, "EMBER_FORGE", "HP_POTION", 1)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVENTORY_FULL"));
    assertThat(stardust(p)).as("가득 차면 돈을 받지 않는다").isEqualTo(100);
  }

  /** 두 요청을 동시에 출발시킨다 (래치로 같이 시작) */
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
  void 동시에_두_번_사도_잔액이_음수가_되지_않고_한_번만_성공한다() throws Exception {
    Player p = newPlayer(); // 100, 견습 지팡이 80 × 2 = 160
    List<Throwable> errors =
        concurrently(
            () -> shopService.purchase(p.accountId, "EMBER_FORGE", "STAFF_APPRENTICE", 1),
            () -> shopService.purchase(p.accountId, "EMBER_FORGE", "STAFF_APPRENTICE", 1));

    assertThat(errors).hasSize(1);
    assertThat(errors.getFirst())
        .isInstanceOf(BusinessException.class)
        .extracting("errorCode")
        .isEqualTo(ErrorCode.NOT_ENOUGH_STARDUST);
    assertThat(stardust(p)).isEqualTo(20);
    assertThat(owned(p, "STAFF_APPRENTICE")).isEqualTo(1);
  }

  @Test
  void 동시에_사서_상한을_넘기면_한_쪽은_돈을_내지_않고_거절된다() throws Exception {
    Player p = newPlayer(); // 별가루 100, 체력 물약 20
    InventoryItem almost = InventoryItem.empty(p.studentId, "HP_POTION");
    almost.add(InventoryItem.MAX_QUANTITY - 3); // 996 → 2개씩 두 번이면 1000
    inventoryRepository.saveAndFlush(almost);

    List<Throwable> errors =
        concurrently(
            () -> shopService.purchase(p.accountId, "EMBER_FORGE", "HP_POTION", 2),
            () -> shopService.purchase(p.accountId, "FROST_WORKSHOP", "HP_POTION", 2));

    assertThat(errors).hasSize(1);
    assertThat(errors.getFirst())
        .isInstanceOf(BusinessException.class)
        .extracting("errorCode")
        .isEqualTo(ErrorCode.INVENTORY_FULL);
    assertThat(owned(p, "HP_POTION")).isEqualTo(998);
    assertThat(stardust(p)).as("받은 물건만큼만 낸다").isEqualTo(60);
  }

  @Test
  void 동시에_같은_새_물건을_사도_둘_다_반영된다() throws Exception {
    Player p = newPlayer(); // 체력 물약 20 × 2, 가방에 아직 없음
    List<Throwable> errors =
        concurrently(
            () -> shopService.purchase(p.accountId, "EMBER_FORGE", "HP_POTION", 1),
            () -> shopService.purchase(p.accountId, "FROST_WORKSHOP", "HP_POTION", 1));

    assertThat(errors).isEmpty();
    assertThat(stardust(p)).as("갱신 손실 없음").isEqualTo(60);
    assertThat(owned(p, "HP_POTION")).isEqualTo(2);
  }
}
