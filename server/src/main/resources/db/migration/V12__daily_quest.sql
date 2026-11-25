-- M7-4a 일일 퀘스트 (docs/03 §9.2): 학생 × 날짜(04시 KST 기준) × 종류. 오늘의 3종은 (학생, 날짜) 시드로 정해지고,
-- 행은 목록을 열거나 그 종류의 이벤트가 처음 올 때 upsert로 생긴다 (동시 첫 이벤트도 UNIQUE + ON DUPLICATE KEY로 안전)
CREATE TABLE daily_quest (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    student_id  BIGINT       NOT NULL,
    quest_date  DATE         NOT NULL,
    type        VARCHAR(12)  NOT NULL,
    target      INT          NOT NULL,
    progress    INT          NOT NULL,
    claimed     BOOLEAN      NOT NULL,
    claimed_at  TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_daily_quest UNIQUE (student_id, quest_date, type),
    CONSTRAINT fk_daily_quest_student FOREIGN KEY (student_id) REFERENCES student (id),
    CONSTRAINT ck_daily_quest_type CHECK (type IN ('BATTLE_WIN', 'LESSON', 'PET_FEED', 'REST')),
    CONSTRAINT ck_daily_quest_progress CHECK (target >= 1 AND progress >= 0 AND progress <= target),
    -- 받은 퀘스트는 반드시 완료된 것 (조건 없이 보상을 주는 버그를 DB가 막는다)
    CONSTRAINT ck_daily_quest_claimed CHECK (claimed = FALSE OR progress = target)
);
