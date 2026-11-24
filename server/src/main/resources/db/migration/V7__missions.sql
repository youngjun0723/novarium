-- M5-3 메인 미션: 미션 정의(시드), 보상 아이템(시드), 학생별 진행 (docs/03-시스템설계.md §9.1)

CREATE TABLE mission (
    code            VARCHAR(30)  NOT NULL,
    seq             INT          NOT NULL,
    npc_code        VARCHAR(30)  NOT NULL,
    type            VARCHAR(10)  NOT NULL,
    target          VARCHAR(30),
    count           INT          NOT NULL,
    reward_exp      INT          NOT NULL,
    reward_stardust INT          NOT NULL,
    reward_credits  INT          NOT NULL,
    reward_promote  BOOLEAN      NOT NULL,
    PRIMARY KEY (code),
    CONSTRAINT uk_mission_seq UNIQUE (seq),
    CONSTRAINT ck_mission_type CHECK (type IN ('TALK', 'LESSON', 'LEARN', 'KILL', 'WIN', 'HATCH', 'EXAM')),
    CONSTRAINT ck_mission_count CHECK (count >= 1),
    CONSTRAINT ck_mission_reward CHECK (reward_exp >= 0 AND reward_stardust >= 0 AND reward_credits >= 0)
);

-- 미션 보상 아이템. item 테이블(M7-1) 전까지는 inventory처럼 코드로만 가리킨다
CREATE TABLE mission_reward_item (
    mission_code VARCHAR(30) NOT NULL,
    item_code    VARCHAR(30) NOT NULL,
    quantity     INT         NOT NULL,
    CONSTRAINT pk_mission_reward_item PRIMARY KEY (mission_code, item_code),
    CONSTRAINT fk_mission_reward_item_mission FOREIGN KEY (mission_code) REFERENCES mission (code),
    CONSTRAINT ck_mission_reward_item_quantity CHECK (quantity >= 1)
);

-- 학생 × 미션. 수락할 때 행이 생긴다 (잠김·수락 가능은 행 없이 앞 미션 상태로 계산)
CREATE TABLE student_mission (
    student_id   BIGINT       NOT NULL,
    mission_code VARCHAR(30)  NOT NULL,
    state        VARCHAR(12)  NOT NULL,
    progress     INT          NOT NULL,
    accepted_at  TIMESTAMP(6) NOT NULL,
    completed_at TIMESTAMP(6),
    updated_at   TIMESTAMP(6) NOT NULL,
    -- 낙관적 락: 같은 미션 보고 두 번이 동시에 와도 보상은 한 번
    version      BIGINT       NOT NULL,
    CONSTRAINT pk_student_mission PRIMARY KEY (student_id, mission_code),
    CONSTRAINT fk_student_mission_student FOREIGN KEY (student_id) REFERENCES student (id),
    CONSTRAINT fk_student_mission_mission FOREIGN KEY (mission_code) REFERENCES mission (code),
    CONSTRAINT ck_student_mission_state CHECK (state IN ('IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT ck_student_mission_progress CHECK (progress >= 0),
    CONSTRAINT ck_student_mission_completed CHECK (
        (state = 'IN_PROGRESS' AND completed_at IS NULL)
        OR (state = 'COMPLETED' AND completed_at IS NOT NULL))
);
-- 이벤트마다 "이 학생의 진행 중 미션"을 찾는다
CREATE INDEX ix_student_mission_state ON student_mission (student_id, state);

-- 시드 (docs/03 §9.1 표와 MissionSeedTest가 대조). 수락·보고 NPC는 MVP에서 모두 학교장
-- M_FIRST_LESSON은 "수업 1회" (주 원소 1단계는 입학 때 이미 알아서, 사용자 결정 2026-11-24)
INSERT INTO mission (code, seq, npc_code, type, target, count, reward_exp, reward_stardust, reward_credits, reward_promote) VALUES
    ('M_WELCOME',       1, 'principal', 'TALK',   'principal',           1,  0,   0, 3, FALSE),
    ('M_FIRST_LESSON',  2, 'principal', 'LESSON', NULL,                  1, 20,   0, 0, FALSE),
    ('M_SCOUT',         3, 'principal', 'KILL',   'HOME_FIELD',          5,  0,  50, 3, FALSE),
    ('M_OTHER_ELEMENT', 4, 'principal', 'LEARN',  'OTHER_ELEMENT_TIER1', 1,  0,   0, 3, FALSE),
    ('M_PET',           5, 'principal', 'HATCH',  NULL,                  1, 30,   0, 0, FALSE),
    ('M_TRAINING',      6, 'principal', 'WIN',    'WITH_PET',           10,  0, 100, 3, FALSE),
    ('M_EXAM',          7, 'principal', 'EXAM',   NULL,                  1,  0,   0, 5, TRUE);

INSERT INTO mission_reward_item (mission_code, item_code, quantity) VALUES
    ('M_WELCOME',       'HP_POTION',        3),
    ('M_FIRST_LESSON',  'STAFF_APPRENTICE', 1),
    ('M_OTHER_ELEMENT', 'MP_POTION',        2),
    ('M_PET',           'PET_FOOD',         3);
