-- M5-1 강의실 수업: 학습 진행도, 수업 세션 (docs/03-시스템설계.md §4.2)

-- 학생 × 마법 진행도. 필요량에 닿으면 learned_at이 찍힌다 (주 원소 1단계는 입학 때 아는 것으로 보고 행을 만들지 않는다)
CREATE TABLE spell_progress (
    student_id BIGINT       NOT NULL,
    spell_code VARCHAR(20)  NOT NULL,
    progress   INT          NOT NULL,
    learned_at TIMESTAMP(6),
    -- 낙관적 락: 같은 마법 진행도를 두 요청이 동시에 올려도 하나가 덮어쓰지 않게
    version    BIGINT       NOT NULL,
    CONSTRAINT pk_spell_progress PRIMARY KEY (student_id, spell_code),
    CONSTRAINT fk_spell_progress_student FOREIGN KEY (student_id) REFERENCES student (id),
    CONSTRAINT fk_spell_progress_spell FOREIGN KEY (spell_code) REFERENCES spell (code),
    CONSTRAINT ck_spell_progress CHECK (progress >= 0)
);

-- 수업 한 번. 시작 시각은 서버가 기록하고 결과는 한 번만 받는다 (version: 동시 제출 방지)
CREATE TABLE lesson_session (
    id           BIGINT           NOT NULL AUTO_INCREMENT,
    student_id   BIGINT           NOT NULL,
    spell_code   VARCHAR(20)      NOT NULL,
    started_at   TIMESTAMP(6)     NOT NULL,
    submitted_at TIMESTAMP(6),
    grade        VARCHAR(1),
    accuracy     DOUBLE PRECISION,
    version      BIGINT           NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_lesson_session_student FOREIGN KEY (student_id) REFERENCES student (id),
    CONSTRAINT fk_lesson_session_spell FOREIGN KEY (spell_code) REFERENCES spell (code),
    CONSTRAINT ck_lesson_session_grade CHECK (grade IN ('S', 'A', 'B', 'C')),
    CONSTRAINT ck_lesson_session_submitted CHECK (
        (submitted_at IS NULL AND grade IS NULL AND accuracy IS NULL)
        OR (submitted_at IS NOT NULL AND grade IS NOT NULL AND accuracy BETWEEN 0 AND 1))
);
-- 학생의 진행 중 수업 찾기 (최근 시작 순)
CREATE INDEX ix_lesson_session_student ON lesson_session (student_id, started_at);
