package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PublicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.QuizDto
import com.example.ui.components.AdaptiveCenteredColumn
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.MonoCodeChip
import com.example.ui.components.QuizStatusBadge
import com.example.ui.viewmodel.CourseDetailViewModel
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    role: String,
    viewModel: CourseDetailViewModel,
    onBack: () -> Unit,
    onStartQuiz: (QuizDto) -> Unit,
    onManageQuiz: (QuizDto) -> Unit,
    onOpenLeaderboard: (QuizDto) -> Unit,
    onOpenAnalytics: (QuizDto) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateQuizDialog by remember { mutableStateOf(false) }

    val canManage = role == "instructor" || role == "admin"

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    if (showCreateQuizDialog) {
        CreateQuizDialog(
            isSubmitting = uiState.isCreatingQuiz,
            onDismiss = { showCreateQuizDialog = false },
            onCreate = { title, limitMin, startsAt, endsAt, maxAttempts, shuffle ->
                viewModel.createQuiz(title, limitMin, startsAt, endsAt, maxAttempts, shuffle) { created ->
                    showCreateQuizDialog = false
                    onManageQuiz(created)
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = uiState.course?.title ?: "Course Quizzes",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1
                        )
                        uiState.course?.let {
                            Text(
                                text = it.instructorName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
                    }
                }
            )
        },
        floatingActionButton = {
            if (role == "instructor") {
                FloatingActionButton(
                    onClick = { showCreateQuizDialog = true },
                    modifier = Modifier.testTag("create_quiz_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create Quiz")
                }
            }
        }
    ) { innerPadding ->
        AdaptiveCenteredColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            uiState.course?.let { course ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = course.description?.takeIf { it.isNotBlank() } ?: "Course Code",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        MonoCodeChip(
                            code = course.joinCode,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        FormatUtils.copyToClipboard(context, "Join Code", course.joinCode)
                                    },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = stringResource(R.string.cd_copy_code),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        )
                    }
                }
            }

            uiState.errorMessage?.let { err ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ErrorBanner(message = err, onDismiss = { viewModel.clearMessages() })
                }
            }

            if (uiState.isLoading && uiState.quizzes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (uiState.quizzes.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        title = "No Quizzes in This Course",
                        subtitle = if (role == "instructor") {
                            "Create a quiz, add questions, and publish it for your students."
                        } else {
                            "Your instructor hasn't published any quizzes for this course yet."
                        },
                        actionLabel = if (role == "instructor") "Create Quiz" else null,
                        onAction = if (role == "instructor") { -> showCreateQuizDialog = true } else null
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.quizzes, key = { it.id }) { quiz ->
                        if (canManage) {
                            InstructorQuizCard(
                                quiz = quiz,
                                onManageQuestions = { onManageQuiz(quiz) },
                                onTogglePublish = { viewModel.togglePublish(quiz) },
                                onAnalytics = { onOpenAnalytics(quiz) },
                                onLeaderboard = { onOpenLeaderboard(quiz) }
                            )
                        } else {
                            StudentQuizCard(
                                quiz = quiz,
                                onStartQuiz = { onStartQuiz(quiz) },
                                onLeaderboard = { onOpenLeaderboard(quiz) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstructorQuizCard(
    quiz: QuizDto,
    onManageQuestions: () -> Unit,
    onTogglePublish: () -> Unit,
    onAnalytics: () -> Unit,
    onLeaderboard: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = quiz.title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                QuizStatusBadge(status = if (quiz.isPublished) quiz.status else "draft")
            }

            Text(
                text = "${quiz.questionCount} questions • ${quiz.timeLimitMin} min • Max ${quiz.maxAttempts} attempt(s)" +
                    if (quiz.shuffle) " • Shuffled" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${FormatUtils.formatShortTimestamp(quiz.startsAt)} → ${FormatUtils.formatShortTimestamp(quiz.endsAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onManageQuestions,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Questions")
                }
                OutlinedButton(
                    onClick = onTogglePublish,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (quiz.isPublished) Icons.Rounded.PublicOff else Icons.Rounded.Public,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (quiz.isPublished) "Unpublish" else "Publish")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onLeaderboard,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Leaderboard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ranks")
                }
                Button(
                    onClick = onAnalytics,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Analytics")
                }
            }
        }
    }
}

@Composable
private fun CreateQuizDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onCreate: (title: String, timeLimitMin: Int, startsAt: Long, endsAt: Long, maxAttempts: Int, shuffle: Boolean) -> Unit
) {
    val now = remember { System.currentTimeMillis() }
    var title by remember { mutableStateOf("") }
    var timeLimitText by remember { mutableStateOf("20") }
    var maxAttemptsText by remember { mutableStateOf("2") }
    var shuffle by remember { mutableStateOf(true) }
    var startOffsetHours by remember { mutableIntStateOf(0) } // 0 = now, 1 = +1h, 24 = +1d
    var durationHours by remember { mutableLongStateOf(24L * 7L) } // 7 days default window

    val startsAt = now + startOffsetHours * 3600_000L
    val endsAt = startsAt + durationHours * 3600_000L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Draft Quiz") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Quiz Title") },
                    placeholder = { Text("Quiz 1 - Android Components") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_quiz_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = timeLimitText,
                        onValueChange = { timeLimitText = it.filter(Char::isDigit) },
                        label = { Text("Time (min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxAttemptsText,
                        onValueChange = { maxAttemptsText = it.filter(Char::isDigit) },
                        label = { Text("Max Tries") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Start Time", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Now", 1 to "+1 hr", 24 to "+1 day").forEach { (hrs, label) ->
                        OutlinedButton(
                            onClick = { startOffsetHours = hrs },
                            border = BorderStroke(
                                width = if (startOffsetHours == hrs) 2.dp else 1.dp,
                                color = if (startOffsetHours == hrs) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Text("Open Window Duration", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24L to "1 Day", 72L to "3 Days", 168L to "7 Days").forEach { (hrs, label) ->
                        OutlinedButton(
                            onClick = { durationHours = hrs },
                            border = BorderStroke(
                                width = if (durationHours == hrs) 2.dp else 1.dp,
                                color = if (durationHours == hrs) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Text(
                    text = "${FormatUtils.formatShortTimestamp(startsAt)} → ${FormatUtils.formatShortTimestamp(endsAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shuffle questions", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = shuffle, onCheckedChange = { shuffle = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val limit = timeLimitText.toIntOrNull() ?: 20
                    val tries = maxAttemptsText.toIntOrNull() ?: 1
                    onCreate(title, limit, startsAt, endsAt, tries, shuffle)
                },
                enabled = !isSubmitting && title.trim().length >= 2,
                modifier = Modifier.testTag("confirm_create_quiz_button")
            ) {
                if (isSubmitting) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
