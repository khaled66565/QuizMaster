<?php

namespace App\Services;

use App\Models\User;
use Firebase\JWT\ExpiredException;
use Firebase\JWT\JWT;
use Firebase\JWT\Key;
use Illuminate\Support\Carbon;
use RuntimeException;
use UnexpectedValueException;

/**
 * Mints and verifies the HS256 JSON Web Tokens used by the API.
 *
 * The token carries the user id (sub), the role and an expiry. The role claim
 * is only a convenience for the client: authorization always re-reads the role
 * from the database so a role change takes effect immediately.
 */
class JwtService
{
    private const ALGO = 'HS256';

    public function issue(User $user): array
    {
        $secret = $this->secret();
        $ttl = (int) config('jwt.ttl', 1440);
        $now = Carbon::now();
        $expiresAt = $now->copy()->addMinutes($ttl);

        $payload = [
            'iss'  => config('jwt.issuer', 'quizmaster-api'),
            'sub'  => (string) $user->id,
            'role' => $user->role,
            'iat'  => $now->getTimestamp(),
            'exp'  => $expiresAt->getTimestamp(),
            'jti'  => bin2hex(random_bytes(8)),
        ];

        return [
            'token'      => JWT::encode($payload, $secret, self::ALGO),
            'token_type' => 'Bearer',
            'expires_at' => $expiresAt->toIso8601String(),
            'expires_in' => $ttl * 60,
        ];
    }

    /**
     * @throws UnexpectedValueException when the token is invalid or expired
     */
    public function decode(string $token): object
    {
        try {
            $claims = JWT::decode($token, new Key($this->secret(), self::ALGO));
        } catch (ExpiredException) {
            throw new UnexpectedValueException('Token has expired.');
        } catch (\Throwable) {
            throw new UnexpectedValueException('Token is invalid.');
        }

        $issuer = config('jwt.issuer', 'quizmaster-api');

        if (($claims->iss ?? null) !== $issuer) {
            throw new UnexpectedValueException('Token was issued for another application.');
        }

        if (empty($claims->sub)) {
            throw new UnexpectedValueException('Token is missing its subject.');
        }

        return $claims;
    }

    private function secret(): string
    {
        $secret = (string) config('jwt.secret');

        if ($secret === '') {
            // Fail loudly instead of signing with an empty key.
            throw new RuntimeException('JWT_SECRET is not set. Copy .env.example to .env and add a secret.');
        }

        return $secret;
    }
}
