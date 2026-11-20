package com.novarium.student.dto;

import com.novarium.student.domain.Element;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.text.Normalizer;

/** 원소가 MVP에서 고를 수 있는 것인지는 서비스가 game-balance.yml 기준으로 확인한다. */
public record CreateStudentRequest(
    @NotNull(message = "이름을 입력해 주세요")
        @Pattern(regexp = "^[가-힣a-zA-Z0-9]{2,12}$", message = "이름은 한글·영문·숫자 2~12자입니다")
        String name,
    @NotNull(message = "주 원소를 골라 주세요") Element mainElement,
    @NotNull(message = "외형을 골라 주세요") @Valid AppearanceDto appearance) {

  /**
   * 검증 전에 정리한다: 자모가 분리된 NFD 한글(일부 macOS·iOS 입력)을 완성형(NFC)으로 합치고 앞뒤 공백을 지운다. 같은 이름이 입력 방식에 따라 다르게
   * 저장되지도 않는다.
   */
  public CreateStudentRequest {
    name = name == null ? null : Normalizer.normalize(name, Normalizer.Form.NFC).strip();
  }
}
