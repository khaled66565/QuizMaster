# QuizMaster — Online Quiz & Exam Platform

**CS303: Mobile Application Programming — Project 4 (QuizMaster)**
Acad. Year 2026–2027, Fall Semester · Faculty of Computers and Information

QuizMaster is a complete three-layer application: a **Kotlin / Jetpack Compose** Android app, a **Laravel REST API**, and a **relational database**. Instructors create courses with a join code, publish timed quizzes, and read analytics. Students join with the code, take a quiz against a server-side countdown, get an automatic grade, review their answers, and compare on the leaderboard.

```
QuizMaster/
├── android/          Kotlin + Compose app (MVVM, Retrofit, Room, DataStore)
├── backend/          Laravel REST API (JWT, bcrypt, role-based authorization)
│   └── database/schema.sql   Full schema + sample data (SQLite, ready to run)
├── docs/
│   ├── API.md        Every endpoint with request and response examples
│   ├── ERD.md        Entity relationship diagram + column reference
│   ├── MODULE_MAP.md The five modules mapped to screens, endpoints and tables
│   ├── TEST_REPORT.md What was tested, how, and the results
│   └── USER_MANUAL.md How to use the app as a student, instructor or admin
└── README.md         This file
```

---

## 1. The five modules

The project sheet splits QuizMaster into five modules, one per team member. Each module below is implemented end to end: screens, endpoints and tables.

| # | Module | Screens | Endpoints | Tables |
|---|--------|---------|-----------|--------|
| 1 | Authentication & Enrollment | Splash, Login, Register, Profile, Join course, My courses | `POST /auth/register`, `POST /auth/login`, `GET/PUT /users/me`, `POST /courses/join`, `GET /courses/mine` | `users`, `courses`, `enrollments` |
| 2 | Quiz & Question Bank | Course quizzes, New/Edit quiz, Question bank | CRUD `/quizzes`, CRUD `/quizzes/{id}/questions`, `POST /quizzes/{id}/publish` | `quizzes`, `questions`, `options` |
| 3 | Quiz Engine (student) | Quiz screen with timer, navigator, submit dialog | `GET /quizzes/{id}/start`, `POST /attempts/{id}/answers`, `POST /attempts/{id}/submit` | `attempts`, `attempt_answers` (+ Room progress cache) |
| 4 | Grading, Results & Leaderboard | Result, Answer review, History, Leaderboard | `GET /attempts/{id}/result`, `GET /quizzes/{id}/leaderboard`, `GET /attempts/mine` | scoring + ranking queries on `attempts`, `attempt_answers` |
| 5 | Analytics & Documentation | Instructor analytics dashboard, CSV export | `GET /quizzes/{id}/analytics`, `GET /quizzes/{id}/analytics/export` | aggregate queries on `attempts`, `attempt_answers` |

`docs/MODULE_MAP.md` expands this into the exact file list per module, for the discussion.

---

## 2. Architecture

```
┌──────────────────────────────┐        HTTPS / JSON         ┌──────────────────────────────┐
│  Android app (Kotlin)        │  ────────────────────────►  │  Laravel REST API            │
│                              │                             │                              │
│  Compose UI (Material 3)     │  Authorization: Bearer JWT  │  routes/api.php              │
│        ▲                     │                             │   → jwt middleware           │
│  ViewModel + StateFlow       │                             │   → role middleware          │
│        ▲                     │                             │   → Controller               │
│  Repository                  │                             │      → Service               │
│    ├── Retrofit (network)    │                             │      → Eloquent model        │
│    └── Room (offline cache)  │                             │                              │
│  DataStore (session token)   │                             │  SQLite / MySQL              │
└──────────────────────────────┘                             └──────────────────────────────┘
```

**App layers**

* `data/remote` — Retrofit interface, OkHttp client, `AuthInterceptor` that attaches the JWT, and the `dto` package with one `@Serializable` class per JSON body.
* `data/local` — Room database with three entities: cached courses, cached quizzes (the offline screens) and `saved_answers` (in-progress quiz progress).
* `data/repository` — one repository per area; every call returns `ApiResult<T>` so a failure becomes a readable message instead of an exception.
* `data/session` — `SessionStore` on DataStore, the single source of the token and the signed-in role.
* `ui/` — one package per feature, each with a `ViewModel` holding a `StateFlow<UiState>` and Compose screens that only render that state.

**Backend layers**

* `routes/api.php` — the whole API surface, grouped by module.
* `app/Http/Middleware/AuthenticateJwt` — verifies the HS256 token and logs the user in for the request.
* `app/Http/Middleware/EnsureRole` — `role:instructor,admin` style authorization.
* `app/Http/Controllers/Api/*` — thin controllers: validate, authorize, delegate.
* `app/Services/AttemptService` — opening an attempt, freezing question and option order, saving answers.
* `app/Services/GradingService` — grading, results, leaderboard, analytics, CSV.
* `app/Models/*` — the eight Eloquent models with their relationships and casts.

**Key design decisions**

1. **The server owns the clock.** `expires_at` is written when the attempt starts, and the app counts down to that timestamp. Every answer save checks the deadline, so changing the phone clock or killing the app gives no extra time.
2. **Question and option order are frozen per attempt** in `attempt_answers.position` and `attempt_answers.option_order`, so a refresh, a crash or an offline period shows the same quiz.
3. **Answers are written to Room before the network call**, so a dropped connection never loses a tap; the row is marked synced only after the API accepts it.
4. **Grading is idempotent**: a double submit or a late auto-submit cannot change a score twice.
5. **Editing is locked once a student has attempted a quiz** (questions and the time limit), which keeps results fair.

---

## 3. Backend setup (Laravel)

Requirements: **PHP 8.2+** with the `pdo_sqlite`, `mbstring`, `openssl` and `zip` extensions, and **Composer 2**.

```bash
cd backend

composer install
cp .env.example .env

# 1) application key
php artisan key:generate

# 2) JWT secret (any long random string; never commit it)
php -r "echo bin2hex(random_bytes(32)), PHP_EOL;"
# paste the output into .env as JWT_SECRET=...

# 3) database file + tables + demo data
touch database/quizmaster.sqlite
php artisan migrate --seed

# 4) run the API on port 8000
php artisan serve
```

The API is then at `http://localhost:8000/api`. `GET http://localhost:8000/` returns a small JSON banner so you can confirm the server is up.

**Demo accounts** (created by the seeder, all with password `Password123!`):

| Role | Email |
|------|-------|
| Admin | `admin@quizmaster.test` |
| Instructor (CS303) | `dr.hassan@quizmaster.test` |
| Instructor (CS301) | `dr.mona@quizmaster.test` |
| Students | `khaled@student.test`, `sara@student.test`, `omar@student.test`, `nour@student.test`, `youssef@student.test`, `mariam@student.test` |

Join codes in the demo data: **MOB303** (CS303) and **OPS301** (CS301).

**Using MySQL instead of SQLite** — set these in `.env` and run `php artisan migrate --seed` again:

```
DB_CONNECTION=mysql
DB_HOST=127.0.0.1
DB_PORT=3306
DB_DATABASE=quizmaster
DB_USERNAME=root
DB_PASSWORD=
```

**Run the API test suite**

```bash
cd backend
php artisan test          # or: ./vendor/bin/phpunit
```

---

## 4. Android setup (Android Studio)

Requirements: **Android Studio Ladybug or newer**, **JDK 17** (bundled with Studio), an emulator or a phone with **Android 8.0 (API 26)** or newer.

1. Open **Android Studio → File → Open** and select the `android/` folder (not the repository root).
2. Let Gradle sync. It downloads AGP 8.7.3, Kotlin 2.0.21, Compose BOM 2024.10.01, Room, Retrofit and DataStore.
3. Start the backend first (`php artisan serve`), then run the app.

**The API address** is set in `android/app/build.gradle.kts`:

```kotlin
buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8000/api/\"")
```

* `10.0.2.2` is how the **emulator** reaches the host machine — keep it for the emulator.
* For a **physical device** on the same Wi-Fi, replace it with your laptop's LAN IP, e.g. `"http://192.168.1.20:8000/api/"`, and start the server with `php artisan serve --host=0.0.0.0`.
* Plain HTTP is allowed only for `10.0.2.2`, `localhost` and `127.0.0.1` (see `res/xml/network_security_config.xml`). A hosted backend should use HTTPS.

**Gradle wrapper note.** The repository ships `gradle/wrapper/gradle-wrapper.properties` but not the `gradle-wrapper.jar`, because a binary jar cannot be reviewed in a pull request. Android Studio regenerates it automatically on the first sync (it also offers *"Gradle wrapper … create"*). If you prefer the command line:

```bash
cd android
gradle wrapper --gradle-version 8.9   # needs a local Gradle install once
./gradlew assembleDebug
```

---

## 5. The database

`backend/database/schema.sql` is the standalone SQL script required by the project sheet: **8 tables**, primary keys, foreign keys with `ON DELETE` behaviour, `UNIQUE` and `CHECK`-style constraints, plus sample data (9 users, 2 courses, 4 quizzes, 21 questions, 70 options, 10 attempts, 66 answers).

```bash
sqlite3 quizmaster.sqlite < backend/database/schema.sql
sqlite3 quizmaster.sqlite "SELECT name FROM sqlite_master WHERE type='table';"
```

It produces exactly the same schema as `php artisan migrate`, so either route works. The ERD and a column-by-column reference are in `docs/ERD.md`.

Tables: `users`, `courses`, `enrollments`, `quizzes`, `questions`, `options`, `attempts`, `attempt_answers`.

---

## 6. API overview

Full request/response examples: `docs/API.md`.

```
POST   /api/auth/register                 POST   /api/auth/login
POST   /api/auth/logout                   GET    /api/users/me
PUT    /api/users/me

GET    /api/courses/mine                  POST   /api/courses/join
GET    /api/courses                       POST   /api/courses
GET    /api/courses/{id}                  GET    /api/courses/{id}/students
GET    /api/courses/{id}/quizzes

GET    /api/quizzes                       POST   /api/quizzes
GET    /api/quizzes/{id}                  PUT    /api/quizzes/{id}
DELETE /api/quizzes/{id}                  POST   /api/quizzes/{id}/publish
GET    /api/quizzes/{id}/questions        POST   /api/quizzes/{id}/questions
PUT    /api/quizzes/{id}/questions/{qid}  DELETE /api/quizzes/{id}/questions/{qid}

GET    /api/quizzes/{id}/start            GET    /api/attempts/{id}
POST   /api/attempts/{id}/answers         POST   /api/attempts/{id}/submit
GET    /api/attempts/mine                 GET    /api/attempts/{id}/result
GET    /api/quizzes/{id}/leaderboard

GET    /api/quizzes/{id}/analytics        GET    /api/quizzes/{id}/analytics/export

GET    /api/admin/users                   PUT    /api/admin/users/{id}/role
GET    /api/admin/courses                 GET    /api/admin/stats
```

Every route except `register` and `login` needs `Authorization: Bearer <token>`.

---

## 7. Screens (15 destinations, 8+ required)

Splash · Login · Register · My courses · Join course · Course quizzes · **Quiz** · Result · Answer review · History · Leaderboard · Question bank · New/Edit quiz · Analytics · Profile.

Each data screen has explicit **loading**, **empty** and **error** states (`ui/components/StateViews.kt`), and the course/quiz lists keep working offline from Room.

---

## 8. Push this to your own GitHub repository

Nothing in this folder is a git repository yet, and there are no secrets in it: `.env` is ignored, only `.env.example` is tracked, and the JWT secret is generated per machine.

```bash
cd QuizMaster

git init
git add .
git commit -m "QuizMaster: Kotlin/Compose app, Laravel API, database schema and docs"

# create an EMPTY repository on github.com first (no README, no .gitignore)
git branch -M main
git remote add origin https://github.com/<your-username>/<repo-name>.git
git push -u origin main
```

Before the first commit, check that nothing private is staged:

```bash
git status --short
git ls-files | grep -E "\.env$|local\.properties|\.sqlite$"   # should print nothing
```

If you use an SSH key instead of HTTPS, the remote looks like `git@github.com:<your-username>/<repo-name>.git`.

**Commit rhythm for the discussion.** The project sheet asks for regular weekly commits, made by the member who wrote the code. One practical way to do it without rewriting history: commit your own module as its own series of commits, for example

```bash
git add backend/app/Services/AttemptService.php backend/app/Http/Controllers/Api/AttemptController.php
git commit -m "Module 3: quiz engine - start attempt, save answers, submit"
```

---

## 9. What was verified

Everything in the table below was actually executed while building this project. Details and the full results are in `docs/TEST_REPORT.md`.

| Area | Status |
|------|--------|
| Backend dependencies install, app boots (Laravel 13.46, PHP 8.3) | ✅ ran |
| Migrations + seeder on SQLite | ✅ ran |
| `backend/database/schema.sql` loads into an empty database and produces the same schema as the migrations | ✅ ran |
| API smoke test: 43 checks over auth, enrollment, quiz engine, grading, leaderboard, analytics, CSV, admin, RBAC | ✅ ran (all passed) |
| PHPUnit suite: 18 tests / 84 assertions | ✅ ran (all passed) |
| Android app compiled and run on an emulator | ❌ not run — no Android SDK or emulator in this environment |

The Android code was written against the exact JSON the API returns (verified from the live responses above) and checked for import resolution, duplicate declarations and state/field consistency, but it has **not** been compiled or executed. Run it in Android Studio before the discussion; anything that needs adjusting will be a compile error, not a silent behaviour change.

---

## 10. Academic integrity

The project sheet allows libraries and AI tools as helpers, but the student must understand every line. Before the discussion, walk through each module's files in `docs/MODULE_MAP.md` and be ready to explain: why the timer uses `expires_at` from the server, why `attempt_answers` stores `option_order`, why the JWT middleware re-reads the role from the database, and how the tie-break in `GradingService::rankComparator` orders two equal scores.
