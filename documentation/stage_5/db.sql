BEGIN;

CREATE TABLE IF NOT EXISTS public.answer_options
(
    id
    bigint
    NOT
    NULL
    GENERATED
    BY
    DEFAULT AS
    IDENTITY
(
    INCREMENT
    1
    START
    1
    MINVALUE
    1
    MAXVALUE
    9223372036854775807
    CACHE
    1
),
    is_correct boolean,
    order_index integer,
    text character varying
(
    255
) COLLATE pg_catalog."default" NOT NULL,
    question_id bigint NOT NULL,
    CONSTRAINT answer_options_pkey PRIMARY KEY
(
    id
)
    );

CREATE TABLE IF NOT EXISTS public.groups
(
    id
    bigint
    NOT
    NULL
    GENERATED
    BY
    DEFAULT AS
    IDENTITY
(
    INCREMENT
    1
    START
    1
    MINVALUE
    1
    MAXVALUE
    9223372036854775807
    CACHE
    1
),
    group_name character varying
(
    255
) COLLATE pg_catalog."default" NOT NULL,
    CONSTRAINT groups_pkey PRIMARY KEY
(
    id
)
    );

CREATE TABLE IF NOT EXISTS public.lectures
(
    id
    bigint
    NOT
    NULL
    GENERATED
    BY
    DEFAULT AS
    IDENTITY
(
    INCREMENT
    1
    START
    1
    MINVALUE
    1
    MAXVALUE
    9223372036854775807
    CACHE
    1
),
    date_added timestamp
(
    6
) without time zone,
    file_path character varying
(
    255
) COLLATE pg_catalog."default",
    original_file_name character varying
(
    255
) COLLATE pg_catalog."default",
    status character varying
(
    255
) COLLATE pg_catalog."default",
    title character varying
(
    255
) COLLATE pg_catalog."default" NOT NULL,
    subject_id bigint NOT NULL,
    CONSTRAINT lectures_pkey PRIMARY KEY
(
    id
)
    );

CREATE TABLE IF NOT EXISTS public.questions
(
    id
    bigint
    NOT
    NULL
    GENERATED
    BY
    DEFAULT AS
    IDENTITY
(
    INCREMENT
    1
    START
    1
    MINVALUE
    1
    MAXVALUE
    9223372036854775807
    CACHE
    1
),
    points integer,
    text text COLLATE pg_catalog."default" NOT NULL,
    type character varying
(
    255
) COLLATE pg_catalog."default",
    test_id bigint NOT NULL,
    CONSTRAINT questions_pkey PRIMARY KEY
(
    id
)
    );

CREATE TABLE IF NOT EXISTS public.student_answer_options
(
    student_answer_id
    bigint
    NOT
    NULL,
    answer_option_id
    bigint
    NOT
    NULL
);

CREATE TABLE IF NOT EXISTS public.student_answers
(
    id
    bigint
    NOT
    NULL
    GENERATED
    BY
    DEFAULT AS
    IDENTITY
(
    INCREMENT
    1
    START
    1
    MINVALUE
    1
    MAXVALUE
    9223372036854775807
    CACHE
    1
),
    points_scored real,
    question_id bigint NOT NULL,
    test_attempt_id bigint NOT NULL,
    CONSTRAINT student_answers_pkey PRIMARY KEY
(
    id
)
    );

CREATE TABLE IF NOT EXISTS public.subjects
(
    id
    bigint
    NOT
    NULL
    GENERATED
    BY
    DEFAULT AS
    IDENTITY
(
    INCREMENT
    1
    START
    1
    MINVALUE
    1
    MAXVALUE
    9223372036854775807
    CACHE
    1
),
    description text COLLATE pg_catalog."default",
    status character varying
(
    255
) COLLATE pg_catalog."default",
    title character varying
(
    255
) COLLATE pg_catalog."default" NOT NULL,
    CONSTRAINT subjects_pkey PRIMARY KEY
(
    id
)
    );

CREATE TABLE IF NOT EXISTS public.subjects_groups
(
    subject_id
    bigint
    NOT
    NULL,
    group_id
    bigint
    NOT
    NULL
);

CREATE TABLE IF NOT EXISTS public.subjects_users
(
    subject_id
    bigint
    NOT
    NULL,
    user_id
    character
    varying
(
    255
) COLLATE pg_catalog."default" NOT NULL
    );

CREATE TABLE IF NOT EXISTS public.test_attempts
(
    id
    bigint
    NOT
    NULL
    GENERATED
    BY
    DEFAULT AS
    IDENTITY
(
    INCREMENT
    1
    START
    1
    MINVALUE
    1
    MAXVALUE
    9223372036854775807
    CACHE
    1
),
    end_time timestamp
(
    6
) without time zone,
    is_completed boolean,
    score real,
    start_time timestamp
(
    6
)
  without time zone,
    student_id character varying
(
    255
) COLLATE pg_catalog."default" NOT NULL,
    test_id bigint NOT NULL,
    CONSTRAINT test_attempts_pkey PRIMARY KEY
(
    id
)
    );

CREATE TABLE IF NOT EXISTS public.tests
(
    id
    bigint
    NOT
    NULL
    GENERATED
    BY
    DEFAULT AS
    IDENTITY
(
    INCREMENT
    1
    START
    1
    MINVALUE
    1
    MAXVALUE
    9223372036854775807
    CACHE
    1
),
    days_to_complete integer,
    max_attempts integer,
    status character varying
(
    255
) COLLATE pg_catalog."default",
    time_limit_minutes integer,
    title character varying
(
    255
) COLLATE pg_catalog."default" NOT NULL,
    subject_id bigint NOT NULL,
    CONSTRAINT tests_pkey PRIMARY KEY
(
    id
)
    );

CREATE TABLE IF NOT EXISTS public.users
(
    id
    character
    varying
(
    255
) COLLATE pg_catalog."default" NOT NULL,
    description text COLLATE pg_catalog."default",
    email character varying
(
    255
) COLLATE pg_catalog."default" NOT NULL,
    full_name character varying
(
    255
) COLLATE pg_catalog."default",
    password character varying
(
    255
) COLLATE pg_catalog."default" NOT NULL,
    role character varying
(
    255
) COLLATE pg_catalog."default",
    group_id bigint,
    CONSTRAINT users_pkey PRIMARY KEY
(
    id
),
    CONSTRAINT uk6dotkott2kjsp8vw4d0m25fb7 UNIQUE
(
    email
)
    );

ALTER TABLE IF EXISTS public.answer_options
    ADD CONSTRAINT fkfapodm8kfiu9a9a4o2r43rcgp FOREIGN KEY (question_id)
    REFERENCES public.questions (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.lectures
    ADD CONSTRAINT fkt05u648hm6sglpllxapd6oqbk FOREIGN KEY (subject_id)
    REFERENCES public.subjects (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.questions
    ADD CONSTRAINT fkoc6xkgj16nhyyes4ath9dyxxw FOREIGN KEY (test_id)
    REFERENCES public.tests (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.student_answer_options
    ADD CONSTRAINT fk3k92ru102ppe2a3h1b7iriopo FOREIGN KEY (answer_option_id)
    REFERENCES public.answer_options (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.student_answer_options
    ADD CONSTRAINT fkk08rp3rfll5n3ejrq3aykbkue FOREIGN KEY (student_answer_id)
    REFERENCES public.student_answers (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.student_answers
    ADD CONSTRAINT fk8nyksamccim8emu803uhf2da FOREIGN KEY (question_id)
    REFERENCES public.questions (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.student_answers
    ADD CONSTRAINT fk9po3vs6n8ih0pvhcfgewikiap FOREIGN KEY (test_attempt_id)
    REFERENCES public.test_attempts (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.subjects_groups
    ADD CONSTRAINT fk9hdcic5g0a8yukcvtyabw1ulm FOREIGN KEY (group_id)
    REFERENCES public.groups (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.subjects_groups
    ADD CONSTRAINT fktg4hlae9ihrfwb0yfj35bnuab FOREIGN KEY (subject_id)
    REFERENCES public.subjects (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.subjects_users
    ADD CONSTRAINT fk93sep2g0pn2p51umprg2lejdw FOREIGN KEY (user_id)
    REFERENCES public.users (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.subjects_users
    ADD CONSTRAINT fkdpvwhx50vtgt4123pnt2hy3g9 FOREIGN KEY (subject_id)
    REFERENCES public.subjects (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.test_attempts
    ADD CONSTRAINT fk51r0t9l26roy10hypgo173xl3 FOREIGN KEY (student_id)
    REFERENCES public.users (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.test_attempts
    ADD CONSTRAINT fk8r0op7uedexgh28uyea7i6des FOREIGN KEY (test_id)
    REFERENCES public.tests (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.tests
    ADD CONSTRAINT fkmf4m9xyitnw6v5a76pq3qhtpq FOREIGN KEY (subject_id)
    REFERENCES public.subjects (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;


ALTER TABLE IF EXISTS public.users
    ADD CONSTRAINT fkemfuglprp85bh5xwhfm898ysc FOREIGN KEY (group_id)
    REFERENCES public.groups (id) MATCH SIMPLE
    ON
UPDATE NO ACTION
ON
DELETE
NO ACTION;

END;