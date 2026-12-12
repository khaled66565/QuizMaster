<?php

use App\Http\Controllers\Api\AdminController;
use App\Http\Controllers\Api\AttemptController;
use App\Http\Controllers\Api\AuthController;
use App\Http\Controllers\Api\CourseController;
use App\Http\Controllers\Api\QuestionController;
use App\Http\Controllers\Api\QuizController;
use App\Http\Controllers\Api\ResultController;
use Illuminate\Support\Facades\Route;

/*
|--------------------------------------------------------------------------
| QuizMaster API (v1)
|--------------------------------------------------------------------------
| Everything below /api. Public routes: register and login. Every other route
| needs "Authorization: Bearer <jwt>" (the jwt middleware) and, where the
| project sheet asks for it, a role (the role middleware).
*/

Route::get('ping', fn () => response()->json(['ok' => true]));

Route::prefix('auth')->group(function () {
    Route::post('register', [AuthController::class, 'register'])->middleware('throttle:10,1');
    Route::post('login', [AuthController::class, 'login'])->middleware('throttle:10,1');
});

Route::middleware('jwt')->group(function () {
    Route::post('auth/logout', [AuthController::class, 'logout']);
    Route::get('users/me', [AuthController::class, 'me']);
    Route::put('users/me', [AuthController::class, 'updateMe']);
    Route::get('me', [AuthController::class, 'me']);
    Route::put('me', [AuthController::class, 'updateMe']);
    Route::put('me/password', [AuthController::class, 'changePassword']);

    // --- Module 1: courses and enrollment -------------------------------
    Route::get('courses/mine', [CourseController::class, 'mine']);
    Route::get('courses/available', [CourseController::class, 'available']);
    Route::post('courses/join', [CourseController::class, 'join'])->middleware('role:student');
    Route::get('courses', [CourseController::class, 'index'])->middleware('role:instructor,admin');
    Route::post('courses', [CourseController::class, 'store'])->middleware('role:instructor,admin');
    Route::get('courses/{course}', [CourseController::class, 'show']);
    Route::get('courses/{course}/students', [CourseController::class, 'students'])->middleware('role:instructor,admin');
    Route::get('courses/{course}/quizzes', [QuizController::class, 'forCourse']);
    Route::post('courses/{course}/quizzes', [QuizController::class, 'storeForCourse'])->middleware('role:instructor,admin');

    // --- Module 2: quiz and question bank -------------------------------
    Route::get('quizzes/available', [QuizController::class, 'available']);
    Route::get('quizzes', [QuizController::class, 'index'])->middleware('role:instructor,admin');
    Route::post('quizzes', [QuizController::class, 'store'])->middleware('role:instructor,admin');
    Route::get('quizzes/{quiz}', [QuizController::class, 'show']);
    Route::put('quizzes/{quiz}', [QuizController::class, 'update'])->middleware('role:instructor,admin');
    Route::delete('quizzes/{quiz}', [QuizController::class, 'destroy'])->middleware('role:instructor,admin');
    Route::match(['post', 'put'], 'quizzes/{quiz}/publish', [QuizController::class, 'publish'])->middleware('role:instructor,admin');
    Route::get('quizzes/{quiz}/questions', [QuestionController::class, 'index'])->middleware('role:instructor,admin');
    Route::post('quizzes/{quiz}/questions', [QuestionController::class, 'store'])->middleware('role:instructor,admin');
    Route::put('quizzes/{quiz}/questions/{question}', [QuestionController::class, 'update'])->middleware('role:instructor,admin');
    Route::delete('quizzes/{quiz}/questions/{question}', [QuestionController::class, 'destroy'])->middleware('role:instructor,admin');
    Route::put('questions/{question}', [QuestionController::class, 'updateStandalone'])->middleware('role:instructor,admin');
    Route::delete('questions/{question}', [QuestionController::class, 'destroyStandalone'])->middleware('role:instructor,admin');

    // --- Module 3: quiz engine ------------------------------------------
    Route::match(['get', 'post'], 'quizzes/{quiz}/start', [AttemptController::class, 'start'])->middleware('role:student');
    Route::get('attempts/mine', [AttemptController::class, 'mine']);
    Route::get('attempts/{attempt}', [AttemptController::class, 'show']);
    Route::post('attempts/{attempt}/answers', [AttemptController::class, 'saveAnswer'])->middleware('role:student');
    Route::post('attempts/{attempt}/submit', [AttemptController::class, 'submit'])->middleware('role:student');

    // --- Module 4: results, review, leaderboard --------------------------
    Route::get('attempts/{attempt}/result', [ResultController::class, 'result']);
    Route::get('quizzes/{quiz}/leaderboard', [ResultController::class, 'leaderboard']);

    // --- Module 5: analytics and export ---------------------------------
    Route::get('quizzes/{quiz}/analytics', [ResultController::class, 'analytics'])->middleware('role:instructor,admin');
    Route::get('quizzes/{quiz}/analytics/export', [ResultController::class, 'exportCsv'])->middleware('role:instructor,admin');
    Route::get('quizzes/{quiz}/export', [ResultController::class, 'exportCsv'])->middleware('role:instructor,admin');

    // --- Admin ----------------------------------------------------------
    Route::prefix('admin')->middleware('role:admin')->group(function () {
        Route::get('users', [AdminController::class, 'users']);
        Route::put('users/{user}/role', [AdminController::class, 'updateRole']);
        Route::put('users/{user}/active', [AdminController::class, 'toggleActive']);
        Route::get('courses', [AdminController::class, 'courses']);
        Route::get('stats', [AdminController::class, 'stats']);
    });
});
