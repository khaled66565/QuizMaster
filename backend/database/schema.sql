-- ============================================================================
--  QuizMaster - SQL script (schema + sample data)
--  CS303 Mobile Application Programming - Project 4
--
--  Engine : SQLite 3 (the same file Laravel uses at backend/database/quizmaster.sqlite)
--  Usage  : sqlite3 quizmaster.sqlite < database/schema.sql
--
--  Notes
--   * Every demo account uses the password: Password123!
--     (the column stores a bcrypt hash, never the plain password)
--   * Table order matters: parents before children, because of the foreign keys.
--   * Laravel builds the same schema with `php artisan migrate --seed`;
--     this script is the standalone version for the report.
-- ============================================================================

PRAGMA foreign_keys = ON;

CREATE TABLE "users" ("id" integer primary key autoincrement not null, "name" varchar not null, "email" varchar not null, "email_verified_at" datetime, "password" varchar not null, "role" varchar check ("role" in ('student', 'instructor', 'admin')) not null default 'student', "remember_token" varchar, "created_at" datetime, "updated_at" datetime);

CREATE UNIQUE INDEX "users_email_unique" on "users" ("email");
CREATE INDEX "users_role_index" on "users" ("role");

CREATE TABLE "courses" ("id" integer primary key autoincrement not null, "instructor_id" integer not null, "title" varchar not null, "code" varchar not null, "description" text, "join_code" varchar not null, "is_active" tinyint(1) not null default '1', "created_at" datetime, "updated_at" datetime, foreign key("instructor_id") references "users"("id") on delete restrict on update cascade);

CREATE UNIQUE INDEX "courses_code_unique" on "courses" ("code");
CREATE INDEX "courses_instructor_id_index" on "courses" ("instructor_id");
CREATE UNIQUE INDEX "courses_join_code_unique" on "courses" ("join_code");

CREATE TABLE "enrollments" ("id" integer primary key autoincrement not null, "course_id" integer not null, "user_id" integer not null, "joined_at" datetime not null default CURRENT_TIMESTAMP, "created_at" datetime, "updated_at" datetime, foreign key("course_id") references "courses"("id") on delete cascade, foreign key("user_id") references "users"("id") on delete cascade);

CREATE UNIQUE INDEX "enrollments_course_id_user_id_unique" on "enrollments" ("course_id", "user_id");

CREATE TABLE "quizzes" ("id" integer primary key autoincrement not null, "course_id" integer not null, "created_by" integer not null, "title" varchar not null, "description" text, "time_limit_minutes" integer not null default '10', "start_at" datetime, "end_at" datetime, "max_attempts" integer not null default '1', "shuffle_questions" tinyint(1) not null default '1', "shuffle_options" tinyint(1) not null default '1', "is_published" tinyint(1) not null default '0', "created_at" datetime, "updated_at" datetime, foreign key("course_id") references "courses"("id") on delete cascade, foreign key("created_by") references "users"("id") on delete restrict);

CREATE INDEX "quizzes_course_id_is_published_index" on "quizzes" ("course_id", "is_published");

CREATE TABLE "questions" ("id" integer primary key autoincrement not null, "quiz_id" integer not null, "type" varchar check ("type" in ('mcq', 'true_false')) not null default 'mcq', "text" text not null, "points" integer not null default '1', "position" integer not null default '0', "created_at" datetime, "updated_at" datetime, foreign key("quiz_id") references "quizzes"("id") on delete cascade);

CREATE INDEX "questions_quiz_id_position_index" on "questions" ("quiz_id", "position");

CREATE TABLE "options" ("id" integer primary key autoincrement not null, "question_id" integer not null, "text" varchar not null, "is_correct" tinyint(1) not null default '0', "position" integer not null default '0', "created_at" datetime, "updated_at" datetime, foreign key("question_id") references "questions"("id") on delete cascade);

CREATE INDEX "options_question_id_position_index" on "options" ("question_id", "position");

CREATE TABLE "attempts" ("id" integer primary key autoincrement not null, "quiz_id" integer not null, "user_id" integer not null, "started_at" datetime not null default CURRENT_TIMESTAMP, "expires_at" datetime not null, "submitted_at" datetime, "status" varchar check ("status" in ('in_progress', 'submitted', 'expired')) not null default 'in_progress', "score" integer not null default '0', "total_points" integer not null default '0', "percentage" numeric not null default '0', "time_taken_seconds" integer not null default '0', "auto_submitted" tinyint(1) not null default '0', "created_at" datetime, "updated_at" datetime, foreign key("quiz_id") references "quizzes"("id") on delete cascade, foreign key("user_id") references "users"("id") on delete cascade);

CREATE INDEX "attempts_quiz_id_user_id_index" on "attempts" ("quiz_id", "user_id");
CREATE INDEX "attempts_user_id_status_index" on "attempts" ("user_id", "status");

CREATE TABLE "attempt_answers" ("id" integer primary key autoincrement not null, "attempt_id" integer not null, "question_id" integer not null, "option_id" integer, "position" integer not null default '0', "option_order" text, "is_correct" tinyint(1), "points_awarded" integer not null default '0', "created_at" datetime, "updated_at" datetime, foreign key("attempt_id") references "attempts"("id") on delete cascade, foreign key("question_id") references "questions"("id") on delete cascade, foreign key("option_id") references "options"("id") on delete set null);

CREATE UNIQUE INDEX "attempt_answers_attempt_id_question_id_unique" on "attempt_answers" ("attempt_id", "question_id");

-- ============================================================================
--  Sample data
-- ============================================================================

-- users: 9 rows
INSERT INTO users (id, name, email, email_verified_at, password, role, remember_token, created_at, updated_at) VALUES (1, 'System Admin', 'admin@quizmaster.test', NULL, '$2y$12$DV8NHy6iLfk6PxGIGGGCBuueY4pNQnrLKZgdiN4geHcapCCgjVFTK', 'admin', NULL, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO users (id, name, email, email_verified_at, password, role, remember_token, created_at, updated_at) VALUES (2, 'Dr. Hassan Kamel', 'dr.hassan@quizmaster.test', NULL, '$2y$12$DV8NHy6iLfk6PxGIGGGCBuueY4pNQnrLKZgdiN4geHcapCCgjVFTK', 'instructor', NULL, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO users (id, name, email, email_verified_at, password, role, remember_token, created_at, updated_at) VALUES (3, 'Dr. Mona Saleh', 'dr.mona@quizmaster.test', NULL, '$2y$12$DV8NHy6iLfk6PxGIGGGCBuueY4pNQnrLKZgdiN4geHcapCCgjVFTK', 'instructor', NULL, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO users (id, name, email, email_verified_at, password, role, remember_token, created_at, updated_at) VALUES (4, 'Khaled Mahmoud', 'khaled@student.test', NULL, '$2y$12$DV8NHy6iLfk6PxGIGGGCBuueY4pNQnrLKZgdiN4geHcapCCgjVFTK', 'student', NULL, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO users (id, name, email, email_verified_at, password, role, remember_token, created_at, updated_at) VALUES (5, 'Sara Adel', 'sara@student.test', NULL, '$2y$12$DV8NHy6iLfk6PxGIGGGCBuueY4pNQnrLKZgdiN4geHcapCCgjVFTK', 'student', NULL, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO users (id, name, email, email_verified_at, password, role, remember_token, created_at, updated_at) VALUES (6, 'Omar Tarek', 'omar@student.test', NULL, '$2y$12$DV8NHy6iLfk6PxGIGGGCBuueY4pNQnrLKZgdiN4geHcapCCgjVFTK', 'student', NULL, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO users (id, name, email, email_verified_at, password, role, remember_token, created_at, updated_at) VALUES (7, 'Nour Hassan', 'nour@student.test', NULL, '$2y$12$DV8NHy6iLfk6PxGIGGGCBuueY4pNQnrLKZgdiN4geHcapCCgjVFTK', 'student', NULL, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO users (id, name, email, email_verified_at, password, role, remember_token, created_at, updated_at) VALUES (8, 'Youssef Samir', 'youssef@student.test', NULL, '$2y$12$DV8NHy6iLfk6PxGIGGGCBuueY4pNQnrLKZgdiN4geHcapCCgjVFTK', 'student', NULL, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO users (id, name, email, email_verified_at, password, role, remember_token, created_at, updated_at) VALUES (9, 'Mariam Fathy', 'mariam@student.test', NULL, '$2y$12$DV8NHy6iLfk6PxGIGGGCBuueY4pNQnrLKZgdiN4geHcapCCgjVFTK', 'student', NULL, '2026-12-10 13:55:54', '2026-12-10 13:55:54');

-- courses: 2 rows
INSERT INTO courses (id, instructor_id, title, code, description, join_code, is_active, created_at, updated_at) VALUES (1, 2, 'Mobile Application Programming', 'CS303', 'Android with Kotlin and Jetpack Compose, MVVM, Retrofit, Room and a REST backend.', 'MOB303', 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO courses (id, instructor_id, title, code, description, join_code, is_active, created_at, updated_at) VALUES (2, 3, 'Operating Systems', 'CS301', 'Linux users, groups, permissions and shell commands.', 'OPS301', 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');

-- enrollments: 12 rows
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (1, 1, 4, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (2, 2, 4, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (3, 1, 5, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (4, 2, 5, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (5, 1, 6, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (6, 2, 6, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (7, 1, 7, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (8, 2, 7, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (9, 1, 8, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (10, 2, 8, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (11, 1, 9, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO enrollments (id, course_id, user_id, joined_at, created_at, updated_at) VALUES (12, 2, 9, '2026-11-28 13:55:54', '2026-12-10 13:55:54', '2026-12-10 13:55:54');

-- quizzes: 4 rows
INSERT INTO quizzes (id, course_id, created_by, title, description, time_limit_minutes, start_at, end_at, max_attempts, shuffle_questions, shuffle_options, is_published, created_at, updated_at) VALUES (1, 1, 2, 'Kotlin & Compose Basics', 'Variables, null safety, composables and state.', 10, '2026-12-08 13:55:54', '2026-12-15 13:55:54', 1, 1, 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO quizzes (id, course_id, created_by, title, description, time_limit_minutes, start_at, end_at, max_attempts, shuffle_questions, shuffle_options, is_published, created_at, updated_at) VALUES (2, 1, 2, 'Room, Retrofit & Coroutines', 'Local cache, REST calls and background work.', 12, '2026-12-09 13:55:54', '2026-12-17 13:55:54', 2, 1, 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO quizzes (id, course_id, created_by, title, description, time_limit_minutes, start_at, end_at, max_attempts, shuffle_questions, shuffle_options, is_published, created_at, updated_at) VALUES (3, 1, 2, 'Final Mock Exam', 'Not published yet - the instructor is still writing it.', 20, '2026-12-20 13:55:54', '2026-12-21 13:55:54', 1, 1, 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO quizzes (id, course_id, created_by, title, description, time_limit_minutes, start_at, end_at, max_attempts, shuffle_questions, shuffle_options, is_published, created_at, updated_at) VALUES (4, 2, 3, 'Linux Users & Permissions', 'useradd, usermod, chmod and the shell.', 8, '2026-12-07 13:55:54', '2026-12-12 13:55:54', 1, 1, 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');

-- questions: 21 rows
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (1, 1, 'mcq', 'Which keyword declares a read-only variable in Kotlin?', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (2, 1, 'true_false', 'Kotlin distinguishes nullable types (String?) from non-nullable types (String).', 1, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (3, 1, 'mcq', 'Which annotation marks a function that builds UI in Jetpack Compose?', 1, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (4, 1, 'mcq', 'What does rememberSaveable keep across configuration changes?', 1, 4, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (5, 1, 'true_false', 'In Compose, a composable function must not modify state directly while it is being composed.', 1, 5, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (6, 1, 'mcq', 'Which operator safely calls a member on a nullable reference?', 1, 6, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (7, 1, 'mcq', 'Which state holder triggers recomposition when its value changes?', 1, 7, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (8, 1, 'true_false', 'Material 3 is available through the androidx.compose.material3 package.', 1, 8, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (9, 2, 'mcq', 'Which Retrofit annotation declares a GET request?', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (10, 2, 'mcq', 'Which Room annotation marks the class that holds the database?', 1, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (11, 2, 'true_false', 'Network calls must run off the main thread; coroutines with Retrofit suspend functions do that for you.', 1, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (12, 2, 'mcq', 'Which dispatcher is right for database work in Room?', 1, 4, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (13, 2, 'mcq', 'What is the job of an OkHttp interceptor in this project?', 1, 5, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (14, 2, 'true_false', 'A DataStore is a good place to keep the session token.', 1, 6, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (15, 3, 'mcq', 'Which component survives configuration changes and holds UI state?', 2, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (16, 3, 'true_false', 'StateFlow is a hot stream that always has a current value.', 2, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (17, 3, 'mcq', 'Which HTTP status means the request was accepted and created a resource?', 2, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (18, 4, 'mcq', 'Which option of useradd creates the home directory?', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (19, 4, 'mcq', 'Which command changes the primary group of an existing user?', 1, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (20, 4, 'true_false', 'chmod 755 gives the owner read, write and execute.', 1, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO questions (id, quiz_id, type, text, points, position, created_at, updated_at) VALUES (21, 4, 'mcq', 'Which command removes an empty directory?', 1, 4, '2026-12-10 13:55:54', '2026-12-10 13:55:54');

-- options: 70 rows
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (1, 1, 'val', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (2, 1, 'var', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (3, 1, 'let', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (4, 1, 'const', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (5, 2, 'True', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (6, 2, 'False', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (7, 3, '@Composable', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (8, 3, '@Preview', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (9, 3, '@UiBuilder', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (10, 3, '@Compose', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (11, 4, 'UI state that must survive rotation', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (12, 4, 'Only database rows', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (13, 4, 'The Activity instance', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (14, 4, 'The ViewModel', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (15, 5, 'True', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (16, 5, 'False', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (17, 6, '?.', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (18, 6, '!!', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (19, 6, ':?', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (20, 6, '::', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (21, 7, 'MutableState', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (22, 7, 'MutableList', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (23, 7, 'Bundle', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (24, 7, 'Intent', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (25, 8, 'True', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (26, 8, 'False', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (27, 9, '@GET', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (28, 9, '@Fetch', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (29, 9, '@Request', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (30, 9, '@Query', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (31, 10, '@Database', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (32, 10, '@Entity', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (33, 10, '@Dao', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (34, 10, '@Repository', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (35, 11, 'True', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (36, 11, 'False', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (37, 12, 'Dispatchers.IO', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (38, 12, 'Dispatchers.Main', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (39, 12, 'Dispatchers.Default only', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (40, 12, 'No dispatcher', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (41, 13, 'Add the JWT Authorization header to every request', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (42, 13, 'Render the UI', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (43, 13, 'Store rows in Room', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (44, 13, 'Hash passwords', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (45, 14, 'True', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (46, 14, 'False', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (47, 15, 'ViewModel', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (48, 15, 'Activity', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (49, 15, 'Fragment view', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (50, 15, 'Application', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (51, 16, 'True', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (52, 16, 'False', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (53, 17, '201', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (54, 17, '204', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (55, 17, '302', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (56, 17, '401', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (57, 18, '-m', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (58, 18, '-M', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (59, 18, '-d', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (60, 18, '-s', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (61, 19, 'usermod -g', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (62, 19, 'groupmod -g', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (63, 19, 'useradd -g', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (64, 19, 'chgrp -g', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (65, 20, 'True', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (66, 20, 'False', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (67, 21, 'rmdir', 1, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (68, 21, 'rm -r', 0, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (69, 21, 'rm -f', 0, 2, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO options (id, question_id, text, is_correct, position, created_at, updated_at) VALUES (70, 21, 'unlink', 0, 3, '2026-12-10 13:55:54', '2026-12-10 13:55:54');

-- attempts: 10 rows
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (1, 1, 4, '2026-12-08 13:50:49', '2026-12-08 14:00:49', '2026-12-08 13:55:54', 'submitted', 8, 8, 100, 305, 0, '2026-12-08 13:50:49', '2026-12-08 13:55:54');
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (2, 1, 5, '2026-12-08 13:49:12', '2026-12-08 13:59:12', '2026-12-08 13:55:54', 'submitted', 6, 8, 75, 402, 0, '2026-12-08 13:49:12', '2026-12-08 13:55:54');
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (3, 1, 6, '2026-12-08 13:47:23', '2026-12-08 13:57:23', '2026-12-08 13:55:54', 'submitted', 5, 8, 62.5, 511, 0, '2026-12-08 13:47:23', '2026-12-08 13:55:54');
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (4, 1, 7, '2026-12-08 13:51:06', '2026-12-08 14:01:06', '2026-12-08 13:55:54', 'submitted', 7, 8, 87.5, 288, 0, '2026-12-08 13:51:06', '2026-12-08 13:55:54');
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (5, 1, 8, '2026-12-08 13:46:04', '2026-12-08 13:56:04', '2026-12-08 13:55:54', 'submitted', 4, 8, 50, 590, 0, '2026-12-08 13:46:04', '2026-12-08 13:55:54');
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (6, 2, 4, '2026-12-09 13:48:44', '2026-12-09 14:00:44', '2026-12-09 13:55:54', 'submitted', 5, 6, 83.33, 430, 0, '2026-12-09 13:48:44', '2026-12-09 13:55:54');
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (7, 2, 6, '2026-12-09 13:47:14', '2026-12-09 13:59:14', '2026-12-09 13:55:54', 'submitted', 4, 6, 66.67, 520, 0, '2026-12-09 13:47:14', '2026-12-09 13:55:54');
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (8, 2, 9, '2026-12-09 13:49:59', '2026-12-09 14:01:59', '2026-12-09 13:55:54', 'submitted', 6, 6, 100, 355, 0, '2026-12-09 13:49:59', '2026-12-09 13:55:54');
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (9, 4, 5, '2026-12-07 13:52:24', '2026-12-07 14:00:24', '2026-12-07 13:55:54', 'submitted', 3, 4, 75, 210, 0, '2026-12-07 13:52:24', '2026-12-07 13:55:54');
INSERT INTO attempts (id, quiz_id, user_id, started_at, expires_at, submitted_at, status, score, total_points, percentage, time_taken_seconds, auto_submitted, created_at, updated_at) VALUES (10, 4, 7, '2026-12-07 13:52:54', '2026-12-07 14:00:54', '2026-12-07 13:55:54', 'submitted', 4, 4, 100, 180, 0, '2026-12-07 13:52:54', '2026-12-07 13:55:54');

-- attempt_answers: 66 rows
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (1, 1, 1, 1, 0, '[1,2,3,4]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (2, 1, 2, 5, 1, '[5,6]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (3, 1, 3, 7, 2, '[7,8,9,10]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (4, 1, 4, 11, 3, '[11,12,13,14]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (5, 1, 5, 15, 4, '[15,16]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (6, 1, 6, 17, 5, '[17,18,19,20]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (7, 1, 7, 21, 6, '[21,22,23,24]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (8, 1, 8, 25, 7, '[25,26]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (9, 2, 1, 1, 0, '[1,2,3,4]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (10, 2, 2, 5, 1, '[5,6]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (11, 2, 3, 7, 2, '[7,8,9,10]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (12, 2, 4, 11, 3, '[11,12,13,14]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (13, 2, 5, 15, 4, '[15,16]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (14, 2, 6, 17, 5, '[17,18,19,20]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (15, 2, 7, 22, 6, '[21,22,23,24]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (16, 2, 8, NULL, 7, '[25,26]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (17, 3, 1, 1, 0, '[1,2,3,4]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (18, 3, 2, 5, 1, '[5,6]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (19, 3, 3, 7, 2, '[7,8,9,10]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (20, 3, 4, 11, 3, '[11,12,13,14]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (21, 3, 5, 15, 4, '[15,16]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (22, 3, 6, 18, 5, '[17,18,19,20]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (23, 3, 7, NULL, 6, '[21,22,23,24]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (24, 3, 8, NULL, 7, '[25,26]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (25, 4, 1, 1, 0, '[1,2,3,4]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (26, 4, 2, 5, 1, '[5,6]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (27, 4, 3, 7, 2, '[7,8,9,10]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (28, 4, 4, 11, 3, '[11,12,13,14]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (29, 4, 5, 15, 4, '[15,16]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (30, 4, 6, 17, 5, '[17,18,19,20]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (31, 4, 7, 21, 6, '[21,22,23,24]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (32, 4, 8, 26, 7, '[25,26]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (33, 5, 1, 1, 0, '[1,2,3,4]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (34, 5, 2, 5, 1, '[5,6]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (35, 5, 3, 7, 2, '[7,8,9,10]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (36, 5, 4, 11, 3, '[11,12,13,14]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (37, 5, 5, 16, 4, '[15,16]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (38, 5, 6, NULL, 5, '[17,18,19,20]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (39, 5, 7, NULL, 6, '[21,22,23,24]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (40, 5, 8, NULL, 7, '[25,26]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (41, 6, 9, 27, 0, '[27,28,29,30]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (42, 6, 10, 31, 1, '[31,32,33,34]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (43, 6, 11, 35, 2, '[35,36]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (44, 6, 12, 37, 3, '[37,38,39,40]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (45, 6, 13, 41, 4, '[41,42,43,44]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (46, 6, 14, 46, 5, '[45,46]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (47, 7, 9, 27, 0, '[27,28,29,30]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (48, 7, 10, 31, 1, '[31,32,33,34]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (49, 7, 11, 35, 2, '[35,36]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (50, 7, 12, 37, 3, '[37,38,39,40]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (51, 7, 13, 42, 4, '[41,42,43,44]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (52, 7, 14, NULL, 5, '[45,46]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (53, 8, 9, 27, 0, '[27,28,29,30]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (54, 8, 10, 31, 1, '[31,32,33,34]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (55, 8, 11, 35, 2, '[35,36]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (56, 8, 12, 37, 3, '[37,38,39,40]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (57, 8, 13, 41, 4, '[41,42,43,44]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (58, 8, 14, 45, 5, '[45,46]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (59, 9, 18, 57, 0, '[57,58,59,60]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (60, 9, 19, 61, 1, '[61,62,63,64]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (61, 9, 20, 65, 2, '[65,66]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (62, 9, 21, 68, 3, '[67,68,69,70]', 0, 0, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (63, 10, 18, 57, 0, '[57,58,59,60]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (64, 10, 19, 61, 1, '[61,62,63,64]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (65, 10, 20, 65, 2, '[65,66]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');
INSERT INTO attempt_answers (id, attempt_id, question_id, option_id, position, option_order, is_correct, points_awarded, created_at, updated_at) VALUES (66, 10, 21, 67, 3, '[67,68,69,70]', 1, 1, '2026-12-10 13:55:54', '2026-12-10 13:55:54');

