<?php

namespace Tests\Feature;

use App\Models\Attempt;
use App\Models\AttemptAnswer;
use App\Models\Course;
use App\Models\Option;
use App\Models\Question;
use App\Models\Quiz;
use App\Models\User;
use App\Services\GradingService;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

/** Modules 4 and 5: leaderboard tie-break rules, analytics numbers, CSV export. */
class AnalyticsTest extends TestCase
{
    use RefreshDatabase;

    private function makeQuiz(): Quiz
    {
        $instructor = User::create([
            'name' => 'Dr. Mona', 'email' => 'mona@example.test',
            'password' => 'Password123!', 'role' => 'instructor',
        ]);

        $course = Course::create([
            'instructor_id' => $instructor->id, 'title' => 'Operating Systems',
            'code' => 'CS301', 'join_code' => 'OPS301', 'is_active' => true,
        ]);

        $quiz = Quiz::create([
            'course_id' => $course->id, 'created_by' => $instructor->id,
            'title' => 'Linux users', 'time_limit_minutes' => 5,
            'max_attempts' => 1, 'is_published' => true,
        ]);

        $question = Question::create([
            'quiz_id' => $quiz->id, 'type' => 'mcq',
            'text' => 'Which flag creates the home directory?',
            'points' => 2, 'position' => 0,
        ]);

        Option::create(['question_id' => $question->id, 'text' => '-m', 'is_correct' => true, 'position' => 0]);
        Option::create(['question_id' => $question->id, 'text' => '-M', 'is_correct' => false, 'position' => 1]);

        return $quiz;
    }

    private function attemptFor(Quiz $quiz, string $name, string $email, bool $correct, int $seconds): Attempt
    {
        $student = User::create([
            'name' => $name, 'email' => $email,
            'password' => 'Password123!', 'role' => 'student',
        ]);

        $attempt = Attempt::create([
            'quiz_id' => $quiz->id, 'user_id' => $student->id,
            'started_at' => now()->subSeconds($seconds),
            'expires_at' => now()->addMinutes(5),
            'status' => Attempt::STATUS_IN_PROGRESS,
            'total_points' => 2,
        ]);

        $question = $quiz->questions()->firstOrFail();
        $option = $question->options()->where('is_correct', $correct)->firstOrFail();

        AttemptAnswer::create([
            'attempt_id' => $attempt->id, 'question_id' => $question->id,
            'option_id' => $option->id, 'position' => 0,
            'option_order' => $question->options()->pluck('id')->all(),
        ]);

        app(GradingService::class)->grade($attempt);

        $attempt->refresh();
        $attempt->time_taken_seconds = $seconds;
        $attempt->submitted_at = now()->subMinutes(1);
        $attempt->save();

        return $attempt;
    }

    private function instructorToken(): string
    {
        $instructor = User::where('role', 'instructor')->firstOrFail();

        return $this->postJson('/api/auth/login', [
            'email' => $instructor->email, 'password' => 'Password123!',
        ])->json('token');
    }

    public function test_leaderboard_ranks_by_score_then_by_time(): void
    {
        $quiz = $this->makeQuiz();
        $this->attemptFor($quiz, 'Fast Wrong', 'fast.wrong@example.test', false, 30);
        $this->attemptFor($quiz, 'Slow Right', 'slow.right@example.test', true, 240);
        $this->attemptFor($quiz, 'Fast Right', 'fast.right@example.test', true, 60);

        $rows = $this->withHeader('Authorization', 'Bearer '.$this->instructorToken())
            ->getJson('/api/quizzes/'.$quiz->id.'/leaderboard')
            ->assertOk()
            ->json('leaderboard');

        $this->assertSame('Fast Right', $rows[0]['student_name']);
        $this->assertSame('Slow Right', $rows[1]['student_name']);
        $this->assertSame('Fast Wrong', $rows[2]['student_name']);
        $this->assertSame(1, $rows[0]['rank']);
    }

    public function test_analytics_returns_average_highest_lowest_and_per_question_rate(): void
    {
        $quiz = $this->makeQuiz();
        $this->attemptFor($quiz, 'One', 'one@example.test', true, 100);
        $this->attemptFor($quiz, 'Two', 'two@example.test', false, 120);

        $payload = $this->withHeader('Authorization', 'Bearer '.$this->instructorToken())
            ->getJson('/api/quizzes/'.$quiz->id.'/analytics')
            ->assertOk()
            ->json();

        $this->assertSame(2, $payload['summary']['attempt_count']);
        $this->assertEquals(50.0, $payload['summary']['average_percentage']);
        $this->assertEquals(100.0, $payload['summary']['highest_percentage']);
        $this->assertEquals(0.0, $payload['summary']['lowest_percentage']);
        $this->assertSame(2, $payload['questions'][0]['answered_count']);
        $this->assertSame(1, $payload['questions'][0]['correct_count']);
        $this->assertEquals(50.0, $payload['questions'][0]['correct_rate']);
        $this->assertCount(5, $payload['distribution']);
    }

    public function test_the_csv_export_contains_one_row_per_attempt(): void
    {
        $quiz = $this->makeQuiz();
        $this->attemptFor($quiz, 'One', 'one@example.test', true, 100);
        $this->attemptFor($quiz, 'Two', 'two@example.test', false, 120);

        $response = $this->withHeader('Authorization', 'Bearer '.$this->instructorToken())
            ->get('/api/quizzes/'.$quiz->id.'/analytics/export');

        $response->assertOk();
        $this->assertStringContainsString('text/csv', $response->headers->get('Content-Type'));

        $lines = array_values(array_filter(explode("\n", trim($response->getContent()))));
        $this->assertCount(3, $lines); // header + 2 attempts
        $this->assertStringContainsString('student_name', $lines[0]);
    }
}
