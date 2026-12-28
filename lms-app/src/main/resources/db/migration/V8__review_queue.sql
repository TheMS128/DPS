-- Требования к лабораторной, по которым готовится черновик проверки. Без них черновики не готовятся.
ALTER TABLE lab_works
    ADD COLUMN requirements jsonb NOT NULL DEFAULT '[]';

-- Что преподаватель сделал с черновиком и какой балл в нём предлагался.
ALTER TABLE lab_submission_versions
    ADD COLUMN draft_decision varchar(16) CHECK (draft_decision IN ('ACCEPTED', 'EDITED', 'REJECTED')),
    ADD COLUMN draft_score real;

-- Очередь между приложением и сервисом ai-review: приложение ставит задания, сервис пишет результаты.
CREATE SCHEMA queue;

CREATE TABLE queue.review_job (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id  bigint      NOT NULL REFERENCES lab_submission_versions ON DELETE CASCADE,
    kind        varchar(16) NOT NULL CHECK (kind IN ('DRAFT')),
    -- Отпечаток содержимого задания: такое же второй раз не ставится.
    dedup_key   varchar(64) NOT NULL,
    payload     jsonb       NOT NULL,
    status      varchar(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'RUNNING', 'DONE', 'DEAD')),
    attempts    integer     NOT NULL DEFAULT 0,
    run_after   timestamptz NOT NULL DEFAULT now(),
    -- До этого времени задание принадлежит взявшему его сервису; потом его можно взять снова.
    lease_until timestamptz,
    last_error  text,
    created_at  timestamptz NOT NULL DEFAULT now(),
    finished_at timestamptz,
    UNIQUE (version_id, kind)
);

CREATE INDEX review_job_waiting_idx ON queue.review_job (id) WHERE status IN ('PENDING', 'RUNNING');

CREATE TABLE queue.review_result (
    job_id     bigint PRIMARY KEY REFERENCES queue.review_job ON DELETE CASCADE,
    result     jsonb       NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);

-- Роль сервиса ai-review: видит только очередь. Вход и пароль ей задаёт администратор базы.
-- Роли общие для всего сервера PostgreSQL, поэтому она уже может существовать.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'lms_ai_review') THEN
        CREATE ROLE lms_ai_review NOLOGIN;
    END IF;
EXCEPTION WHEN duplicate_object OR unique_violation THEN
    NULL;
END
$$;

GRANT USAGE ON SCHEMA queue TO lms_ai_review;
GRANT SELECT, UPDATE (status, attempts, run_after, lease_until, last_error, finished_at) ON queue.review_job TO lms_ai_review;
GRANT SELECT, INSERT ON queue.review_result TO lms_ai_review;
