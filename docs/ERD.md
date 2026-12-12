# Database design (ERD)

Eight tables, all with a primary key, and every relationship enforced with a foreign key.
The script that creates exactly this schema, plus sample data, is `backend/database/schema.sql`.

## Diagram

```mermaid
erDiagram
    USERS ||--o{ COURSES : "teaches (instructor_id)"
    USERS ||--o{ ENROLLMENTS : "joins"
    USERS ||--o{ ATTEMPTS : "takes"
    COURSES ||--o{ ENROLLMENTS : "has"
    COURSES ||--o{ QUIZZES : "contains"
    QUIZZES ||--o{ QUESTIONS : "contains"
    QUIZZES ||--o{ ATTEMPTS : "is taken in"
    QUESTIONS ||--o{ OPTIONS : "offers"
    QUESTIONS ||--o{ ATTEMPT_ANSWERS : "is answered in"
    OPTIONS ||--o{ ATTEMPT_ANSWERS : "chosen as"
    ATTEMPTS ||--o{ ATTEMPT_ANSWERS : "records"

    USERS {
        int id PK
        string name
        string email UK
        string password "bcrypt hash"
        enum role "student | instructor | admin"
        timestamp email_verified_at
        timestamp created_at
    }

    COURSES {
        int id PK
        int instructor_id FK "users.id"
        string title
        string code UK
        text description
        string join_code UK "6 characters"
        bool is_active
    }

    ENROLLMENTS {
        int id PK
        int course_id FK "courses.id"
        int user_id FK "users.id"
        timestamp joined_at
    }

    QUIZZES {
        int id PK
        int course_id FK "courses.id"
        int created_by FK "users.id"
        string title
        text description
        int time_limit_minutes "1..180"
        timestamp start_at
        timestamp end_at
        int max_attempts "default 1"
        bool shuffle_questions
        bool shuffle_options
        bool is_published
    }

    QUESTIONS {
        int id PK
        int quiz_id FK "quizzes.id"
        enum type "mcq | true_false"
        text text
        int points
        int position
    }

    OPTIONS {
        int id PK
        int question_id FK "questions.id"
        string text
        bool is_correct
        int position
    }

    ATTEMPTS {
        int id PK
        int quiz_id FK "quizzes.id"
        int user_id FK "users.id"
        timestamp started_at
        timestamp expires_at "server deadline"
        timestamp submitted_at
        enum status "in_progress | submitted | expired"
        int score
        int total_points
        decimal percentage
        int time_taken_seconds
        bool auto_submitted
    }

    ATTEMPT_ANSWERS {
        int id PK
        int attempt_id FK "attempts.id"
        int question_id FK "questions.id"
        int option_id FK "options.id"
        int position "frozen question order"
        json option_order "frozen option order"
        bool is_correct
        int points_awarded
    }
```

A copy of just the diagram is in `docs/erd.mmd` (paste it into <https://mermaid.live> to export a PNG for the report).

## Constraints that carry the rules

| Table | Constraint | Why |
|-------|-----------|-----|
| `users` | `UNIQUE(email)`, `role IN (student, instructor, admin)` | one account per email, no invented roles |
| `courses` | `UNIQUE(code)`, `UNIQUE(join_code)`, `FK instructor_id → users.id` | codes are how students find the course |
| `enrollments` | `UNIQUE(course_id, user_id)`, `FK` both sides `ON DELETE CASCADE` | a student joins once; deleting a course or a user cleans up |
| `quizzes` | `FK course_id → courses.id` (`ON DELETE CASCADE`), `FK created_by → users.id` (`RESTRICT`) | deleting a course removes its quizzes; an instructor who authored quizzes cannot be deleted silently |
| `questions` | `type IN (mcq, true_false)`, `FK quiz_id` cascade | deleting a quiz removes its questions |
| `options` | `FK question_id` cascade | same for options |
| `attempts` | `FK quiz_id`, `FK user_id`, `status IN (in_progress, submitted, expired)` | every attempt belongs to one student and one quiz |
| `attempt_answers` | `UNIQUE(attempt_id, question_id)`, `FK option_id … ON DELETE SET NULL` | one answer per question per attempt; deleting an option does not delete the history |

"One attempt per student unless allowed" is enforced in `AttemptService::assertCanStart()` against `quizzes.max_attempts`, because the rule depends on the quiz setting and cannot be a static `UNIQUE` constraint.

## Where each table is used

| Table | Read by | Written by |
|-------|---------|-----------|
| `users` | login, profile, rosters, admin | register, profile update, admin role change, seeder |
| `courses` | my courses, course detail, admin | instructor create, seeder |
| `enrollments` | my courses, "is this student enrolled?" checks | join by code, seeder |
| `quizzes` | quiz lists, quiz screen, analytics | instructor CRUD, publish, seeder |
| `questions` / `options` | question bank, attempt snapshot, grading, analytics | instructor CRUD, seeder |
| `attempts` | quiz engine, result, history, leaderboard, analytics | start, submit, auto-submit, seeder |
| `attempt_answers` | quiz screen resume, grading, review, per-question analytics | start (creates the rows), save answer, grading, seeder |

## Sample data in `backend/database/schema.sql`

| Table | Rows |
|-------|------|
| users | 9 (1 admin, 2 instructors, 6 students) |
| courses | 2 (CS303 join code MOB303, CS301 join code OPS301) |
| enrollments | 12 |
| quizzes | 4 (3 published, 1 draft) |
| questions | 21 |
| options | 70 |
| attempts | 10 submitted attempts |
| attempt_answers | 66 |
