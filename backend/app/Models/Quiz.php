<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

class Quiz extends Model
{
    use HasFactory;

    protected $fillable = [
        'course_id', 'created_by', 'title', 'description', 'time_limit_minutes',
        'start_at', 'end_at', 'max_attempts', 'shuffle_questions', 'shuffle_options', 'is_published',
    ];

    protected function casts(): array
    {
        return [
            'start_at'           => 'datetime',
            'end_at'             => 'datetime',
            'max_attempts'       => 'integer',
            'time_limit_minutes' => 'integer',
            'shuffle_questions'  => 'boolean',
            'shuffle_options'    => 'boolean',
            'is_published'       => 'boolean',
        ];
    }

    public function course(): BelongsTo
    {
        return $this->belongsTo(Course::class);
    }

    public function author(): BelongsTo
    {
        return $this->belongsTo(User::class, 'created_by');
    }

    public function questions(): HasMany
    {
        return $this->hasMany(Question::class)->orderBy('position');
    }

    public function attempts(): HasMany
    {
        return $this->hasMany(Attempt::class);
    }

    public function isOpenNow(): bool
    {
        $now = now();

        if (! $this->is_published) {
            return false;
        }

        if ($this->start_at && $now->lt($this->start_at)) {
            return false;
        }

        if ($this->end_at && $now->gt($this->end_at)) {
            return false;
        }

        return true;
    }

    public function totalPoints(): int
    {
        return (int) $this->questions()->sum('points');
    }
}
