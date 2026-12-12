<?php

use Illuminate\Support\Facades\Route;

// The backend is API-only. This route just confirms the server is up when
// someone opens http://localhost:8000/ in a browser.
Route::get('/', fn () => response()->json([
    'name'    => config('app.name'),
    'version' => '1.0.0',
    'docs'    => 'See docs/API.md in the repository',
]));
