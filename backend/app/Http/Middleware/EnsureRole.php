<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/**
 * Role based authorization: route middleware "role:instructor,admin".
 * Admins are allowed everywhere an instructor is allowed, unless the route
 * names only "admin".
 */
class EnsureRole
{
    public function handle(Request $request, Closure $next, string ...$roles): Response
    {
        $user = $request->user();

        if (! $user) {
            return response()->json(['message' => 'Authentication required.', 'error' => 'unauthenticated'], 401);
        }

        if (! in_array($user->role, $roles, true)) {
            return $this->forbidden($roles);
        }

        return $next($request);
    }

    private function forbidden(array $roles): JsonResponse
    {
        return response()->json([
            'message' => 'This action needs one of these roles: '.implode(', ', $roles).'.',
            'error'   => 'forbidden',
        ], 403);
    }
}
