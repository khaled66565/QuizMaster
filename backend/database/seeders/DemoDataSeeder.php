<?php

namespace Database\Seeders;

use App\Models\Attempt;
use App\Models\AttemptAnswer;
use App\Models\Course;
use App\Models\Enrollment;
use App\Models\Option;
use App\Models\Question;
use App\Models\Quiz;
use App\Models\User;
use App\Services\GradingService;
use Illuminate\Database\Seeder;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\Hash;

/**
 * Demo data so every screen of the app has something to show on first run.
 *
 * Every demo account uses the same password: Password123!
 */
class DemoDataSeeder extends Seeder
{
    public function run(): void
    {
        $password = Hash::make('Password123!');

        $admin = User::create([
            'name' => 'System Admin', 'email' => 'admin@quizmaster.test',
            'password' => $password, 'role' => User::ROLE_ADMIN,
        ]);

        $hassan = User::create([
            'name' => 'Dr. Hassan Kamel', 'email' => 'dr.hassan@quizmaster.test',
            'password' => $password, 'role' => User::ROLE_INSTRUCTOR,
        ]);

        $mona = User::create([
            'name' => 'Dr. Mona Saleh', 'email' => 'dr.mona@quizmaster.test',
            'password' => $password, 'role' => User::ROLE_INSTRUCTOR,
        ]);

        $students = collect([
            ['Khaled Mahmoud', 'khaled@student.test'],
            ['Sara Adel', 'sara@student.test'],
            ['Omar Tarek', 'omar@student.test'],
            ['Nour Hassan', 'nour@student.test'],
            ['Youssef Samir', 'youssef@student.test'],
            ['Mariam Fathy', 'mariam@student.test'],
        ])->map(fn ($row) => User::create([
            'name' => $row[0], 'email' => $row[1], 'password' => $password, 'role' => User::ROLE_STUDENT,
        ]));

        $cs303 = Course::create([
            'instructor_id' => $hassan->id,
            'title'         => 'Mobile Application Programming',
            'code'          => 'CS303',
            'description'   => 'Android with Kotlin and Jetpack Compose, MVVM, Retrofit, Room and a REST backend.',
            'join_code'     => 'MOB303',
            'is_active'     => true,
        ]);

        $cs301 = Course::create([
            'instructor_id' => $mona->id,
            'title'         => 'Operating Systems',
            'code'          => 'CS301',
            'description'   => 'Linux users, groups, permissions and shell commands.',
            'join_code'     => 'OPS301',
            'is_active'     => true,
        ]);

        foreach ($students as $student) {
            foreach ([$cs303, $cs301] as $course) {
                Enrollment::create([
                    'course_id' => $course->id,
                    'user_id'   => $student->id,
                    'joined_at' => Carbon::now()->subDays(12),
                ]);
            }
        }

        // --- CS303 quizzes -------------------------------------------------
        $basics = Quiz::create([
            'course_id' => $cs303->id, 'created_by' => $hassan->id,
            'title' => 'Kotlin & Compose Basics',
            'description' => 'Variables, null safety, composables and state.',
            'time_limit_minutes' => 10, 'max_attempts' => 1,
            'start_at' => Carbon::now()->subDays(2), 'end_at' => Carbon::now()->addDays(5),
            'shuffle_questions' => true, 'shuffle_options' => true, 'is_published' => true,
        ]);

        $this->addQuestion($basics, 'mcq', 'Which keyword declares a read-only variable in Kotlin?',
            [['val', true], ['var', false], ['let', false], ['const', false]], 1);
        $this->addQuestion($basics, 'true_false', 'Kotlin distinguishes nullable types (String?) from non-nullable types (String).',
            [['True', true], ['False', false]], 1);
        $this->addQuestion($basics, 'mcq', 'Which annotation marks a function that builds UI in Jetpack Compose?',
            [['@Composable', true], ['@Preview', false], ['@UiBuilder', false], ['@Compose', false]], 1);
        $this->addQuestion($basics, 'mcq', 'What does rememberSaveable keep across configuration changes?',
            [['UI state that must survive rotation', true], ['Only database rows', false], ['The Activity instance', false], ['The ViewModel', false]], 1);
        $this->addQuestion($basics, 'true_false', 'In Compose, a composable function must not modify state directly while it is being composed.',
            [['True', true], ['False', false]], 1);
        $this->addQuestion($basics, 'mcq', 'Which operator safely calls a member on a nullable reference?',
            [['?.', true], ['!!', false], [':?', false], ['::', false]], 1);
        $this->addQuestion($basics, 'mcq', 'Which state holder triggers recomposition when its value changes?',
            [['MutableState', true], ['MutableList', false], ['Bundle', false], ['Intent', false]], 1);
        $this->addQuestion($basics, 'true_false', 'Material 3 is available through the androidx.compose.material3 package.',
            [['True', true], ['False', false]], 1);

        $networking = Quiz::create([
            'course_id' => $cs303->id, 'created_by' => $hassan->id,
            'title' => 'Room, Retrofit & Coroutines',
            'description' => 'Local cache, REST calls and background work.',
            'time_limit_minutes' => 12, 'max_attempts' => 2,
            'start_at' => Carbon::now()->subDay(), 'end_at' => Carbon::now()->addDays(7),
            'shuffle_questions' => true, 'shuffle_options' => true, 'is_published' => true,
        ]);

        $this->addQuestion($networking, 'mcq', 'Which Retrofit annotation declares a GET request?',
            [['@GET', true], ['@Fetch', false], ['@Request', false], ['@Query', false]], 1);
        $this->addQuestion($networking, 'mcq', 'Which Room annotation marks the class that holds the database?',
            [['@Database', true], ['@Entity', false], ['@Dao', false], ['@Repository', false]], 1);
        $this->addQuestion($networking, 'true_false', 'Network calls must run off the main thread; coroutines with Retrofit suspend functions do that for you.',
            [['True', true], ['False', false]], 1);
        $this->addQuestion($networking, 'mcq', 'Which dispatcher is right for database work in Room?',
            [['Dispatchers.IO', true], ['Dispatchers.Main', false], ['Dispatchers.Default only', false], ['No dispatcher', false]], 1);
        $this->addQuestion($networking, 'mcq', 'What is the job of an OkHttp interceptor in this project?',
            [['Add the JWT Authorization header to every request', true], ['Render the UI', false], ['Store rows in Room', false], ['Hash passwords', false]], 1);
        $this->addQuestion($networking, 'true_false', 'A DataStore is a good place to keep the session token.',
            [['True', true], ['False', false]], 1);

        $finalMock = Quiz::create([
            'course_id' => $cs303->id, 'created_by' => $hassan->id,
            'title' => 'Final Mock Exam',
            'description' => 'Not published yet - the instructor is still writing it.',
            'time_limit_minutes' => 20, 'max_attempts' => 1,
            'start_at' => Carbon::now()->addDays(10), 'end_at' => Carbon::now()->addDays(11),
            'shuffle_questions' => true, 'shuffle_options' => true, 'is_published' => false,
        ]);

        $this->addQuestion($finalMock, 'mcq', 'Which component survives configuration changes and holds UI state?',
            [['ViewModel', true], ['Activity', false], ['Fragment view', false], ['Application', false]], 2);
        $this->addQuestion($finalMock, 'true_false', 'StateFlow is a hot stream that always has a current value.',
            [['True', true], ['False', false]], 2);
        $this->addQuestion($finalMock, 'mcq', 'Which HTTP status means the request was accepted and created a resource?',
            [['201', true], ['204', false], ['302', false], ['401', false]], 2);

        // --- CS301 quiz ----------------------------------------------------
        $linux = Quiz::create([
            'course_id' => $cs301->id, 'created_by' => $mona->id,
            'title' => 'Linux Users & Permissions',
            'description' => 'useradd, usermod, chmod and the shell.',
            'time_limit_minutes' => 8, 'max_attempts' => 1,
            'start_at' => Carbon::now()->subDays(3), 'end_at' => Carbon::now()->addDays(2),
            'shuffle_questions' => true, 'shuffle_options' => true, 'is_published' => true,
        ]);

        $this->addQuestion($linux, 'mcq', 'Which option of useradd creates the home directory?',
            [['-m', true], ['-M', false], ['-d', false], ['-s', false]], 1);
        $this->addQuestion($linux, 'mcq', 'Which command changes the primary group of an existing user?',
            [['usermod -g', true], ['groupmod -g', false], ['useradd -g', false], ['chgrp -g', false]], 1);
        $this->addQuestion($linux, 'true_false', 'chmod 755 gives the owner read, write and execute.',
            [['True', true], ['False', false]], 1);
        $this->addQuestion($linux, 'mcq', 'Which command removes an empty directory?',
            [['rmdir', true], ['rm -r', false], ['rm -f', false], ['unlink', false]], 1);

        // --- Sample attempts so the leaderboard and analytics are not empty --
        $grading = app(GradingService::class);

        // Each row: student, the question indexes they got wrong, seconds used,
        // days ago, and whether they left the last question unanswered.
        $this->simulateAttempt($grading, $basics, $students[0], [], 305, 2);
        $this->simulateAttempt($grading, $basics, $students[1], [3, 6], 402, 2);
        $this->simulateAttempt($grading, $basics, $students[2], [1, 3, 5], 511, 2, true);
        $this->simulateAttempt($grading, $basics, $students[3], [6], 288, 2);
        $this->simulateAttempt($grading, $basics, $students[4], [0, 2, 4, 7], 590, 2);

        $this->simulateAttempt($grading, $networking, $students[0], [4], 430, 1);
        $this->simulateAttempt($grading, $networking, $students[2], [1, 5], 520, 1);
        $this->simulateAttempt($grading, $networking, $students[5], [], 355, 1);

        $this->simulateAttempt($grading, $linux, $students[1], [2], 210, 3);
        $this->simulateAttempt($grading, $linux, $students[3], [], 180, 3);

        $this->command?->info('Demo data ready. Admin: admin@quizmaster.test / Password123!');
        $this->command?->info('Instructor: dr.hassan@quizmaster.test, Student: khaled@student.test (same password).');
    }

    /** Adds one question with its options and returns it. */
    private function addQuestion(Quiz $quiz, string $type, string $text, array $options, int $points): Question
    {
        $question = Question::create([
            'quiz_id'  => $quiz->id,
            'type'     => $type,
            'text'     => $text,
            'points'   => $points,
            'position' => (int) $quiz->questions()->max('position') + 1,
        ]);

        foreach ($options as $index => [$optionText, $isCorrect]) {
            Option::create([
                'question_id' => $question->id,
                'text'        => $optionText,
                'is_correct'  => $isCorrect,
                'position'    => $index,
            ]);
        }

        return $question;
    }

    /**
     * Builds a finished attempt for one student. The questions whose index is
     * in $wrongIndexes are answered with a wrong option, and when $skipLast is
     * true the final question is left unanswered - that is how the demo data
     * ends up with realistic per-question correct rates.
     *
     * @param int[] $wrongIndexes
     */
    private function simulateAttempt(
        GradingService $grading,
        Quiz $quiz,
        User $student,
        array $wrongIndexes,
        int $seconds,
        int $daysAgo,
        bool $skipLast = false,
    ): Attempt {
        $questions = $quiz->questions()->with('options')->get();
        $startedAt = Carbon::now()->subDays($daysAgo)->subSeconds($seconds);

        $attempt = Attempt::create([
            'quiz_id'      => $quiz->id,
            'user_id'      => $student->id,
            'started_at'   => $startedAt,
            'expires_at'   => $startedAt->copy()->addMinutes($quiz->time_limit_minutes),
            'status'       => Attempt::STATUS_IN_PROGRESS,
            'total_points' => $questions->sum('points'),
        ]);

        foreach ($questions->values() as $index => $question) {
            $correctOption = $question->options->firstWhere('is_correct', true);
            $wrongOption = $question->options->firstWhere('is_correct', false);

            $chosen = match (true) {
                $skipLast && $index === $questions->count() - 1 => null,
                in_array($index, $wrongIndexes, true)            => $wrongOption?->id,
                default                                          => $correctOption?->id,
            };

            AttemptAnswer::create([
                'attempt_id'   => $attempt->id,
                'question_id'  => $question->id,
                'option_id'    => $chosen,
                'position'     => $index,
                'option_order' => $question->options->pluck('id')->all(),
            ]);
        }

        $grading->grade($attempt, auto: false);

        // Put the attempt back on its historical date with a realistic duration.
        $attempt->submitted_at = $startedAt->copy()->addSeconds($seconds);
        $attempt->time_taken_seconds = $seconds;
        $attempt->created_at = $startedAt;
        $attempt->updated_at = $attempt->submitted_at;
        $attempt->saveQuietly();

        return $attempt;
    }
}
