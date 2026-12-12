<?php

namespace App\Http\Middleware;

use App\Models\User;
use App\Services\JwtService;
use Closure;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Auth;
use Symfony\Component\HttpFoundation\Response;
use UnexpectedValueException;

/**
 * Reads "Authorization: Bearer <jwt>", validates the signature and expiry, then
 * logs the matching user into the application for the rest of the request.
 */
class AuthenticateJwt
{
    public function __construct(private readonly JwtService $jwt)
    {
    }

    public function handle(Request $request, Closure $next): Response
    {
        $header = (string) $request->header('Authorization', '');

        if (! preg_match('/^Bearer\s+(.+)$/i', $header, $matches)) {
            return $this->unauthorized('Authorization header with a Bearer token is required.');
        }

        try {
            $claims = $this->jwt->decode(trim($matches[1]));
        } catch (UnexpectedValueException $e) {
            return $this->unauthorized($e->getMessage());
        }

        $user = User::find($claims->sub);

        if (! $user) {
            return $this->unauthorized('The account for this token no longer exists.');
        }

        Auth::setUser($user);
        $request->setUserResolver(fn () => $user);

        return $next($request);
    }

    private function unauthorized(string $message): JsonResponse
    {
        return response()->json(['message' => $message, 'error' => 'unauthenticated'], 401);
    }
}
