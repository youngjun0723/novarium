package com.novarium.mission.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

/** 메인 미션 정의 (docs/03 §9.1, V7 Flyway 시드). 읽기 전용 기준 데이터 */
@Entity
@Immutable // 기준 데이터: 바꾸려면 Flyway 마이그레이션
@Table(name = "mission")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Mission {

  @Id private String code;

  /** 체인 순서 (1부터). 앞 미션을 끝내야 다음을 받는다 */
  @Column(nullable = false)
  private int seq;

  /** 수락·보고하는 NPC (클라이언트가 누구에게 말을 걸지 안다) */
  @Column(name = "npc_code", nullable = false)
  private String npcCode;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  private MissionType type;

  /** 조건의 대상. 뜻은 {@link MissionType}마다 다르다 ({@link MissionCondition}) */
  private String target;

  /** 필요 횟수 */
  @Column(nullable = false)
  private int count;

  @Column(name = "reward_exp", nullable = false)
  private int rewardExp;

  @Column(name = "reward_stardust", nullable = false)
  private int rewardStardust;

  @Column(name = "reward_credits", nullable = false)
  private int rewardCredits;

  /** 2학년 진급 (M_EXAM, docs/03 §5.3) */
  @Column(name = "reward_promote", nullable = false)
  private boolean rewardPromote;

  @ElementCollection(fetch = FetchType.EAGER) // 미션 7개뿐이라 목록 조회 때 같이 읽는다
  @CollectionTable(name = "mission_reward_item", joinColumns = @JoinColumn(name = "mission_code"))
  @OrderBy("itemCode")
  private List<RewardItem> rewardItems = new ArrayList<>();

  /** 보상 아이템 한 종류 */
  @Embeddable
  public record RewardItem(
      @Column(name = "item_code", nullable = false) String itemCode,
      @Column(nullable = false) int quantity) {}

  /** 단위 테스트용 (실제 미션은 시드에서 읽는다) */
  public static Mission of(
      String code, int seq, String npcCode, MissionType type, String target, int count) {
    Mission m = new Mission();
    m.code = code;
    m.seq = seq;
    m.npcCode = npcCode;
    m.type = type;
    m.target = target;
    m.count = count;
    return m;
  }

  public List<RewardItem> getRewardItems() {
    return Collections.unmodifiableList(rewardItems);
  }

  /** 인벤토리에 넣을 아이템 코드 (개수만큼 반복) */
  public List<String> rewardItemCodes() {
    List<String> codes = new ArrayList<>();
    rewardItems.forEach(
        item -> codes.addAll(Collections.nCopies(item.quantity(), item.itemCode())));
    return codes;
  }
}
