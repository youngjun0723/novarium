package com.novarium.mission.domain;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 메인 미션 체인의 상태 계산 (순수 함수). 앞 미션을 끝내야 다음 미션이 열린다 */
public final class MissionChain {

  private MissionChain() {}

  /**
   * @param missions 전체 미션 (순서 상관없음, seq로 정렬한다)
   * @param rows 학생의 미션 행 (미션 코드 → 행)
   * @return seq 순서의 미션 코드 → 상태
   * @throws IllegalStateException 앞 미션을 끝내지 않았는데 뒤 미션 행이 있는 경우 (수락 검사를 우회한 데이터)
   */
  public static Map<String, MissionStatus> statuses(
      List<Mission> missions, Map<String, StudentMission> rows) {
    Map<String, MissionStatus> result = new LinkedHashMap<>();
    boolean previousDone = true; // 첫 미션은 처음부터 열려 있다
    for (Mission m : missions.stream().sorted(Comparator.comparingInt(Mission::getSeq)).toList()) {
      StudentMission row = rows.get(m.getCode());
      MissionStatus status;
      if (row != null) {
        if (!previousDone) {
          throw new IllegalStateException("앞 미션을 끝내지 않은 채 수락된 미션: " + m.getCode());
        }
        status = row.status(m);
      } else {
        status = previousDone ? MissionStatus.AVAILABLE : MissionStatus.LOCKED;
      }
      result.put(m.getCode(), status);
      previousDone = status == MissionStatus.COMPLETED;
    }
    return result;
  }
}
