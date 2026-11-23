package com.novarium.battle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.novarium.battle.config.BattleBalance;
import com.novarium.battle.domain.Battle;
import com.novarium.battle.domain.BattleEngine;
import com.novarium.battle.domain.BattleRule;
import com.novarium.battle.domain.BattleState;
import com.novarium.battle.domain.BattleUnit;
import com.novarium.battle.domain.Field;
import com.novarium.battle.dto.BattleCommandRequest;
import com.novarium.battle.dto.BattleCommandRequest.ActionType;
import com.novarium.battle.repository.BattleRepository;
import com.novarium.common.random.SeededRandom;
import com.novarium.inventory.service.InventoryService;
import com.novarium.student.domain.Element;
import com.novarium.student.domain.StatBlock;
import com.novarium.student.domain.Student;
import com.novarium.student.repository.StudentRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 보상 반영은 한 트랜잭션 (docs/05 M4-4): 드랍 지급이 실패하면 경험치·별가루·HP와 전투 진행(턴·상태)까지 모두 되돌아가야 한다. 그래야 다시 명령해 보상을
 * 정확히 한 번 받는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class BattleRewardRollbackTest {

  @Autowired MockMvc mockMvc;
  @Autowired BattleService battleService;
  @Autowired BattleRepository battleRepository;
  @Autowired StudentRepository studentRepository;
  @Autowired BattleStateCodec codec;
  @Autowired BattleBalance battleBalance;

  @MockitoBean InventoryService inventoryService;

  Student newStudent(String email) throws Exception {
    String credentials = "{\"email\":\"" + email + "\",\"password\":\"password123\"}";
    mockMvc
        .perform(
            post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials))
        .andExpect(status().isCreated());
    String token =
        JsonPath.read(
            mockMvc
                .perform(
                    post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials))
                .andReturn()
                .getResponse()
                .getContentAsString(),
            "$.accessToken");
    String created =
        mockMvc
            .perform(
                post("/api/v1/students")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"name\":\"롤백\",\"mainElement\":\"FROST\",\"appearance\":{\"skin\":0,\"hair\":0,\"outfit\":0}}"))
            .andReturn()
            .getResponse()
            .getContentAsString();
    long id = ((Number) JsonPath.read(created, "$.id")).longValue();
    return studentRepository.findById(id).orElseThrow();
  }

  /** 학생 차례이고, 한 대 치면 이기며 드랍 100%인 전투를 저장해 둔다 */
  Battle oneHitFromVictory(Student student) {
    BattleUnit me =
        BattleUnit.student(
            student.getName(),
            Element.FROST,
            new StatBlock(60, 20, 8, 10, 6, 100),
            student.getHp(),
            student.getMp(),
            List.of());
    BattleUnit hare =
        BattleUnit.monster(
            "SNOW_HARE",
            Element.FROST,
            new StatBlock(1, 0, 6, 5, 3, 1),
            List.of(),
            6,
            4,
            List.of(new BattleUnit.Drop("HP_POTION", 100)));
    BattleState state = BattleState.of(List.of(me), List.of(hare), true);
    SeededRandom rnd = new SeededRandom(1);
    new BattleEngine(BattleRule.defaults()).start(state, rnd);
    assertThat(state.actorId()).isEqualTo(0);

    Instant now = Instant.now();
    Battle battle =
        Battle.start(student.getId(), Battle.Kind.FIELD, Field.FROSTMIST_SHORE, 1L, now);
    battle.record(codec.write(state), rnd.state(), state.turn(), state.status(), now);
    return battleRepository.saveAndFlush(battle);
  }

  @Test
  void 드랍_지급이_실패하면_경험치_별가루_전투_진행까지_모두_롤백된다() throws Exception {
    Student student = newStudent("rollback@novarium.dev");
    Battle battle = oneHitFromVictory(student);
    willThrow(new IllegalStateException("인벤토리 저장 실패"))
        .given(inventoryService)
        .addAll(any(), anyList());

    assertThatThrownBy(() ->
            battleService.command(
                student.getAccountId(),
                battle.getId(),
                new BattleCommandRequest(0, 0, ActionType.ATTACK, null, null, 1)))
        .isInstanceOf(IllegalStateException.class);

    Battle after = battleRepository.findById(battle.getId()).orElseThrow();
    assertThat(after.getStatus()).isEqualTo(BattleState.Status.ONGOING);
    assertThat(after.getTurn()).isZero();
    assertThat(after.getOngoingStudentId()).isEqualTo(student.getId());
    Student unchanged = studentRepository.findById(student.getId()).orElseThrow();
    assertThat(unchanged.getExp()).isZero();
    assertThat(unchanged.getStardust()).isEqualTo(100);
  }

  @Test
  void game_balance_yml의_전투_수치는_문서_기본값과_같다() {
    assertThat(battleBalance.rule()).isEqualTo(BattleRule.defaults());
  }
}
