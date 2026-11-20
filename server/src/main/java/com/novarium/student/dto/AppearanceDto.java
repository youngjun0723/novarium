package com.novarium.student.dto;

import com.novarium.student.domain.Appearance;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record AppearanceDto(
    @Min(value = 0, message = "0~7") @Max(value = 7, message = "0~7") int skin,
    @Min(value = 0, message = "0~7") @Max(value = 7, message = "0~7") int hair,
    @Min(value = 0, message = "0~7") @Max(value = 7, message = "0~7") int outfit) {

  public Appearance toDomain() {
    return new Appearance(skin, hair, outfit);
  }

  public static AppearanceDto from(Appearance appearance) {
    return new AppearanceDto(appearance.skin(), appearance.hair(), appearance.outfit());
  }
}
