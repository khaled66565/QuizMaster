<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use Tests\TestCase;

/** Module 1: registration, login, JWT protection and role authorization. */
class AuthTest extends TestCase
{
    use RefreshDatabase;

    public function test_a_student_can_register_and_receives_a_token(): void
    {
        $response = $this->postJson('/api/auth/register', [
            'name' => 'Khaled Mahmoud',
            'email' => 'khaled@example.test',
            'password' => 'Password123!',
            'password_confirmation' => 'Password123!',
        ]);

        $response->assertCreated()
            ->assertJsonPath('user.role', 'student')
            ->assertJsonStructure(['token', 'expires_at', 'user' => ['id', 'name', 'email', 'role']]);

        $user = User::where('email', 'khaled@example.test')->firstOrFail();

        // The password is stored as a bcrypt hash, never in plain text.
        $this->assertNotSame('Password123!', $user->password);
        $this->assertTrue(Hash::check('Password123!', $user->password));
    }

    public function test_registration_rejects_a_duplicate_email_and_a_short_password(): void
    {
        User::create([
            'name' => 'Existing', 'email' => 'taken@example.test',
            'password' => 'Password123!', 'role' => 'student',
        ]);

        $this->postJson('/api/auth/register', [
            'name' => 'Someone Else',
            'email' => 'taken@example.test',
            'password' => 'Password123!',
            'password_confirmation' => 'Password123!',
        ])->assertStatus(422)->assertJsonValidationErrors('email');

        $this->postJson('/api/auth/register', [
            'name' => 'Someone Else',
            'email' => 'new@example.test',
            'password' => 'short',
            'password_confirmation' => 'short',
        ])->assertStatus(422)->assertJsonValidationErrors('password');
    }

    public function test_login_returns_a_token_and_a_wrong_password_is_rejected(): void
    {
        User::create([
            'name' => 'Sara', 'email' => 'sara@example.test',
            'password' => 'Password123!', 'role' => 'student',
        ]);

        $this->postJson('/api/auth/login', [
            'email' => 'sara@example.test', 'password' => 'Password123!',
        ])->assertOk()->assertJsonStructure(['token', 'user']);

        $this->postJson('/api/auth/login', [
            'email' => 'sara@example.test', 'password' => 'wrong-password',
        ])->assertStatus(422)->assertJsonValidationErrors('email');
    }

    public function test_protected_routes_need_a_valid_token(): void
    {
        $this->getJson('/api/users/me')->assertUnauthorized();
        $this->withHeader('Authorization', 'Bearer not-a-token')->getJson('/api/users/me')->assertUnauthorized();
    }

    public function test_an_authenticated_user_can_read_and_update_the_profile(): void
    {
        User::create([
            'name' => 'Omar', 'email' => 'omar@example.test',
            'password' => 'Password123!', 'role' => 'student',
        ]);

        $token = $this->postJson('/api/auth/login', [
            'email' => 'omar@example.test', 'password' => 'Password123!',
        ])->json('token');

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->getJson('/api/users/me')
            ->assertOk()
            ->assertJsonPath('user.name', 'Omar');

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->putJson('/api/users/me', ['name' => 'Omar Tarek'])
            ->assertOk()
            ->assertJsonPath('user.name', 'Omar Tarek');
    }

    public function test_role_middleware_blocks_a_student_from_instructor_routes(): void
    {
        User::create([
            'name' => 'Student', 'email' => 'student@example.test',
            'password' => 'Password123!', 'role' => 'student',
        ]);

        $token = $this->postJson('/api/auth/login', [
            'email' => 'student@example.test', 'password' => 'Password123!',
        ])->json('token');

        $this->withHeader('Authorization', 'Bearer '.$token)
            ->getJson('/api/quizzes')
            ->assertForbidden();
    }
}
