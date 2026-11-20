-- M2-2 학생 (계정당 1명)
CREATE TABLE student (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    account_id        BIGINT       NOT NULL,
    name              VARCHAR(12)  NOT NULL,
    main_element      VARCHAR(10)  NOT NULL,
    appearance_skin   INT          NOT NULL,
    appearance_hair   INT          NOT NULL,
    appearance_outfit INT          NOT NULL,
    stardust          INT          NOT NULL,
    energy            INT          NOT NULL,
    energy_updated_at TIMESTAMP(6) NOT NULL,
    version           BIGINT       NOT NULL,
    created_at        TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_student_account UNIQUE (account_id),
    CONSTRAINT fk_student_account FOREIGN KEY (account_id) REFERENCES account (id),
    -- 수치 범위는 DB에서도 한 번 더 막는다 (docs/03-시스템설계.md §1)
    CONSTRAINT ck_student_stardust CHECK (stardust BETWEEN 0 AND 999999),
    CONSTRAINT ck_student_energy CHECK (energy BETWEEN 0 AND 100)
);
