# User manual

Three kinds of account: **student**, **instructor**, **admin**. The same app shows different actions
depending on the role stored with the session.

---

## 1. First run

1. Start the backend: `cd backend && php artisan serve`.
2. Run the app from Android Studio on an emulator (the API address `10.0.2.2:8000` already points at your laptop).
3. The splash screen checks for a saved session and takes you to **Login** the first time.

Demo accounts (password `Password123!` for all):

| Role | Email |
|------|-------|
| Student | `khaled@student.test` |
| Instructor | `dr.hassan@quizmaster.test` |
| Admin | `admin@quizmaster.test` |

---

## 2. Student

### Join a course
1. **My courses → +** (top bar) opens **Join a course**.
2. Type the 6-character code your instructor gives you (demo: `MOB303`).
3. **Join**. The course appears in **My courses** and stays there offline.

### Take a quiz
1. Open the course → the quiz card shows the time limit, the number of questions and how many attempts are left.
2. **Start quiz** (or **Continue** if an attempt is already open).
3. The bar at the top counts down. It turns amber under two minutes and red under thirty seconds.
4. Tap an option to answer. The number strip under the question shows which questions are answered (filled) and which are not.
5. Use **Previous / Next** or tap a number to move around.
6. **Submit** on the last question opens a confirmation that tells you how many questions are still unanswered. Unanswered questions score zero.
7. If the timer reaches zero, the app submits for you; the result screen says so.

**If the app closes or the network drops:** the quiz reopens with the same questions in the same order and your answers already selected. Answers you tapped offline are saved on the phone and sent when the connection returns.

### After submitting
* **Result**: score, percentage, correct / wrong / skipped, time taken.
* **Review answers**: every question with your answer next to the correct one.
* **Leaderboard**: the class ranked by score, then by the faster finish, then by the earlier submission. Your row is highlighted.
* **My results**: every attempt you have submitted, newest first. Tap one to reopen its result.

### Profile
Tap **Profile** in the top bar to change your name or email, change your password (needs the current one), or sign out.

---

## 3. Instructor

### Create a course
1. **My courses → +** opens **New course**.
2. Enter a title, a short code (`CS303`) and an optional description.
3. The server generates a 6-character **join code**; it is shown on the course screen. Give it to the class.

### Create a quiz
1. Open the course → **+** in the top bar → **New quiz**.
2. Fill in the title, the time limit in minutes, the number of attempts allowed, and optionally the opening and closing dates (`2026-12-20 10:00`).
3. **Create quiz** takes you to the question bank.

### Add questions
1. **+** in the question bank opens the question dialog.
2. Choose **Multiple choice** or **True / False**.
3. Write the question, set the points, fill 2–4 options and tap the circle next to the correct one.
4. **Add**. Repeat. The header counts questions and total points.

Exactly one option must be correct; the server rejects anything else.

### Publish
Tap the paper-plane icon. Publishing fails if the quiz has no questions or a question has no single correct answer. Once a student has attempted the quiz, its questions and time limit are locked — create a new quiz instead.

### Analytics
Open a quiz → **Stats**:
* attempts, average, highest, lowest, average time, how many attempts were auto-submitted;
* a score distribution chart in five bands;
* per-question correct rate, and how many students picked each option (the correct one is marked `OK`).

**Export CSV** shows a preview of the file that `GET /api/quizzes/{id}/analytics/export` serves.

---

## 4. Admin

Sign in with an admin account and open **Profile**: the *Platform statistics* card shows students,
instructors, courses, quizzes, attempts and the average score. The admin API also lists users and courses
and can change a role (`PUT /api/admin/users/{id}/role`); those endpoints are documented in `docs/API.md`
and are exercised by the smoke test.

---

## 5. Common problems

| Symptom | Cause and fix |
|---------|---------------|
| "Cannot reach the server" on every screen | The backend is not running, or the address is wrong. Start `php artisan serve`; for a physical phone change `API_BASE_URL` in `app/build.gradle.kts` to your laptop's LAN IP and run `php artisan serve --host=0.0.0.0`. |
| Login fails with "The email or password is incorrect." | Wrong password, or you registered with a different email. Demo password is `Password123!`. |
| "No course matches that code" | Codes are 6 characters, upper case. Check the code on the instructor's course screen. |
| "You have used all 1 attempt(s) for this quiz" | The quiz allows a single attempt. Open **My results** to review it. |
| Quiz says "This quiz has not opened yet" | The instructor set a future opening date. |
| Answers stop saving | The network dropped; they are stored on the phone. Reopen the quiz when you are back online. |
| The timer shows a different time than your watch | The timer follows the server, which is the authority. A phone clock that is off does not matter. |
