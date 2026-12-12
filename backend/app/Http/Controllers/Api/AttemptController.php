<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Attempt;
use App\Models\Quiz;
use App\Services\AttemptService;
use App\Services\GradingService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\ValidationException;

/**
 * Module 3 - the quiz engine endpoints used by the student's quiz screen.
 */
class AttemptController extends Controller
{
    public function __construct(
        private readonly AttemptService $attempts,
        private readonly GradingService $grading,
    ) {
    }

    /** GET /quizzes/{quiz}/start - resume or open an attempt. */
    public function start(Request $request, Quiz $quiz): JsonResponse
    {
        $attempt = $this->attempts->start($request->user(), $quiz);

        return response()->json($this->attempts->state($attempt));
    }

    /** GET /attempts/{attempt} - reload the quiz screen after a restart. */
    public function show(Request $request, Attempt $attempt): JsonResponse
    {
        $this->authorizeAttempt($request->user(), $attempt);

        return response()->json($this->attempts->state($attempt));
    }

    /** POST /attempts/{attempt}/answers  { question_id, option_id } */
    public function saveAnswer(Request $request, Attempt $attempt): JsonResponse
    {
        $this->authorizeAttempt($request->user(), $attempt);

        // Time is up: grade now and tell the app to leave the quiz screen.
        if ($attempt->isInProgress() && $attempt->secondsRemaining() <= 0) {
            $this->grading->grade($attempt, auto: true);

            return response()->json([
                'message' => 'Time is up. Your attempt was submitted automatically.',
                'error'   => 'time_up',
                'result'  => $this->grading->result($attempt->fresh()),
            ], 409);
        }

        $data = $request->validate([
            'question_id' => ['required', 'integer'],
            'option_id'   => ['nullable', 'integer'],
        ]);

        $answer = $this->attempts->saveAnswer($attempt, (int) $data['question_id'], $data['option_id']);

        return response()->json([
            'saved'              => true,
            'message'            => 'Answer saved.',
            'question_id'        => $answer->question_id,
            'selected_option_id' => $answer->option_id,
            'seconds_remaining'  => $attempt->fresh()->secondsRemaining(),
        ]);
    }

    /** POST /attempts/{attempt}/submit */
    public function submit(Request $request, Attempt $attempt): JsonResponse
    {
        $this->authorizeAttempt($request->user(), $attempt);

        $expired = $attempt->secondsRemaining() <= 0;

        $attempt = $this->grading->grade($attempt, auto: $expired);

        return response()->json(
            $this->grading->result($attempt->fresh())
        );
    }

    /** GET /attempts/mine - personal results history. */
    public function mine(Request $request): JsonResponse
    {
        return response()->json(
            $this->grading->history($request->user())
        );
    }

    private function authorizeAttempt($user, Attempt $attempt): void
    {
        if ($user->isAdmin() || $attempt->user_id === $user->id) {
            return;
        }

        // An instructor may look at attempts on their own quizzes.
        if ($user->isInstructor() && $attempt->quiz->created_by === $user->id) {
            return;
        }

        abort(403, 'You cannot open this attempt.');
    }
}
