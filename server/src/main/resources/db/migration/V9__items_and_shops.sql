-- M7-1 아이템·상점 (docs/03-시스템설계.md §7). 가구는 M7-5에서 (사용자 결정 2026-11-24)

-- 아이템 정의 (시드). effect_json 대신 효과마다 컬럼: CHECK로 검증되고 시드 테스트로 문서와 대조한다
CREATE TABLE item (
    code       VARCHAR(30)  NOT NULL,
    name       VARCHAR(30)  NOT NULL,
    type       VARCHAR(12)  NOT NULL,
    price      INT          NOT NULL,
    heal_hp    INT          NOT NULL,
    heal_mp    INT          NOT NULL,
    mag_bonus  INT          NOT NULL,
    req_level  INT          NOT NULL,
    req_year   INT          NOT NULL,
    PRIMARY KEY (code),
    CONSTRAINT ck_item_type CHECK (type IN ('CONSUMABLE', 'STAFF', 'FOOD', 'FURNITURE')),
    CONSTRAINT ck_item_values CHECK (price >= 1 AND heal_hp >= 0 AND heal_mp >= 0 AND mag_bonus >= 0),
    CONSTRAINT ck_item_req CHECK (req_level BETWEEN 1 AND 15 AND req_year BETWEEN 1 AND 2)
);

CREATE TABLE shop (
    code VARCHAR(30) NOT NULL,
    name VARCHAR(30) NOT NULL,
    PRIMARY KEY (code)
);

-- 상점 진열 (sort_order 순으로 보여 준다)
CREATE TABLE shop_item (
    shop_code  VARCHAR(30) NOT NULL,
    item_code  VARCHAR(30) NOT NULL,
    sort_order INT         NOT NULL,
    CONSTRAINT pk_shop_item PRIMARY KEY (shop_code, item_code),
    CONSTRAINT fk_shop_item_shop FOREIGN KEY (shop_code) REFERENCES shop (code),
    CONSTRAINT fk_shop_item_item FOREIGN KEY (item_code) REFERENCES item (code)
);

INSERT INTO item (code, name, type, price, heal_hp, heal_mp, mag_bonus, req_level, req_year) VALUES
    ('HP_POTION',        '체력 물약',     'CONSUMABLE',  20, 50,  0,  0,  1, 1),
    ('MP_POTION',        '마력 물약',     'CONSUMABLE',  30,  0, 20,  0,  1, 1),
    ('STAFF_APPRENTICE', '견습 지팡이',   'STAFF',       80,  0,  0,  3,  1, 1),
    ('STAFF_OAK',        '참나무 지팡이', 'STAFF',      250,  0,  0,  6,  5, 1),
    ('STAFF_STARLIGHT',  '별빛 지팡이',   'STAFF',      600,  0,  0, 10, 10, 2),
    ('PET_FOOD',         '펫 먹이',       'FOOD',        15,  0,  0,  0,  1, 1);

-- 알은 돌봄소 무료 입양이라 팔지 않는다 (2026-11-24 결정). 가구점은 M7-5
INSERT INTO shop (code, name) VALUES
    ('EMBER_FORGE',    '잿불 대장간'),
    ('FROST_WORKSHOP', '서리 공방'),
    ('NURSERY',        '돌봄소');

INSERT INTO shop_item (shop_code, item_code, sort_order) VALUES
    ('EMBER_FORGE',    'STAFF_APPRENTICE', 1),
    ('EMBER_FORGE',    'STAFF_OAK',        2),
    ('EMBER_FORGE',    'STAFF_STARLIGHT',  3),
    ('EMBER_FORGE',    'HP_POTION',        4),
    ('EMBER_FORGE',    'MP_POTION',        5),
    ('FROST_WORKSHOP', 'STAFF_APPRENTICE', 1),
    ('FROST_WORKSHOP', 'STAFF_OAK',        2),
    ('FROST_WORKSHOP', 'STAFF_STARLIGHT',  3),
    ('FROST_WORKSHOP', 'HP_POTION',        4),
    ('FROST_WORKSHOP', 'MP_POTION',        5),
    ('NURSERY',        'PET_FOOD',         1);

-- V4·V5·V7에서 예고한 FK: 아이템 코드는 이제 item 표에 있어야 한다 (오타 코드가 보상·드랍으로 들어가는 것을 DB가 막는다)
ALTER TABLE inventory ADD CONSTRAINT fk_inventory_item FOREIGN KEY (item_code) REFERENCES item (code);
ALTER TABLE mission_reward_item ADD CONSTRAINT fk_mission_reward_item_item FOREIGN KEY (item_code) REFERENCES item (code);
ALTER TABLE monster_drop ADD CONSTRAINT fk_monster_drop_item FOREIGN KEY (item_code) REFERENCES item (code);
