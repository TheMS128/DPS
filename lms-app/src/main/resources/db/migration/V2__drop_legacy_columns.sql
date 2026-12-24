-- Колонки остались от старых версий сущностей: Hibernate с ddl-auto=update лишние колонки не удаляет.

-- Раньше у лекции был один файл. Переносим его во вложения, если его там ещё нет.
INSERT INTO lecture_attachments (lecture_id, file_path, original_file_name)
SELECT l.id, l.file_path, coalesce(l.original_file_name, l.title)
FROM lectures l
WHERE l.file_path IS NOT NULL
  AND NOT EXISTS (SELECT 1
                  FROM lecture_attachments a
                  WHERE a.lecture_id = l.id
                    AND a.file_path = l.file_path);

ALTER TABLE lectures
    DROP COLUMN file_path,
    DROP COLUMN original_file_name;

-- Срок сдачи теста теперь задаёт колонка deadline.
ALTER TABLE tests
    DROP COLUMN days_to_complete;
