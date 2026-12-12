<?php

namespace App\Services;

use App\Models\Attempt;
use App\Models\AttemptAnswer;
use App\Models\Option;
use App\Models\Quiz;
use App\Models\User;
use Illuminate\Support\Carbon;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\ValidationException;

/**
 * Module 3 - Quiz Engine (student side).
 *
 * Starting a quiz freezes the question order and the option order for that
 * attempt in attempt_answers, so refreshing the screen, going offline or
 * reopening the app shows exactly the same quiz. The deadline is stored on the
 * attempt (server clock) and never trusted from the phone.
 */
class AttemptService
{
    public function __construct(private readonly GradingService $grading)
    {
    }

    /**
     * Resume an open attempt, or create a new one.
     *
     * @throws ValidationException
     */
    public function start(User $student, Quiz $quiz): Attempt
    {
        $this->assertCanStart($student, $quiz);

        $open = Attempt::where('quiz_id', $quiz->id)
            ->where('user_id', $student->id)
            ->where('status', Attempt::STATUS_IN_PROGRESS)
            ->latest('id')
            ->first();

        if ($open) {
            if ($open->secondsRemaining() > 0) {
                return $open->load('answers.question.options', 'answers.selectedOption', 'quiz');
            }

            // The clock ran out while the student was away: grade what we have.
            $this->grading->grade($open, auto: true);

            throw ValidationException::withMessages([
                'attempt' => 'Your previous attempt on this quiz ended because the time limit expired. Open the result screen to review it.',
            ]);
        }

        $attempt = DB::transaction(function () use ($student, $quiz) {
            $attempt = Attempt::create([
                'quiz_id'     => $quiz->id,
                'user_id'     => $student->id,
                'started_at'  => Carbon::now(),
                'expires_at'  => Carbon::now()->addMinutes($quiz->time_limit_minutes),
                'status'      => Attempt::STATUS_IN_PROGRESS,
                'total_points'=> $quiz->totalPoints(),
            ]);

            $questions = $quiz->questions()->with('options')->get();

            if ($quiz->shuffle_questions) {
                $questions = $questions->shuffle();
            }

            $position = 0;

            foreach ($questions as $question) {
                $optionIds = $question->options->pluck('id')->all();

                if ($quiz->shuffle_options) {
                    shuffle($optionIds);
                }

                AttemptAnswer::create([
                    'attempt_id'   => $attempt->id,
                    'question_id'  => $question->id,
                    'option_id'    => null,
                    'position'     => $position++,
                    'option_order' => $optionIds,
                ]);
            }

            return $attempt;
        });

        return $attempt->load('answers.question.options', 'answers.selectedOption', 'quiz');
    }

    /**
     * Save one answer. Called on every tap, so a dropped connection only loses
     * the last tap and the app can retry.
     */
    public function saveAnswer(Attempt $attempt, int $questionId, ?int $optionId): AttemptAnswer
    {
        $this->assertOpen($attempt);

        $answer = $attempt->answers()->where('question_id', $questionId)->first();

        if (! $answer) {
            throw ValidationException::withMessages([
                'question_id' => 'That question does not belong to this attempt.',
            ]);
        }

        if ($optionId !== null) {
            $option = Option::find($optionId);

            if (! $option || $option->question_id !== $answer->question_id) {
                throw ValidationException::withMessages([
                    'option_id' => 'That option does not belong to this question.',
                ]);
            }
        }

        $answer->option_id = $optionId;
        $answer->save();

        return $answer;
    }

    /**
     * The payload the quiz screen needs: questions in the frozen order, their
     * options in the frozen order, what the student already picked, and the
     * seconds left according to the server.
     */
    public function state(Attempt $attempt): array
    {
        $attempt->load('answers.question.options', 'answers.selectedOption', 'quiz');

        $questions = $attempt->answers->map(function (AttemptAnswer $answer) {
            $order = $answer->option_order ?: $answer->question->options->pluck('id')->all();
            $options = collect($order)->map(function ($optionId) use ($answer) {
                $option = $answer->question->options->firstWhere('id', (int) $optionId);

                return $option ? [
                    'id'   => $option->id,
                    'text' => $option->text,
                ] : null;
            })->filter()->values();

            return [
                'id'            => $answer->question_id,
                'question_id'   => $answer->question_id,
                'position'      => $answer->position,
                'type'          => $answer->question->type,
                'text'          => $answer->question->text,
                'points'        => $answer->question->points,
                'options'       => $options,
                'selected_option_id' => $answer->option_id,
            ];
        })->values();

        return [
            'attempt_id'        => $attempt->id,
            'quiz_id'           => $attempt->quiz_id,
            'quiz_title'        => $attempt->quiz->title,
            'started_at'        => $attempt->started_at ? $attempt->started_at->getTimestampMs() : 0,
            'expires_at'        => $attempt->expires_at ? $attempt->expires_at->getTimestampMs() : 0,
            'ends_at'           => $attempt->expires_at ? $attempt->expires_at->getTimestampMs() : 0,
            'server_time'       => now()->getTimestampMs(),
            'seconds_remaining' => $attempt->secondsRemaining(),
            'attempt'           => [
                'id'                 => $attempt->id,
                'quiz_id'            => $attempt->quiz_id,
                'quiz_title'         => $attempt->quiz->title,
                'status'             => $attempt->status,
                'started_at'         => optional($attempt->started_at)->toIso8601String(),
                'expires_at'         => optional($attempt->expires_at)->toIso8601String(),
                'seconds_remaining'  => $attempt->secondsRemaining(),
                'total_points'       => $attempt->total_points,
                'answered_count'     => $attempt->answers->whereNotNull('option_id')->count(),
                'question_count'     => $attempt->answers->count(),
            ],
            'questions' => $questions,
        ];
    }

    public function assertOpen(Attempt $attempt): void
    {
        if (! $attempt->isInProgress()) {
            throw ValidationException::withMessages([
                'attempt' => 'This attempt is already submitted.',
            ]);
        }

        if ($attempt->secondsRemaining() <= 0) {
            throw ValidationException::withMessages([
                'attempt' => 'Time is up for this attempt. Submit it to see your result.',
            ]);
        }
    }

    /**
     * @throws ValidationException
     */
    private function assertCanStart(User $student, Quiz $quiz): void
    {
        if (! $student->isStudent()) {
            throw ValidationException::withMessages([
                'quiz' => 'Only students can take a quiz.',
            ]);
        }

        $enrolled = $quiz->course->enrollments()->where('user_id', $student->id)->exists();

        if (! $enrolled) {
            throw ValidationException::withMessages([
                'quiz' => 'Join the course first, then you can take its quizzes.',
            ]);
        }

        if (! $quiz->is_published) {
            throw ValidationException::withMessages(['quiz' => 'This quiz is not published yet.']);
        }

        if ($quiz->start_at && now()->lt($quiz->start_at)) {
            throw ValidationException::withMessages(['quiz' => 'This quiz has not opened yet.']);
        }

        if ($quiz->end_at && now()->gt($quiz->end_at)) {
            throw ValidationException::withMessages(['quiz' => 'This quiz has closed.']);
        }

        if ($quiz->questions()->count() === 0) {
            throw ValidationException::withMessages(['quiz' => 'This quiz has no questions yet.']);
        }

        $used = Attempt::where('quiz_id', $quiz->id)
            ->where('user_id', $student->id)
            ->where('status', '!=', Attempt::STATUS_IN_PROGRESS)
            ->count();

        if ($used >= $quiz->max_attempts) {
            throw ValidationException::withMessages([
                'quiz' => 'You have used all '.$quiz->max_attempts.' attempt(s) for this quiz.',
            ]);
        }
    }
}
