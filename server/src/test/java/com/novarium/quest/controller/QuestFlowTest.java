package com.novarium.quest.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.common.event.GameEvent;
import com.novarium.common.event.GameEvent.BattleWon;
import com.novarium.common.event.GameEvent.LessonFinished;
import com.novarium.common.event.GameEvent.PetFed;
import com.novarium.common.event.GameEvent.Rested;
import com.novarium.quest.service.QuestService;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import com.novarium.support.MutableClock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 일일 퀘스트 (docs/03 §9.2, docs/04 /quests/daily). 하루는 04시 KST, 3개, 완료마다 별가루 15 + 학점 1, 셋 다면 별가루 30 더
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClock.Config.class)
@RecordApplicationEvents
class QuestFlowTest {

  static final AtomicInteger SEQ = new AtomicInteger();

  /** game-balance.yml balance.quest.targets (2026-11-25 결정) */
  static final Map<String, Integer> TARGET =
      Map.of("BATTLE_WIN", 3, "LESSON", 1, "PET_FEED", 2, "REST", 1);

  @Autowired MockMvc mockMvc;
  @Autowired MutableClock clock;
  @Autowired StudentRepository studentRepository;
  @Autowired GrowthBalance growthBalance;
  @Autowired TransactionTemplate tx;
  @Autowired ApplicationEventPublisher publisher;
  @Autowired QuestService questService;
  @Autowired ApplicationEvents events;

  record Player(String token, Long studentId, Long accountId, String credentials) {}

  record Quest(long id, String type, int target, int progress, boolean claimed) {}

  Player newPlayer() throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials = "{\"email\":\"quest" + n + "@novarium.dev\",\"password\":\"password123\"}";
    mockMvc
        .perform(
            post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials))
        .andExpect(status().isCreated());
    String token = login(credentials);
    String created =
        body(
            mockMvc
                .perform(
                    post("/api/v1/students")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                            "{\"name\":\"퀘스트"
                                + n
                                + "\",\"mainElement\":\"FIRE\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
                .andExpect(status().isCreated()));
    long id = ((Number) JsonPath.read(created, "$.id")).longValue();
    return new Player(
        token, id, studentRepository.findById(id).orElseThrow().getAccountId(), credentials);
  }

  String login(String credentials) throws Exception {
    return JsonPath.read(
        body(
            mockMvc.perform(
                post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(credentials))),
        "$.accessToken");
  }

  static String body(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  List<Quest> daily(String token) throws Exception {
    String json =
        body(
            mockMvc
                .perform(get("/api/v1/quests/daily").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()));
    List<Map<String, Object>> list = JsonPath.read(json, "$.quests");
    return list.stream()
        .map(m ->
            new Quest(
                ((Number) m.get("id")).longValue(),
                (String) m.get("type"),
                (int) m.get("target"),
                (int) m.get("progress"),
                (boolean) m.get("claimed")))
        .toList();
  }

  ResultActions claim(String token, long questId) throws Exception {
    return mockMvc.perform(
        post("/api/v1/quests/daily/" + questId + "/claim")
            .header("Authorization", "Bearer " + token));
  }

  /** 각 도메인이 발행하는 것과 같은 이벤트를 트랜잭션 안에서 n번 */
  void happen(int n, GameEvent... kinds) {
    tx.executeWithoutResult(t -> {
      for (int i = 0; i < n; i++) for (GameEvent e : kinds) publisher.publishEvent(e);
    });
  }

  /** 4종을 모두 목표 이상으로 */
  void finishAll(Player p) {
    happen(
        3,
        new BattleWon(p.studentId, false),
        new LessonFinished(p.studentId, "FIRE_1"),
        new PetFed(p.studentId),
        new Rested(p.studentId));
  }

  Student student(Player p) {
    return studentRepository.findById(p.studentId).orElseThrow();
  }

  @Test
  void 오늘의_퀘스트_3개를_주고_다시_물어도_같다() throws Exception {
    Player p = newPlayer();
    List<Quest> first = daily(p.token);
    assertThat(first).hasSize(3);
    for (Quest q : first) {
      assertThat(q.target).isEqualTo(TARGET.get(q.type));
      assertThat(q.progress).isZero();
      assertThat(q.claimed).isFalse();
    }
    assertThat(daily(p.token)).isEqualTo(first);
    mockMvc
        .perform(get("/api/v1/quests/daily").header("Authorization", "Bearer " + p.token))
        .andExpect(jsonPath("$.reward.stardust").value(15))
        .andExpect(jsonPath("$.reward.credits").value(1))
        .andExpect(jsonPath("$.bonusStardust").value(30))
        .andExpect(jsonPath("$.allClaimed").value(false));
  }

  @Test
  void 오늘의_퀘스트에_맞는_이벤트만_세고_목표에서_멈춘다() throws Exception {
    Player p = newPlayer();
    daily(p.token);
    happen(1, new BattleWon(p.studentId, true));
    happen(5, new LessonFinished(p.studentId, "FIRE_1"), new PetFed(p.studentId));
    Map<String, Integer> happened = Map.of("BATTLE_WIN", 1, "LESSON", 5, "PET_FEED", 5, "REST", 0);

    for (Quest q : daily(p.token)) {
      assertThat(q.progress)
          .as(q.type)
          .isEqualTo(Math.min(happened.get(q.type), TARGET.get(q.type)));
    }
  }

  @Test
  void 목록을_열기_전에_한_일도_센다() throws Exception {
    Player p = newPlayer();
    happen(1, new Rested(p.studentId), new LessonFinished(p.studentId, "FIRE_1"));
    for (Quest q : daily(p.token)) {
      int expected = q.type.equals("REST") || q.type.equals("LESSON") ? 1 : 0;
      assertThat(q.progress).as(q.type).isEqualTo(expected);
    }
  }

  @Test
  void 완료한_퀘스트마다_보상_셋_다_받으면_보너스() throws Exception {
    Player p = newPlayer(); // 별가루 100, 학점 3
    List<Quest> quests = daily(p.token);
    claim(p.token, quests.get(0).id)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("QUEST_NOT_COMPLETED"));

    finishAll(p);
    claim(p.token, quests.get(0).id)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.quest.claimed").value(true))
        .andExpect(jsonPath("$.stardust").value(115))
        .andExpect(jsonPath("$.credits").value(4))
        .andExpect(jsonPath("$.bonusStardust").value(0));
    claim(p.token, quests.get(0).id)
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("QUEST_ALREADY_CLAIMED"));
    claim(p.token, quests.get(1).id).andExpect(status().isOk());
    claim(p.token, quests.get(2).id)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bonusStardust").value(30))
        .andExpect(jsonPath("$.stardust").value(100 + 15 * 3 + 30))
        .andExpect(jsonPath("$.credits").value(3 + 3));

    mockMvc
        .perform(get("/api/v1/quests/daily").header("Authorization", "Bearer " + p.token))
        .andExpect(jsonPath("$.allClaimed").value(true));
    assertThat(student(p).getStardust()).isEqualTo(175);
  }

  @Test
  void 남의_퀘스트나_없는_퀘스트는_404() throws Exception {
    Player me = newPlayer();
    Player other = newPlayer();
    long theirs = daily(other.token).getFirst().id;
    claim(me.token, theirs)
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.code").value("QUEST_NOT_FOUND"));
    claim(me.token, 999_999).andExpect(status().isNotFound());
  }

  @Test
  void 하루가_지나면_새_퀘스트가_나오고_지난_퀘스트는_받을_수_없다() throws Exception {
    Player p = newPlayer();
    List<Quest> yesterday = daily(p.token);
    finishAll(p);

    clock.advance(Duration.ofDays(1));
    String token = login(p.credentials); // 시계를 돌리면 access 토큰도 만료된다
    claim(token, yesterday.getFirst().id)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("QUEST_EXPIRED"));
    List<Quest> today = daily(token);
    assertThat(today).hasSize(3);
    assertThat(today).allSatisfy(q -> assertThat(q.progress).isZero());
    assertThat(today.stream().map(Quest::id).toList())
        .doesNotContainAnyElementsOf(yesterday.stream().map(Quest::id).toList());
  }

  @Test
  void 마지막_두_개를_동시에_받아도_보상과_보너스는_정확히() throws Exception {
    Player p = newPlayer();
    List<Quest> quests = daily(p.token);
    finishAll(p);
    claim(p.token, quests.get(0).id).andExpect(status().isOk());

    concurrently(
        () -> questService.claim(p.accountId, quests.get(1).id),
        () -> questService.claim(p.accountId, quests.get(2).id));

    long claimed = daily(p.token).stream().filter(Quest::claimed).count();
    Student s = student(p);
    // 받은 수만큼만 보상, 보너스는 셋 다 받았을 때만 한 번
    assertThat(s.getStardust()).isEqualTo(100 + 15 * claimed + (claimed == 3 ? 30 : 0));
    assertThat(s.getCredits()).isEqualTo(3 + claimed);
  }

  /** 그 종류의 퀘스트에 세지는 이벤트 */
  static GameEvent eventOf(String type, Long studentId) {
    return switch (type) {
      case "BATTLE_WIN" -> new BattleWon(studentId, false);
      case "LESSON" -> new LessonFinished(studentId, "FIRE_1");
      case "PET_FEED" -> new PetFed(studentId);
      default -> new Rested(studentId);
    };
  }

  @Test
  void 받는_중에_같은_종류의_이벤트가_와도_교착이_나지_않는다() throws Exception {
    // 전투 승리처럼 학생 행을 먼저 바꾸고 이벤트를 내는 트랜잭션과, 같은 퀘스트를 받는 요청이 겹쳐도
    // 잠그는 순서(학생 → 퀘스트)가 같아서 서로 기다리다 멈추지 않는다 (리뷰 지적: 순서가 반대면 교착)
    for (int round = 0; round < 5; round++) {
      Player p = newPlayer();
      Quest q = daily(p.token).getFirst();
      finishAll(p);

      List<Throwable> errors =
          concurrently(
              () -> questService.claim(p.accountId, q.id),
              () -> {
                tx.executeWithoutResult(t -> {
                  Student s = studentRepository.findById(p.studentId).orElseThrow();
                  s.gainStardust(1, 999_999);
                  studentRepository.saveAndFlush(s);
                  publisher.publishEvent(eventOf(q.type, p.studentId));
                });
                return null;
              });

      // 교착(잠금 대기 시간 초과·데드락 → 500)은 없어야 한다. 전투 쪽은 학생을 잠그지 않고 읽으므로, 받기가 먼저 커밋하면
      // 문서대로 낙관적 락 409(다시 보내면 됨)가 날 수는 있다
      assertThat(errors)
          .as("round " + round)
          .allSatisfy(
              e -> assertThat(e).isInstanceOf(ObjectOptimisticLockingFailureException.class));
      boolean claimed = daily(p.token).stream().anyMatch(x -> x.id == q.id && x.claimed);
      boolean battleCommitted = errors.isEmpty();
      assertThat(claimed).as("받기는 학생을 잠그므로 항상 성공").isTrue();
      assertThat(student(p).getStardust()).isEqualTo(100 + 15 + (battleCommitted ? 1 : 0));
    }
  }

  @Test
  void 쉼터에서_실제로_쉬면_Rested를_발행한다() throws Exception {
    Player p = newPlayer();
    mockMvc.perform(post("/api/v1/students/me/rest").header("Authorization", "Bearer " + p.token));
    assertThat(events.stream(Rested.class).count()).as("가득이면 쉬지 않음").isZero();

    tx.executeWithoutResult(t ->
        studentRepository.findById(p.studentId).orElseThrow().setHpMp(1, 0, growthBalance.rule()));
    mockMvc
        .perform(post("/api/v1/students/me/rest").header("Authorization", "Bearer " + p.token))
        .andExpect(status().isOk());
    assertThat(events.stream(Rested.class).filter(e -> e.studentId().equals(p.studentId)).count())
        .isEqualTo(1);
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
}
