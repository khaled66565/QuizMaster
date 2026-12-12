# QuizMaster API reference

Base URL: `http://localhost:8000/api`
All bodies are JSON. Every route except `POST /auth/register` and `POST /auth/login` requires:

```
Authorization: Bearer <jwt>
Accept: application/json
```

Validation failures return **422** with Laravel's shape:

```json
{
  "message": "The email has already been taken.",
  "errors": { "email": ["The email has already been taken."] }
}
```

Other error codes used by the API: **401** missing/expired token, **403** wrong role or not your resource, **404** unknown id, **409** the attempt closed while you were answering, **429** too many login attempts.

---

## 1. Authentication (Module 1)

### POST /auth/register

```json
{
  "name": "Khaled Mahmoud",
  "email": "khaled@example.com",
  "password": "Password123!",
  "password_confirmation": "Password123!",
  "role": "student"
}
```

`role` is optional and limited to `student` or `instructor`; admin accounts are created by the seeder or by an admin. Response **201**:

```json
{
  "message": "Account created.",
  "user": { "id": 7, "name": "Khaled Mahmoud", "email": "khaled@example.com", "role": "student", "created_at": "2026-12-10T11:20:00+02:00" },
  "token": "eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9...",
  "token_type": "Bearer",
  "expires_at": "2026-12-11T11:20:00+02:00",
  "expires_in": 86400
}
```

Rate limit: 10 requests per minute per IP.

### POST /auth/login

```json
{ "email": "khaled@student.test", "password": "Password123!" }
```

Returns the same shape as register with **200**. A wrong password returns **422** with `errors.email`.

### POST /auth/logout

Returns **200**. JWTs are stateless: the app deletes its stored token.

### GET /users/me

```json
{ "user": { "id": 4, "name": "Khaled Mahmoud", "email": "khaled@student.test", "role": "student" } }
```

### PUT /users/me

```json
{ "name": "Khaled M.", "email": "khaled@student.test" }
```

Password change needs the current password:

```json
{
  "current_password": "Password123!",
  "password": "NewPassword456!",
  "password_confirmation": "NewPassword456!"
}
```

---

## 2. Courses and enrollment (Module 1)

### GET /courses/mine

Student: the courses they joined. Instructor: the courses they teach. Admin: every course.

```json
{
  "courses": [
    { "id": 1, "title": "Mobile Application Programming", "code": "CS303", "join_code": "MOB303",
      "instructor_name": "Dr. Hassan Kamel", "quizzes_count": 2, "students_count": null }
  ]
}
```

### POST /courses/join  *(student)*

```json
{ "code": "MOB303" }
```

**201** the first time, **200** with `"already_joined": true` after that. Unknown code → **422**.

### GET /courses  *(instructor, admin)*

Every course the caller may manage, with `students_count` and `quizzes_count`.

### POST /courses  *(instructor, admin)*

```json
{ "title": "Mobile Application Programming", "code": "CS303", "description": "Android with Kotlin" }
```

The server generates the 6-character `join_code` (alphabet without `0/O/1/I`). Response **201** with the course.

### GET /courses/{id}

Student (must be enrolled): `{ "course": {...}, "quizzes": [ ...published quizzes... ] }`.
Instructor/admin: the course with all its quizzes.

### GET /courses/{id}/students  *(instructor, admin)*

`{ "students": [ { "id": 4, "name": "Sara Adel", "email": "sara@student.test", "role": "student" } ] }`

### GET /courses/{id}/quizzes

The student's "available quizzes" screen. Each quiz carries:

```json
{
  "id": 1, "title": "Kotlin & Compose Basics", "time_limit_minutes": 10,
  "start_at": "2026-12-08T11:00:00+02:00", "end_at": "2026-12-15T11:00:00+02:00",
  "questions_count": 8, "is_open": true, "attempts_used": 0, "attempts_left": 1,
  "best_percentage": null, "in_progress_attempt_id": null
}
```

---

## 3. Quizzes and the question bank (Module 2)

### GET /quizzes  *(instructor, admin)*

`?course_id=1` filters. Each row includes `questions_count` and `attempts_count`.

### POST /quizzes  *(instructor, admin)*

```json
{
  "course_id": 1,
  "title": "Kotlin & Compose Basics",
  "description": "Variables, null safety, composables and state.",
  "time_limit_minutes": 10,
  "start_at": "2026-12-08 11:00",
  "end_at": "2026-12-15 11:00",
  "max_attempts": 1,
  "shuffle_questions": true,
  "shuffle_options": true
}
```

Validation: `title` 3–150 chars, `time_limit_minutes` 1–180, `end_at` after `start_at`. New quizzes start unpublished.

### GET /quizzes/{id}

Students see published quizzes of courses they joined. Instructors see their own.

### PUT /quizzes/{id}  *(instructor, admin)*

Same body as create, without `course_id`. The time limit cannot change once a student has started the quiz (422).

### DELETE /quizzes/{id}  *(instructor, admin)*

Deletes the quiz, its questions, options and attempts (cascade).

### POST /quizzes/{id}/publish  *(instructor, admin)*

Refuses with **422** when the quiz has no questions, or when any question does not have exactly one correct option.

### GET /quizzes/{id}/questions  *(instructor, admin)*

```json
{
  "questions": [
    {
      "id": 1, "quiz_id": 1, "type": "mcq", "text": "Which keyword declares a read-only variable in Kotlin?",
      "points": 1, "position": 0,
      "options": [
        { "id": 1, "question_id": 1, "text": "val", "position": 0, "is_correct": true },
        { "id": 2, "question_id": 1, "text": "var", "position": 1, "is_correct": false }
      ]
    }
  ]
}
```

### POST /quizzes/{id}/questions  *(instructor, admin)*

```json
{
  "type": "mcq",
  "text": "Which annotation builds UI in Compose?",
  "points": 2,
  "options": [
    { "text": "@Composable", "is_correct": true },
    { "text": "@Preview", "is_correct": false },
    { "text": "@Dao", "is_correct": false }
  ]
}
```

* `type` is `mcq` or `true_false`.
* 2–6 options, **exactly one** marked correct (422 otherwise).
* A `true_false` question needs exactly two options.
* Adding questions is blocked once a student has attempted the quiz (422).

### PUT /quizzes/{id}/questions/{questionId}

Same body; the options are replaced. **DELETE** removes the question.

---

## 4. Quiz engine (Module 3)

### GET /quizzes/{id}/start  *(student)*

Opens an attempt, or resumes the one in progress. Creates one `attempt_answers` row per question with the frozen question order (`position`) and option order (`option_order`).

```json
{
  "attempt": {
    "id": 11, "quiz_id": 1, "quiz_title": "Kotlin & Compose Basics", "status": "in_progress",
    "started_at": "2026-12-10T11:40:00+02:00", "expires_at": "2026-12-10T11:50:00+02:00",
    "seconds_remaining": 599, "total_points": 8, "answered_count": 0, "question_count": 8
  },
  "questions": [
    {
      "question_id": 1, "position": 0, "type": "mcq", "text": "Which keyword declares a read-only variable in Kotlin?",
      "points": 1,
      "options": [ { "id": 1, "text": "val" }, { "id": 2, "text": "var" } ],
      "selected_option_id": null
    }
  ]
}
```

Options are returned **without** `is_correct`, so the answer key never reaches the phone.

Refusals (422): not enrolled, not published, outside the start/end window, no questions, attempts used up. If the previous attempt ran out of time, it is graded first and the error says so.

### GET /attempts/{id}

The same payload, for reloading the screen after the app was killed.

### POST /attempts/{id}/answers  *(student)*

```json
{ "question_id": 1, "option_id": 1 }
```

`option_id: null` clears the answer. Returns **200**:

```json
{ "message": "Answer saved.", "question_id": 1, "selected_option_id": 1, "seconds_remaining": 571 }
```

If the deadline passed, the server grades the attempt and returns **409**:

```json
{ "message": "Time is up. Your attempt was submitted automatically.", "error": "time_up", "result": { ... } }
```

### POST /attempts/{id}/submit  *(student)*

Grades on the server (idempotent) and returns the result. Submitting after the deadline sets `auto_submitted: true`.

```json
{
  "message": "Attempt submitted.",
  "result": {
    "attempt": {
      "id": 11, "quiz_id": 1, "quiz_title": "Kotlin & Compose Basics", "course_title": "Mobile Application Programming",
      "student_name": "Test Student", "status": "submitted", "score": 6, "total_points": 8, "percentage": 75.0,
      "correct_count": 6, "wrong_count": 1, "unanswered_count": 1, "question_count": 8,
      "time_taken_seconds": 214, "auto_submitted": false, "submitted_at": "2026-12-10T11:43:34+02:00"
    },
    "questions": [
      {
        "question_id": 1, "position": 0, "type": "mcq", "text": "Which keyword declares a read-only variable in Kotlin?",
        "points": 1, "points_awarded": 1, "is_correct": true, "answered": true,
        "selected_option_id": 1, "selected_option_text": "val",
        "correct_option_id": 1, "correct_option_text": "val"
      }
    ]
  }
}
```

---

## 5. Results, history and leaderboard (Module 4)

### GET /attempts/{id}/result

The same `result` object. Allowed for the student who owns it, the quiz author and admins.

### GET /attempts/mine

```json
{
  "attempts": [
    { "attempt_id": 11, "quiz_id": 1, "quiz_title": "Kotlin & Compose Basics",
      "course_title": "Mobile Application Programming", "score": 6, "total_points": 8,
      "percentage": 75.0, "time_taken_seconds": 214, "submitted_at": "2026-12-10T11:43:34+02:00" }
  ]
}
```

### GET /quizzes/{id}/leaderboard

Best submitted attempt per student. Tie-break: **higher score → faster finish → earlier submission**.

```json
{
  "quiz": { "id": 1, "title": "Kotlin & Compose Basics" },
  "tie_break_rules": ["Higher score wins.", "On equal scores, the faster student is ranked first.", "If both are equal, the earlier submission is ranked first."],
  "leaderboard": [
    { "rank": 1, "student_id": 4, "student_name": "Khaled Mahmoud", "score": 8, "total_points": 8,
      "percentage": 100.0, "time_taken_seconds": 305, "submitted_at": "2026-12-08T11:55:19+02:00", "is_me": true }
  ]
}
```

---

## 6. Analytics and export (Module 5)

### GET /quizzes/{id}/analytics  *(instructor, admin)*

```json
{
  "quiz": { "id": 1, "title": "Kotlin & Compose Basics", "course_title": "Mobile Application Programming", "time_limit_minutes": 10, "is_published": true },
  "summary": {
    "attempt_count": 6, "average_percentage": 62.5, "highest_percentage": 100.0, "lowest_percentage": 0.0,
    "average_score": 5.0, "average_time_seconds": 349, "auto_submit_count": 0,
    "question_count": 8, "total_points": 8
  },
  "distribution": [
    { "label": "0-20%", "count": 1 }, { "label": "21-40%", "count": 0 }, { "label": "41-60%", "count": 1 },
    { "label": "61-80%", "count": 2 }, { "label": "81-100%", "count": 2 }
  ],
  "questions": [
    {
      "question_id": 1, "text": "Which keyword declares a read-only variable in Kotlin?", "type": "mcq", "points": 1,
      "answered_count": 5, "correct_count": 4, "correct_rate": 80.0,
      "options": [
        { "option_id": 1, "text": "val", "is_correct": true, "picked_count": 4 },
        { "option_id": 2, "text": "var", "is_correct": false, "picked_count": 1 }
      ]
    }
  ]
}
```

### GET /quizzes/{id}/analytics/export  *(instructor, admin)*

`text/csv` attachment, one row per submitted attempt:

```csv
rank,student_id,student_name,email,score,total_points,percentage,time_taken_seconds,submitted_at,auto_submitted
1,4,"Khaled Mahmoud",khaled@student.test,8,8,100.00,305,2026-12-08T11:55:19+02:00,no
```

---

## 7. Admin

| Endpoint | Returns |
|----------|---------|
| `GET /admin/users?role=&search=` | paginated users + `meta` |
| `PUT /admin/users/{id}/role` | `{ "role": "instructor" }` — you cannot change your own role |
| `GET /admin/courses` | every course with counts |
| `GET /admin/stats` | students, instructors, courses, quizzes, published quizzes, attempts, average percentage |

---

## 8. Quick manual test with curl

```bash
BASE=http://localhost:8000/api

# 1. sign in as the demo student
TOKEN=$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"khaled@student.test","password":"Password123!"}' | jq -r .token)

# 2. my courses
curl -s $BASE/courses/mine -H "Authorization: Bearer $TOKEN" | jq

# 3. open a quiz, answer the first question, submit
curl -s $BASE/quizzes/1/start -H "Authorization: Bearer $TOKEN" | jq '.attempt, .questions[0]'
curl -s -X POST $BASE/attempts/11/answers -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"question_id":1,"option_id":1}' | jq
curl -s -X POST $BASE/attempts/11/submit -H "Authorization: Bearer $TOKEN" | jq '.result.attempt'
```
