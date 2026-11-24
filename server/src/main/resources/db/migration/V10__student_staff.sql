-- M7-2 지팡이 장착 (docs/03 §7.1). 학생당 1개, 장착해도 인벤토리에 남는다. 비어 있으면 맨손
ALTER TABLE student ADD COLUMN staff_item_code VARCHAR(30);
ALTER TABLE student ADD CONSTRAINT fk_student_staff FOREIGN KEY (staff_item_code) REFERENCES item (code);
