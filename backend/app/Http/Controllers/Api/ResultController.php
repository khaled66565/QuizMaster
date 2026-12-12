<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Attempt;
use App\Models\Quiz;
use App\Services\GradingService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\ValidationException;

/**
 * Module 4 - result, answer review, leaderboard.
 * Module 5 - analytics dashboard and CSV export.
 */
class ResultController extends Controller
{
    public function __construct(private readonly GradingService $grading)
    {
    }

    /** GET /attempts/{attempt}/result */
    public function result(Request $request, Attempt $attempt): JsonResponse
    {
        $user = $request->user();

        $allowed = $user->isAdmin()
            || $attempt->user_id === $user->id
            || ($user->isInstructor() && $attempt->quiz->created_by === $user->id);

        abort_unless($allowed, 403, 'You cannot open this result.');

        if ($attempt->isInProgress()) {
            throw ValidationException::withMessages([
                'attempt' => 'Submit the attempt before opening its result.',
            ]);
        }

        return response()->json($this->grading->result($attempt));
    }

    /** GET /quizzes/{quiz}/leaderboard */
    public function leaderboard(Request $request, Quiz $quiz): JsonResponse
    {
        $user = $request->user();

        if ($user->isStudent()) {
            $enrolled = $quiz->course->enrollments()->where('user_id', $user->id)->exists();
            abort_unless($enrolled, 403, 'Join the course first.');
        } elseif ($user->isInstructor()) {
            abort_unless($quiz->created_by === $user->id, 403, 'You can only see your own quizzes.');
        }

        $rows = $this->grading->leaderboard($quiz);

        foreach ($rows as &$row) {
            $row['is_me'] = $row['student_id'] === $user->id;
            $row['user_name'] = $row['user_name'] ?? $row['student_name'] ?? 'Student';
            $row['duration_sec'] = $row['duration_sec'] ?? $row['time_taken_seconds'] ?? $row['duration_seconds'] ?? 0;
        }
        unset($row);

        return response()->json([
            'quiz'  => [
                'id'    => $quiz->id,
                'title' => $quiz->title,
            ],
            'tie_break_rules' => [
                'Higher score wins.',
                'On equal scores, the faster student is ranked first.',
                'If both are equal, the earlier submission is ranked first.',
            ],
            'items'       => $rows,
            'leaderboard' => $rows,
        ]);
    }

    /** GET /quizzes/{quiz}/analytics */
    public function analytics(Request $request, Quiz $quiz): JsonResponse
    {
        $this->authorizeInstructor($request->user(), $quiz);

        return response()->json($this->grading->analytics($quiz));
    }

    /** GET /quizzes/{quiz}/analytics/export - CSV download. */
    public function exportCsv(Request $request, Quiz $quiz)
    {
        $this->authorizeInstructor($request->user(), $quiz);

        $csv = $this->grading->resultsCsv($quiz);
        $filename = 'quiz-'.$quiz->id.'-results-'.now()->format('Ymd-His').'.csv';

        return response($csv, 200, [
            'Content-Type'        => 'text/csv; charset=UTF-8',
            'Content-Disposition' => 'attachment; filename="'.$filename.'"',
        ]);
    }

    private function authorizeInstructor($user, Quiz $quiz): void
    {
        if ($user->isAdmin()) {
            return;
        }

        abort_unless($user->isInstructor() && $quiz->created_by === $user->id, 403, 'You can only see analytics for your own quizzes.');
    }
}
