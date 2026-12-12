<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

class Attempt extends Model
{
    use HasFactory;

    public const STATUS_IN_PROGRESS = 'in_progress';
    public const STATUS_SUBMITTED   = 'submitted';
    public const STATUS_EXPIRED     = 'expired';

    protected $fillable = [
        'quiz_id', 'user_id', 'started_at', 'expires_at', 'submitted_at', 'status',
        'score', 'total_points', 'percentage', 'time_taken_seconds', 'auto_submitted',
    ];

    protected function casts(): array
    {
        return [
            'started_at'         => 'datetime',
            'expires_at'         => 'datetime',
            'submitted_at'       => 'datetime',
            'score'              => 'integer',
            'total_points'       => 'integer',
            'percentage'         => 'float',
            'time_taken_seconds' => 'integer',
            'auto_submitted'     => 'boolean',
        ];
    }

    public function quiz(): BelongsTo
    {
        return $this->belongsTo(Quiz::class);
    }

    public function student(): BelongsTo
    {
        return $this->belongsTo(User::class, 'user_id');
    }

    public function answers(): HasMany
    {
        return $this->hasMany(AttemptAnswer::class)->orderBy('position');
    }

    public function isInProgress(): bool
    {
        return $this->status === self::STATUS_IN_PROGRESS;
    }

    /** Seconds left on the server clock (never negative). */
    public function secondsRemaining(): int
    {
        if (! $this->expires_at) {
            return 0;
        }

        return max(0, (int) now()->diffInSeconds($this->expires_at, false));
    }
}
