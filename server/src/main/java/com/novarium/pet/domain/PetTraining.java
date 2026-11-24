package com.novarium.pet.domain;

/**
 * 훈련 결과. 실패해도 기력은 쓴다 (docs/03 §6.3).
 *
 * @param gained 실제로 오른 양 (상한에서 잘린 만큼은 빼고)
 * @param grewUp 이번 훈련으로 성체가 됐는지
 */
public record PetTraining(boolean success, PetStat stat, int gained, boolean grewUp) {}
