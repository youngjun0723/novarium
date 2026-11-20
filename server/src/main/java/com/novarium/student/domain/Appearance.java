package com.novarium.student.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** 아바타 외형. 각 값은 클라이언트 스프라이트 팔레트의 인덱스(0~7). */
@Embeddable
public record Appearance(
    @Column(name = "appearance_skin", nullable = false) int skin,
    @Column(name = "appearance_hair", nullable = false) int hair,
    @Column(name = "appearance_outfit", nullable = false) int outfit) {}
