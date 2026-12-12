<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Course;
use App\Models\Quiz;
use App\Support\ApiPresenter;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\ValidationException;

/**
 * Module 2 - quiz CRUD (instructor side).
 */
class QuizController extends Controller
{
    public function available(Request $request): JsonResponse
    {
        $user = $request->user();

        $query = Quiz::with('course')
            ->withCount(['questions', 'attempts'])
            ->where('is_published', true);

        if ($user->isStudent()) {
            $courseIds = $user->enrolledCourses()->pluck('courses.id');
            $query->whereIn('course_id', $courseIds);
        } elseif ($user->isInstructor()) {
            $query->where('created_by', $user->id);
        }

        $quizzes = $query->latest('id')->get();

        $attemptsByQuiz = $user->isStudent()
            ? $user->attempts()->whereIn('quiz_id', $quizzes->pluck('id'))->get()->groupBy('quiz_id')
            : collect();

        return response()->json(
            $quizzes->map(function (Quiz $quiz) use ($attemptsByQuiz, $user) {
                $used = $user->isStudent()
                    ? $attemptsByQuiz->get($quiz->id, collect())->where('status', '!=', 'in_progress')->count()
                    : 0;

                $status = 'available';
                if ($user->isStudent() && $used >= $quiz->max_attempts) {
                    $status = 'done';
                } elseif ($quiz->start_at && now()->lt($quiz->start_at)) {
                    $status = 'upcoming';
                } elseif ($quiz->end_at && now()->gt($quiz->end_at)) {
                    $status = 'closed';
                }

                return ApiPresenter::quiz($quiz, [
                    'questions_count' => $quiz->questions_count,
                    'attempts_count'  => $quiz->attempts_count,
                    'attempts_used'   => $used,
                    'status'          => $status,
                ]);
            })->all()
        );
    }

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();

        $quizzes = Quiz::with('course')
            ->withCount(['questions', 'attempts'])
            ->when($user->isInstructor(), fn ($query) => $query->where('created_by', $user->id))
            ->when($request->filled('course_id'), fn ($query) => $query->where('course_id', $request->integer('course_id')))
            ->latest('id')
            ->get();

        return response()->json(
            $quizzes->map(fn (Quiz $quiz) => ApiPresenter::quiz($quiz, [
                'questions_count' => $quiz->questions_count,
                'attempts_count'  => $quiz->attempts_count,
            ]))->all()
        );
    }

    public function storeForCourse(Request $request, Course $course): JsonResponse
    {
        $merge = ['course_id' => $course->id];
        if (! $request->has('time_limit_minutes') && $request->has('time_limit_min')) {
            $merge['time_limit_minutes'] = $request->input('time_limit_min');
        }
        if (! $request->has('start_at') && is_numeric($request->input('starts_at'))) {
            $merge['start_at'] = \Carbon\Carbon::createFromTimestampMs((int) $request->input('starts_at'))->toIso8601String();
        }
        if (! $request->has('end_at') && is_numeric($request->input('ends_at'))) {
            $merge['end_at'] = \Carbon\Carbon::createFromTimestampMs((int) $request->input('ends_at'))->toIso8601String();
        }
        $request->merge($merge);

        return $this->store($request);
    }

    public function store(Request $request): JsonResponse
    {
        $data = $this->validated($request);
        $course = Course::findOrFail($data['course_id']);

        $this->authorizeCourse($request->user(), $course);

        $quiz = Quiz::create([
            'course_id'          => $course->id,
            'created_by'         => $request->user()->id,
            'title'              => $data['title'],
            'description'        => $data['description'] ?? null,
            'time_limit_minutes' => $data['time_limit_minutes'],
            'start_at'           => $data['start_at'] ?? null,
            'end_at'             => $data['end_at'] ?? null,
            'max_attempts'       => $data['max_attempts'] ?? 1,
            'shuffle_questions'  => $data['shuffle_questions'] ?? true,
            'shuffle_options'    => $data['shuffle_options'] ?? true,
            'is_published'       => false,
        ]);

        return response()->json(
            ApiPresenter::quiz($quiz->load('course'), ['questions_count' => 0]),
            201
        );
    }

    public function show(Request $request, Quiz $quiz): JsonResponse
    {
        $user = $request->user();
        $quiz->load('course')->loadCount(['questions', 'attempts']);

        if ($user->isStudent()) {
            if (! $quiz->is_published) {
                throw ValidationException::withMessages(['quiz' => 'This quiz is not published yet.']);
            }

            if (! $quiz->course->enrollments()->where('user_id', $user->id)->exists()) {
                throw ValidationException::withMessages(['quiz' => 'Join the course first.']);
            }
        } else {
            $this->authorizeQuiz($user, $quiz);
        }

        return response()->json([
            'quiz' => ApiPresenter::quiz($quiz, [
                'questions_count' => $quiz->questions_count,
                'attempts_count'  => $quiz->attempts_count,
            ]),
        ]);
    }

    public function update(Request $request, Quiz $quiz): JsonResponse
    {
        $this->authorizeQuiz($request->user(), $quiz);

        $data = $this->validated($request, $quiz);

        if ($quiz->attempts()->exists() && (int) ($data['time_limit_minutes'] ?? $quiz->time_limit_minutes) !== $quiz->time_limit_minutes) {
            throw ValidationException::withMessages([
                'time_limit_minutes' => 'Students already started this quiz, so its time limit cannot change.',
            ]);
        }

        $quiz->fill([
            'title'              => $data['title'],
            'description'        => $data['description'] ?? null,
            'time_limit_minutes' => $data['time_limit_minutes'],
            'start_at'           => $data['start_at'] ?? null,
            'end_at'             => $data['end_at'] ?? null,
            'max_attempts'       => $data['max_attempts'] ?? $quiz->max_attempts,
            'shuffle_questions'  => $data['shuffle_questions'] ?? $quiz->shuffle_questions,
            'shuffle_options'    => $data['shuffle_options'] ?? $quiz->shuffle_options,
        ])->save();

        return response()->json([
            'message' => 'Quiz updated.',
            'quiz'    => ApiPresenter::quiz($quiz->fresh()->load('course')),
        ]);
    }

    public function destroy(Request $request, Quiz $quiz): JsonResponse
    {
        $this->authorizeQuiz($request->user(), $quiz);

        $quiz->delete();

        return response()->json(['ok' => true, 'message' => 'Quiz deleted.']);
    }

    /** POST /quizzes/{quiz}/publish - flips the quiz to visible for students. */
    public function publish(Request $request, Quiz $quiz): JsonResponse
    {
        $this->authorizeQuiz($request->user(), $quiz);

        $questions = $quiz->questions()->with('options')->get();

        if ($questions->isEmpty()) {
            throw ValidationException::withMessages(['quiz' => 'Add at least one question before publishing.']);
        }

        foreach ($questions as $question) {
            $correct = $question->options->where('is_correct', true)->count();

            if ($correct !== 1) {
                throw ValidationException::withMessages([
                    'quiz' => 'Question "'.$question->text.'" must have exactly one correct option.',
                ]);
            }
        }

        $quiz->is_published = $request->has('is_published') ? $request->boolean('is_published') : true;
        $quiz->save();

        return response()->json(
            ApiPresenter::quiz($quiz->load('course'), ['questions_count' => $questions->count()])
        );
    }

    /** GET /courses/{course}/quizzes - the student's "available quizzes" screen. */
    public function forCourse(Request $request, Course $course): JsonResponse
    {
        $user = $request->user();

        if ($user->isStudent() && ! $course->enrollments()->where('user_id', $user->id)->exists()) {
            throw ValidationException::withMessages(['course' => 'Join this course first.']);
        }

        if (! $user->isStudent()) {
            $this->authorizeCourse($user, $course);
        }

        $quizzes = Quiz::with('course')
            ->withCount('questions')
            ->where('course_id', $course->id)
            ->when($user->isStudent(), fn ($query) => $query->where('is_published', true))
            ->orderBy('start_at')
            ->get();

        // For students, include how many attempts they used and their best score.
        $attempts = $user->isStudent()
            ? $user->attempts()->whereIn('quiz_id', $quizzes->pluck('id'))->get()->groupBy('quiz_id')
            : collect();

        return response()->json(
            $quizzes->map(function (Quiz $quiz) use ($attempts, $user) {
                $mine = $attempts->get($quiz->id, collect());
                $used = $mine->where('status', '!=', 'in_progress')->count();

                return ApiPresenter::quiz($quiz, [
                    'questions_count' => $quiz->questions_count,
                    'is_open'         => $quiz->isOpenNow(),
                    'attempts_used'   => $user->isStudent() ? $used : 0,
                    'attempts_left'   => $user->isStudent() ? max(0, $quiz->max_attempts - $used) : null,
                    'best_percentage' => $user->isStudent() && $mine->isNotEmpty()
                        ? (float) $mine->max('percentage')
                        : null,
                    'in_progress_attempt_id' => $user->isStudent()
                        ? optional($mine->firstWhere('status', 'in_progress'))->id
                        : null,
                ]);
            })->all()
        );
    }

    private function validated(Request $request, ?Quiz $quiz = null): array
    {
        return $request->validate([
            'course_id'          => [$quiz ? 'sometimes' : 'required', 'integer', 'exists:courses,id'],
            'title'              => ['required', 'string', 'min:3', 'max:150'],
            'description'        => ['nullable', 'string', 'max:2000'],
            'time_limit_minutes' => ['required', 'integer', 'min:1', 'max:180'],
            'start_at'           => ['nullable', 'date'],
            'end_at'             => ['nullable', 'date', 'after:start_at'],
            'max_attempts'       => ['sometimes', 'integer', 'min:1', 'max:5'],
            'shuffle_questions'  => ['sometimes', 'boolean'],
            'shuffle_options'    => ['sometimes', 'boolean'],
        ], [
            'end_at.after' => 'The end date must be after the start date.',
        ]);
    }

    public function authorizeQuiz($user, Quiz $quiz): void
    {
        if ($user->isAdmin()) {
            return;
        }

        if ($user->isInstructor() && $quiz->created_by === $user->id) {
            return;
        }

        abort(403, 'You can only manage your own quizzes.');
    }

    private function authorizeCourse($user, Course $course): void
    {
        if ($user->isAdmin()) {
            return;
        }

        if ($user->isInstructor() && $course->instructor_id === $user->id) {
            return;
        }

        abort(403, 'You can only manage your own courses.');
    }
}
