package com.novarium.inventory.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.battle.domain.Battle;
import com.novarium.battle.domain.BattleEngine;
import com.novarium.battle.domain.BattleRule;
import com.novarium.battle.domain.BattleState;
import com.novarium.battle.domain.BattleUnit;
import com.novarium.battle.domain.Field;
import com.novarium.battle.repository.BattleRepository;
import com.novarium.battle.service.BattleStateCodec;
import com.novarium.common.random.SeededRandom;
import com.novarium.inventory.domain.InventoryItem;
import com.novarium.inventory.repository.InventoryRepository;
import com.novarium.student.config.GrowthBalance;
import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 장비·소모품 (docs/03 §7.1, docs/04): 지팡이 장착, 전투 밖·전투 중 물약 */
@SpringBootTest
@AutoConfigureMockMvc
class ItemUseFlowTest {

  static final AtomicInteger SEQ = new AtomicInteger();

  @Autowired MockMvc mockMvc;
  @Autowired StudentRepository studentRepository;
  @Autowired InventoryRepository inventoryRepository;
  @Autowired BattleRepository battleRepository;
  @Autowired BattleStateCodec codec;
  @Autowired GrowthBalance growthBalance;
  @Autowired TransactionTemplate tx;

  record Player(String token, Long studentId) {}

  Player newPlayer() throws Exception {
    int n = SEQ.incrementAndGet();
    String credentials = "{\"email\":\"use" + n + "@novarium.dev\",\"password\":\"password123\"}";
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
                            "{\"name\":\"사용"
                                + n
                                + "\",\"mainElement\":\"FROST\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
                .andExpect(status().isCreated()));
    return new Player(token, ((Number) JsonPath.read(created, "$.id")).longValue());
  }

  static String body(ResultActions r) throws Exception {
    return r.andReturn().getResponse().getContentAsString();
  }

  void give(Player p, String itemCode, int n) {
    InventoryItem item = InventoryItem.empty(p.studentId, itemCode);
    item.add(n);
    inventoryRepository.saveAndFlush(item);
  }

  int owned(Player p, String itemCode) {
    return inventoryRepository
        .findById(new InventoryItem.Key(p.studentId, itemCode))
        .map(InventoryItem::getQuantity)
        .orElse(0);
  }

  ResultActions equip(Player p, String itemCode) throws Exception {
    String value = itemCode == null ? "null" : "\"" + itemCode + "\"";
    return mockMvc.perform(
        put("/api/v1/students/me/equipment")
            .header("Authorization", "Bearer " + p.token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"itemCode\":" + value + "}"));
  }

  ResultActions use(Player p, String itemCode) throws Exception {
    return mockMvc.perform(
        post("/api/v1/inventory/" + itemCode + "/use")
            .header("Authorization", "Bearer " + p.token));
  }

  int mag(Player p) throws Exception {
    return JsonPath.read(
        body(
            mockMvc.perform(
                get("/api/v1/students/me").header("Authorization", "Bearer " + p.token))),
        "$.stats.mag");
  }

  void hurt(Player p, int hp, int mp) {
    tx.executeWithoutResult(t ->
        studentRepository
            .findById(p.studentId)
            .orElseThrow()
            .setHpMp(hp, mp, growthBalance.rule()));
  }

  @Test
  void 가진_지팡이를_장착하면_마력이_오르고_해제하면_돌아간다() throws Exception {
    Player p = newPlayer();
    int base = mag(p);
    equip(p, "STAFF_APPRENTICE")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ITEM_NOT_OWNED"));

    give(p, "STAFF_APPRENTICE", 1);
    equip(p, "STAFF_APPRENTICE")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.staffItemCode").value("STAFF_APPRENTICE"))
        .andExpect(jsonPath("$.stats.mag").value(base + 3));
    assertThat(owned(p, "STAFF_APPRENTICE")).as("장착해도 가방에 남는다").isEqualTo(1);
    assertThat(mag(p)).isEqualTo(base + 3);

    equip(p, null).andExpect(status().isOk()).andExpect(jsonPath("$.staffItemCode").doesNotExist());
    assertThat(mag(p)).isEqualTo(base);
  }

  @Test
  void 레벨_학년이_모자라거나_지팡이가_아니면_장착할_수_없다() throws Exception {
    Player p = newPlayer();
    give(p, "STAFF_OAK", 1); // Lv5
    give(p, "STAFF_STARLIGHT", 1); // Lv10·2학년
    give(p, "HP_POTION", 1);

    equip(p, "STAFF_OAK")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("EQUIP_REQUIREMENT"))
        .andExpect(jsonPath("$.details.reason").value("LEVEL"));
    tx.executeWithoutResult(t ->
        studentRepository.findById(p.studentId).orElseThrow().gainExp(3000, growthBalance.rule()));
    equip(p, "STAFF_OAK").andExpect(status().isOk());
    equip(p, "STAFF_STARLIGHT")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.details.reason").value("YEAR"));
    equip(p, "HP_POTION")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ITEM_NOT_EQUIPPABLE"));
  }

  @Test
  void 전투_밖에서_물약을_쓰면_회복하고_하나_줄며_가득_차_있으면_쓰지_않는다() throws Exception {
    Player p = newPlayer();
    give(p, "HP_POTION", 2);
    use(p, "HP_POTION")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ITEM_NO_EFFECT"));
    assertThat(owned(p, "HP_POTION")).isEqualTo(2);

    hurt(p, 5, 20);
    use(p, "HP_POTION")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hpHealed").value(50))
        .andExpect(jsonPath("$.hp").value(55))
        .andExpect(jsonPath("$.left").value(1));
    use(p, "MP_POTION")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("NOT_ENOUGH_ITEMS"));
    give(p, "STAFF_APPRENTICE", 1);
    use(p, "STAFF_APPRENTICE")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ITEM_NOT_USABLE"));
  }

  /** 학생 차례인 전투 (적은 튼튼해서 끝나지 않는다) */
  Battle studentTurnBattle(Player p, int hp) {
    Student s = studentRepository.findById(p.studentId).orElseThrow();
    BattleUnit me =
        BattleUnit.student(
            s.getName(), Element.FROST, new StatBlock(60, 20, 8, 10, 6, 100), hp, 20, List.of());
    BattleUnit hare =
        BattleUnit.monster(
            "SNOW_HARE",
            Element.FROST,
            new StatBlock(500, 0, 1, 1, 50, 1),
            List.of(),
            6,
            4,
            List.of());
    BattleState state = BattleState.of(List.of(me), List.of(hare), true);
    SeededRandom rnd = new SeededRandom(1);
    new BattleEngine(BattleRule.defaults()).start(state, rnd);
    assertThat(state.actorId()).isZero();
    Instant now = Instant.now();
    Battle battle = Battle.start(s.getId(), Battle.Kind.FIELD, Field.FROSTMIST_SHORE, 1L, now);
    battle.record(codec.write(state), rnd.state(), state.turn(), state.status(), now);
    return battleRepository.saveAndFlush(battle);
  }

  ResultActions itemCommand(Player p, Battle battle, String itemCode) throws Exception {
    return mockMvc.perform(
        post("/api/v1/battles/" + battle.getId() + "/commands")
            .header("Authorization", "Bearer " + p.token)
            .contentType(MediaType.APPLICATION_JSON)
            .content(
                "{\"turn\":0,\"actor\":0,\"action\":\"ITEM\",\"itemCode\":\""
                    + itemCode
                    + "\",\"target\":0}"));
  }

  @Test
  void 전투_중에_물약을_쓰면_아군이_회복하고_가방에서_하나_준다() throws Exception {
    Player p = newPlayer();
    give(p, "HP_POTION", 1);
    Battle battle = studentTurnBattle(p, 10);

    String json = body(itemCommand(p, battle, "HP_POTION").andExpect(status().isOk()));
    List<Integer> healed = JsonPath.read(json, "$.events[?(@.type == 'ITEM_USED')].hpHealed");
    assertThat(healed).containsExactly(50);
    assertThat(owned(p, "HP_POTION")).isZero();
    assertThat((int) JsonPath.read(json, "$.turn")).isEqualTo(1);
  }

  @Test
  void 전투_중에는_전투_밖_물약을_쓸_수_없고_가득_찬_대상에게는_물약이_줄지_않는다() throws Exception {
    Player p = newPlayer();
    give(p, "HP_POTION", 2);
    hurt(p, 5, 20);
    Battle battle = studentTurnBattle(p, 60); // 전투 안의 학생은 HP 가득

    // 전투가 끝날 때 전투 쪽 HP로 덮어쓰므로, 진행 중엔 전투 밖 사용을 막는다
    use(p, "HP_POTION")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("BATTLE_ALREADY_ONGOING"));
    itemCommand(p, battle, "HP_POTION")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ITEM_NO_EFFECT"));
    assertThat(owned(p, "HP_POTION")).as("거절되면 차감도 롤백").isEqualTo(2);
    assertThat(battleRepository.findById(battle.getId()).orElseThrow().getTurn()).isZero();
  }

  @Test
  void 없는_아이템_코드는_장착할_수_없는_것으로_본다() throws Exception {
    equip(newPlayer(), "NOPE")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ITEM_NOT_EQUIPPABLE"));
  }

  @Test
  void 전투에서_쓸_수_없는_아이템이나_없는_아이템은_턴을_쓰지_않고_거절한다() throws Exception {
    Player p = newPlayer();
    give(p, "STAFF_APPRENTICE", 1);
    Battle battle = studentTurnBattle(p, 10);

    itemCommand(p, battle, "STAFF_APPRENTICE")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("ITEM_NOT_USABLE"));
    itemCommand(p, battle, "MP_POTION")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("NOT_ENOUGH_ITEMS"));
    assertThat(battleRepository.findById(battle.getId()).orElseThrow().getTurn()).isZero();
  }
}
