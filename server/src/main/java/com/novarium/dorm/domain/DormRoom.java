package com.novarium.dorm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 학생의 기숙사 방 (V13). 행은 upsert로 만들고, version은 조건부 UPDATE로만 올린다 (DormRoomRepository) — 그래서 엔티티는 읽기
 * 전용으로 쓴다. version은 JPA @Version이 아니라 클라이언트가 들고 있다가 저장할 때 돌려보내는 값이다.
 */
@Entity
@Table(name = "dorm_room")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DormRoom {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "student_id", nullable = false)
  private Long studentId;

  @Column(nullable = false)
  private long version;
}
