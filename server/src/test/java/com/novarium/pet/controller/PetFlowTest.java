package com.novarium.pet.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.common.event.GameEvent.PetFed;
import com.novarium.inventory.domain.InventoryItem;
import com.novarium.inventory.repository.InventoryRepository;
import com.novarium.mission.domain.Mission;
import com.novarium.mission.domain.StudentMission;
import com.novarium.mission.repository.MissionRepository;
import com.novarium.mission.repository.StudentMissionRepository;
import com.novarium.student.config.StudentBalance;
import com.novarium.student.repository.StudentRepository;
import com.novarium.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 펫 API (docs/04 펫, docs/03 §6). 시간은 MutableClock으로 앞으로 돌린다 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClock.Config.class)
@RecordApplicationEvents
class PetFlowTest {

  static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired MockMvc mockMvc;
  @Autowired ApplicationEvents events;
  @Autowired MutableClock clock;
  @Autowired StudentRepository studentRepository;
  @Autowired StudentBalance studentBalance;
  @Autowired InventoryRepository inventoryRepository;
  @Autowired MissionRepository missionRepository;
  @Autowired StudentMissionRepository studentMissionRepository;

  record Player(String token, Long studentId, String credentials) {}

  Player newPlayer() throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials = "{\"email\":\"pet" + n + "@novarium.dev\",\"password\":\"password123\"}";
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
                            "{\"name\":\"펫"
                                + n
                                + "\",\"mainElement\":\"FIRE\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
                .andExpect(status().isCreated()));
    return new Player(token, ((Number) JsonPath.read(created, "$.id")).longValue(), credentials);
  }

  /** 시계를 크게 돌리면 access 토큰(30분)도 만료된다 (JWT 검증이 같은 시계를 씀) → 다시 로그인 */
  Player relogin(Player p) throws Exception {
    String token =
        JsonPath.read(
            body(
                mockMvc.perform(
                    post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(p.credentials))),
            "$.accessToken");
    return new Player(token, p.studentId, p.credentials);
  }

  static String body(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  ResultActions adopt(Player p, String species) throws Exception {
    return mockMvc.perform(
        post("/api/v1/pets")
            .header("Authorization", "Bearer " + p.token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"species\":\"" + species + "\"}"));
  }

  ResultActions action(Player p, long petId, String what) throws Exception {
    return mockMvc.perform(
        post("/api/v1/pets/" + petId + "/" + what).header("Authorization", "Bearer " + p.token));
  }

  ResultActions train(Player p, long petId, String stat) throws Exception {
    return mockMvc.perform(
        post("/api/v1/pets/" + petId + "/train")
            .header("Authorization", "Bearer " + p.token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"stat\":\"" + stat + "\"}"));
  }

  static long id(ResultActions r) throws Exception {
    return ((Number) JsonPath.read(body(r), "$.id")).longValue();
  }

  long hatchedPet(Player p, String species) throws Exception {
    long id = id(adopt(p, species).andExpect(status().isCreated()));
    clock.advance(Duration.ofMinutes(10));
    action(p, id, "hatch").andExpect(status().isOk());
    return id;
  }

  void giveFood(Player p, int n) {
    InventoryItem item = InventoryItem.empty(p.studentId, "PET_FOOD");
    item.add(n);
    inventoryRepository.saveAndFlush(item);
  }

  int energy(Player p) {
    return studentRepository
        .findById(p.studentId)
        .orElseThrow()
        .energyAt(clock.instant(), studentBalance.energyRule());
  }

  @Test
  void 돌봄소에서_알을_받고_종마다_한_마리뿐이다() throws Exception {
    Player p = newPlayer();
    adopt(p, "PIKO")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.stage").value("EGG"))
        .andExpect(jsonPath("$.element").value("FIRE"))
        .andExpect(jsonPath("$.hunger").value(100))
        .andExpect(jsonPath("$.level").value(1))
        .andExpect(jsonPath("$.hatchAt").isNotEmpty())
        // 기기 시계와 상관없이 셀 수 있게 서버 시계 기준 남은 초도 준다
        .andExpect(jsonPath("$.secondsToHatch").value(600));
    adopt(p, "PIKO")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PET_SPECIES_OWNED"));
    adopt(p, "MOCHI").andExpect(status().isCreated());
    adopt(p, "DRAGON").andExpect(status().isBadRequest());

    mockMvc
        .perform(get("/api/v1/pets").header("Authorization", "Bearer " + p.token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2));
  }

  @Test
  void 부화는_10분_뒤부터이고_부화하면_첫_펫_미션이_채워진다() throws Exception {
    Player p = newPlayer();
    Instant now = clock.instant();
    for (Mission m : missionRepository.findAllByOrderBySeq()) {
      if (m.getSeq() > 5) break;
      StudentMission row = StudentMission.accept(p.studentId, m, 0, now);
      if (m.getSeq() < 5) {
        row.advance(m, m.getCount(), now);
        row.complete(m, now);
      }
      studentMissionRepository.saveAndFlush(row);
    }

    long id = id(adopt(p, "MOCHI"));
    clock.advance(Duration.ofMinutes(9));
    action(p, id, "hatch")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PET_NOT_READY"))
        .andExpect(jsonPath("$.details.hatchAt").isNotEmpty());

    clock.advance(Duration.ofMinutes(1));
    action(p, id, "hatch")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.stage").value("BABY"))
        .andExpect(jsonPath("$.hatchAt").doesNotExist())
        .andExpect(jsonPath("$.patsLeft").value(10));
    action(p, id, "hatch")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("PET_ALREADY_HATCHED"));

    assertThat(
            studentMissionRepository
                .findById(new StudentMission.Key(p.studentId, "M_PET"))
                .orElseThrow()
                .getProgress())
        .isEqualTo(1);
  }

  @Test
  void 먹이가_없으면_펫도_그대로이고_있으면_하나_쓴다() throws Exception {
    Player p = newPlayer();
    long egg = id(adopt(p, "PIKO"));
    action(p, egg, "feed")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PET_NOT_HATCHED"));

    clock.advance(Duration.ofMinutes(10));
    action(p, egg, "hatch").andExpect(status().isOk());
    clock.advance(Duration.ofHours(10)); // 배고픔 50
    p = relogin(p);
    action(p, egg, "feed")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("NOT_ENOUGH_ITEMS"));
    // 먹이 차감이 실패하면 펫 쪽 변경(배고픔 +30, 애정 +2)도 롤백된다
    mockMvc
        .perform(get("/api/v1/pets").header("Authorization", "Bearer " + p.token))
        .andExpect(jsonPath("$[0].hunger").value(50))
        .andExpect(jsonPath("$[0].affection").value(0));

    giveFood(p, 3);
    action(p, egg, "feed")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.pet.hunger").value(80))
        .andExpect(jsonPath("$.pet.affection").value(2))
        .andExpect(jsonPath("$.foodLeft").value(2));
    action(p, egg, "feed")
        .andExpect(jsonPath("$.pet.hunger").value(100))
        .andExpect(jsonPath("$.foodLeft").value(1));
    // 배가 가득 차면 먹지 않고 먹이도 줄지 않는다
    action(p, egg, "feed")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PET_FULL"));
    assertThat(
            inventoryRepository
                .findById(new InventoryItem.Key(p.studentId(), "PET_FOOD"))
                .orElseThrow()
                .getQuantity())
        .isEqualTo(1);
    // 일일 퀘스트용 이벤트는 실제로 먹인 2번만 (거절된 시도는 발행하지 않음)
    long studentId = p.studentId();
    assertThat(events.stream(PetFed.class).filter(e -> e.studentId().equals(studentId)).count())
        .isEqualTo(2);
  }

  @Test
  void 쓰다듬기는_하루_10번() throws Exception {
    Player p = newPlayer();
    long id = hatchedPet(p, "MOCHI");
    for (int i = 0; i < 10; i++) action(p, id, "pet").andExpect(status().isOk());
    action(p, id, "pet")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PET_DAILY_LIMIT"));
    mockMvc
        .perform(get("/api/v1/pets").header("Authorization", "Bearer " + p.token))
        .andExpect(jsonPath("$[0].affection").value(10))
        .andExpect(jsonPath("$[0].patsLeft").value(0));
  }

  @Test
  void 훈련은_기력_10을_쓰고_배고프면_기력을_쓰지_않고_거절한다() throws Exception {
    Player p = newPlayer();
    long id = hatchedPet(p, "PIKO");
    int before = energy(p);

    String json = body(train(p, id, "STR").andExpect(status().isOk()));
    boolean success = JsonPath.read(json, "$.success");
    int gained = JsonPath.read(json, "$.gained");
    int str = JsonPath.read(json, "$.pet.str");
    assertThat(str).isEqualTo(gained);
    if (success) {
      assertThat(gained).as("2~5 + 특기 1").isBetween(3, 6);
    } else {
      assertThat(gained).isZero();
    }
    assertThat((int) JsonPath.read(json, "$.energy")).as("실패해도 기력은 쓴다").isEqualTo(before - 10);

    clock.advance(Duration.ofHours(17)); // 배고픔 15 (< 20)
    p = relogin(p);
    int beforeHungry = energy(p);
    train(p, id, "AGI")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("PET_TOO_HUNGRY"));
    assertThat(energy(p)).as("거절되면 기력을 쓰지 않는다").isEqualTo(beforeHungry);

    train(p, id, "LUCK").andExpect(status().isBadRequest());
  }

  @Test
  void 남의_펫과_없는_펫은_404이고_인증이_없으면_401() throws Exception {
    Player owner = newPlayer();
    Player other = newPlayer();
    long id = hatchedPet(owner, "PIKO");

    action(other, id, "pet")
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("PET_NOT_FOUND"));
    train(other, id, "STR").andExpect(status().isNotFound());
    action(owner, 999_999, "pet").andExpect(status().isNotFound());
    mockMvc.perform(get("/api/v1/pets")).andExpect(status().isUnauthorized());
  }
}
