-- M7-5a 기숙사 꾸미기 (docs/03 §8). 가구 16종의 크기·가격·판매처는 2026-11-25 사용자 결정
-- 가구 크기·테마는 아이템 속성으로 둔다 (가구가 아니면 1×1·COMMON)
ALTER TABLE item ADD COLUMN width INT NOT NULL DEFAULT 1;
ALTER TABLE item ADD COLUMN height INT NOT NULL DEFAULT 1;
ALTER TABLE item ADD COLUMN theme VARCHAR(10) NOT NULL DEFAULT 'COMMON';
ALTER TABLE item ADD CONSTRAINT ck_item_size CHECK (width BETWEEN 1 AND 2 AND height BETWEEN 1 AND 2);
ALTER TABLE item ADD CONSTRAINT ck_item_size_furniture CHECK (type = 'FURNITURE' OR (width = 1 AND height = 1));
ALTER TABLE item ADD CONSTRAINT ck_item_theme CHECK (theme IN ('COMMON', 'FIRE', 'FROST', 'NATURE', 'STORM'));

INSERT INTO item (code, name, type, price, heal_hp, heal_mp, mag_bonus, req_level, req_year, width, height, theme) VALUES
    ('BED',          '침대',        'FURNITURE', 120, 0, 0, 0, 1, 1, 1, 2, 'COMMON'),
    ('DESK',         '책상',        'FURNITURE',  80, 0, 0, 0, 1, 1, 2, 1, 'COMMON'),
    ('CHAIR',        '의자',        'FURNITURE',  30, 0, 0, 0, 1, 1, 1, 1, 'COMMON'),
    ('BOOKSHELF',    '책장',        'FURNITURE',  70, 0, 0, 0, 1, 1, 1, 1, 'COMMON'),
    ('PLANT',        '화분',        'FURNITURE',  25, 0, 0, 0, 1, 1, 1, 1, 'COMMON'),
    ('RUG',          '러그',        'FURNITURE',  60, 0, 0, 0, 1, 1, 2, 2, 'COMMON'),
    ('LAMP',         '램프',        'FURNITURE',  40, 0, 0, 0, 1, 1, 1, 1, 'COMMON'),
    ('CURTAIN',      '창문 커튼',   'FURNITURE',  35, 0, 0, 0, 1, 1, 1, 1, 'COMMON'),
    ('WARDROBE',     '옷장',        'FURNITURE',  90, 0, 0, 0, 1, 1, 1, 1, 'COMMON'),
    ('CRYSTAL_BALL', '수정구 장식', 'FURNITURE', 100, 0, 0, 0, 1, 1, 1, 1, 'COMMON'),
    ('STAR_MOBILE',  '별 모빌',     'FURNITURE',  50, 0, 0, 0, 1, 1, 1, 1, 'COMMON'),
    ('SOFA',         '소파',        'FURNITURE', 110, 0, 0, 0, 1, 1, 2, 1, 'COMMON'),
    ('FLAG_FIRE',    '불 깃발',     'FURNITURE',  45, 0, 0, 0, 1, 1, 1, 1, 'FIRE'),
    ('FLAG_FROST',   '서리 깃발',   'FURNITURE',  45, 0, 0, 0, 1, 1, 1, 1, 'FROST'),
    ('FLAG_NATURE',  '나무 깃발',   'FURNITURE',  45, 0, 0, 0, 1, 1, 1, 1, 'NATURE'),
    ('FLAG_STORM',   '폭풍 깃발',   'FURNITURE',  45, 0, 0, 0, 1, 1, 1, 1, 'STORM');

INSERT INTO shop (code, name) VALUES ('ROSALYN_FURNITURE', '로살린 가구점');

-- 마을 상점은 그 마을 깃발, 나머지는 로살린 가구점 (나무·폭풍 마을은 MVP에 없어서)
INSERT INTO shop_item (shop_code, item_code, sort_order) VALUES
    ('EMBER_FORGE',       'FLAG_FIRE',     6),
    ('FROST_WORKSHOP',    'FLAG_FROST',    6),
    ('ROSALYN_FURNITURE', 'BED',           1),
    ('ROSALYN_FURNITURE', 'DESK',          2),
    ('ROSALYN_FURNITURE', 'CHAIR',         3),
    ('ROSALYN_FURNITURE', 'BOOKSHELF',     4),
    ('ROSALYN_FURNITURE', 'PLANT',         5),
    ('ROSALYN_FURNITURE', 'RUG',           6),
    ('ROSALYN_FURNITURE', 'LAMP',          7),
    ('ROSALYN_FURNITURE', 'CURTAIN',       8),
    ('ROSALYN_FURNITURE', 'WARDROBE',      9),
    ('ROSALYN_FURNITURE', 'CRYSTAL_BALL', 10),
    ('ROSALYN_FURNITURE', 'STAR_MOBILE',  11),
    ('ROSALYN_FURNITURE', 'SOFA',         12),
    ('ROSALYN_FURNITURE', 'FLAG_NATURE',  13),
    ('ROSALYN_FURNITURE', 'FLAG_STORM',   14);

-- 학생마다 방 하나. version은 저장할 때마다 +1 (클라이언트가 보낸 version과 같을 때만 — 조건부 UPDATE)
CREATE TABLE dorm_room (
    id          BIGINT  NOT NULL AUTO_INCREMENT,
    student_id  BIGINT  NOT NULL,
    version     BIGINT  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_dorm_room_student UNIQUE (student_id),
    CONSTRAINT fk_dorm_room_student FOREIGN KEY (student_id) REFERENCES student (id),
    CONSTRAINT ck_dorm_room_version CHECK (version >= 0)
);

-- 놓인 가구. 방 크기(10×6)와 회전은 DB도 막는다 (balance.dorm은 이 범위 안이어야 서버가 뜬다)
CREATE TABLE furniture_placement (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    room_id    BIGINT       NOT NULL,
    item_code  VARCHAR(30)  NOT NULL,
    x          INT          NOT NULL,
    y          INT          NOT NULL,
    rotation   INT          NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_placement_room FOREIGN KEY (room_id) REFERENCES dorm_room (id),
    CONSTRAINT fk_placement_item FOREIGN KEY (item_code) REFERENCES item (code),
    CONSTRAINT ck_placement_position CHECK (x BETWEEN 0 AND 9 AND y BETWEEN 0 AND 5),
    CONSTRAINT ck_placement_rotation CHECK (rotation IN (0, 90, 180, 270))
);

CREATE INDEX idx_placement_room ON furniture_placement (room_id);
