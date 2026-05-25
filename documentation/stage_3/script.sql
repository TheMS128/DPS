CREATE TABLE groups (
    id SERIAL PRIMARY KEY,
    group_name VARCHAR(200) NOT NULL
);

CREATE TABLE users (
    id VARCHAR(255) PRIMARY KEY,
    username VARCHAR(255) NOT NULL,
    email VARCHAR(255),
    password_hash VARCHAR(500),
    full_name VARCHAR(255),
    description TEXT,
    role VARCHAR(50) DEFAULT 'STUDENT', -- 'STUDENT', 'TEACHER', 'ADMIN'
    group_id INTEGER,
    CONSTRAINT fk_users_group FOREIGN KEY (group_id) REFERENCES groups(id) ON DELETE SET NULL
);

CREATE TABLE subjects (
    id SERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    status INTEGER DEFAULT 0 -- 0: Hidden, 1: Visible (Map to Java Enum)
);

CREATE TABLE group_subjects (
    group_id INTEGER NOT NULL,
    subject_id INTEGER NOT NULL,
    PRIMARY KEY (group_id, subject_id),
    CONSTRAINT fk_gs_group FOREIGN KEY (group_id) REFERENCES groups(id) ON DELETE CASCADE,
    CONSTRAINT fk_gs_subject FOREIGN KEY (subject_id) REFERENCES subjects(id) ON DELETE CASCADE
);

CREATE TABLE subject_teachers (
    teacher_id VARCHAR(255) NOT NULL,
    subject_id INTEGER NOT NULL,
    PRIMARY KEY (teacher_id, subject_id),
    CONSTRAINT fk_st_user FOREIGN KEY (teacher_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_st_subject FOREIGN KEY (subject_id) REFERENCES subjects(id) ON DELETE CASCADE
);

CREATE TABLE lectures (
    id SERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    file_path TEXT NOT NULL,
    original_file_name VARCHAR(255),
    date_added TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    status INTEGER DEFAULT 0,
    subject_id INTEGER NOT NULL,
    CONSTRAINT fk_lectures_subject FOREIGN KEY (subject_id) REFERENCES subjects(id) ON DELETE CASCADE
);

CREATE TABLE tests (
    id SERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    days_to_complete INTEGER,
    time_limit_minutes INTEGER,
    max_attempts INTEGER,
    status INTEGER DEFAULT 0,
    subject_id INTEGER NOT NULL,
    CONSTRAINT fk_tests_subject FOREIGN KEY (subject_id) REFERENCES subjects(id) ON DELETE CASCADE
);

CREATE TABLE practical_works (
    id SERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    deadline TIMESTAMP,
    max_points INTEGER NOT NULL DEFAULT 100,
    subject_id INTEGER NOT NULL,
    CONSTRAINT fk_pw_subject FOREIGN KEY (subject_id) REFERENCES subjects(id) ON DELETE CASCADE
);

CREATE TABLE questions (
    id SERIAL PRIMARY KEY,
    text TEXT NOT NULL,
    type VARCHAR(50) NOT NULL, -- SINGLE_CHOICE, MULTIPLE_CHOICE
    points INTEGER NOT NULL DEFAULT 1,
    test_id INTEGER NOT NULL,
    CONSTRAINT fk_questions_test FOREIGN KEY (test_id) REFERENCES tests(id) ON DELETE CASCADE
);

CREATE TABLE answer_options (
    id SERIAL PRIMARY KEY,
    text TEXT NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    order_index INTEGER DEFAULT 0,
    question_id INTEGER NOT NULL,
    CONSTRAINT fk_answers_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE
);

CREATE TABLE attendance_records (
    id SERIAL PRIMARY KEY,
    date TIMESTAMP NOT NULL,
    status INTEGER NOT NULL, -- 0: PRESENT, 1: ABSENT, 2: LATE
    subject_id INTEGER NOT NULL,
    student_id VARCHAR(255) NOT NULL,
    CONSTRAINT fk_att_subject FOREIGN KEY (subject_id) REFERENCES subjects(id) ON DELETE CASCADE,
    CONSTRAINT fk_att_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE practical_work_submissions (
    id SERIAL PRIMARY KEY,
    file_path TEXT,
    submission_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    grade REAL, -- Java Float/Double
    teacher_comment TEXT,
    practical_work_id INTEGER NOT NULL,
    student_id VARCHAR(255) NOT NULL,
    CONSTRAINT fk_pws_work FOREIGN KEY (practical_work_id) REFERENCES practical_works(id) ON DELETE CASCADE,
    CONSTRAINT fk_pws_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE test_attempts (
    id SERIAL PRIMARY KEY,
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP,
    score REAL DEFAULT 0,
    is_completed BOOLEAN DEFAULT FALSE,
    test_id INTEGER NOT NULL,
    student_id VARCHAR(255) NOT NULL,
    CONSTRAINT fk_ta_test FOREIGN KEY (test_id) REFERENCES tests(id) ON DELETE CASCADE,
    CONSTRAINT fk_ta_student FOREIGN KEY (student_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE student_answers (
    id SERIAL PRIMARY KEY,
    points_scored REAL DEFAULT 0,
    test_attempt_id INTEGER NOT NULL,
    question_id INTEGER NOT NULL,
    CONSTRAINT fk_sa_attempt FOREIGN KEY (test_attempt_id) REFERENCES test_attempts(id) ON DELETE CASCADE,
    CONSTRAINT fk_sa_question FOREIGN KEY (question_id) REFERENCES questions(id) ON DELETE CASCADE
);

CREATE TABLE student_answer_selected_options (
    student_answer_id INTEGER NOT NULL,
    answer_option_id INTEGER NOT NULL,
    PRIMARY KEY (student_answer_id, answer_option_id),
    CONSTRAINT fk_saso_answer FOREIGN KEY (student_answer_id) REFERENCES student_answers(id) ON DELETE CASCADE,
    CONSTRAINT fk_saso_option FOREIGN KEY (answer_option_id) REFERENCES answer_options(id) ON DELETE CASCADE
);