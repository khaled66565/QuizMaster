<?php

namespace App\Support;

use App\Models\Course;
use App\Models\Option;
use App\Models\Question;
use App\Models\Quiz;
use App\Models\User;

/**
 * One place that decides the JSON shape of each model, so every endpoint
 * returns the same field names and the Android DTOs stay stable.
 */
class ApiPresenter
{
    public static function user(User $user): array
    {
        return [
            'id'         => $user->id,
            'name'       => $user->name,
            'email'      => $user->email,
            'role'       => $user->role,
            'is_active'  => (bool) ($user->is_active ?? true),
            'created_at' => optional($user->created_at)->toIso8601String(),
        ];
    }

    public static function course(Course $course, array $extra = []): array
    {
        return array_merge([
            'id'             => $course->id,
            'title'          => $course->title,
            'code'           => $course->code,
            'description'    => $course->description,
            'join_code'      => $course->join_code,
            'is_active'      => (bool) $course->is_active,
            'instructor_id'  => $course->instructor_id,
            'instructor_name'=> $course->relationLoaded('instructor') ? $course->instructor?->name : null,
            'students_count' => $course->relationLoaded('enrollments') ? $course->enrollments->count() : null,
            'quizzes_count'  => $course->relationLoaded('quizzes') ? $course->quizzes->count() : null,
        ], $extra);
    }

    public static function quiz(Quiz $quiz, array $extra = []): array
    {
        return array_merge([
            'id'                 => $quiz->id,
            'course_id'          => $quiz->course_id,
            'course_title'       => $quiz->relationLoaded('course') ? $quiz->course?->title : null,
            'title'              => $quiz->title,
            'description'        => $quiz->description,
            'time_limit_minutes' => $quiz->time_limit_minutes,
            'time_limit_min'     => $quiz->time_limit_minutes,
            'start_at'           => optional($quiz->start_at)->toIso8601String(),
            'starts_at'          => $quiz->start_at ? $quiz->start_at->getTimestampMs() : 0,
            'end_at'             => optional($quiz->end_at)->toIso8601String(),
            'ends_at'            => $quiz->end_at ? $quiz->end_at->getTimestampMs() : 0,
            'max_attempts'       => $quiz->max_attempts,
            'shuffle_questions'  => (bool) $quiz->shuffle_questions,
            'shuffle_options'    => (bool) $quiz->shuffle_options,
            'is_published'       => (bool) $quiz->is_published,
            'status'             => $quiz->is_published ? 'available' : 'draft',
            'questions_count'    => $quiz->relationLoaded('questions') ? $quiz->questions->count() : null,
            'question_count'     => $extra['questions_count'] ?? ($quiz->relationLoaded('questions') ? $quiz->questions->count() : 0),
            'total_points'       => $quiz->relationLoaded('questions') ? (int) $quiz->questions->sum('points') : null,
        ], $extra);
    }

    public static function question(Question $question, bool $includeCorrect = false): array
    {
        return [
            'id'       => $question->id,
            'quiz_id'  => $question->quiz_id,
            'type'     => $question->type,
            'text'     => $question->text,
            'points'   => $question->points,
            'position' => $question->position,
            'options'  => $question->options->map(fn (Option $option) => self::option($option, $includeCorrect))->values()->all(),
        ];
    }

    public static function option(Option $option, bool $includeCorrect = false): array
    {
        $data = [
            'id'          => $option->id,
            'question_id' => $option->question_id,
            'text'        => $option->text,
            'position'    => $option->position,
        ];

        if ($includeCorrect) {
            $data['is_correct'] = (bool) $option->is_correct;
        }

        return $data;
    }
}
