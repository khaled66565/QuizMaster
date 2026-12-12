package com.example.ui

import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.AppContainer
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AttemptResultScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CourseDetailScreen
import com.example.ui.screens.CoursesTabScreen
import com.example.ui.screens.HistoryTabScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.ProfileTabScreen
import com.example.ui.screens.QuizBuilderScreen
import com.example.ui.screens.QuizzesTabScreen
import com.example.ui.screens.TakeQuizScreen
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.AnalyticsViewModel
import com.example.ui.viewmodel.AttemptResultViewModel
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.CourseDetailViewModel
import com.example.ui.viewmodel.CoursesViewModel
import com.example.ui.viewmodel.LeaderboardViewModel
import com.example.ui.viewmodel.ProfileViewModel
import com.example.ui.viewmodel.QuizBuilderViewModel
import com.example.ui.viewmodel.QuizzesHomeViewModel
import com.example.ui.viewmodel.TakeQuizViewModel

private data class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private object AppRoutes {
    const val TAB_QUIZZES = "tab_quizzes"
    const val TAB_COURSES = "tab_courses"
    const val TAB_HISTORY = "tab_history"
    const val TAB_ADMIN = "tab_admin"
    const val TAB_PROFILE = "tab_profile"

    const val COURSE_DETAIL = "course_detail/{courseId}"
    const val QUIZ_BUILDER = "quiz_builder/{quizId}/{quizTitle}/{isPublished}"
    const val TAKE_QUIZ = "take_quiz/{quizId}/{quizTitle}"
    const val ATTEMPT_RESULT = "attempt_result/{attemptId}"
    const val LEADERBOARD = "leaderboard/{quizId}/{quizTitle}"
    const val ANALYTICS = "analytics/{quizId}/{quizTitle}"

    fun courseDetail(courseId: Long) = "course_detail/$courseId"
    fun quizBuilder(quizId: Long, quizTitle: String, isPublished: Boolean) =
        "quiz_builder/$quizId/${Uri.encode(quizTitle)}/$isPublished"
    fun takeQuiz(quizId: Long, quizTitle: String) =
        "take_quiz/$quizId/${Uri.encode(quizTitle)}"
    fun attemptResult(attemptId: Long) = "attempt_result/$attemptId"
    fun leaderboard(quizId: Long, quizTitle: String) =
        "leaderboard/$quizId/${Uri.encode(quizTitle)}"
    fun analytics(quizId: Long, quizTitle: String) =
        "analytics/$quizId/${Uri.encode(quizTitle)}"
}

@Composable
fun QuizMasterApp(container: AppContainer) {
    val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory(container.repository))
    val session by authViewModel.sessionState.collectAsStateWithLifecycle()

    val user = session.user
    if (!session.isLoggedIn || user == null) {
        AuthScreen(viewModel = authViewModel)
        return
    }

    val navController = rememberNavController()
    val role = user.role.lowercase()

    val tabs = remember(role) {
        when (role) {
            "admin" -> listOf(
                MainTab(AppRoutes.TAB_ADMIN, "Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
                MainTab(AppRoutes.TAB_COURSES, "Courses", Icons.Rounded.Book, Icons.Outlined.Book),
                MainTab(AppRoutes.TAB_PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
            )
            "instructor" -> listOf(
                MainTab(AppRoutes.TAB_COURSES, "Courses", Icons.Rounded.Book, Icons.Outlined.Book),
                MainTab(AppRoutes.TAB_PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
            )
            else -> listOf(
                MainTab(AppRoutes.TAB_QUIZZES, "Quizzes", Icons.Rounded.Quiz, Icons.Outlined.Quiz),
                MainTab(AppRoutes.TAB_COURSES, "Courses", Icons.Rounded.Book, Icons.Outlined.Book),
                MainTab(AppRoutes.TAB_HISTORY, "History", Icons.Rounded.History, Icons.Outlined.History),
                MainTab(AppRoutes.TAB_PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
            )
        }
    }

    val startTabRoute = remember(role) {
        when (role) {
            "admin" -> AppRoutes.TAB_ADMIN
            "instructor" -> AppRoutes.TAB_COURSES
            else -> AppRoutes.TAB_QUIZZES
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = tabs.any { it.route == currentRoute }

    // Shared tab ViewModels scoped to authenticated session
    val coursesViewModel: CoursesViewModel = viewModel(
        key = "courses_${user.id}",
        factory = CoursesViewModel.Factory(container.repository)
    )
    val quizzesHomeViewModel: QuizzesHomeViewModel = viewModel(
        key = "quizzes_home_${user.id}",
        factory = QuizzesHomeViewModel.Factory(container.repository)
    )
    val profileViewModel: ProfileViewModel = viewModel(
        key = "profile_${user.id}",
        factory = ProfileViewModel.Factory(container.repository)
    )
    val adminViewModel: AdminViewModel? = if (role == "admin") {
        viewModel(
            key = "admin_${user.id}",
            factory = AdminViewModel.Factory(container.repository)
        )
    } else null

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(startTabRoute) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavigationRail) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(startTabRoute) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (session.isDemoMode) {
                        Surface(
                            color = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Demo Mode • بيانات تجريبية (${user.name})",
                                style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .align(Alignment.CenterHorizontally)
                            )
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = startTabRoute,
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (session.isDemoMode) {
                                    Modifier.consumeWindowInsets(WindowInsets.statusBars)
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                    composable(AppRoutes.TAB_QUIZZES) {
                        QuizzesTabScreen(
                            viewModel = quizzesHomeViewModel,
                            onStartQuiz = { quiz ->
                                navController.navigate(AppRoutes.takeQuiz(quiz.id, quiz.title))
                            },
                            onOpenLeaderboard = { quiz ->
                                navController.navigate(AppRoutes.leaderboard(quiz.id, quiz.title))
                            }
                        )
                    }

                    composable(AppRoutes.TAB_COURSES) {
                        CoursesTabScreen(
                            role = role,
                            viewModel = coursesViewModel,
                            onOpenCourse = { course ->
                                navController.navigate(AppRoutes.courseDetail(course.id))
                            }
                        )
                    }

                    composable(AppRoutes.TAB_HISTORY) {
                        HistoryTabScreen(
                            viewModel = quizzesHomeViewModel,
                            onOpenAttemptResult = { attemptId ->
                                navController.navigate(AppRoutes.attemptResult(attemptId))
                            }
                        )
                    }

                    composable(AppRoutes.TAB_ADMIN) {
                        if (adminViewModel != null) {
                            AdminDashboardScreen(
                                currentUserId = user.id,
                                viewModel = adminViewModel
                            )
                        }
                    }

                    composable(AppRoutes.TAB_PROFILE) {
                        ProfileTabScreen(viewModel = profileViewModel)
                    }

                    composable(
                        route = AppRoutes.COURSE_DETAIL,
                        arguments = listOf(navArgument("courseId") { type = NavType.LongType })
                    ) { backStack ->
                        val courseId = backStack.arguments?.getLong("courseId") ?: 0L
                        val vm: CourseDetailViewModel = viewModel(
                            key = "course_detail_$courseId",
                            factory = CourseDetailViewModel.Factory(container.repository, courseId)
                        )
                        CourseDetailScreen(
                            role = role,
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onStartQuiz = { quiz ->
                                navController.navigate(AppRoutes.takeQuiz(quiz.id, quiz.title))
                            },
                            onManageQuiz = { quiz ->
                                navController.navigate(
                                    AppRoutes.quizBuilder(quiz.id, quiz.title, quiz.isPublished)
                                )
                            },
                            onOpenLeaderboard = { quiz ->
                                navController.navigate(AppRoutes.leaderboard(quiz.id, quiz.title))
                            },
                            onOpenAnalytics = { quiz ->
                                navController.navigate(AppRoutes.analytics(quiz.id, quiz.title))
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.QUIZ_BUILDER,
                        arguments = listOf(
                            navArgument("quizId") { type = NavType.LongType },
                            navArgument("quizTitle") { type = NavType.StringType },
                            navArgument("isPublished") { type = NavType.BoolType }
                        )
                    ) { backStack ->
                        val quizId = backStack.arguments?.getLong("quizId") ?: 0L
                        val quizTitle = Uri.decode(backStack.arguments?.getString("quizTitle") ?: "Quiz")
                        val isPublished = backStack.arguments?.getBoolean("isPublished") ?: false
                        val vm: QuizBuilderViewModel = viewModel(
                            key = "quiz_builder_$quizId",
                            factory = QuizBuilderViewModel.Factory(
                                container.repository,
                                quizId,
                                isPublished
                            )
                        )
                        QuizBuilderScreen(
                            quizTitle = quizTitle,
                            viewModel = vm,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.TAKE_QUIZ,
                        arguments = listOf(
                            navArgument("quizId") { type = NavType.LongType },
                            navArgument("quizTitle") { type = NavType.StringType }
                        )
                    ) { backStack ->
                        val quizId = backStack.arguments?.getLong("quizId") ?: 0L
                        val quizTitle = Uri.decode(backStack.arguments?.getString("quizTitle") ?: "Quiz")
                        val vm: TakeQuizViewModel = viewModel(
                            key = "take_quiz_${quizId}_${backStack.id}",
                            factory = TakeQuizViewModel.Factory(container.repository, quizId)
                        )
                        TakeQuizScreen(
                            quizTitle = quizTitle,
                            viewModel = vm,
                            onExitWithoutSubmit = { navController.popBackStack() },
                            onSubmitted = { attemptId ->
                                quizzesHomeViewModel.refreshAll()
                                navController.navigate(AppRoutes.attemptResult(attemptId)) {
                                    popUpTo(AppRoutes.TAKE_QUIZ) { inclusive = true }
                                }
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.ATTEMPT_RESULT,
                        arguments = listOf(navArgument("attemptId") { type = NavType.LongType })
                    ) { backStack ->
                        val attemptId = backStack.arguments?.getLong("attemptId") ?: 0L
                        val vm: AttemptResultViewModel = viewModel(
                            key = "attempt_result_$attemptId",
                            factory = AttemptResultViewModel.Factory(container.repository, attemptId)
                        )
                        AttemptResultScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onOpenLeaderboard = { quizId, quizTitle ->
                                navController.navigate(AppRoutes.leaderboard(quizId, quizTitle))
                            }
                        )
                    }

                    composable(
                        route = AppRoutes.LEADERBOARD,
                        arguments = listOf(
                            navArgument("quizId") { type = NavType.LongType },
                            navArgument("quizTitle") { type = NavType.StringType }
                        )
                    ) { backStack ->
                        val quizId = backStack.arguments?.getLong("quizId") ?: 0L
                        val quizTitle = Uri.decode(backStack.arguments?.getString("quizTitle") ?: "Leaderboard")
                        val vm: LeaderboardViewModel = viewModel(
                            key = "leaderboard_$quizId",
                            factory = LeaderboardViewModel.Factory(container.repository, quizId)
                        )
                        LeaderboardScreen(
                            quizTitle = quizTitle,
                            viewModel = vm,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(
                        route = AppRoutes.ANALYTICS,
                        arguments = listOf(
                            navArgument("quizId") { type = NavType.LongType },
                            navArgument("quizTitle") { type = NavType.StringType }
                        )
                    ) { backStack ->
                        val quizId = backStack.arguments?.getLong("quizId") ?: 0L
                        val quizTitle = Uri.decode(backStack.arguments?.getString("quizTitle") ?: "Analytics")
                        val vm: AnalyticsViewModel = viewModel(
                            key = "analytics_$quizId",
                            factory = AnalyticsViewModel.Factory(container.repository, quizId)
                        )
                        AnalyticsScreen(
                            quizTitle = quizTitle,
                            viewModel = vm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
                }
            }
        }
    }
}
