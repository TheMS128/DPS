-- Содержимое вопроса и ответ студента хранятся в JSON, у каждого вида вопроса своя структура.
-- Ответ теперь хранит копию вопроса: правка теста не меняет начатые и завершённые попытки.

-- 1. Вопросы. Вид вопроса хранится внутри content.
UPDATE questions SET type = 'SINGLE' WHERE type IS NULL;

ALTER TABLE questions ADD COLUMN content jsonb;

UPDATE questions q
SET content = CASE q.type
    WHEN 'OPEN' THEN jsonb_build_object('type', 'OPEN', 'referenceAnswer', coalesce(q.reference_answer, ''))
    ELSE jsonb_build_object(
            'type', q.type,
            'options', coalesce(
                    (SELECT jsonb_agg(jsonb_build_object('id', o.id::text, 'text', o.text,
                                                         'correct', coalesce(o.is_correct, false))
                                      ORDER BY o.order_index, o.id)
                     FROM answer_options o
                     WHERE o.question_id = q.id), '[]'::jsonb))
        || CASE q.type WHEN 'MULTIPLE' THEN '{"partialCredit": false}'::jsonb ELSE '{}'::jsonb END
    END;

UPDATE questions SET points = 0 WHERE points IS NULL;

ALTER TABLE questions
    ALTER COLUMN points SET NOT NULL,
    ALTER COLUMN content SET NOT NULL;

-- 2. Ответы студентов
ALTER TABLE student_answers
    ADD COLUMN position      integer,
    ADD COLUMN question_text text,
    ADD COLUMN max_points    integer,
    ADD COLUMN content       jsonb,
    ADD COLUMN answer        jsonb;

UPDATE student_answers a
SET question_text = q.text,
    max_points    = q.points,
    content       = q.content,
    answer        = CASE
        WHEN q.type = 'OPEN' THEN
            CASE WHEN a.text_answer IS NOT NULL THEN jsonb_build_object('type', 'TEXT', 'text', a.text_answer) END
        ELSE (SELECT jsonb_build_object('type', 'CHOICE', 'optionIds', jsonb_agg(s.answer_option_id::text))
              FROM student_answer_options s
              WHERE s.student_answer_id = a.id
              HAVING count(*) > 0)
        END
FROM questions q
WHERE q.id = a.question_id;

UPDATE student_answers a
SET position = n.position
FROM (SELECT id, row_number() OVER (PARTITION BY test_attempt_id ORDER BY question_id, id) - 1 AS position
      FROM student_answers) n
WHERE n.id = a.id;

ALTER TABLE student_answers
    ALTER COLUMN position SET NOT NULL,
    ALTER COLUMN question_text SET NOT NULL,
    ALTER COLUMN max_points SET NOT NULL,
    ALTER COLUMN content SET NOT NULL,
    ALTER COLUMN question_id DROP NOT NULL,
    ADD CONSTRAINT uk_student_answers_attempt_position UNIQUE (test_attempt_id, position);

-- Вопрос можно удалить, даже если на него уже отвечали: ответ хранит его копию.
ALTER TABLE student_answers
    DROP CONSTRAINT fk8nyksamccim8emu803uhf2da,
    ADD CONSTRAINT fk_student_answers_question FOREIGN KEY (question_id) REFERENCES questions ON DELETE SET NULL;

-- 3. Старое хранение
DROP TABLE student_answer_options;
DROP TABLE answer_options;
ALTER TABLE questions
    DROP COLUMN reference_answer,
    DROP COLUMN type;
ALTER TABLE student_answers DROP COLUMN text_answer;
