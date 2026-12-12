package com.example.data.demo

import android.content.Context
import com.example.data.model.AdminStatsResponse
import com.example.data.model.AttemptAnswerResultDto
import com.example.data.model.AttemptResultDto
import com.example.data.model.AuthResponse
import com.example.data.model.CourseDto
import com.example.data.model.CreateOptionRequest
import com.example.data.model.LeaderboardEntryDto
import com.example.data.model.LeaderboardResponse
import com.example.data.model.MyAttemptDto
import com.example.data.model.PaginatedUsersResponse
import com.example.data.model.PaginationMetaDto
import com.example.data.model.QuestionAnalyticsDto
import com.example.data.model.QuestionDto
import com.example.data.model.QuizAnalyticsResponse
import com.example.data.model.QuizDto
import com.example.data.model.SavedAnswerDto
import com.example.data.model.ScoreBucketDto
import com.example.data.model.StartQuizResponse
import com.example.data.model.SubmitQuizResponse
import com.example.data.model.UserDto
import com.example.data.model.OptionDto
import com.example.data.remote.ApiResult
import java.io.File
import java.util.Locale

class DemoBackend(private val context: Context) {

    private data class StoredAttempt(
        val attemptId: Long,
        val quizId: Long,
        val userId: Long,
        val userName: String,
        val startedAt: Long,
        val endsAt: Long,
        var submittedAt: Long? = null,
        var status: String = "in_progress",
        val selectedAnswers: MutableMap<Long, Long> = mutableMapOf()
    )

    private var nextCourseId = 4L
    private var nextQuizId = 16L
    private var nextQuestionId = 200L
    private var nextOptionId = 1000L
    private var nextAttemptId = 90L

    private val users = mutableListOf(
        UserDto(id = 1L, name = "م. خالد المنصور", email = "admin@sgu.edu", role = "admin", isActive = true),
        UserDto(id = 2L, name = "د. سارة أحمد", email = "sarah@sgu.edu", role = "instructor", isActive = true),
        UserDto(id = 3L, name = "د. عمر الشريف", email = "omar@sgu.edu", role = "instructor", isActive = true),
        UserDto(id = 7L, name = "يوسف سلام", email = "st1@sgu.edu", role = "student", isActive = true),
        UserDto(id = 8L, name = "نور الهدى علي", email = "noor@sgu.edu", role = "student", isActive = true),
        UserDto(id = 9L, name = "أحمد طارق", email = "ahmed@sgu.edu", role = "student", isActive = true),
        UserDto(id = 10L, name = "مريم حسن", email = "mariam@sgu.edu", role = "student", isActive = true),
        UserDto(id = 11L, name = "كريم محمود", email = "karim@sgu.edu", role = "student", isActive = false)
    )

    private val courses = mutableListOf(
        CourseDto(
            id = 1L,
            title = "CS303 - Mobile Programming",
            description = "تطوير تطبيقات أندرويد باستخدام Kotlin و Jetpack Compose",
            joinCode = "MOB303",
            instructorName = "د. سارة أحمد",
            instructorId = 2L,
            quizCount = 3
        ),
        CourseDto(
            id = 2L,
            title = "CS204 - Data Structures",
            description = "هياكل البيانات والخوارزميات وتحليل التعقيد الزمني",
            joinCode = "DSA204",
            instructorName = "د. سارة أحمد",
            instructorId = 2L,
            quizCount = 2
        ),
        CourseDto(
            id = 3L,
            title = "AI401 - Applied Machine Learning",
            description = "أساسيات تعلم الآلة والشبكات العصبية الحديثة",
            joinCode = "ML401",
            instructorName = "د. عمر الشريف",
            instructorId = 3L,
            quizCount = 1
        )
    )

    // Student ID -> enrolled Course IDs
    private val enrollments = mutableMapOf(
        7L to mutableSetOf(1L, 2L),
        8L to mutableSetOf(1L, 2L, 3L),
        9L to mutableSetOf(1L),
        10L to mutableSetOf(1L, 2L)
    )

    private val now = System.currentTimeMillis()
    private val hour = 3_600_000L
    private val day = 24 * hour

    private val quizzes = mutableListOf(
        QuizDto(
            id = 11L,
            courseId = 1L,
            courseTitle = "CS303 - Mobile Programming",
            title = "Quiz 1 - Android Components & Compose",
            timeLimitMin = 15,
            startsAt = now - 2 * day,
            endsAt = now + 5 * day,
            maxAttempts = 3,
            shuffle = false,
            isPublished = true,
            questionCount = 4,
            attemptsUsed = 0,
            status = "available"
        ),
        QuizDto(
            id = 12L,
            courseId = 1L,
            courseTitle = "CS303 - Mobile Programming",
            title = "Quiz 2 - Coroutines & StateFlow",
            timeLimitMin = 20,
            startsAt = now + 1 * day,
            endsAt = now + 7 * day,
            maxAttempts = 2,
            shuffle = true,
            isPublished = true,
            questionCount = 3,
            attemptsUsed = 0,
            status = "upcoming"
        ),
        QuizDto(
            id = 13L,
            courseId = 1L,
            courseTitle = "CS303 - Mobile Programming",
            title = "Draft - Room & Offline Sync",
            timeLimitMin = 15,
            startsAt = now,
            endsAt = now + 7 * day,
            maxAttempts = 1,
            shuffle = false,
            isPublished = false,
            questionCount = 2,
            attemptsUsed = 0,
            status = "draft"
        ),
        QuizDto(
            id = 14L,
            courseId = 2L,
            courseTitle = "CS204 - Data Structures",
            title = "Midterm Review - Trees & Graphs",
            timeLimitMin = 10,
            startsAt = now - 3 * day,
            endsAt = now + 4 * day,
            maxAttempts = 2,
            shuffle = false,
            isPublished = true,
            questionCount = 3,
            attemptsUsed = 1,
            status = "done"
        ),
        QuizDto(
            id = 15L,
            courseId = 3L,
            courseTitle = "AI401 - Applied Machine Learning",
            title = "Quiz 1 - Regression & Evaluation",
            timeLimitMin = 15,
            startsAt = now - 1 * day,
            endsAt = now + 6 * day,
            maxAttempts = 2,
            shuffle = true,
            isPublished = true,
            questionCount = 3,
            attemptsUsed = 0,
            status = "available"
        )
    )

    private val questionsByQuiz = mutableMapOf<Long, MutableList<QuestionDto>>(
        11L to mutableListOf(
            QuestionDto(
                id = 41L,
                text = "أي من التالي يحفظ حالة الـ UI عند تدوير الشاشة (Configuration Change)؟",
                type = "mcq",
                points = 2,
                options = listOf(
                    OptionDto(101L, "Activity", false),
                    OptionDto(102L, "ViewModel", true),
                    OptionDto(103L, "BroadcastReceiver", false),
                    OptionDto(104L, "Intent", false)
                )
            ),
            QuestionDto(
                id = 42L,
                text = "في Jetpack Compose، أي دالة تُستخدم لحفظ حالة محلية عبر عمليات Recomposition؟",
                type = "mcq",
                points = 2,
                options = listOf(
                    OptionDto(105L, "remember", true),
                    OptionDto(106L, "LaunchedEffect", false),
                    OptionDto(107L, "Modifier.padding", false)
                )
            ),
            QuestionDto(
                id = 43L,
                text = "StateFlow يتطلب وجود قيمة ابتدائية (Initial Value) عند إنشائه.",
                type = "tf",
                points = 2,
                options = listOf(
                    OptionDto(108L, "صح (True)", true),
                    OptionDto(109L, "خطأ (False)", false)
                )
            ),
            QuestionDto(
                id = 44L,
                text = "ما المكتبة الموصى بها لتحميل الصور بكفاءة في Compose؟",
                type = "mcq",
                points = 2,
                options = listOf(
                    OptionDto(110L, "Retrofit", false),
                    OptionDto(111L, "Moshi", false),
                    OptionDto(112L, "Coil", true),
                    OptionDto(113L, "DataStore", false)
                )
            )
        ),
        12L to mutableListOf(
            QuestionDto(
                id = 45L,
                text = "أي Dispatcher مناسب لعمليات الشبكة وقراءة الملفات؟",
                type = "mcq",
                points = 3,
                options = listOf(
                    OptionDto(114L, "Dispatchers.Main", false),
                    OptionDto(115L, "Dispatchers.IO", true),
                    OptionDto(116L, "Dispatchers.Unconfined", false)
                )
            ),
            QuestionDto(
                id = 46L,
                text = "collectAsStateWithLifecycle يتوقف عن جمع البيانات تلقائياً عند توقف الشاشة في الخلفية.",
                type = "tf",
                points = 2,
                options = listOf(
                    OptionDto(117L, "صح (True)", true),
                    OptionDto(118L, "خطأ (False)", false)
                )
            ),
            QuestionDto(
                id = 47L,
                text = "أي من التالي يُعد Cold Stream في Kotlin Coroutines؟",
                type = "mcq",
                points = 3,
                options = listOf(
                    OptionDto(119L, "Flow", true),
                    OptionDto(120L, "MutableStateFlow", false)
                )
            )
        ),
        13L to mutableListOf(
            QuestionDto(
                id = 48L,
                text = "يستخدم Room مكتبة KSP لتوليد كود الـ DAO وقت الترجمة (Compile Time).",
                type = "tf",
                points = 2,
                options = listOf(
                    OptionDto(121L, "صح (True)", true),
                    OptionDto(122L, "خطأ (False)", false)
                )
            ),
            QuestionDto(
                id = 49L,
                text = "أي Annotation يُستخدم لتعريف جدول قاعدة بيانات في Room؟",
                type = "mcq",
                points = 2,
                options = listOf(
                    OptionDto(123L, "@Entity", true),
                    OptionDto(124L, "@Dao", false),
                    OptionDto(125L, "@Query", false)
                )
            )
        ),
        14L to mutableListOf(
            QuestionDto(
                id = 50L,
                text = "ما التعقيد الزمني للبحث في Binary Search Tree متوازنة؟",
                type = "mcq",
                points = 3,
                options = listOf(
                    OptionDto(126L, "O(1)", false),
                    OptionDto(127L, "O(log n)", true),
                    OptionDto(128L, "O(n)", false)
                )
            ),
            QuestionDto(
                id = 51L,
                text = "خوارزمية BFS تستخدم Queue لزيارة العقد مستوى بمستوى.",
                type = "tf",
                points = 2,
                options = listOf(
                    OptionDto(129L, "صح (True)", true),
                    OptionDto(130L, "خطأ (False)", false)
                )
            ),
            QuestionDto(
                id = 52L,
                text = "أي بنية بيانات تعمل بمبدأ LIFO (آخر من يدخل أول من يخرج)؟",
                type = "mcq",
                points = 3,
                options = listOf(
                    OptionDto(131L, "Queue", false),
                    OptionDto(132L, "Stack", true),
                    OptionDto(133L, "Heap", false)
                )
            )
        ),
        15L to mutableListOf(
            QuestionDto(
                id = 53L,
                text = "ما المقياس الأنسب لتقييم نموذج انحدار خطي (Linear Regression)؟",
                type = "mcq",
                points = 2,
                options = listOf(
                    OptionDto(134L, "RMSE / MSE", true),
                    OptionDto(135L, "Cross-Entropy Loss فقط", false)
                )
            ),
            QuestionDto(
                id = 54L,
                text = "تقسيم البيانات إلى Train و Validation يساعد في اكتشاف الـ Overfitting.",
                type = "tf",
                points = 2,
                options = listOf(
                    OptionDto(136L, "صح (True)", true),
                    OptionDto(137L, "خطأ (False)", false)
                )
            ),
            QuestionDto(
                id = 55L,
                text = "أي خوارزمية تُستخدم للتصنيف الثنائي؟",
                type = "mcq",
                points = 2,
                options = listOf(
                    OptionDto(138L, "Logistic Regression", true),
                    OptionDto(139L, "K-Means Clustering", false)
                )
            )
        )
    )

    private val attempts = mutableListOf(
        // Completed attempts by student 7 (يوسف سلام) and peers for realistic Leaderboard, History & Analytics!
        StoredAttempt(
            attemptId = 81L,
            quizId = 14L,
            userId = 7L,
            userName = "يوسف سلام",
            startedAt = now - 2 * day,
            endsAt = now - 2 * day + 600_000L,
            submittedAt = now - 2 * day + 310_000L,
            status = "submitted",
            selectedAnswers = mutableMapOf(50L to 127L, 51L to 129L, 52L to 131L) // 5/8 pts
        ),
        StoredAttempt(
            attemptId = 82L,
            quizId = 14L,
            userId = 8L,
            userName = "نور الهدى علي",
            startedAt = now - 2 * day,
            endsAt = now - 2 * day + 600_000L,
            submittedAt = now - 2 * day + 265_000L,
            status = "submitted",
            selectedAnswers = mutableMapOf(50L to 127L, 51L to 129L, 52L to 132L) // 8/8 pts
        ),
        StoredAttempt(
            attemptId = 83L,
            quizId = 11L,
            userId = 8L,
            userName = "نور الهدى علي",
            startedAt = now - 1 * day,
            endsAt = now - 1 * day + 900_000L,
            submittedAt = now - 1 * day + 410_000L,
            status = "submitted",
            selectedAnswers = mutableMapOf(41L to 102L, 42L to 105L, 43L to 108L, 44L to 112L) // 8/8
        ),
        StoredAttempt(
            attemptId = 84L,
            quizId = 11L,
            userId = 9L,
            userName = "أحمد طارق",
            startedAt = now - 1 * day,
            endsAt = now - 1 * day + 900_000L,
            submittedAt = now - 1 * day + 520_000L,
            status = "submitted",
            selectedAnswers = mutableMapOf(41L to 102L, 42L to 105L, 43L to 109L, 44L to 112L) // 6/8
        ),
        StoredAttempt(
            attemptId = 85L,
            quizId = 11L,
            userId = 10L,
            userName = "مريم حسن",
            startedAt = now - 12 * hour,
            endsAt = now - 12 * hour + 900_000L,
            submittedAt = now - 12 * hour + 605_000L,
            status = "submitted",
            selectedAnswers = mutableMapOf(41L to 101L, 42L to 105L, 43L to 108L, 44L to 110L) // 4/8
        )
    )

    fun loginAsDemoRole(role: String): AuthResponse {
        val target = when (role.lowercase()) {
            "admin" -> users.first { it.role == "admin" }
            "instructor" -> users.first { it.role == "instructor" }
            else -> users.first { it.role == "student" }
        }
        return AuthResponse(user = target, token = "demo-token-${target.id}")
    }

    fun updateMe(userId: Long, name: String): ApiResult<UserDto> {
        val idx = users.indexOfFirst { it.id == userId }
        if (idx < 0) return ApiResult.Error(404, "User not found")
        val updated = users[idx].copy(name = name.trim())
        users[idx] = updated
        return ApiResult.Success(updated)
    }

    fun getMyCourses(user: UserDto): ApiResult<List<CourseDto>> {
        val list = when (user.role.lowercase()) {
            "admin" -> courses.toList()
            "instructor" -> courses.filter { it.instructorId == user.id }
            else -> {
                val enrolled = enrollments[user.id] ?: emptySet()
                courses.filter { it.id in enrolled }
            }
        }.map { c ->
            c.copy(quizCount = quizzes.count { it.courseId == c.id })
        }
        return ApiResult.Success(list)
    }

    fun createCourse(user: UserDto, title: String, description: String?): ApiResult<CourseDto> {
        if (user.role.lowercase() != "instructor") {
            return ApiResult.Error(403, "متاح للمحاضر فقط")
        }
        val id = nextCourseId++
        val prefix = title.trim().take(3).uppercase(Locale.US).filter { it.isLetterOrDigit() }.ifEmpty { "CRS" }
        val course = CourseDto(
            id = id,
            title = title.trim(),
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            joinCode = "${prefix}${100 + id}",
            instructorName = user.name,
            instructorId = user.id,
            quizCount = 0
        )
        courses.add(0, course)
        return ApiResult.Success(course)
    }

    fun joinCourse(user: UserDto, joinCode: String): ApiResult<CourseDto> {
        if (user.role.lowercase() != "student") {
            return ApiResult.Error(403, "الانضمام بالكود متاح للطلاب فقط")
        }
        val course = courses.firstOrNull { it.joinCode.equals(joinCode.trim(), ignoreCase = true) }
            ?: return ApiResult.Error(404, "كود المقرر غير صحيح (جرب MOB303 أو DSA204 أو ML401)")
        val set = enrollments.getOrPut(user.id) { mutableSetOf() }
        if (!set.add(course.id)) {
            return ApiResult.Error(409, "أنت مسجل بالفعل في هذا المقرر")
        }
        return ApiResult.Success(course.copy(quizCount = quizzes.count { it.courseId == course.id }))
    }

    private fun computeQuizForCaller(quiz: QuizDto, user: UserDto): QuizDto {
        val qs = questionsByQuiz[quiz.id].orEmpty()
        val myAttemptsCount = attempts.count { it.quizId == quiz.id && it.userId == user.id && it.status != "in_progress" }
        val nowMs = System.currentTimeMillis()
        val computedStatus = when {
            !quiz.isPublished -> "draft"
            nowMs < quiz.startsAt -> "upcoming"
            myAttemptsCount >= quiz.maxAttempts -> "done"
            nowMs > quiz.endsAt -> "closed"
            myAttemptsCount > 0 -> "available"
            else -> "available"
        }
        return quiz.copy(
            questionCount = qs.size,
            attemptsUsed = myAttemptsCount,
            status = computedStatus
        )
    }

    fun getCourseQuizzes(user: UserDto, courseId: Long): ApiResult<List<QuizDto>> {
        val list = quizzes.filter { it.courseId == courseId }
            .filter { user.role != "student" || it.isPublished }
            .map { computeQuizForCaller(it, user) }
        return ApiResult.Success(list)
    }

    fun createQuiz(
        user: UserDto,
        courseId: Long,
        title: String,
        timeLimitMin: Int,
        startsAt: Long,
        endsAt: Long,
        maxAttempts: Int,
        shuffle: Boolean
    ): ApiResult<QuizDto> {
        val course = courses.firstOrNull { it.id == courseId }
            ?: return ApiResult.Error(404, "Course not found")
        if (course.instructorId != user.id && user.role != "admin") {
            return ApiResult.Error(403, "Forbidden")
        }
        val quiz = QuizDto(
            id = nextQuizId++,
            courseId = courseId,
            courseTitle = course.title,
            title = title.trim(),
            timeLimitMin = timeLimitMin,
            startsAt = startsAt,
            endsAt = endsAt,
            maxAttempts = maxAttempts,
            shuffle = shuffle,
            isPublished = false,
            questionCount = 0,
            attemptsUsed = 0,
            status = "draft"
        )
        quizzes.add(0, quiz)
        questionsByQuiz[quiz.id] = mutableListOf()
        return ApiResult.Success(quiz)
    }

    fun getAvailableQuizzes(user: UserDto): ApiResult<List<QuizDto>> {
        val enrolled = enrollments[user.id] ?: emptySet()
        val list = quizzes
            .filter { it.isPublished && (user.role != "student" || it.courseId in enrolled) }
            .map { computeQuizForCaller(it, user) }
            .sortedBy {
                when (it.status) {
                    "available" -> 0
                    "upcoming" -> 1
                    "done" -> 2
                    else -> 3
                }
            }
        return ApiResult.Success(list)
    }

    fun publishQuiz(quizId: Long, isPublished: Boolean, user: UserDto): ApiResult<QuizDto> {
        val idx = quizzes.indexOfFirst { it.id == quizId }
        if (idx < 0) return ApiResult.Error(404, "Quiz not found")
        val qs = questionsByQuiz[quizId].orEmpty()
        if (isPublished && qs.isEmpty()) {
            return ApiResult.Error(400, "لا يمكن نشر اختبار بدون أسئلة")
        }
        val updated = quizzes[idx].copy(isPublished = isPublished)
        quizzes[idx] = updated
        return ApiResult.Success(computeQuizForCaller(updated, user))
    }

    fun getQuizQuestions(quizId: Long): ApiResult<List<QuestionDto>> {
        return ApiResult.Success(questionsByQuiz[quizId]?.toList().orEmpty())
    }

    fun createQuestion(
        quizId: Long,
        text: String,
        type: String,
        points: Int,
        options: List<CreateOptionRequest>
    ): ApiResult<QuestionDto> {
        val qList = questionsByQuiz.getOrPut(quizId) { mutableListOf() }
        val qId = nextQuestionId++
        val builtOptions = options.map {
            OptionDto(id = nextOptionId++, text = it.text, isCorrect = it.isCorrect)
        }
        val question = QuestionDto(
            id = qId,
            text = text.trim(),
            type = type,
            points = points,
            options = builtOptions
        )
        qList.add(question)
        return ApiResult.Success(question)
    }

    fun deleteQuestion(questionId: Long): ApiResult<Boolean> {
        questionsByQuiz.values.forEach { list ->
            if (list.removeAll { it.id == questionId }) {
                return ApiResult.Success(true)
            }
        }
        return ApiResult.Error(404, "Question not found")
    }

    fun startQuiz(user: UserDto, quizId: Long): ApiResult<StartQuizResponse> {
        val quiz = quizzes.firstOrNull { it.id == quizId }
            ?: return ApiResult.Error(404, "Quiz not found")
        if (!quiz.isPublished) return ApiResult.Error(404, "الاختبار غير منشور")
        val qs = questionsByQuiz[quizId].orEmpty()
        if (qs.isEmpty()) return ApiResult.Error(400, "الاختبار لا يحتوي على أسئلة")

        val active = attempts.firstOrNull {
            it.quizId == quizId && it.userId == user.id && it.status == "in_progress"
        }
        val nowMs = System.currentTimeMillis()
        val attempt = if (active != null && active.endsAt > nowMs) {
            active
        } else {
            val doneCount = attempts.count { it.quizId == quizId && it.userId == user.id && it.status != "in_progress" }
            if (doneCount >= quiz.maxAttempts) {
                return ApiResult.Error(409, "لقد استنفدت الحد الأقصى للمحاولات")
            }
            val created = StoredAttempt(
                attemptId = nextAttemptId++,
                quizId = quizId,
                userId = user.id,
                userName = user.name,
                startedAt = nowMs,
                endsAt = nowMs + quiz.timeLimitMin * 60_000L
            )
            attempts.add(created)
            created
        }

        val maskedQuestions = (if (quiz.shuffle) qs.shuffled() else qs).map { q ->
            q.copy(options = q.options.map { it.copy(isCorrect = false) })
        }
        val saved = attempt.selectedAnswers.entries.map { (qid, oid) ->
            SavedAnswerDto(questionId = qid, optionId = oid)
        }

        return ApiResult.Success(
            StartQuizResponse(
                attemptId = attempt.attemptId,
                quizId = quizId,
                startedAt = attempt.startedAt,
                endsAt = attempt.endsAt,
                serverTime = nowMs,
                questions = maskedQuestions,
                savedAnswers = saved
            )
        )
    }

    fun saveAnswer(attemptId: Long, questionId: Long, optionId: Long): ApiResult<Boolean> {
        val attempt = attempts.firstOrNull { it.attemptId == attemptId }
            ?: return ApiResult.Error(404, "Attempt not found")
        if (attempt.status != "in_progress") {
            return ApiResult.Error(400, "تم تسليم هذا الاختبار بالفعل")
        }
        attempt.selectedAnswers[questionId] = optionId
        return ApiResult.Success(true)
    }

    private fun scoreAttempt(attempt: StoredAttempt): Pair<Double, Double> {
        val qs = questionsByQuiz[attempt.quizId].orEmpty()
        var score = 0.0
        var total = 0.0
        qs.forEach { q ->
            total += q.points
            val selectedId = attempt.selectedAnswers[q.id]
            val correctId = q.options.firstOrNull { it.isCorrect }?.id
            if (selectedId != null && selectedId == correctId) {
                score += q.points
            }
        }
        return score to total
    }

    fun submitQuiz(attemptId: Long, timedOut: Boolean): ApiResult<SubmitQuizResponse> {
        val attempt = attempts.firstOrNull { it.attemptId == attemptId }
            ?: return ApiResult.Error(404, "Attempt not found")
        if (attempt.status == "in_progress") {
            attempt.submittedAt = System.currentTimeMillis()
            attempt.status = if (timedOut) "timed_out" else "submitted"
        }
        val (score, total) = scoreAttempt(attempt)
        return ApiResult.Success(
            SubmitQuizResponse(
                attemptId = attempt.attemptId,
                score = score,
                total = total,
                status = attempt.status
            )
        )
    }

    fun getAttemptResult(attemptId: Long): ApiResult<AttemptResultDto> {
        val attempt = attempts.firstOrNull { it.attemptId == attemptId }
            ?: return ApiResult.Error(404, "Attempt not found")
        val quiz = quizzes.firstOrNull { it.id == attempt.quizId }
            ?: return ApiResult.Error(404, "Quiz not found")
        val qs = questionsByQuiz[attempt.quizId].orEmpty()

        var score = 0.0
        var total = 0.0
        var correctCount = 0
        var wrongCount = 0

        val breakdown = qs.map { q ->
            total += q.points
            val selId = attempt.selectedAnswers[q.id]
            val selOpt = q.options.firstOrNull { it.id == selId }
            val corOpt = q.options.firstOrNull { it.isCorrect }
            val isCorrect = selId != null && selId == corOpt?.id
            if (isCorrect) {
                score += q.points
                correctCount++
            } else {
                wrongCount++
            }
            AttemptAnswerResultDto(
                questionId = q.id,
                text = q.text,
                points = q.points,
                selectedOptionId = selId,
                selectedOptionText = selOpt?.text,
                correctOptionId = corOpt?.id,
                correctOptionText = corOpt?.text,
                isCorrect = isCorrect
            )
        }

        val percent = if (total > 0) ((score / total) * 100).toInt() else 0
        val durationSec = (((attempt.submittedAt ?: System.currentTimeMillis()) - attempt.startedAt) / 1000L)
            .toInt()
            .coerceAtLeast(1)

        val leaderboard = computeLeaderboardEntries(attempt.quizId, attempt.userId)
        val rank = leaderboard.firstOrNull { it.isMe }?.rank

        return ApiResult.Success(
            AttemptResultDto(
                attemptId = attempt.attemptId,
                quizId = attempt.quizId,
                quizTitle = quiz.title,
                score = score,
                total = total,
                percent = percent,
                correct = correctCount,
                wrong = wrongCount,
                durationSec = durationSec,
                rank = rank,
                answers = breakdown
            )
        )
    }

    fun getMyAttempts(user: UserDto): ApiResult<List<MyAttemptDto>> {
        val mine = attempts
            .filter { it.userId == user.id && it.status != "in_progress" }
            .sortedByDescending { it.submittedAt ?: 0L }
            .mapNotNull { att ->
                val quiz = quizzes.firstOrNull { it.id == att.quizId } ?: return@mapNotNull null
                val (score, total) = scoreAttempt(att)
                MyAttemptDto(
                    attemptId = att.attemptId,
                    quizId = att.quizId,
                    quizTitle = quiz.title,
                    courseTitle = quiz.courseTitle ?: "Course",
                    score = score,
                    total = total,
                    submittedAt = att.submittedAt ?: att.startedAt
                )
            }
        return ApiResult.Success(mine)
    }

    private fun computeLeaderboardEntries(quizId: Long, currentUserId: Long): List<LeaderboardEntryDto> {
        val completed = attempts
            .filter { it.quizId == quizId && it.status != "in_progress" }
            .groupBy { it.userId }
            .mapValues { (_, list) ->
                list.maxByOrNull { scoreAttempt(it).first }!!
            }
            .values
            .sortedWith(
                compareByDescending<StoredAttempt> { scoreAttempt(it).first }
                    .thenBy { (it.submittedAt ?: Long.MAX_VALUE) - it.startedAt }
            )

        return completed.mapIndexed { idx, att ->
            val durationSec = (((att.submittedAt ?: att.startedAt) - att.startedAt) / 1000L).toInt().coerceAtLeast(1)
            LeaderboardEntryDto(
                rank = idx + 1,
                userName = att.userName,
                score = scoreAttempt(att).first,
                durationSec = durationSec,
                isMe = att.userId == currentUserId
            )
        }
    }

    fun getQuizLeaderboard(quizId: Long, currentUserId: Long): ApiResult<LeaderboardResponse> {
        val items = computeLeaderboardEntries(quizId, currentUserId)
        return ApiResult.Success(
            LeaderboardResponse(
                items = items,
                me = items.firstOrNull { it.isMe }
            )
        )
    }

    fun getQuizAnalytics(quizId: Long): ApiResult<QuizAnalyticsResponse> {
        val quiz = quizzes.firstOrNull { it.id == quizId }
            ?: return ApiResult.Error(404, "Quiz not found")
        val qs = questionsByQuiz[quizId].orEmpty()
        val submitted = attempts.filter { it.quizId == quizId && it.status != "in_progress" }

        if (submitted.isEmpty()) {
            return ApiResult.Success(
                QuizAnalyticsResponse(
                    quizTitle = quiz.title,
                    attempts = 0,
                    avg = 0.0,
                    max = 0.0,
                    min = 0.0,
                    distribution = listOf(
                        ScoreBucketDto("0-20%", 0),
                        ScoreBucketDto("21-40%", 0),
                        ScoreBucketDto("41-60%", 0),
                        ScoreBucketDto("61-80%", 0),
                        ScoreBucketDto("81-100%", 0)
                    ),
                    questions = qs.map { QuestionAnalyticsDto(it.id, it.text, 0.0) }
                )
            )
        }

        val scores = submitted.map { scoreAttempt(it) }
        val rawScores = scores.map { it.first }
        val buckets = intArrayOf(0, 0, 0, 0, 0)
        scores.forEach { (sc, tot) ->
            val pct = if (tot > 0) (sc / tot) * 100.0 else 0.0
            when {
                pct <= 20.0 -> buckets[0]++
                pct <= 40.0 -> buckets[1]++
                pct <= 60.0 -> buckets[2]++
                pct <= 80.0 -> buckets[3]++
                else -> buckets[4]++
            }
        }

        val qAnalytics = qs.map { q ->
            val correctId = q.options.firstOrNull { it.isCorrect }?.id
            val correctHits = submitted.count { it.selectedAnswers[q.id] == correctId }
            val rate = (correctHits.toDouble() / submitted.size.toDouble()) * 100.0
            QuestionAnalyticsDto(q.id, q.text, rate)
        }

        return ApiResult.Success(
            QuizAnalyticsResponse(
                quizTitle = quiz.title,
                attempts = submitted.size,
                avg = rawScores.average(),
                max = rawScores.maxOrNull() ?: 0.0,
                min = rawScores.minOrNull() ?: 0.0,
                distribution = listOf(
                    ScoreBucketDto("0-20%", buckets[0]),
                    ScoreBucketDto("21-40%", buckets[1]),
                    ScoreBucketDto("41-60%", buckets[2]),
                    ScoreBucketDto("61-80%", buckets[3]),
                    ScoreBucketDto("81-100%", buckets[4])
                ),
                questions = qAnalytics
            )
        )
    }

    fun exportCsvFile(quizId: Long): ApiResult<File> {
        val submitted = attempts.filter { it.quizId == quizId && it.status != "in_progress" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, "quiz_${quizId}_results.csv")
        val sb = StringBuilder("\uFEFFname,score,duration_sec,submitted_at\n")
        submitted.forEach { att ->
            val (score, _) = scoreAttempt(att)
            val dur = (((att.submittedAt ?: att.startedAt) - att.startedAt) / 1000L).toInt().coerceAtLeast(1)
            sb.append("\"${att.userName}\",$score,$dur,${att.submittedAt ?: att.startedAt}\n")
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return ApiResult.Success(outFile)
    }

    fun getAdminStats(): ApiResult<AdminStatsResponse> {
        return ApiResult.Success(
            AdminStatsResponse(
                users = users.size,
                courses = courses.size,
                quizzes = quizzes.size
            )
        )
    }

    fun getAdminUsers(activeOnly: Boolean, page: Int, perPage: Int): ApiResult<PaginatedUsersResponse> {
        val filtered = if (activeOnly) users.filter { it.isActive } else users.toList()
        val total = filtered.size
        val lastPage = ((total + perPage - 1) / perPage).coerceAtLeast(1)
        val safePage = page.coerceIn(1, lastPage)
        val from = (safePage - 1) * perPage
        val to = (from + perPage).coerceAtMost(total)
        val slice = if (from < to) filtered.subList(from, to) else emptyList()
        return ApiResult.Success(
            PaginatedUsersResponse(
                data = slice,
                meta = PaginationMetaDto(
                    currentPage = safePage,
                    perPage = perPage,
                    total = total,
                    lastPage = lastPage
                )
            )
        )
    }

    fun setUserActive(currentUserId: Long, userId: Long, isActive: Boolean): ApiResult<UserDto> {
        if (currentUserId == userId) return ApiResult.Error(400, "لا يمكنك تعطيل حسابك الحالي")
        val idx = users.indexOfFirst { it.id == userId }
        if (idx < 0) return ApiResult.Error(404, "User not found")
        val updated = users[idx].copy(isActive = isActive)
        users[idx] = updated
        return ApiResult.Success(updated)
    }

    fun setUserRole(currentUserId: Long, userId: Long, role: String): ApiResult<UserDto> {
        if (currentUserId == userId) return ApiResult.Error(400, "لا يمكنك تغيير صلاحيتك الحالية")
        val idx = users.indexOfFirst { it.id == userId }
        if (idx < 0) return ApiResult.Error(404, "User not found")
        val updated = users[idx].copy(role = role)
        users[idx] = updated
        return ApiResult.Success(updated)
    }
}
