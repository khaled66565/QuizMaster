<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Attempt;
use App\Models\Course;
use App\Models\Quiz;
use App\Models\User;
use App\Support\ApiPresenter;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

/**
 * Admin dashboard: users, courses and platform statistics.
 * Reached only through the "role:admin" middleware.
 */
class AdminController extends Controller
{
    public function users(Request $request): JsonResponse
    {
        $users = User::query()
            ->when($request->filled('role'), fn ($query) => $query->where('role', $request->string('role')))
            ->when($request->filled('search'), function ($query) use ($request) {
                $search = '%'.$request->string('search').'%';
                $query->where(fn ($inner) => $inner->where('name', 'like', $search)->orWhere('email', 'like', $search));
            })
            ->orderBy('name')
            ->paginate(50);

        $items = collect($users->items())->map(fn (User $user) => ApiPresenter::user($user))->all();

        return response()->json([
            'users' => $items,
            'data'  => $items,
            'meta'  => [
                'current_page' => $users->currentPage(),
                'per_page'     => $users->perPage(),
                'last_page'    => $users->lastPage(),
                'total'        => $users->total(),
            ],
        ]);
    }

    public function courses(): JsonResponse
    {
        $courses = Course::with('instructor')->withCount(['enrollments', 'quizzes'])->orderBy('title')->get();

        return response()->json([
            'courses' => $courses->map(fn (Course $course) => ApiPresenter::course($course, [
                'students_count' => $course->enrollments_count,
                'quizzes_count'  => $course->quizzes_count,
            ]))->all(),
        ]);
    }

    public function stats(): JsonResponse
    {
        $students = User::where('role', User::ROLE_STUDENT)->count();
        $instructors = User::where('role', User::ROLE_INSTRUCTOR)->count();
        $courses = Course::count();
        $quizzes = Quiz::count();
        $attempts = Attempt::where('status', Attempt::STATUS_SUBMITTED)->count();

        return response()->json([
            'users'    => User::count(),
            'courses'  => $courses,
            'quizzes'  => $quizzes,
            'attempts' => $attempts,
            'stats'    => [
                'students'           => $students,
                'instructors'        => $instructors,
                'courses'            => $courses,
                'quizzes'            => $quizzes,
                'published_quizzes'  => Quiz::where('is_published', true)->count(),
                'attempts'           => $attempts,
                'average_percentage' => round((float) Attempt::where('status', Attempt::STATUS_SUBMITTED)->avg('percentage'), 2),
            ],
        ]);
    }

    /** PUT /admin/users/{user}/role - promote or demote an account. */
    public function updateRole(Request $request, User $user): JsonResponse
    {
        $data = $request->validate([
            'role' => ['required', 'in:student,instructor,admin'],
        ]);

        if ($user->id === $request->user()->id) {
            abort(422, 'You cannot change your own role.');
        }

        $user->role = $data['role'];
        $user->save();

        return response()->json(ApiPresenter::user($user->fresh()));
    }

    public function toggleActive(Request $request, User $user): JsonResponse
    {
        $user->is_active = $request->has('is_active')
            ? $request->boolean('is_active')
            : ! (bool) ($user->is_active ?? true);
        $user->save();

        return response()->json(ApiPresenter::user($user->fresh()));
    }
}
