package com.novarium.mission.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 미션 체인 상태와 진행도 (docs/03 §9.1): 앞 미션을 끝내야 다음을 받을 수 있다 */
class MissionChainTest {

  static final Instant NOW = Instant.parse("2026-11-24T00:00:00Z");

  final Mission first = Mission.of("A", 1, "principal", MissionType.TALK, "principal", 1);
  final Mission second = Mission.of("B", 2, "principal", MissionType.KILL, "HOME_FIELD", 5);
  final Mission third = Mission.of("C", 3, "principal", MissionType.LESSON, null, 1);
  final List<Mission> chain = List.of(third, first, second); // 순서는 seq로 정렬한다

  @Test
  void 처음에는_첫_미션만_수락할_수_있고_나머지는_잠겨_있다() {
    Map<String, MissionStatus> s = MissionChain.statuses(chain, Map.of());
    assertThat(s).containsEntry("A", MissionStatus.AVAILABLE);
    assertThat(s).containsEntry("B", MissionStatus.LOCKED);
    assertThat(s).containsEntry("C", MissionStatus.LOCKED);
  }

  @Test
  void 수락하면_진행_조건을_채우면_보고_가능_끝내면_다음이_열린다() {
    StudentMission a = StudentMission.accept(1L, first, 0, NOW);
    assertThat(MissionChain.statuses(chain, Map.of("A", a)))
        .containsEntry("A", MissionStatus.IN_PROGRESS)
        .containsEntry("B", MissionStatus.LOCKED);

    a.advance(first, 1, NOW);
    assertThat(MissionChain.statuses(chain, Map.of("A", a)))
        .containsEntry("A", MissionStatus.REPORTABLE)
        .containsEntry("B", MissionStatus.LOCKED);

    a.complete(first, NOW);
    assertThat(MissionChain.statuses(chain, Map.of("A", a)))
        .containsEntry("A", MissionStatus.COMPLETED)
        .containsEntry("B", MissionStatus.AVAILABLE)
        .containsEntry("C", MissionStatus.LOCKED);
  }

  @Test
  void 진행도는_필요량에서_멈추고_끝난_미션은_더_오르지_않는다() {
    StudentMission b = StudentMission.accept(1L, second, 0, NOW);
    assertThat(b.advance(second, 3, NOW)).isTrue();
    assertThat(b.getProgress()).isEqualTo(3);
    b.advance(second, 10, NOW);
    assertThat(b.getProgress()).isEqualTo(5);
    assertThat(b.advance(second, 1, NOW)).as("이미 가득").isFalse();

    b.complete(second, NOW);
    assertThat(b.advance(second, 1, NOW)).isFalse();
    assertThat(b.getProgress()).isEqualTo(5);
    assertThat(b.getCompletedAt()).isEqualTo(NOW);
  }

  @Test
  void 조건을_못_채웠거나_이미_끝난_미션은_완료할_수_없다() {
    StudentMission b = StudentMission.accept(1L, second, 4, NOW);
    assertThatThrownBy(() -> b.complete(second, NOW)).isInstanceOf(IllegalStateException.class);
    b.advance(second, 1, NOW);
    b.complete(second, NOW);
    assertThatThrownBy(() -> b.complete(second, NOW)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 수락할_때_이미_채운_조건은_바로_반영하되_필요량을_넘지_않는다() {
    StudentMission b = StudentMission.accept(1L, second, 99, NOW);
    assertThat(b.getProgress()).isEqualTo(5);
    assertThat(b.status(second)).isEqualTo(MissionStatus.REPORTABLE);
  }

  @Test
  void 앞_미션_행이_없는데_뒤_미션_행이_있으면_데이터가_깨진_것이다() {
    StudentMission b = StudentMission.accept(1L, second, 0, NOW);
    assertThatThrownBy(() -> MissionChain.statuses(chain, Map.of("B", b)))
        .isInstanceOf(IllegalStateException.class);
  }
}
