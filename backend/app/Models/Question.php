<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

class Question extends Model
{
    use HasFactory;

    public const TYPE_MCQ = 'mcq';
    public const TYPE_TRUE_FALSE = 'true_false';

    public const TYPES = [self::TYPE_MCQ, self::TYPE_TRUE_FALSE];

    protected $fillable = ['quiz_id', 'type', 'text', 'points', 'position'];

    protected function casts(): array
    {
        return ['points' => 'integer', 'position' => 'integer'];
    }

    public function quiz(): BelongsTo
    {
        return $this->belongsTo(Quiz::class);
    }

    public function options(): HasMany
    {
        return $this->hasMany(Option::class)->orderBy('position');
    }

    public function correctOption(): ?Option
    {
        return $this->options->firstWhere('is_correct', true);
    }
}
