-- M7-3a 온실 쉼터 (docs/03 §10): 하루 5회. rest_date(04시 KST 기준 하루)에 rest_count번 쉬었다
ALTER TABLE student ADD COLUMN rest_count INT NOT NULL DEFAULT 0;
ALTER TABLE student ADD COLUMN rest_date DATE;
ALTER TABLE student ADD CONSTRAINT ck_student_rest_count CHECK (rest_count >= 0);
