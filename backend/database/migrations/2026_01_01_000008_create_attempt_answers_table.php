<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('attempt_answers', function (Blueprint $table) {
            $table->id();
            $table->foreignId('attempt_id')->constrained('attempts')->cascadeOnDelete();
            $table->foreignId('question_id')->constrained('questions')->cascadeOnDelete();
            $table->foreignId('option_id')->nullable()->constrained('options')->nullOnDelete();
            $table->unsignedSmallInteger('position')->default(0);     // question order shown to the student
            $table->json('option_order')->nullable();                 // option ids in the shuffled order
            $table->boolean('is_correct')->nullable();                // null until graded
            $table->unsignedSmallInteger('points_awarded')->default(0);
            $table->timestamps();

            // One answer row per question per attempt.
            $table->unique(['attempt_id', 'question_id']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('attempt_answers');
    }
};
