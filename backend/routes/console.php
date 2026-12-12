<?php

use Illuminate\Support\Facades\Schedule;

// Nothing scheduled by default. Kept so `php artisan schedule:*` works.
Schedule::command('model:prune')->daily();
