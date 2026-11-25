package com.novarium.dorm.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.novarium.common.exception.BusinessException;
import com.novarium.common.exception.ErrorCode;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** 기숙사 배치 검증 (docs/03 §8): 가구인가·회전 → 범위 → 겹침 → 보유 수량 */
class DormLayoutTest {

  static final Map<String, Size> FURNITURE =
      Map.of(
          "CHAIR", new Size(1, 1),
          "SOFA", new Size(2, 1),
          "RUG", new Size(2, 2));

  static final Map<String, Integer> PLENTY = Map.of("CHAIR", 9, "SOFA", 9, "RUG", 9);

  static Placement p(String code, int x, int y, int rotation) {
    return new Placement(code, x, y, rotation);
  }

  static void validate(List<Placement> placements, Map<String, Integer> owned) {
    DormLayout.validate(10, 6, placements, FURNITURE, owned);
  }

  static void fails(ThrowingCallable call, ErrorCode code, Map<String, Object> details) {
    assertThatThrownBy(call)
        .isInstanceOfSatisfying(
            BusinessException.class,
            e -> {
              assertThat(e.getErrorCode()).isEqualTo(code);
              assertThat(e.getDetails()).containsAllEntriesOf(details);
            });
  }

  @Test
  void 빈_방과_네_모서리는_된다() {
    assertThatCode(() -> validate(List.of(), Map.of())).doesNotThrowAnyException();
    assertThatCode(() ->
            validate(
                List.of(
                    p("CHAIR", 0, 0, 0),
                    p("CHAIR", 9, 0, 0),
                    p("CHAIR", 0, 5, 0),
                    p("CHAIR", 9, 5, 0)),
                PLENTY))
        .doesNotThrowAnyException();
  }

  @Test
  void 방_밖으로_나가면_OUT_OF_BOUNDS() {
    fails(() -> validate(List.of(p("SOFA", 9, 0, 0)), PLENTY), ErrorCode.OUT_OF_BOUNDS, Map.of());
    fails(
        () -> validate(List.of(p("CHAIR", 0, 0, 0), p("CHAIR", -1, 0, 0)), PLENTY),
        ErrorCode.OUT_OF_BOUNDS,
        Map.of("index", 1));
    fails(() -> validate(List.of(p("RUG", 0, 5, 0)), PLENTY), ErrorCode.OUT_OF_BOUNDS, Map.of());
    // 아주 큰 좌표: x + 너비가 int 범위를 넘어 음수가 되어도 범위 밖이다 (리뷰 지적: 500이 나던 경우)
    fails(
        () -> validate(List.of(p("CHAIR", Integer.MAX_VALUE, 0, 0)), PLENTY),
        ErrorCode.OUT_OF_BOUNDS,
        Map.of());
    fails(
        () -> validate(List.of(p("CHAIR", 0, Integer.MAX_VALUE, 0)), PLENTY),
        ErrorCode.OUT_OF_BOUNDS,
        Map.of());
  }

  @Test
  void _90도와_270도는_가로세로가_바뀐다() {
    // 소파 2×1을 세우면 1×2: 오른쪽 끝 열에 들어가고, 맨 아랫줄에서는 넘친다
    assertThatCode(() -> validate(List.of(p("SOFA", 9, 4, 90)), PLENTY)).doesNotThrowAnyException();
    assertThatCode(() -> validate(List.of(p("SOFA", 9, 4, 270)), PLENTY))
        .doesNotThrowAnyException();
    fails(() -> validate(List.of(p("SOFA", 9, 5, 90)), PLENTY), ErrorCode.OUT_OF_BOUNDS, Map.of());
    // 180도는 그대로 2×1
    fails(() -> validate(List.of(p("SOFA", 9, 0, 180)), PLENTY), ErrorCode.OUT_OF_BOUNDS, Map.of());
  }

  @Test
  void 회전은_0_90_180_270만() {
    fails(
        () -> validate(List.of(p("CHAIR", 0, 0, 45)), PLENTY),
        ErrorCode.BAD_REQUEST,
        Map.of("index", 0));
  }

  @Test
  void 가구가_아니면_NOT_FURNITURE() {
    fails(
        () -> validate(List.of(p("HP_POTION", 0, 0, 0)), PLENTY),
        ErrorCode.NOT_FURNITURE,
        Map.of("index", 0, "itemCode", "HP_POTION"));
  }

  @Test
  void 칸이_하나라도_겹치면_OVERLAP() {
    fails(
        () -> validate(List.of(p("RUG", 0, 0, 0), p("CHAIR", 1, 1, 0)), PLENTY),
        ErrorCode.OVERLAP,
        Map.of("index", 1));
    // 바로 옆은 된다
    assertThatCode(() -> validate(List.of(p("RUG", 0, 0, 0), p("CHAIR", 2, 1, 0)), PLENTY))
        .doesNotThrowAnyException();
    // 세운 소파(0,0)~(0,1)과 (0,1)의 의자
    fails(
        () -> validate(List.of(p("SOFA", 0, 0, 90), p("CHAIR", 0, 1, 0)), PLENTY),
        ErrorCode.OVERLAP,
        Map.of());
  }

  @Test
  void 가진_개수보다_많이_놓으면_ITEM_NOT_OWNED() {
    fails(
        () -> validate(List.of(p("CHAIR", 0, 0, 0), p("CHAIR", 1, 0, 0)), Map.of("CHAIR", 1)),
        ErrorCode.ITEM_NOT_OWNED,
        Map.of("itemCode", "CHAIR", "owned", 1, "placed", 2));
    fails(
        () -> validate(List.of(p("SOFA", 0, 0, 0)), Map.of()),
        ErrorCode.ITEM_NOT_OWNED,
        Map.of("itemCode", "SOFA", "owned", 0));
    assertThatCode(
            () -> validate(List.of(p("CHAIR", 0, 0, 0), p("CHAIR", 1, 0, 0)), Map.of("CHAIR", 2)))
        .doesNotThrowAnyException();
  }

  @Test
  void 확인_순서는_범위_겹침_보유() {
    // 범위와 보유가 둘 다 틀리면 범위
    fails(() -> validate(List.of(p("SOFA", 9, 0, 0)), Map.of()), ErrorCode.OUT_OF_BOUNDS, Map.of());
    // 겹침과 보유가 둘 다 틀리면 겹침
    fails(
        () -> validate(List.of(p("CHAIR", 0, 0, 0), p("CHAIR", 0, 0, 0)), Map.of("CHAIR", 1)),
        ErrorCode.OVERLAP,
        Map.of());
  }
}
