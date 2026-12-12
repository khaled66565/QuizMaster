<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Option;
use App\Models\Question;
use App\Models\Quiz;
use App\Support\ApiPresenter;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\ValidationException;

/**
 * Module 2 - the question bank: MCQ and True/False questions with options.
 */
class QuestionController extends Controller
{
    public function updateStandalone(Request $request, Question $question): JsonResponse
    {
        return $this->update($request, $question->quiz, $question);
    }

    public function destroyStandalone(Request $request, Question $question): JsonResponse
    {
        return $this->destroy($request, $question->quiz, $question);
    }

    public function index(Request $request, Quiz $quiz): JsonResponse
    {
        $this->authorizeQuiz($request->user(), $quiz);

        $questions = $quiz->questions()->with('options')->get();

        return response()->json(
            $questions->map(fn (Question $question) => ApiPresenter::question($question, true))->all()
        );
    }

    public function store(Request $request, Quiz $quiz): JsonResponse
    {
        $this->authorizeQuiz($request->user(), $quiz);
        $this->assertEditable($quiz);

        $data = $this->validated($request);
        $options = $this->normalizeOptions($data);

        $question = DB::transaction(function () use ($quiz, $data, $options) {
            $question = Question::create([
                'quiz_id'  => $quiz->id,
                'type'     => $data['type'],
                'text'     => $data['text'],
                'points'   => $data['points'] ?? 1,
                'position' => (int) $quiz->questions()->max('position') + 1,
            ]);

            foreach ($options as $index => $option) {
                Option::create([
                    'question_id' => $question->id,
                    'text'        => $option['text'],
                    'is_correct'  => $option['is_correct'],
                    'position'    => $index,
                ]);
            }

            return $question;
        });

        return response()->json(
            ApiPresenter::question($question->load('options'), true),
            201
        );
    }

    public function update(Request $request, Quiz $quiz, Question $question): JsonResponse
    {
        $this->authorizeQuiz($request->user(), $quiz);
        $this->assertQuestionBelongs($quiz, $question);
        $this->assertEditable($quiz);

        $data = $this->validated($request);
        $options = $this->normalizeOptions($data);

        DB::transaction(function () use ($question, $data, $options) {
            $question->update([
                'type'   => $data['type'],
                'text'   => $data['text'],
                'points' => $data['points'] ?? $question->points,
            ]);

            // Replace the options: simple and keeps positions predictable.
            $question->options()->delete();

            foreach ($options as $index => $option) {
                Option::create([
                    'question_id' => $question->id,
                    'text'        => $option['text'],
                    'is_correct'  => $option['is_correct'],
                    'position'    => $index,
                ]);
            }
        });

        return response()->json(
            ApiPresenter::question($question->fresh()->load('options'), true)
        );
    }

    public function destroy(Request $request, Quiz $quiz, Question $question): JsonResponse
    {
        $this->authorizeQuiz($request->user(), $quiz);
        $this->assertQuestionBelongs($quiz, $question);
        $this->assertEditable($quiz);

        $question->delete();

        return response()->json(['ok' => true, 'message' => 'Question deleted.']);
    }

    private function validated(Request $request): array
    {
        $rawType = strtolower((string) $request->input('type', ''));
        if ($rawType === 'tf') {
            $rawType = 'true_false';
        }
        if ($rawType !== '') {
            $request->merge(['type' => $rawType]);
        }

        return $request->validate([
            'type'            => ['required', 'in:mcq,true_false'],
            'text'            => ['required', 'string', 'min:5', 'max:1000'],
            'points'          => ['sometimes', 'integer', 'min:1', 'max:100'],
            'options'         => ['required', 'array', 'min:2', 'max:6'],
            'options.*.text'  => ['required', 'string', 'max:255'],
            'options.*.is_correct' => ['required', 'boolean'],
        ], [
            'options.min' => 'A question needs at least two options.',
            'options.max' => 'A question can have at most six options.',
        ]);
    }

    /**
     * Validates the "exactly one correct option" rule from the project sheet
     * and returns the options ready to insert. A True/False question always
     * gets the two fixed options.
     *
     * @throws ValidationException
     */
    private function normalizeOptions(array $data): array
    {
        if ($data['type'] === Question::TYPE_TRUE_FALSE) {
            if (count($data['options']) !== 2) {
                throw ValidationException::withMessages([
                    'options' => 'A True/False question needs exactly two options.',
                ]);
            }
        }

        $correct = array_values(array_filter($data['options'], fn ($option) => (bool) $option['is_correct']));

        if (count($correct) !== 1) {
            throw ValidationException::withMessages([
                'options' => 'Mark exactly one option as correct.',
            ]);
        }

        return array_map(fn ($option) => [
            'text'       => trim($option['text']),
            'is_correct' => (bool) $option['is_correct'],
        ], array_values($data['options']));
    }

    private function assertQuestionBelongs(Quiz $quiz, Question $question): void
    {
        if ($question->quiz_id !== $quiz->id) {
            abort(404, 'That question is not part of this quiz.');
        }
    }

    /** Editing is blocked once a student has an attempt, so grades stay fair. */
    private function assertEditable(Quiz $quiz): void
    {
        if ($quiz->attempts()->exists()) {
            throw ValidationException::withMessages([
                'quiz' => 'Students already attempted this quiz, so its questions are locked. Create a new quiz instead.',
            ]);
        }
    }

    private function authorizeQuiz($user, Quiz $quiz): void
    {
        if ($user->isAdmin()) {
            return;
        }

        if ($user->isInstructor() && $quiz->created_by === $user->id) {
            return;
        }

        abort(403, 'You can only edit your own quizzes.');
    }
}
