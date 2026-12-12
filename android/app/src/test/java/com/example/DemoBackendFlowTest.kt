package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.demo.DemoBackend
import com.example.data.model.CreateOptionRequest
import com.example.data.remote.ApiResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DemoBackendFlowTest {

    private lateinit var backend: DemoBackend

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        backend = DemoBackend(context)
    }

    @Test
    fun `student joins course, takes quiz, submits, and views result and leaderboard`() {
        val student = backend.loginAsDemoRole("student").user
        assertEquals("student", student.role)

        // Join ML401 (case-insensitive)
        val joinRes = backend.joinCourse(student, "ml401")
        assertTrue(joinRes is ApiResult.Success)
        assertEquals("ML401", (joinRes as ApiResult.Success).data.joinCode)

        // Duplicate join returns 409
        val dupJoin = backend.joinCourse(student, "ML401")
        assertTrue(dupJoin is ApiResult.Error && dupJoin.code == 409)

        // Start Quiz 11
        val startRes = backend.startQuiz(student, 11L)
        assertTrue(startRes is ApiResult.Success)
        val started = (startRes as ApiResult.Success).data
        assertEquals(4, started.questions.size)
        // Server masks is_correct as false during active attempt
        assertTrue(started.questions.all { q -> q.options.all { !it.isCorrect } })

        // Answer all 4 questions (2 correct, 2 wrong -> 4/8 pts)
        backend.saveAnswer(started.attemptId, 41L, 102L) // ViewModel (correct)
        backend.saveAnswer(started.attemptId, 42L, 105L) // remember (correct)
        backend.saveAnswer(started.attemptId, 43L, 109L) // wrong
        backend.saveAnswer(started.attemptId, 44L, 110L) // wrong

        val submitRes = backend.submitQuiz(started.attemptId, timedOut = false)
        assertTrue(submitRes is ApiResult.Success)
        val submitted = (submitRes as ApiResult.Success).data
        assertEquals(4.0, submitted.score, 0.01)
        assertEquals(8.0, submitted.total, 0.01)

        val resultRes = backend.getAttemptResult(started.attemptId)
        assertTrue(resultRes is ApiResult.Success)
        val result = (resultRes as ApiResult.Success).data
        assertEquals(50, result.percent)
        assertEquals(2, result.correct)
        assertEquals(2, result.wrong)
        assertNotNull(result.rank)

        val lbRes = backend.getQuizLeaderboard(11L, student.id)
        assertTrue(lbRes is ApiResult.Success)
        assertTrue((lbRes as ApiResult.Success).data.me?.isMe == true)
    }

    @Test
    fun `instructor creates course, authors quiz, validates empty publish, publishes, and exports csv`() {
        val instructor = backend.loginAsDemoRole("instructor").user
        assertEquals("instructor", instructor.role)

        val courseRes = backend.createCourse(instructor, "SE401 - Software Testing", "Automated testing")
        assertTrue(courseRes is ApiResult.Success)
        val course = (courseRes as ApiResult.Success).data

        val now = System.currentTimeMillis()
        val quizRes = backend.createQuiz(
            user = instructor,
            courseId = course.id,
            title = "Unit Testing Quiz",
            timeLimitMin = 15,
            startsAt = now,
            endsAt = now + 86_400_000L,
            maxAttempts = 2,
            shuffle = false
        )
        assertTrue(quizRes is ApiResult.Success)
        val quiz = (quizRes as ApiResult.Success).data
        assertFalse(quiz.isPublished)

        // Publishing with 0 questions must fail with 400
        val emptyPublish = backend.publishQuiz(quiz.id, true, instructor)
        assertTrue(emptyPublish is ApiResult.Error && emptyPublish.code == 400)

        // Add question and publish
        val qRes = backend.createQuestion(
            quizId = quiz.id,
            text = "Robolectric runs Android tests on the JVM.",
            type = "tf",
            points = 5,
            options = listOf(
                CreateOptionRequest("True", isCorrect = true),
                CreateOptionRequest("False", isCorrect = false)
            )
        )
        assertTrue(qRes is ApiResult.Success)

        val published = backend.publishQuiz(quiz.id, true, instructor)
        assertTrue(published is ApiResult.Success && published.data.isPublished)

        // Export CSV for Quiz 11 (has existing attempts)
        val csvRes = backend.exportCsvFile(11L)
        assertTrue(csvRes is ApiResult.Success)
        val csvText = (csvRes as ApiResult.Success).data.readText(Charsets.UTF_8)
        assertTrue(csvText.contains("name,score,duration_sec,submitted_at"))
    }

    @Test
    fun `admin views stats, filters users, and prevents self modification`() {
        val admin = backend.loginAsDemoRole("admin").user
        assertEquals("admin", admin.role)

        val stats = backend.getAdminStats() as ApiResult.Success
        assertTrue(stats.data.users >= 5)

        val activeUsers = backend.getAdminUsers(activeOnly = true, page = 1, perPage = 20) as ApiResult.Success
        assertTrue(activeUsers.data.data.all { it.isActive })

        // Self-modification blocked
        val selfToggle = backend.setUserActive(admin.id, admin.id, false)
        assertTrue(selfToggle is ApiResult.Error && selfToggle.code == 400)

        // Deactivate another user works
        val otherToggle = backend.setUserActive(admin.id, 7L, false)
        assertTrue(otherToggle is ApiResult.Success && !otherToggle.data.isActive)
    }
}
