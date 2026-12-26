-- Вход закрывает администратор, работы и оценки пользователя при этом сохраняются.
ALTER TABLE users
    ADD COLUMN blocked boolean NOT NULL DEFAULT false;
