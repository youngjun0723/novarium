-- M4-1 학생 성장: 레벨·경험치·학년·학점·HP/MP (docs/03-시스템설계.md §1, §5)
-- 능력치(공격·마력 등)는 레벨·원소로 계산하므로 저장하지 않는다. 현재 HP·MP만 저장.
ALTER TABLE student ADD COLUMN level INT NOT NULL DEFAULT 1;
ALTER TABLE student ADD COLUMN exp INT NOT NULL DEFAULT 0;
ALTER TABLE student ADD COLUMN school_year INT NOT NULL DEFAULT 1;
ALTER TABLE student ADD COLUMN credits INT NOT NULL DEFAULT 3;
ALTER TABLE student ADD COLUMN hp INT NOT NULL DEFAULT 60;
ALTER TABLE student ADD COLUMN mp INT NOT NULL DEFAULT 20;

ALTER TABLE student ADD CONSTRAINT ck_student_level CHECK (level BETWEEN 1 AND 15);
ALTER TABLE student ADD CONSTRAINT ck_student_exp CHECK (exp >= 0);
ALTER TABLE student ADD CONSTRAINT ck_student_year CHECK (school_year BETWEEN 1 AND 2);
ALTER TABLE student ADD CONSTRAINT ck_student_credits CHECK (credits BETWEEN 0 AND 999);
ALTER TABLE student ADD CONSTRAINT ck_student_hp_mp CHECK (hp >= 0 AND mp >= 0);
