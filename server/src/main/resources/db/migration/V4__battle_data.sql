-- M4-3 전투 데이터: 마법 6종, 몬스터 8종, 들판 조우표, 드랍표 (docs/03-시스템설계.md §3, §4)
-- 값은 BattleDataSeedTest가 문서 표와 대조한다. 수치를 바꾸면 새 마이그레이션 + 문서 + 테스트를 함께 고친다.

CREATE TABLE spell (
    code           VARCHAR(20) NOT NULL,
    name           VARCHAR(30) NOT NULL,
    element        VARCHAR(10) NOT NULL,
    tier           INT         NOT NULL,
    target         VARCHAR(10) NOT NULL,
    power          INT         NOT NULL,
    mp_cost        INT         NOT NULL,
    req_year       INT         NOT NULL,
    req_level      INT         NOT NULL,
    req_spell_code VARCHAR(20),
    CONSTRAINT pk_spell PRIMARY KEY (code),
    CONSTRAINT fk_spell_requires FOREIGN KEY (req_spell_code) REFERENCES spell (code),
    CONSTRAINT ck_spell_element CHECK (element IN ('FIRE', 'FROST', 'NATURE', 'STORM')),
    CONSTRAINT ck_spell_target CHECK (target IN ('SINGLE', 'ALL')),
    CONSTRAINT ck_spell_numbers CHECK (tier BETWEEN 1 AND 3 AND power >= 0 AND mp_cost >= 0
        AND req_year BETWEEN 1 AND 2 AND req_level BETWEEN 1 AND 15)
);

-- 몬스터 MP는 없다: 몬스터 마법은 MP 대신 판정 확률(33%)로만 쓴다
CREATE TABLE monster (
    code       VARCHAR(20) NOT NULL,
    name       VARCHAR(30) NOT NULL,
    field      VARCHAR(20) NOT NULL,
    element    VARCHAR(10),
    level      INT         NOT NULL,
    hp         INT         NOT NULL,
    atk        INT         NOT NULL,
    mag        INT         NOT NULL,
    def        INT         NOT NULL,
    spd        INT         NOT NULL,
    exp        INT         NOT NULL,
    stardust   INT         NOT NULL,
    exam       BOOLEAN     NOT NULL,
    spell_code VARCHAR(20),
    CONSTRAINT pk_monster PRIMARY KEY (code),
    -- 조우표의 복합 FK 대상: (몬스터, 들판, 시험 여부)가 실제 몬스터와 같아야 한다
    CONSTRAINT uk_monster_field_exam UNIQUE (code, field, exam),
    CONSTRAINT fk_monster_spell FOREIGN KEY (spell_code) REFERENCES spell (code),
    CONSTRAINT ck_monster_field CHECK (field IN ('ASHWIND_PLAINS', 'FROSTMIST_SHORE')),
    CONSTRAINT ck_monster_element CHECK (element IS NULL OR element IN ('FIRE', 'FROST', 'NATURE', 'STORM')),
    CONSTRAINT ck_monster_numbers CHECK (level BETWEEN 1 AND 15 AND hp >= 1 AND atk >= 0 AND mag >= 0
        AND def >= 0 AND spd >= 1 AND exp >= 0 AND stardust >= 0)
);

-- 조우표: 한 번 조우하면 가중치로 한 종을 고르고 min~max 마리
-- 적 최대 3 = BattleState.MAX_ENEMIES (바꾸면 둘 다 고친다)
-- exam은 항상 FALSE: 복합 FK로 '그 들판 소속의 시험 아닌 몬스터'만 들어가게 DB가 막는다
CREATE TABLE encounter (
    field        VARCHAR(20) NOT NULL,
    monster_code VARCHAR(20) NOT NULL,
    exam         BOOLEAN     NOT NULL DEFAULT FALSE,
    weight       INT         NOT NULL,
    min_count    INT         NOT NULL,
    max_count    INT         NOT NULL,
    CONSTRAINT pk_encounter PRIMARY KEY (field, monster_code),
    CONSTRAINT fk_encounter_monster FOREIGN KEY (monster_code, field, exam)
        REFERENCES monster (code, field, exam),
    CONSTRAINT ck_encounter_not_exam CHECK (exam = FALSE),
    CONSTRAINT ck_encounter_field CHECK (field IN ('ASHWIND_PLAINS', 'FROSTMIST_SHORE')),
    CONSTRAINT ck_encounter_numbers CHECK (weight >= 1 AND min_count >= 1 AND max_count <= 3
        AND min_count <= max_count)
);

-- 드랍표: item 테이블(M7)이 생기면 item_code에 FK를 건다. drop은 SQL 예약어라 monster_drop
CREATE TABLE monster_drop (
    monster_code VARCHAR(20) NOT NULL,
    item_code    VARCHAR(30) NOT NULL,
    chance       INT         NOT NULL,
    CONSTRAINT pk_monster_drop PRIMARY KEY (monster_code, item_code),
    CONSTRAINT fk_monster_drop_monster FOREIGN KEY (monster_code) REFERENCES monster (code),
    CONSTRAINT ck_monster_drop_chance CHECK (chance BETWEEN 0 AND 100)
);

-- 선행 마법이 먼저 들어가야 FK가 맞는다
INSERT INTO spell (code, name, element, tier, target, power, mp_cost, req_year, req_level, req_spell_code) VALUES
    ('FIRE_1',  '불씨 튕기기', 'FIRE',  1, 'SINGLE', 12,  3, 1, 1, NULL),
    ('FROST_1', '서리 숨결',   'FROST', 1, 'SINGLE', 11,  3, 1, 1, NULL);
INSERT INTO spell (code, name, element, tier, target, power, mp_cost, req_year, req_level, req_spell_code) VALUES
    ('FIRE_2',  '화염구',      'FIRE',  2, 'SINGLE', 28,  7, 1, 5, 'FIRE_1'),
    ('FROST_2', '얼음 창',     'FROST', 2, 'SINGLE', 27,  7, 1, 5, 'FROST_1');
INSERT INTO spell (code, name, element, tier, target, power, mp_cost, req_year, req_level, req_spell_code) VALUES
    ('FIRE_3',  '불꽃 회오리', 'FIRE',  3, 'ALL',    22, 12, 2, 1, 'FIRE_2'),
    ('FROST_3', '서리 폭발',   'FROST', 3, 'ALL',    21, 12, 2, 1, 'FROST_2');

INSERT INTO monster (code, name, field, element, level, hp, atk, mag, def, spd, exp, stardust, exam, spell_code) VALUES
    ('EMBER_NEWT',   '불씨 도롱뇽', 'ASHWIND_PLAINS',  'FIRE',   2,  30,  7,  4,  3,  8,   6,   4, FALSE, NULL),
    ('ASH_BAT',      '재먼지 박쥐', 'ASHWIND_PLAINS',  'FIRE',   4,  26,  9,  6,  3, 16,   9,   5, FALSE, 'FIRE_1'),
    ('LAVA_SNAIL',   '용암 달팽이', 'ASHWIND_PLAINS',  'FIRE',   6,  70, 10,  8, 12,  5,  16,   8, FALSE, 'FIRE_1'),
    ('CINDER_GOLEM', '숯불 골렘',   'ASHWIND_PLAINS',  'FIRE',  10, 320, 18, 16, 14,  9, 120, 100, TRUE,  'FIRE_2'),
    ('SNOW_HARE',    '눈뭉치 토끼', 'FROSTMIST_SHORE', 'FROST',  2,  28,  6,  5,  3, 12,   6,   4, FALSE, NULL),
    ('ICICLE_BAT',   '고드름 박쥐', 'FROSTMIST_SHORE', 'FROST',  4,  24,  8,  8,  3, 15,   9,   5, FALSE, 'FROST_1'),
    ('FROST_WOLF',   '서리 늑대',   'FROSTMIST_SHORE', 'FROST',  6,  60, 13,  4,  8, 12,  16,   8, FALSE, NULL),
    ('GLACIER_BEAR', '빙하 곰',     'FROSTMIST_SHORE', 'FROST', 10, 340, 20, 12, 16,  8, 120, 100, TRUE,  'FROST_2');

-- 시험 몬스터(숯불 골렘·빙하 곰)는 조우표에 없다 (진급 시험으로만)
INSERT INTO encounter (field, monster_code, weight, min_count, max_count) VALUES
    ('ASHWIND_PLAINS',  'EMBER_NEWT', 50, 1, 3),
    ('ASHWIND_PLAINS',  'ASH_BAT',    35, 1, 2),
    ('ASHWIND_PLAINS',  'LAVA_SNAIL', 15, 1, 1),
    ('FROSTMIST_SHORE', 'SNOW_HARE',  50, 1, 3),
    ('FROSTMIST_SHORE', 'ICICLE_BAT', 35, 1, 2),
    ('FROSTMIST_SHORE', 'FROST_WOLF', 15, 1, 1);

INSERT INTO monster_drop (monster_code, item_code, chance) VALUES
    ('EMBER_NEWT', 'HP_POTION', 10),
    ('LAVA_SNAIL', 'MP_POTION', 10),
    ('SNOW_HARE',  'HP_POTION', 10),
    ('FROST_WOLF', 'MP_POTION', 10);
