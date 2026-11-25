package com.novarium.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.novarium.common.random.RandomProvider;
import com.novarium.common.random.SeededRandom;
import com.novarium.support.MutableClock;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/**
 * MVP 시나리오 E2E (docs/01 §6, M8-1): 한 계정이 실제 HTTP로 아바타 생성 → 학교장 미션 → 첫 마법 수업 → 들판 전투 레벨업 → 펫 부화·동행
 * 전투 → 상점 물약·지팡이 → Lv10 진급 시험 통과(2학년)까지 끊김 없이 간다.
 *
 * <p>서버는 실제 포트로 뜨고(RANDOM_PORT) 수치는 game-balance.yml 그대로다. 기다려야 하는 시간(부화 10분, 수업 3초, 하루 휴식 횟수·기력)만
 * 테스트 시계(MutableClock)로 앞당긴다 — 서버가 시간을 주입받는 Clock으로만 읽기 때문에 가능하다. 난수도 주입받는 RandomProvider라서 고정 시드로
 * 바꿔 매번 같은 판이 나온다(CLAUDE.md: 테스트에서 고정, 리뷰 반영) — 다른 판을 보려면 {@code -De2e.seed=숫자}. 전투는 플레이어처럼 규칙(상성을
 * 본 가장 센 마법, HP가 낮으면 물약, 전투 사이 쉼터)으로 싸운다. 멈추면 실패 메시지에 지나온 단계와 시드가 찍힌다.
 *
 * <p>실행: {@code ./gradlew e2eTest} (일반 {@code test}에서는 @Tag("e2e")로 빠진다)
 */
@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({MutableClock.Config.class, MvpScenarioE2ETest.SeedConfig.class})
class MvpScenarioE2ETest {

  /** 전투 시드·조우·훈련 판정의 출발점. 같은 시드 = 같은 시나리오 (실패를 그대로 재현) */
  static final long SEED = Long.getLong("e2e.seed", 20261125L);

  /** 시나리오는 한 스레드에서 차례로 요청하므로 상태를 가진 SeededRandom 하나로 충분하다 */
  @TestConfiguration
  static class SeedConfig {
    @Bean
    @Primary
    RandomProvider seededRandom() {
      return new SeededRandom(SEED);
    }
  }

  /** 펫이 이보다 배고프면 전투에서 빠진다 (game-balance.yml balance.pet.min-hunger) */
  static final int PET_MIN_HUNGER = 20;

  static final String CREDENTIALS =
      "{\"email\":\"mvp-e2e@novarium.dev\",\"password\":\"password123\"}";

  /** 불 학생의 출신 마을 들판 (M_SCOUT은 출신 들판 몬스터만 센다) */
  static final String FIELD = "ASHWIND_PLAINS";

  /** 전투 수 안전장치 (보통 100~200판이면 Lv10) */
  static final int MAX_BATTLES = 800;

  @LocalServerPort int port;
  @Autowired MutableClock clock;

  private final HttpClient http = HttpClient.newHttpClient();
  private final List<String> steps = new ArrayList<>();
  private final Map<String, Integer> spellPower = new HashMap<>();
  private String token;
  private int battles;
  private int wins;
  private int days;
  private int rests;
  private int potions;

  record Res(int status, String body) {
    DocumentContext json() {
      return JsonPath.parse(body);
    }

    <T> T read(String path) {
      return JsonPath.read(body, path);
    }
  }

  @FunctionalInterface
  interface Check {
    boolean get() throws Exception;
  }

  // ---------- HTTP ----------

  Res send(String method, String path, String json) throws Exception {
    HttpRequest.Builder b =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", "application/json")
            .method(method, json == null ? BodyPublishers.noBody() : BodyPublishers.ofString(json));
    if (token != null) b.header("Authorization", "Bearer " + token);
    HttpResponse<String> r = http.send(b.build(), BodyHandlers.ofString());
    return new Res(r.statusCode(), r.body());
  }

  /** 2xx가 아니면 지나온 단계와 함께 실패 */
  Res ok(String method, String path, String json) throws Exception {
    Res r = send(method, path, json);
    if (r.status() / 100 != 2) {
      fail(
          "%s %s → %d %s%n단계: %s (시드 %d)",
          method, path, r.status(), r.body(), String.join(" > ", steps), SEED);
    }
    return r;
  }

  Res get(String path) throws Exception {
    return ok("GET", path, null);
  }

  Res post(String path, String json) throws Exception {
    return ok("POST", path, json);
  }

  void step(String name) {
    steps.add(name);
    System.out.println("[E2E] " + name);
  }

  void login() throws Exception {
    token = null;
    token = post("/auth/login", CREDENTIALS).read("$.accessToken");
  }

  /** 시간을 앞당긴다. JWT 검증도 같은 시계를 쓰므로 access 토큰(30분)이 지났을 수 있어 다시 로그인한다 */
  void advance(Duration d) throws Exception {
    clock.advance(d);
    login();
  }

  DocumentContext me() throws Exception {
    return get("/students/me").json();
  }

  int owned(String itemCode) throws Exception {
    List<Integer> q = get("/inventory").read("$[?(@.itemCode=='" + itemCode + "')].quantity");
    return q.isEmpty() ? 0 : q.getFirst();
  }

  // ---------- 미션·수업 ----------

  String mission(String code) throws Exception {
    List<String> s = get("/missions").read("$[?(@.code=='" + code + "')].status");
    return s.getFirst();
  }

  void accept(String code) throws Exception {
    post("/missions/" + code + "/accept", null);
  }

  void report(String code) throws Exception {
    assertThat(mission(code)).as(code).isEqualTo("REPORTABLE");
    post("/missions/" + code + "/report", null);
  }

  /** 수업 1회: 시작 → (서버 시계로) 5초 뒤 정확도 0.95 제출. 시간은 서버가 잰다 */
  void lesson(String spellCode) throws Exception {
    int id = post("/lessons", "{\"spellCode\":\"" + spellCode + "\"}").read("$.id");
    clock.advance(Duration.ofSeconds(5));
    post("/lessons/" + id + "/result", "{\"accuracy\":0.95}");
  }

  // ---------- 회복 ----------

  /** 쉼터에서 쉰다. 오늘 횟수·기력이 없으면 하루를 앞당긴다 (04시에 횟수가 돌아오고 기력도 찬다) */
  void rest() throws Exception {
    for (int i = 0; i < 3; i++) {
      Res r = send("POST", "/students/me/rest", null);
      if (r.status() == 200) {
        rests++;
        return;
      }
      String code = r.read("$.code");
      if (code.equals("REST_NOT_NEEDED")) return;
      assertThat(code).isIn("REST_DAILY_LIMIT", "NOT_ENOUGH_ENERGY");
      advance(Duration.ofDays(1));
      days++;
    }
    fail("쉼터에서 회복하지 못했다. 단계: %s", String.join(" > ", steps));
  }

  /** 상점 진열 가격 (시드 값을 테스트에 박지 않는다) */
  int price(String shop, String itemCode) throws Exception {
    List<Integer> p =
        get("/shops/" + shop + "/items").read("$[?(@.code=='" + itemCode + "')].price");
    return p.getFirst();
  }

  /**
   * 파티 펫이 다쳤거나 배고프면 먹이(HP 가득 + 배고픔 회복). 배고프면 전투에서 빠지므로(하루를 앞당기면 금방 0) 꼭 먹인다 — 빠진 펫은 다치지도 않아 HP만 보면
   * 영영 못 돌아온다 (리뷰 반영). 먹이가 없으면 돌봄소에서 산다
   */
  @SuppressWarnings("unchecked")
  void feedPets() throws Exception {
    List<Map<String, Object>> pets = get("/pets").read("$[?(@.inParty==true)]");
    for (Map<String, Object> pet : pets) {
      int hp = (Integer) pet.get("hp");
      int max = (Integer) ((Map<String, Object>) pet.get("stats")).get("maxHp");
      int hunger = (Integer) pet.get("hunger");
      if (hp * 2 >= max && hunger >= PET_MIN_HUNGER * 2) continue;
      if (owned("PET_FOOD") == 0) {
        post("/shops/NURSERY/purchase", "{\"itemCode\":\"PET_FOOD\",\"quantity\":3}");
      }
      Res r = send("POST", "/pets/" + pet.get("id") + "/feed", null);
      // 실패는 '이미 배도 HP도 가득'만 괜찮다 (리뷰 반영: 다른 400을 삼키지 않는다)
      if (r.status() != 200) {
        assertThat(r.status()).as(r.body()).isEqualTo(400);
        assertThat((String) r.read("$.code")).as(r.body()).isEqualTo("PET_FULL");
      }
    }
  }

  /** 전투 전 준비: HP가 절반 아래면 쉼터, 다친 펫은 먹이 */
  void prepare() throws Exception {
    DocumentContext me = me();
    int hp = me.read("$.hp");
    int max = me.read("$.stats.maxHp");
    if (hp * 2 < max) rest();
    feedPets();
  }

  // ---------- 전투 ----------

  /** docs/03 §2.4 상성 (서로 약점인 쌍 150%, 같은 원소 50%) */
  static int elementPct(String attack, String defense) {
    if (attack == null || defense == null) return 100;
    if (attack.equals(defense)) return 50;
    return switch (attack + ">" + defense) {
      case "FIRE>FROST", "FROST>FIRE", "NATURE>STORM", "STORM>NATURE" -> 150;
      default -> 100;
    };
  }

  /** 들판 전투 한 판 */
  String fieldBattle() throws Exception {
    prepare();
    battles++;
    return fight(post("/battles", "{\"field\":\"" + FIELD + "\"}").json());
  }

  /** 끝날 때까지 명령을 보낸다 → WON·LOST·FLED */
  String fight(DocumentContext battle) throws Exception {
    DocumentContext me = me();
    int atk = me.read("$.stats.atk");
    int mag = me.read("$.stats.mag");
    long id = ((Number) battle.read("$.id")).longValue();
    for (int i = 0; i < 300; i++) {
      String status = battle.read("$.status");
      if (!status.equals("ONGOING")) {
        if (status.equals("WON")) wins++;
        return status;
      }
      battle = post("/battles/" + id + "/commands", command(battle, atk, mag)).json();
    }
    fail("전투가 300 명령 안에 끝나지 않았다. 단계: %s", String.join(" > ", steps));
    return null;
  }

  /** 차례인 아군의 명령: 학생은 HP 35% 아래면 물약, 아니면 상성을 본 가장 센 마법(평타보다 셀 때), 펫은 스킬이 있으면 스킬 */
  @SuppressWarnings("unchecked")
  String command(DocumentContext battle, int atk, int mag) throws Exception {
    int turn = battle.read("$.turn");
    int actorId = battle.read("$.actorId");
    List<Map<String, Object>> units = battle.read("$.units");
    Map<String, Object> actor =
        units.stream().filter(u -> (Integer) u.get("id") == actorId).findFirst().orElseThrow();
    Map<String, Object> target =
        units.stream()
            .filter(u -> "ENEMY".equals(u.get("side")) && (Boolean) u.get("alive"))
            .min(Comparator.comparingInt(u -> (Integer) u.get("hp")))
            .orElseThrow();
    int targetId = (Integer) target.get("id");
    String targetElement = (String) target.get("element");
    int hp = (Integer) actor.get("hp");
    int maxHp = (Integer) actor.get("maxHp");
    int mp = (Integer) actor.get("mp");
    boolean student = "STUDENT".equals(actor.get("kind"));

    if (student && hp * 100 < maxHp * 35 && owned("HP_POTION") > 0) {
      potions++;
      return body(turn, actorId, "ITEM", null, "HP_POTION", actorId);
    }
    String best = null;
    long bestScore = student ? (long) atk * 2 * 100 : 0;
    for (Map<String, Object> s : (List<Map<String, Object>>) actor.get("spells")) {
      if ((Integer) s.get("cooldownLeft") > 0 || (Integer) s.get("mpCost") > mp) continue;
      String code = (String) s.get("code");
      long score =
          student
              ? (long) (spellPower.getOrDefault(code, 0) + mag * 2)
                  * elementPct((String) s.get("element"), targetElement)
              : 1;
      if (score > bestScore) {
        best = code;
        bestScore = score;
      }
    }
    return best == null
        ? body(turn, actorId, "ATTACK", null, null, targetId)
        : body(turn, actorId, "SPELL", best, null, targetId);
  }

  static String body(
      int turn, int actor, String action, String spellCode, String itemCode, Integer target) {
    StringBuilder b =
        new StringBuilder(
            "{\"turn\":" + turn + ",\"actor\":" + actor + ",\"action\":\"" + action + "\"");
    if (spellCode != null) b.append(",\"spellCode\":\"").append(spellCode).append('"');
    if (itemCode != null) b.append(",\"itemCode\":\"").append(itemCode).append('"');
    if (target != null) b.append(",\"target\":").append(target);
    return b.append('}').toString();
  }

  /** 조건이 될 때까지 들판에서 싸운다 */
  void battleUntil(String what, Check done) throws Exception {
    while (!done.get()) {
      if (battles >= MAX_BATTLES) {
        fail("%s: 전투 %d판 안에 끝나지 않았다. 단계: %s", what, MAX_BATTLES, String.join(" > ", steps));
      }
      fieldBattle();
    }
  }

  // ---------- 시나리오 ----------

  @Test
  void MVP_시나리오_가입부터_2학년_진급까지() throws Exception {
    step("1 가입·로그인·아바타 생성");
    post("/auth/signup", CREDENTIALS);
    login();
    post(
        "/students",
        "{\"name\":\"Lumi\",\"mainElement\":\"FIRE\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}");
    List<Map<String, Object>> spells = get("/magic/spells").read("$");
    for (Map<String, Object> s : spells) {
      spellPower.put((String) s.get("code"), (Integer) s.get("power"));
    }

    step("2 학교장 미션: 입학 인사");
    accept("M_WELCOME");
    ok("POST", "/npcs/principal/talk", null);
    report("M_WELCOME");

    step("3 첫 마법 수업 (서리 숨결)");
    accept("M_FIRST_LESSON");
    lesson("FROST_1");
    report("M_FIRST_LESSON");
    ok("PUT", "/students/me/equipment", "{\"itemCode\":\"STAFF_APPRENTICE\"}");

    step("4 들판 정찰: 재바람 들판 몬스터 5마리");
    accept("M_SCOUT");
    battleUntil("M_SCOUT", () -> mission("M_SCOUT").equals("REPORTABLE"));
    report("M_SCOUT");

    step("5 다른 원소 배우기: 서리 숨결 습득");
    accept("M_OTHER_ELEMENT");
    for (int i = 0; i < 4 && !mission("M_OTHER_ELEMENT").equals("REPORTABLE"); i++) {
      lesson("FROST_1");
    }
    report("M_OTHER_ELEMENT");

    step("6 첫 펫: 알 받기 → 10분 → 부화 → 동행 편성");
    accept("M_PET");
    long petId = ((Number) post("/pets", "{\"species\":\"PIKO\"}").read("$.id")).longValue();
    advance(Duration.ofMinutes(10).plusSeconds(1));
    post("/pets/" + petId + "/hatch", null);
    report("M_PET");
    ok("PUT", "/pets/party", "{\"petIds\":[" + petId + "]}");

    step("7 실전 훈련: 펫과 함께 10승");
    accept("M_TRAINING");
    battleUntil("M_TRAINING", () -> mission("M_TRAINING").equals("REPORTABLE"));
    report("M_TRAINING");

    step("8 들판 전투로 Lv10");
    battleUntil("Lv10", () -> (Integer) me().read("$.level") >= 10);

    step("9 상점: 참나무 지팡이·체력 물약 구매, 장착");
    int cost = price("EMBER_FORGE", "STAFF_OAK") + price("EMBER_FORGE", "HP_POTION") * 3;
    battleUntil("별가루 " + cost, () -> (Integer) me().read("$.stardust") >= cost);
    int magBefore = me().read("$.stats.mag");
    post("/shops/EMBER_FORGE/purchase", "{\"itemCode\":\"STAFF_OAK\",\"quantity\":1}");
    post("/shops/EMBER_FORGE/purchase", "{\"itemCode\":\"HP_POTION\",\"quantity\":3}");
    ok("PUT", "/students/me/equipment", "{\"itemCode\":\"STAFF_OAK\"}");
    assertThat((Integer) me().read("$.stats.mag")).isGreaterThan(magBefore);

    step("10 진급 시험: 숯불 골렘 (지면 회복하고 다시)");
    accept("M_EXAM");
    String result = null;
    for (int attempt = 1; attempt <= 5 && !"WON".equals(result); attempt++) {
      rest(); // 가득이면 그대로
      feedPets();
      battles++;
      result = fight(post("/exams", null).json());
      System.out.println("[E2E] 시험 " + attempt + "회차: " + result);
    }
    assertThat(result).as("진급 시험 5회 안에 통과").isEqualTo("WON");
    report("M_EXAM");

    DocumentContext me = me();
    assertThat((Integer) me.read("$.year")).isEqualTo(2);
    assertThat((Integer) me.read("$.level")).isGreaterThanOrEqualTo(10);
    assertThat((String) me.read("$.staffItemCode")).isEqualTo("STAFF_OAK");
    assertThat(mission("M_EXAM")).isEqualTo("COMPLETED");
    System.out.printf(
        "[E2E] 완료(시드 %d): 전투 %d판(시험 포함, 승 %d), 물약 %d, 쉼터 %d번, 앞당긴 날 %d일, Lv%d%n",
        SEED, battles, wins, potions, rests, days, (Integer) me.read("$.level"));
  }
}
