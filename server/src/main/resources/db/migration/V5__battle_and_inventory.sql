-- M4-4 전투 세션 + 최소 인벤토리 (docs/03-시스템설계.md §2.6, docs/04-기술설계.md ERD)

-- 전투 상태(유닛 HP·게이지 등)는 서버만 가진다: state_json + 난수 상태(rng_state)로 이어서 진행
CREATE TABLE battle (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    student_id         BIGINT       NOT NULL,
    -- 진행 중일 때만 student_id와 같고, 끝나면 NULL → UNIQUE가 '학생당 진행 중 전투 1개'를 DB에서 보장
    -- (NULL은 UNIQUE에서 서로 다른 값으로 취급되므로 끝난 전투는 몇 개든 쌓인다)
    ongoing_student_id BIGINT,
    kind               VARCHAR(10)  NOT NULL,
    field              VARCHAR(20),
    status             VARCHAR(10)  NOT NULL,
    state_json         LONGTEXT     NOT NULL,
    seed               BIGINT       NOT NULL,
    rng_state          BIGINT       NOT NULL,
    turn               INT          NOT NULL,
    version            BIGINT       NOT NULL,
    created_at         TIMESTAMP(6) NOT NULL,
    finished_at        TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_battle_ongoing UNIQUE (ongoing_student_id),
    CONSTRAINT fk_battle_student FOREIGN KEY (student_id) REFERENCES student (id),
    CONSTRAINT ck_battle_kind CHECK (kind IN ('FIELD', 'EXAM')),
    CONSTRAINT ck_battle_status CHECK (status IN ('ONGOING', 'WON', 'LOST', 'FLED')),
    CONSTRAINT ck_battle_ongoing CHECK (
        (status = 'ONGOING' AND ongoing_student_id = student_id AND finished_at IS NULL)
        OR (status <> 'ONGOING' AND ongoing_student_id IS NULL AND finished_at IS NOT NULL)),
    CONSTRAINT ck_battle_turn CHECK (turn >= 0)
);
CREATE INDEX ix_battle_student ON battle (student_id);

-- 최소 인벤토리 (사용자 결정 2026-11-23): 드랍을 받을 곳. item 테이블은 M7-1에서 만들고 item_code에 FK를 건다
CREATE TABLE inventory (
    student_id BIGINT      NOT NULL,
    item_code  VARCHAR(30) NOT NULL,
    quantity   INT         NOT NULL,
    CONSTRAINT pk_inventory PRIMARY KEY (student_id, item_code),
    CONSTRAINT fk_inventory_student FOREIGN KEY (student_id) REFERENCES student (id),
    CONSTRAINT ck_inventory_quantity CHECK (quantity BETWEEN 0 AND 999)
);
