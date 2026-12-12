<?php

namespace App\Services;

use App\Models\Attempt;
use App\Models\AttemptAnswer;
use App\Models\Quiz;
use App\Models\User;
use Illuminate\Support\Carbon;
use Illuminate\Support\Collection;

/**
 * Modules 4 and 5 - grading, results, leaderboard and analytics.
 *
 * Every number the student or the instructor sees is computed here on the
 * server: the phone only renders it. Grading is idempotent, so a double submit
 * or a late auto-submit cannot change a score twice.
 */
class GradingService
{
    /**
     * Grade an attempt and mark it submitted.
     *
     * @param bool $auto true when the server closes the attempt because the
     *                   deadline passed (the app's timer hit zero, or the
     *                   student came back after time was up).
     */
    public function grade(Attempt $attempt, bool $auto = false): Attempt
    {
        if (! $attempt->isInProgress()) {
            return $attempt;
        }

        $attempt->load('answers.question.options', 'quiz');

        $score = 0;
        $totalPoints = 0;

        foreach ($attempt->answers as $answer) {
            $question = $answer->question;
            $totalPoints += $question->points;

            $chosen = $answer->option_id
                ? $question->options->firstWhere('id', $answer->option_id)
                : null;

            $isCorrect = $chosen !== null && $chosen->is_correct;

            $answer->is_correct = $isCorrect;
            $answer->points_awarded = $isCorrect ? $question->points : 0;
            $answer->save();

            $score += $answer->points_awarded;
        }

        // A quiz can gain or lose questions while an attempt is open; keep the
        // attempt's own total in that case so the percentage stays meaningful.
        $totalPoints = max($totalPoints, (int) $attempt->total_points);

        $submittedAt = Carbon::now();
        $secondsUsed = (int) $attempt->started_at->diffInSeconds($submittedAt);

        // If the deadline passed, count the time the student actually had.
        if ($attempt->expires_at && $submittedAt->gt($attempt->expires_at)) {
            $secondsUsed = (int) $attempt->started_at->diffInSeconds($attempt->expires_at);
        }

        $attempt->fill([
            'score'              => $score,
            'total_points'       => $totalPoints,
            'percentage'         => $totalPoints > 0 ? round($score / $totalPoints * 100, 2) : 0.0,
            'time_taken_seconds' => max(0, $secondsUsed),
            'status'             => Attempt::STATUS_SUBMITTED,
            'submitted_at'       => $submittedAt,
            'auto_submitted'     => $auto,
        ])->save();

        return $attempt;
    }

    /** Result screen payload: summary plus a per-question review. */
    public function result(Attempt $attempt): array
    {
        $attempt->load('answers.question.options', 'answers.selectedOption', 'quiz.course', 'student');

        $review = $attempt->answers->map(function (AttemptAnswer $answer) {
            $question = $answer->question;
            $correct = $question->options->firstWhere('is_correct', true);

            return [
                'question_id'         => $question->id,
                'position'            => $answer->position,
                'type'                => $question->type,
                'text'                => $question->text,
                'points'              => $question->points,
                'points_awarded'      => $answer->points_awarded,
                'is_correct'          => (bool) $answer->is_correct,
                'answered'            => $answer->option_id !== null,
                'selected_option_id'  => $answer->option_id,
                'selected_option_text'=> $answer->selectedOption?->text,
                'correct_option_id'   => $correct?->id,
                'correct_option_text' => $correct?->text,
            ];
        })->values();

        $correctCount = $review->where('is_correct', true)->count();
        $wrongCount = $review->count() - $correctCount;
        $durationSec = ($attempt->started_at && $attempt->submitted_at)
            ? max(0, $attempt->submitted_at->getTimestamp() - $attempt->started_at->getTimestamp())
            : 0;

        return [
            'attempt_id'   => $attempt->id,
            'quiz_id'      => $attempt->quiz_id,
            'quiz_title'   => $attempt->quiz->title,
            'score'        => (float) $attempt->score,
            'total'        => (float) $attempt->total_points,
            'percent'      => (int) round((float) $attempt->percentage),
            'correct'      => $correctCount,
            'wrong'        => $wrongCount,
            'duration_sec' => $durationSec,
            'status'       => $attempt->status,
            'attempt'      => [
                'id'                 => $attempt->id,
                'quiz_id'            => $attempt->quiz_id,
                'quiz_title'         => $attempt->quiz->title,
                'course_title'       => $attempt->quiz->course->title,
                'student_name'       => $attempt->student->name,
                'status'             => $attempt->status,
                'score'              => $attempt->score,
                'total_points'       => $attempt->total_points,
                'percentage'         => (float) $attempt->percentage,
                'correct_count'      => $review->where('is_correct', true)->count(),
                'wrong_count'        => $review->where('answered', true)->where('is_correct', false)->count(),
                'unanswered_count'   => $review->where('answered', false)->count(),
                'question_count'     => $review->count(),
                'time_taken_seconds' => $attempt->time_taken_seconds,
                'auto_submitted'     => $attempt->auto_submitted,
                'submitted_at'       => optional($attempt->submitted_at)->toIso8601String(),
            ],
            'questions' => $review,
        ];
    }

    /** Personal history: newest first. */
    public function history(User $student): array
    {
        $attempts = Attempt::with('quiz.course')
            ->where('user_id', $student->id)
            ->whereIn('status', [Attempt::STATUS_SUBMITTED, Attempt::STATUS_EXPIRED])
            ->latest('submitted_at')
            ->limit(100)
            ->get();

        return $attempts->map(fn (Attempt $attempt) => [
            'attempt_id'         => $attempt->id,
            'quiz_id'            => $attempt->quiz_id,
            'quiz_title'         => $attempt->quiz->title,
            'course_title'       => $attempt->quiz->course->title,
            'score'              => (float) $attempt->score,
            'total'              => (float) $attempt->total_points,
            'total_points'       => $attempt->total_points,
            'percentage'         => (float) $attempt->percentage,
            'time_taken_seconds' => $attempt->time_taken_seconds,
            'submitted_at'       => $attempt->submitted_at ? $attempt->submitted_at->getTimestampMs() : 0,
        ])->values()->all();
    }

    /**
     * Leaderboard: best submitted attempt per student.
     *
     * Tie-break rules, applied in this order:
     *   1. higher score
     *   2. faster finish (fewer seconds)
     *   3. earlier submission
     */
    public function leaderboard(Quiz $quiz): array
    {
        $attempts = Attempt::with('student')
            ->where('quiz_id', $quiz->id)
            ->where('status', Attempt::STATUS_SUBMITTED)
            ->get();

        $best = $attempts
            ->groupBy('user_id')
            ->map(fn (Collection $group) => $group->sort($this->rankComparator())->first())
            ->values()
            ->sort($this->rankComparator())
            ->values();

        return $best->map(fn (Attempt $attempt, int $index) => [
            'rank'               => $index + 1,
            'student_id'         => $attempt->user_id,
            'student_name'       => $attempt->student->name,
            'score'              => (float) $attempt->score,
            'total'              => (float) $attempt->total_points,
            'total_points'       => $attempt->total_points,
            'percentage'         => (float) $attempt->percentage,
            'time_taken_seconds' => $attempt->time_taken_seconds,
            'submitted_at'       => $attempt->submitted_at ? $attempt->submitted_at->getTimestampMs() : 0,
            'is_me'              => false,
        ])->all();
    }

    /** Analytics dashboard payload for one quiz. */
    public function analytics(Quiz $quiz): array
    {
        $attempts = Attempt::where('quiz_id', $quiz->id)
            ->where('status', Attempt::STATUS_SUBMITTED)
            ->get();

        $percentages = $attempts->pluck('percentage')->map(fn ($value) => (float) $value);

        $summary = [
            'attempt_count'       => $attempts->count(),
            'average_percentage'  => $percentages->isEmpty() ? 0.0 : round($percentages->avg(), 2),
            'highest_percentage'  => $percentages->isEmpty() ? 0.0 : round($percentages->max(), 2),
            'lowest_percentage'   => $percentages->isEmpty() ? 0.0 : round($percentages->min(), 2),
            'average_score'       => $attempts->isEmpty() ? 0.0 : round($attempts->avg('score'), 2),
            'average_time_seconds'=> $attempts->isEmpty() ? 0 : (int) round($attempts->avg('time_taken_seconds')),
            'auto_submit_count'   => $attempts->where('auto_submitted', true)->count(),
            'question_count'      => $quiz->questions()->count(),
            'total_points'        => $quiz->totalPoints(),
        ];

        // Per-question statistics: how many students saw it, how many got it.
        $questions = $quiz->questions()->with('options')->get();
        $answers = AttemptAnswer::whereIn('attempt_id', $attempts->pluck('id'))
            ->get()
            ->groupBy('question_id');

        $perQuestion = $questions->map(function ($question) use ($answers) {
            $rows = $answers->get($question->id, collect());
            $answered = $rows->whereNotNull('option_id')->count();
            $correct = $rows->where('is_correct', true)->count();
            $optionCounts = $question->options->map(fn ($option) => [
                'option_id'    => $option->id,
                'text'         => $option->text,
                'is_correct'   => (bool) $option->is_correct,
                'picked_count' => $rows->where('option_id', $option->id)->count(),
            ])->values()->all();

            return [
                'question_id'   => $question->id,
                'text'          => $question->text,
                'type'          => $question->type,
                'points'        => $question->points,
                'answered_count'=> $answered,
                'correct_count' => $correct,
                'correct_rate'  => $answered > 0 ? round($correct / $answered * 100, 2) : 0.0,
                'options'       => $optionCounts,
            ];
        })->values()->all();

        // Distribution in five buckets for the bar chart.
        $buckets = [
            ['label' => '0-20%',   'range' => '0-20%',   'count' => 0],
            ['label' => '21-40%',  'range' => '21-40%',  'count' => 0],
            ['label' => '41-60%',  'range' => '41-60%',  'count' => 0],
            ['label' => '61-80%',  'range' => '61-80%',  'count' => 0],
            ['label' => '81-100%', 'range' => '81-100%', 'count' => 0],
        ];

        foreach ($percentages as $percentage) {
            $index = match (true) {
                $percentage <= 20 => 0,
                $percentage <= 40 => 1,
                $percentage <= 60 => 2,
                $percentage <= 80 => 3,
                default           => 4,
            };
            $buckets[$index]['count']++;
        }

        return [
            'quiz' => [
                'id'                 => $quiz->id,
                'title'              => $quiz->title,
                'course_title'       => $quiz->course->title,
                'time_limit_minutes' => $quiz->time_limit_minutes,
                'is_published'       => $quiz->is_published,
            ],
            'quiz_id'      => $quiz->id,
            'quiz_title'   => $quiz->title,
            'attempts'     => $attempts->count(),
            'avg'          => $summary['average_percentage'] ?? 0,
            'min'          => $summary['min_percentage'] ?? 0,
            'max'          => $summary['max_percentage'] ?? 0,
            ...$summary,
            'summary'      => $summary,
            'distribution' => $buckets,
            'questions'    => $perQuestion,
        ];
    }

    /** CSV export: one row per submitted attempt. */
    public function resultsCsv(Quiz $quiz): string
    {
        $attempts = Attempt::with('student')
            ->where('quiz_id', $quiz->id)
            ->where('status', Attempt::STATUS_SUBMITTED)
            ->orderByDesc('percentage')
            ->orderBy('time_taken_seconds')
            ->get();

        $rows = [['rank', 'student_id', 'student_name', 'email', 'score', 'total_points', 'percentage', 'time_taken_seconds', 'submitted_at', 'auto_submitted']];

        foreach ($attempts as $index => $attempt) {
            $rows[] = [
                $index + 1,
                $attempt->user_id,
                $attempt->student->name,
                $attempt->student->email,
                $attempt->score,
                $attempt->total_points,
                number_format((float) $attempt->percentage, 2, '.', ''),
                $attempt->time_taken_seconds,
                optional($attempt->submitted_at)->toIso8601String(),
                $attempt->auto_submitted ? 'yes' : 'no',
            ];
        }

        $handle = fopen('php://temp', 'r+');
        foreach ($rows as $row) {
            fputcsv($handle, $row);
        }
        rewind($handle);
        $csv = (string) stream_get_contents($handle);
        fclose($handle);

        return $csv;
    }

    private function rankComparator(): callable
    {
        return function (Attempt $a, Attempt $b) {
            return [$b->score, $a->time_taken_seconds, $a->submitted_at?->getTimestamp() ?? PHP_INT_MAX]
                <=> [$a->score, $b->time_taken_seconds, $b->submitted_at?->getTimestamp() ?? PHP_INT_MAX];
        };
    }
}
