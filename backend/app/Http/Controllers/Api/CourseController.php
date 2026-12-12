<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Course;
use App\Models\Enrollment;
use App\Models\Quiz;
use App\Models\User;
use App\Support\ApiPresenter;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\Validation\ValidationException;

/**
 * Module 1 - courses, join by code, my courses.
 * Also hosts the instructor's course creation used by modules 2 and 5.
 */
class CourseController extends Controller
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();

        $courses = Course::with('instructor')
            ->withCount(['enrollments', 'quizzes'])
            ->when($user->isInstructor(), fn ($query) => $query->where('instructor_id', $user->id))
            ->orderBy('title')
            ->get();

        return response()->json(
            $courses->map(fn (Course $course) => ApiPresenter::course($course, [
                'students_count' => $course->enrollments_count,
                'quizzes_count'  => $course->quizzes_count,
            ]))->all()
        );
    }

    public function store(Request $request): JsonResponse
    {
        $user = $request->user();

        $data = $request->validate([
            'title'       => ['required', 'string', 'min:3', 'max:120'],
            'code'        => ['sometimes', 'nullable', 'string', 'max:20', 'unique:courses,code'],
            'description' => ['nullable', 'string', 'max:2000'],
        ]);

        $code = ! empty($data['code'])
            ? strtoupper($data['code'])
            : strtoupper(\Illuminate\Support\Str::random(6));

        $course = Course::create([
            'instructor_id' => $user->id,
            'title'         => $data['title'],
            'code'          => $code,
            'description'   => $data['description'] ?? null,
            'join_code'     => Course::generateJoinCode(),
            'is_active'     => true,
        ]);

        return response()->json(
            ApiPresenter::course($course->load('instructor')),
            201
        );
    }

    public function show(Request $request, Course $course): JsonResponse
    {
        $course->load('instructor')->loadCount(['enrollments', 'quizzes']);

        $quizzes = collect();

        if ($request->user()->isStudent()) {
            $enrolled = $course->enrollments()->where('user_id', $request->user()->id)->exists();

            if (! $enrolled) {
                throw ValidationException::withMessages(['course' => 'Join this course first.']);
            }

            $quizzes = Quiz::with('course')
                ->withCount('questions')
                ->where('course_id', $course->id)
                ->where('is_published', true)
                ->orderBy('start_at')
                ->get();
        }

        return response()->json([
            'course'  => ApiPresenter::course($course, [
                'students_count' => $course->enrollments_count,
                'quizzes_count'  => $course->quizzes_count,
            ]),
            'quizzes' => $quizzes->map(fn (Quiz $quiz) => ApiPresenter::quiz($quiz, [
                'questions_count' => $quiz->questions_count,
            ]))->all(),
        ]);
    }

    /** POST /courses/join  { code } - the student's entry point. */
    public function join(Request $request): JsonResponse
    {
        $user = $request->user();

        if (! $user->isStudent()) {
            throw ValidationException::withMessages(['code' => 'Only student accounts join courses.']);
        }

        if (! $request->has('code') && $request->has('join_code')) {
            $request->merge(['code' => $request->input('join_code')]);
        }

        $data = $request->validate([
            'code' => ['required', 'string', 'min:3', 'max:20'],
        ]);

        $normalizedCode = strtoupper(trim($data['code']));
        $course = Course::with('instructor')
            ->where(fn ($q) => $q->where('join_code', $normalizedCode)->orWhere('code', $normalizedCode))
            ->first();

        if (! $course) {
            throw ValidationException::withMessages(['code' => 'No course matches that code. Check it with your instructor.']);
        }

        if (! $course->is_active) {
            throw ValidationException::withMessages(['code' => 'This course is closed.']);
        }

        $enrollment = Enrollment::firstOrCreate(
            ['course_id' => $course->id, 'user_id' => $user->id],
            ['joined_at' => Carbon::now()],
        );

        return response()->json(
            ['course' => ApiPresenter::course($course)],
            $enrollment->wasRecentlyCreated ? 201 : 200
        );
    }

    /** GET /courses/mine - the "My Courses" screen. */
    public function available(Request $request): JsonResponse
    {
        $user = $request->user();
        $enrolledIds = $user->enrolledCourses()->pluck('courses.id')->all();

        $courses = Course::with('instructor')
            ->where('is_active', true)
            ->when(! empty($enrolledIds), fn ($q) => $q->whereNotIn('id', $enrolledIds))
            ->orderBy('title')
            ->get();

        return response()->json(
            $courses->map(fn (Course $course) => ApiPresenter::course($course))->all()
        );
    }

    public function mine(Request $request): JsonResponse
    {
        $user = $request->user();

        if ($user->isStudent()) {
            $courses = $user->enrolledCourses()
                ->with('instructor')
                ->withCount(['quizzes' => fn ($query) => $query->where('is_published', true)])
                ->orderBy('title')
                ->get();

            $quizCounts = Quiz::whereIn('course_id', $courses->pluck('id'))
                ->where('is_published', true)
                ->selectRaw('course_id, count(*) as aggregate')
                ->groupBy('course_id')
                ->pluck('aggregate', 'course_id');

            return response()->json(
                $courses->map(fn (Course $course) => ApiPresenter::course($course, [
                    'quizzes_count' => (int) ($quizCounts[$course->id] ?? 0),
                ]))->all()
            );
        }

        $courses = Course::with('instructor')
            ->withCount(['enrollments', 'quizzes'])
            ->when($user->isInstructor(), fn ($query) => $query->where('instructor_id', $user->id))
            ->orderBy('title')
            ->get();

        return response()->json(
            $courses->map(fn (Course $course) => ApiPresenter::course($course, [
                'students_count' => $course->enrollments_count,
                'quizzes_count'  => $course->quizzes_count,
            ]))->all()
        );
    }

    /** GET /courses/{course}/students - instructor roster (module 5). */
    public function students(Request $request, Course $course): JsonResponse
    {
        $this->authorizeCourse($request->user(), $course);

        $students = $course->students()->orderBy('name')->get();

        return response()->json([
            'students' => $students->map(fn (User $student) => ApiPresenter::user($student))->all(),
        ]);
    }

    public function authorizeCourse(User $user, Course $course): void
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
