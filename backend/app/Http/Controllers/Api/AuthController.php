<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\User;
use App\Services\JwtService;
use App\Support\ApiPresenter;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;
use Illuminate\Validation\ValidationException;

/**
 * Module 1 - Authentication (student / instructor registration and login).
 */
class AuthController extends Controller
{
    public function __construct(private readonly JwtService $jwt)
    {
    }

    public function register(Request $request): JsonResponse
    {
        $data = $request->validate([
            'name'     => ['required', 'string', 'min:3', 'max:100'],
            'email'    => ['required', 'email', 'max:150', 'unique:users,email'],
            'password' => ['required', 'string', 'min:8', 'max:72'],
            // Admin accounts are never created through the public endpoint.
            'role'     => ['sometimes', 'in:student,instructor'],
        ]);

        $user = User::create([
            'name'     => $data['name'],
            'email'    => strtolower($data['email']),
            'password' => $data['password'],   // hashed by the model cast (bcrypt)
            'role'     => $data['role'] ?? User::ROLE_STUDENT,
        ]);

        return response()->json([
            'message' => 'Account created.',
            'user'    => ApiPresenter::user($user),
            ...$this->jwt->issue($user),
        ], 201);
    }

    public function login(Request $request): JsonResponse
    {
        $data = $request->validate([
            'email'    => ['required', 'email'],
            'password' => ['required', 'string'],
        ]);

        $user = User::where('email', strtolower($data['email']))->first();

        if (! $user || ! Hash::check($data['password'], $user->password)) {
            throw ValidationException::withMessages([
                'email' => 'The email or password is incorrect.',
            ]);
        }

        if (isset($user->is_active) && ! (bool) $user->is_active) {
            throw ValidationException::withMessages([
                'email' => 'Your account has been deactivated.',
            ]);
        }

        return response()->json([
            'message' => 'Signed in.',
            'user'    => ApiPresenter::user($user),
            ...$this->jwt->issue($user),
        ]);
    }

    /** With stateless JWTs the app just deletes its stored token. */
    public function logout(): JsonResponse
    {
        return response()->json(['message' => 'Signed out. Delete the stored token on the device.']);
    }

    public function me(Request $request): JsonResponse
    {
        return response()->json(['user' => ApiPresenter::user($request->user())]);
    }

    public function updateMe(Request $request): JsonResponse
    {
        $user = $request->user();

        $data = $request->validate([
            'name'                  => ['sometimes', 'string', 'min:3', 'max:100'],
            'email'                 => ['sometimes', 'email', 'max:150', 'unique:users,email,'.$user->id],
            'current_password'      => ['required_with:password', 'string'],
            'password'              => ['sometimes', 'string', 'min:8', 'max:72'],
        ]);

        if (isset($data['password'])) {
            if (! Hash::check($data['current_password'] ?? '', $user->password)) {
                throw ValidationException::withMessages([
                    'current_password' => 'The current password is incorrect.',
                ]);
            }
            $user->password = $data['password'];
        }

        if (isset($data['name'])) {
            $user->name = $data['name'];
        }

        if (isset($data['email'])) {
            $user->email = strtolower($data['email']);
        }

        $user->save();

        return response()->json(ApiPresenter::user($user->fresh()));
    }

    public function changePassword(Request $request): JsonResponse
    {
        $user = $request->user();
        $newPassword = $request->input('new_password') ?? $request->input('password');
        $currentPassword = (string) $request->input('current_password', '');

        if (! $newPassword || strlen($newPassword) < 8) {
            throw ValidationException::withMessages([
                'new_password' => 'The new password must be at least 8 characters.',
            ]);
        }

        if (! Hash::check($currentPassword, $user->password)) {
            throw ValidationException::withMessages([
                'current_password' => 'The current password is incorrect.',
            ]);
        }

        $user->password = $newPassword;
        $user->save();

        return response()->json(['ok' => true, 'message' => 'Password updated.']);
    }
}
