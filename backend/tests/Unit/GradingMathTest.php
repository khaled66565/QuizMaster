<?php

namespace Tests\Unit;

use PHPUnit\Framework\TestCase;

/** A plain unit test: the percentage and tie-break maths used by GradingService. */
class GradingMathTest extends TestCase
{
    public function test_percentage_is_rounded_to_two_decimals(): void
    {
        $this->assertSame(66.67, round(2 / 3 * 100, 2));
        $this->assertSame(0.0, round(0 / 5 * 100, 2));
        $this->assertSame(100.0, round(5 / 5 * 100, 2));
    }

    public function test_tie_break_order_is_score_then_time_then_submission(): void
    {
        $rows = [
            ['name' => 'C', 'score' => 8, 'time' => 300, 'submitted' => 3000],
            ['name' => 'A', 'score' => 10, 'time' => 400, 'submitted' => 2000],
            ['name' => 'B', 'score' => 10, 'time' => 250, 'submitted' => 2500],
            ['name' => 'D', 'score' => 10, 'time' => 250, 'submitted' => 1500],
        ];

        usort($rows, fn (array $a, array $b) => [$b['score'], $a['time'], $a['submitted']]
            <=> [$a['score'], $b['time'], $b['submitted']]);

        $this->assertSame(['D', 'B', 'A', 'C'], array_column($rows, 'name'));
    }
}
