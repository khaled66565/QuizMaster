# Test report

Two kinds of testing were done: an **automated PHPUnit suite** that runs against a fresh in-memory
database, and a **live smoke test** that drives the running API over HTTP exactly as the Android app does.
The database script was checked separately.

Environment used: PHP 8.3.28 (CLI), Laravel 13.46.0, SQLite 3, PHPUnit 12.5.48.

---

## 1. Automated suite — `php artisan test`

```
PHPUnit 12.5.48 by Sebastian Bergmann and contributors.

Runtime:       PHP 8.3.28
Configuration: /backend/phpunit.xml

..................                                                18 / 18 (100%)

Time: 00:00.431, Memory: 52.50 MB

OK (18 tests, 84 assertions)
```

| File | Tests | What it proves |
|------|-------|----------------|
| `tests/Feature/AuthTest.php` | 6 | register returns a token and stores a bcrypt hash (not the plain password); duplicate email and short password are rejected; login works and a wrong password returns 422; protected routes need a valid token; profile read/update works; a student gets 403 on instructor routes |
| `tests/Feature/QuizEngineTest.php` | 7 | join by code (201, then 200 "already joined", 422 for an unknown code); the full attempt flow scores on the server (1 of 2 correct = 50%); answering another attempt's question is rejected; the attempt closes automatically past its deadline with `auto_submitted = true` and a 409 `time_up`; a second attempt is refused when `max_attempts = 1` and allowed when it is 2; a question with two correct options is rejected; an instructor cannot publish a quiz they do not own |
| `tests/Feature/AnalyticsTest.php` | 3 | leaderboard order is score → time → submission; analytics returns count, average, highest, lowest, per-question correct rate and five distribution buckets; the CSV export has a header and one row per attempt with `text/csv` |
| `tests/Unit/GradingMathTest.php` | 2 | percentage rounding and the tie-break comparator, as pure unit tests |

Run them with:

```bash
cd backend
php artisan test
```

---

## 2. Live API smoke test

The server was started with `php artisan serve` on a database rebuilt with `migrate:fresh --seed`, then
driven with `curl` (script kept at the bottom of this file). **43 checks, 43 passed, 0 failed.**

Some values below depend on which questions the seeder made each demo student answer wrongly, so the exact
percentages change between seeds. The check is that the field is present and consistent, not that a number
matches.

| # | Check | Expected | Result |
|---|-------|----------|--------|
| 1 | `GET /` banner | 200 | ✅ |
| 2 | `GET /courses/mine` with no token | 401 | ✅ |
| 3 | Login with a wrong password | 422 | ✅ |
| 4 | Login as a student | 200 + token | ✅ |
| 5 | `GET /users/me` | 200 | ✅ |
| 6 | Student calls an instructor route | 403 | ✅ |
| 7 | Malformed token | 401 | ✅ |
| 8 | Register a new student | 201 | ✅ |
| 9 | Register the same email again | 422 | ✅ |
| 10 | Join with an unknown code | 422 | ✅ |
| 11 | Join with `MOB303` | 201 | ✅ |
| 12 | Join again | 200 (`already_joined`) | ✅ |
| 13 | `GET /courses/mine` shows the course | 200 | ✅ |
| 14 | `GET /courses/{id}/quizzes` lists 2 open quizzes with `attempts_left` | 200 | ✅ |
| 15 | Start a quiz: 8 questions, 599 seconds left | 200 | ✅ |
| 16 | Start again resumes the **same** attempt id | same id | ✅ |
| 17 | Save an answer | 200 | ✅ |
| 18 | Save an answer for a question outside the attempt | 422 | ✅ |
| 19 | Submit | 200 with score 0/8 (first option chosen was wrong) | ✅ |
| 20 | Submit twice (idempotent) | 200, score unchanged | ✅ |
| 21 | Start after using the only attempt | 422 | ✅ |
| 22 | `GET /attempts/{id}/result` | 200 | ✅ |
| 23 | `GET /attempts/mine` history | 200, 1 row | ✅ |
| 24 | Leaderboard ordered 100% → 87.5% → 75% | 200 | ✅ |
| 25 | Student calls analytics | 403 | ✅ |
| 26 | Instructor login | 200 | ✅ |
| 27 | `GET /quizzes` lists 3 quizzes with question and attempt counts | 200 | ✅ |
| 28 | Create a quiz | 201 | ✅ |
| 29 | Create a quiz whose end date precedes its start | 422 | ✅ |
| 30 | Add an MCQ | 201 | ✅ |
| 31 | Add a question with two correct options | 422 | ✅ |
| 32 | Add a True/False question | 201 | ✅ |
| 33 | Publish the quiz | 200 | ✅ |
| 34 | List questions | 200, 2 rows | ✅ |
| 35 | Analytics: 6 attempts with average, highest, lowest, average time and auto-submit count | 200 | ✅ |
| 36 | Distribution buckets (five bands) sum to the attempt count | 200 | ✅ |
| 37 | Per-question correct rate and answered count returned for every question | 200 | ✅ |
| 38 | CSV export downloads | 200, `text/csv`, header row + one row per attempt | ✅ |
| 39 | Instructor calls an admin route | 403 | ✅ |
| 40 | Admin login and `GET /admin/stats` | 200 | ✅ |
| 41 | `GET /admin/users` | 200 | ✅ |
| 42 | `GET /admin/courses` | 200 | ✅ |
| 43 | Profile update / short password rejected | 200 / 422 | ✅ |

---

## 3. Database script

`backend/database/schema.sql` was loaded into an empty SQLite file and compared with a database built by
`php artisan migrate`:

| Check | Result |
|-------|--------|
| Script loads with `sqlite3 quizmaster.sqlite < backend/database/schema.sql` | ✅ |
| Row counts after load: 9 users, 2 courses, 12 enrollments, 4 quizzes, 21 questions, 70 options, 10 attempts, 66 answers | ✅ |
| `sqlite_master` (tables, indexes, constraints) is identical to the migration-built database, apart from Laravel's own `migrations` bookkeeping table | ✅ |
| Inserting an option for a non-existent question fails (`FOREIGN KEY constraint failed`) | ✅ |
| Inserting the same student into the same course twice fails (`UNIQUE constraint failed`) | ✅ |
| Leaderboard `RANK() OVER (ORDER BY score DESC, time_taken_seconds, submitted_at)` returns 1–5 in the expected order | ✅ |
| Analytics aggregate (`count`, `avg`, `max`, `min`) and the per-question correct-rate query return the expected numbers | ✅ |

---

## 4. Clean install from the delivered ZIP

The archive that was delivered was unzipped into an empty folder and set up following only the README:

| Step | Command | Result |
|------|---------|--------|
| Install dependencies | `composer install` | ✅ 79 packages, `composer.lock` honoured |
| Create environment | `cp .env.example .env` | ✅ no secret is committed |
| App key | `php artisan key:generate` | ✅ |
| JWT secret | generated into `.env` (documented in the README) | ✅ |
| Database | `touch database/quizmaster.sqlite && php artisan migrate --seed` | ✅ 8 migrations, demo data seeded |
| Test suite | `php artisan test` | ✅ 18 tests, 84 assertions |
| Schema script | `sqlite3 /tmp/s.sqlite < database/schema.sql` | ✅ 9 users, 2 courses, 12 enrollments, 4 quizzes, 21 questions, 70 options, 10 attempts, 66 answers |
| Live boot | `php artisan serve` then `POST /api/auth/login` | ✅ 200 with a JWT for `khaled@student.test` |

The archive contains no `vendor/`, no `.env`, no `.sqlite` file and no build output — only source,
`composer.lock`, `.env.example`, the SQL script and the docs.

---

## 5. Not tested

| Area | Why | Risk |
|------|-----|------|
| Compiling and running the Android app | No Android SDK, emulator or JDK 17 in the environment the project was written in | A compile error is possible. Every DTO field name was taken from real API responses, and imports/duplicates/state fields were checked with a script, but the app has not been built. **Build it in Android Studio before the discussion.** |
| Push notifications, file upload | Not part of the QuizMaster requirements | None |
| Load/performance testing | Out of scope for the project | Under a few hundred concurrent users SQLite would be the limit; switch to MySQL for a real deployment |

### Manual checklist to run once on the emulator

1. Launch with the backend running → splash → login with `khaled@student.test` / `Password123!`.
2. My courses shows CS303 → open it → "Kotlin & Compose Basics" → Start quiz.
3. Answer two questions, kill the app, reopen: the quiz resumes with the same questions, same order, same answers.
4. Turn the emulator's network off and tap an answer: the answer stays selected and a "saved on this device" message appears.
5. Let the timer reach zero: the app submits automatically and the result screen shows "submitted automatically".
6. Result → Review answers → every question shows your answer next to the correct one.
7. Leaderboard shows the class ranked, with your row highlighted.
8. Sign out, sign in as `dr.hassan@quizmaster.test`: create a quiz, add a question, publish it, open Analytics, tap Export CSV.

---

## 6. Smoke-test script

The script below is what produced the 43 checks (kept here so the team can re-run it).

```bash
B=http://127.0.0.1:8000/api
req() { curl -s -o /tmp/r.json -w '%{http_code}' -X "$1" "$B$2" \
        -H 'Accept: application/json' ${3:+-H "Authorization: Bearer $3"} \
        ${4:+-H 'Content-Type: application/json' -d "$4"}; }

req POST /auth/login '' '{"email":"khaled@student.test","password":"Password123!"}'
TOKEN=$(jq -r .token /tmp/r.json)
req GET /courses/mine "$TOKEN"
req GET /quizzes/1/start "$TOKEN"
# ... then answers, submit, result, leaderboard, analytics, CSV, admin
```
