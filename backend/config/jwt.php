<?php

return [
    /*
     * HS256 secret used to sign every token. Never commit a real value:
     * generate one per environment with
     *   php -r "echo bin2hex(random_bytes(32)), PHP_EOL;"
     * and put it in .env as JWT_SECRET.
     */
    'secret' => env('JWT_SECRET'),

    'algo' => 'HS256',

    // Token lifetime in minutes (default 24h).
    'ttl' => (int) env('JWT_TTL_MINUTES', 1440),

    // Included as the "iss" claim so a token minted for another app is rejected.
    'issuer' => env('JWT_ISSUER', 'quizmaster-api'),
];
