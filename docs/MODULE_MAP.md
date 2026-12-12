# Module map (for the discussion)

Every module is implemented end to end: Compose screens, Laravel endpoints, and database tables.
Use this file to find the exact files for the module you own.

---

## Module 1 — Authentication & Enrollment (team leader)

**Screens**
| Screen | File |
|--------|------|
| Splash (session check) | `android/.../ui/auth/SplashScreen.kt` |
| Login | `android/.../ui/auth/LoginScreen.kt` |
| Register (student / instructor) | `android/.../ui/auth/RegisterScreen.kt` |
| Profile (edit, change password, sign out) | `android/.../ui/profile/ProfileScreen.kt` |
| Join course by code | `android/.../ui/courses/JoinCourseScreen.kt` |
| My courses | `android/.../ui/courses/MyCoursesScreen.kt` |

**ViewModels**: `AuthViewModel.kt`, `CoursesViewModel.kt`, `ProfileViewModel.kt`
**Repositories**: `AuthRepository.kt`, `CourseRepository.kt`; session in `data/session/SessionStore.kt` (DataStore)

**API**: `POST /auth/register`, `POST /auth/login`, `POST /auth/logout`, `GET/PUT /users/me`, `POST /courses/join`, `GET /courses/mine`, `GET /courses`, `POST /courses`, `GET /courses/{id}`, `GET /courses/{id}/students`
**Backend files**: `AuthController.php`, `CourseController.php`, `AuthenticateJwt.php`, `EnsureRole.php`, `JwtService.php`
**Tables**: `users`, `courses`, `enrollments`

**Can explain**: why bcrypt (`password` cast) and not MD5; what a JWT contains and why the role is re-read from the database; how the join code avoids `0/O/1/I`; why `enrollments` has a composite unique key.

---

## Module 2 — Quiz & Question Bank

**Screens**
| Screen | File |
|--------|------|
| Course quizzes (instructor view with manage buttons) | `android/.../ui/courses/CourseDetailScreen.kt` |
| New / Edit quiz | `android/.../ui/instructor/QuizFormScreen.kt` |
| Question bank + add question dialog | `android/.../ui/instructor/QuestionBankScreen.kt` |

**ViewModels**: `InstructorViewModel.kt`, `CourseDetailViewModel.kt`
**Repository**: `QuizRepository.kt`

**API**: `GET/POST /quizzes`, `GET/PUT/DELETE /quizzes/{id}`, `POST /quizzes/{id}/publish`, `GET/POST /quizzes/{id}/questions`, `PUT/DELETE /quizzes/{id}/questions/{qid}`
**Backend files**: `QuizController.php`, `QuestionController.php`
**Tables**: `quizzes`, `questions`, `options`

**Validation to be ready to explain**
* `title` 3–150 characters, `time_limit_minutes` 1–180, `end_at` must be after `start_at`.
* Exactly one correct option per question (checked in `QuestionController::normalizeOptions`, again in `publish`).
* A `true_false` question must have exactly two options.
* Questions and the time limit are locked once a student has an attempt (`assertEditable`), so grades stay fair.

---

## Module 3 — Quiz Engine (student side)

**Screens**
| Screen | File |
|--------|------|
| Quiz screen: countdown, question navigator, submit dialog, auto-submit | `android/.../ui/quiz/QuizScreen.kt` |

**ViewModel**: `QuizViewModel.kt` (timer loop, optimistic answer save, 409 handling)
**Repository**: `AttemptRepository.kt`
**Offline**: `data/local/entity/Entities.kt` → `SavedAnswerEntity`, `data/local/dao/SavedAnswerDao.kt`, `QuizDatabase.kt`

**API**: `GET /quizzes/{id}/start`, `GET /attempts/{id}`, `POST /attempts/{id}/answers`, `POST /attempts/{id}/submit`
**Backend files**: `AttemptController.php`, `AttemptService.php`
**Tables**: `attempts`, `attempt_answers`

**Can explain**
* The deadline is `expires_at`, written on the server at start; the phone counts down to it, so changing the device clock gains nothing.
* `attempt_answers.position` and `option_order` freeze the shuffle per attempt.
* Answers go to Room first, then to the API; the row is marked `synced = 1` only after a 200.
* Auto-submit: the app calls `submit` at zero, and the server also grades any attempt touched after its deadline (409 `time_up`).

---

## Module 4 — Grading, Results & Leaderboard

**Screens**
| Screen | File |
|--------|------|
| Result | `android/.../ui/result/ResultScreen.kt` |
| Answer review | `android/.../ui/result/AnswerReviewScreen.kt` |
| History | `android/.../ui/result/HistoryScreen.kt` |
| Leaderboard | `android/.../ui/result/LeaderboardScreen.kt` |

**ViewModels**: `ResultViewModel.kt`, `HistoryViewModel.kt`, `LeaderboardViewModel.kt`
**API**: `GET /attempts/{id}/result`, `GET /attempts/mine`, `GET /quizzes/{id}/leaderboard`
**Backend files**: `ResultController.php`, `GradingService.php` (`grade`, `result`, `history`, `leaderboard`, `rankComparator`)
**Tables**: `attempts`, `attempt_answers` (scoring and ranking queries)

**Tie-break rules** (in `GradingService::rankComparator`): higher score → fewer seconds → earlier submission. The leaderboard keeps each student's **best** attempt.

---

## Module 5 — Analytics & Documentation (testing & documentation)

**Screens**
| Screen | File |
|--------|------|
| Analytics dashboard: summary, distribution bars, per-question rates, CSV preview | `android/.../ui/instructor/AnalyticsScreen.kt` |

**ViewModel**: `InstructorViewModel.kt` (`loadAnalytics`, `exportCsv`)
**Repository**: `AnalyticsRepository.kt`
**API**: `GET /quizzes/{id}/analytics`, `GET /quizzes/{id}/analytics/export`, `GET /admin/stats`
**Backend files**: `ResultController.php` (`analytics`, `exportCsv`), `GradingService.php` (`analytics`, `resultsCsv`), `AdminController.php`
**Tables**: aggregate queries over `attempts` and `attempt_answers`

**Documentation owned by this module**: `README.md`, `docs/API.md`, `docs/ERD.md`, `docs/USER_MANUAL.md`, `docs/TEST_REPORT.md`
**Tests**: `backend/tests/Feature/AuthTest.php`, `QuizEngineTest.php`, `AnalyticsTest.php`, `backend/tests/Unit/GradingMathTest.php`

---

## Architecture every member must be able to explain

```
Compose screen → ViewModel (StateFlow<UiState>) → Repository → { Retrofit → Laravel, Room cache }
                                                        ↑
                                              SessionStore (DataStore) → AuthInterceptor → Bearer JWT
```

* **MVVM**: the screen only renders `UiState`; the ViewModel owns logic and survives rotation; the repository owns data sources.
* **Why coroutines**: every Retrofit call is `suspend`, launched from `viewModelScope`, so the main thread never blocks.
* **Why Room**: the course and quiz lists and the in-progress answers must survive a dead network or a killed app.
* **Why DataStore**: the token must outlive the process; it is read by the OkHttp interceptor on every request.
