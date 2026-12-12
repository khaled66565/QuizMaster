<?php

namespace Tests\Feature;

use App\Models\Attempt;
use App\Models\AttemptAnswer;
use App\Models\Course;
use App\Models\Option;
use App\Models\Question;
use App\Models\Quiz;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Carbon;
use Tests\TestCase;

/** Modules 1 to 4: join by code, start a quiz, answer, submit, result. */
class QuizEngineTest extends TestCase
{
    use RefreshDatabase;

    private User $instructor;
    private User $student;
    private Quiz $quiz;

    protected function setUp(): void
    {
        parent::setUp();

        $this->instructor = User::create([
            'name' => 'Dr. Hassan', 'email' => 'hassan@example.test',
            'password' => 'Password123!', 'role' => 'instructor',
        ]);

        $this->student = User::create([
            'name' => 'Khaled', 'email' => 'khaled@example.test',
            'password' => 'Password123!', 'role' => 'student',
        ]);

        $course = Course::create([
            'instructor_id' => $this->instructor->id,
            'title' => 'Mobile Application Programming',
            'code' => 'CS303',
            'join_code' => 'MOB303',
            'is_active' => true,
        ]);

        $this->quiz = Quiz::create([
            'course_id' => $course->id,
            'created_by' => $this->instructor->id,
            'title' => 'Kotlin basics',
            'time_limit_minutes' => 10,
            'max_attempts' => 1,
            'shuffle_questions' => true,
            'shuffle_options' => true,
            'is_published' => true,
        ]);

        $this->addQuestion($this->quiz, 'Which keyword declares a read-only variable?', ['val' => true, 'var' => false]);
        $this->addQuestion($this->quiz, 'Room is a persistence library.', ['True' => true, 'False' => false]);
    }

    public function test_a_student_joins_a_course_with_the_code(): void
    {
        $token = $this->token($this->student);

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/courses/join', ['code' => 'MOB303'])
            ->assertCreated()
            ->assertJsonPath('course.code', 'CS303');

        // Joining twice is not an error, it just reports that you are already in.
        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/courses/join', ['code' => 'MOB303'])
            ->assertOk()
            ->assertJsonPath('already_joined', true);

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/courses/join', ['code' => 'NOPE12'])
            ->assertStatus(422);
    }

    public function test_the_full_attempt_flow_scores_the_attempt_on_the_server(): void
    {
        $token = $this->token($this->student);
        $this->joinCourse($token);

        $state = $this->withHeader('Authorization', 'Bearer '.$token)
            ->getJson('/api/quizzes/'.$this->quiz->id.'/start')
            ->assertOk()
            ->json();

        $this->assertCount(2, $state['questions']);
        $this->assertSame(2, $state['attempt']['question_count']);
        $this->assertSame(2, $state['attempt']['total_points']);

        $attemptId = $state['attempt']['id'];
        $firstQuestion = $state['questions'][0];

        // Answer the first question correctly and leave the second unanswered.
        $correctOptionId = Option::where('question_id', $firstQuestion['question_id'])
            ->where('is_correct', true)
            ->value('id');

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/attempts/'.$attemptId.'/answers', [
                'question_id' => $firstQuestion['question_id'],
                'option_id' => $correctOptionId,
            ])
            ->assertOk();

        $result = $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/attempts/'.$attemptId.'/submit')
            ->assertOk()
            ->json('result');

        $this->assertSame(1, $result['attempt']['score']);
        $this->assertSame(2, $result['attempt']['total_points']);
        $this->assertEquals(50.0, $result['attempt']['percentage']);
        $this->assertSame(1, $result['attempt']['correct_count']);
        $this->assertSame(1, $result['attempt']['unanswered_count']);

        // The second attempt is refused because max_attempts is 1.
        $this->withHeader('Authorization', 'Bearer '.$token)
            ->getJson('/api/quizzes/'.$this->quiz->id.'/start')
            ->assertStatus(422);
    }

    public function test_an_answer_to_another_quiz_question_is_rejected(): void
    {
        $token = $this->token($this->student);
        $this->joinCourse($token);

        $attemptId = $this->withHeader('Authorization', 'Bearer '.$token)
            ->getJson('/api/quizzes/'.$this->quiz->id.'/start')
            ->json('attempt.id');

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/attempts/'.$attemptId.'/answers', [
                'question_id' => 999999,
                'option_id' => 1,
            ])
            ->assertStatus(422);
    }

    public function test_the_attempt_is_closed_automatically_when_the_time_runs_out(): void
    {
        $token = $this->token($this->student);
        $this->joinCourse($token);

        $state = $this->withHeader('Authorization', 'Bearer '.$token)
            ->getJson('/api/quizzes/'.$this->quiz->id.'/start')
            ->json();

        $attemptId = $state['attempt']['id'];
        $questionId = $state['questions'][0]['question_id'];
        $optionId = $state['questions'][0]['options'][0]['id'];

        // Move the clock past the deadline: the next request must close it.
        Carbon::setTestNow(Carbon::now()->addMinutes(11));

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/attempts/'.$attemptId.'/answers', [
                'question_id' => $questionId,
                'option_id' => $optionId,
            ])
            ->assertStatus(409)
            ->assertJsonPath('error', 'time_up');

        $attempt = Attempt::findOrFail($attemptId);
        $this->assertSame(Attempt::STATUS_SUBMITTED, $attempt->status);
        $this->assertTrue($attempt->auto_submitted);

        Carbon::setTestNow();
    }

    public function test_two_attempts_are_allowed_when_the_quiz_configures_them(): void
    {
        $this->quiz->update(['max_attempts' => 2]);

        $token = $this->token($this->student);
        $this->joinCourse($token);

        $first = $this->withHeader('Authorization', 'Bearer '.$token)
            ->getJson('/api/quizzes/'.$this->quiz->id.'/start')
            ->json('attempt.id');

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/attempts/'.$first.'/submit')
            ->assertOk();

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->getJson('/api/quizzes/'.$this->quiz->id.'/start')
            ->assertOk();
    }

    public function test_the_question_bank_rejects_a_question_without_exactly_one_correct_option(): void
    {
        $token = $this->token($this->instructor);

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/quizzes/'.$this->quiz->id.'/questions', [
                'type' => 'mcq',
                'text' => 'Broken question with two correct answers',
                'options' => [
                    ['text' => 'A', 'is_correct' => true],
                    ['text' => 'B', 'is_correct' => true],
                ],
            ])
            ->assertStatus(422)
            ->assertJsonValidationErrors('options');
    }

    public function test_an_instructor_cannot_edit_a_quiz_they_do_not_own(): void
    {
        $other = User::create([
            'name' => 'Dr. Other', 'email' => 'other@example.test',
            'password' => 'Password123!', 'role' => 'instructor',
        ]);

        $token = $this->token($other);

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/quizzes/'.$this->quiz->id.'/publish')
            ->assertForbidden();
    }

    private function addQuestion(Quiz $quiz, string $text, array $options): void
    {
        $question = Question::create([
            'quiz_id' => $quiz->id,
            'type' => count($options) === 2 ? 'true_false' : 'mcq',
            'text' => $text,
            'points' => 1,
            'position' => $quiz->questions()->count(),
        ]);

        $position = 0;
        foreach ($options as $optionText => $isCorrect) {
            Option::create([
                'question_id' => $question->id,
                'text' => $optionText,
                'is_correct' => $isCorrect,
                'position' => $position++,
            ]);
        }
    }

    private function token(User $user): string
    {
        return $this->postJson('/api/auth/login', [
            'email' => $user->email, 'password' => 'Password123!',
        ])->json('token');
    }

    private function joinCourse(string $token): void
    {
        $this->withHeader('Authorization', 'Bearer '.$token)
            ->postJson('/api/courses/join', ['code' => 'MOB303'])
            ->assertCreated();
    }
}
