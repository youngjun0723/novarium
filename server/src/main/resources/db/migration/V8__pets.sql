-- M6-1 펫 (docs/03-시스템설계.md §6). 배고픔은 저장 값 + 시각으로 계산한다 (기력과 같은 방식)

CREATE TABLE pet (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    student_id        BIGINT       NOT NULL,
    species           VARCHAR(10)  NOT NULL,
    stage             VARCHAR(10)  NOT NULL,
    hunger            INT          NOT NULL,
    hunger_updated_at TIMESTAMP(6) NOT NULL,
    affection         INT          NOT NULL,
    str               INT          NOT NULL,
    agi               INT          NOT NULL,
    mag               INT          NOT NULL,
    level             INT          NOT NULL,
    exp               INT          NOT NULL,
    hp                INT          NOT NULL,
    in_party          BOOLEAN      NOT NULL,
    obtained_at       TIMESTAMP(6) NOT NULL,
    -- 쓰다듬기: pat_date(04시 기준 하루)에 pat_count번
    pat_count         INT          NOT NULL,
    pat_date          DATE,
    -- 낙관적 락: 같은 펫을 두 요청이 동시에 바꿔도 한쪽 변경이 사라지지 않게
    version           BIGINT       NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_pet_student FOREIGN KEY (student_id) REFERENCES student (id),
    -- 종마다 1마리: MVP 2종이라 학생당 최대 2마리를 DB가 보장 (동시 입양도 여기서 막힘)
    CONSTRAINT uk_pet_student_species UNIQUE (student_id, species),
    CONSTRAINT ck_pet_species CHECK (species IN ('PIKO', 'MOCHI')),
    CONSTRAINT ck_pet_stage CHECK (stage IN ('EGG', 'BABY', 'ADULT')),
    CONSTRAINT ck_pet_hunger CHECK (hunger BETWEEN 0 AND 100),
    CONSTRAINT ck_pet_affection CHECK (affection BETWEEN 0 AND 100),
    CONSTRAINT ck_pet_stats CHECK (str BETWEEN 0 AND 999 AND agi BETWEEN 0 AND 999 AND mag BETWEEN 0 AND 999),
    CONSTRAINT ck_pet_level CHECK (level BETWEEN 1 AND 15),
    CONSTRAINT ck_pet_exp CHECK (exp >= 0),
    CONSTRAINT ck_pet_hp CHECK (hp >= 0),
    CONSTRAINT ck_pet_pat_count CHECK (pat_count >= 0)
);
