-- Замена файлов решения после оценки: разрешает преподаватель, по умолчанию нельзя.
ALTER TABLE lab_works
    ADD COLUMN allow_changes_after_grading boolean NOT NULL DEFAULT false;

-- Пометка для преподавателя, что оценка поставлена за прежние файлы.
ALTER TABLE lab_submissions
    ADD COLUMN changed_after_grading boolean NOT NULL DEFAULT false;
