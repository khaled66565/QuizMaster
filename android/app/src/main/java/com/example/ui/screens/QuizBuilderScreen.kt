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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PublicOff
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CreateOptionRequest
import com.example.data.model.QuestionDto
import com.example.ui.components.AdaptiveCenteredColumn
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.QuizBuilderViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizBuilderScreen(
    quizTitle: String,
    viewModel: QuizBuilderViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddQuestionDialog by remember { mutableStateOf(false) }
    var questionToDelete by remember { mutableStateOf<QuestionDto?>(null) }

    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    if (showAddQuestionDialog) {
        AddQuestionDialog(
            isSaving = uiState.isSaving,
            onDismiss = { showAddQuestionDialog = false },
            onSave = { text, type, points, options ->
                viewModel.addQuestion(text, type, points, options) {
                    showAddQuestionDialog = false
                }
            }
        )
    }

    questionToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { questionToDelete = null },
            title = { Text("Delete Question?") },
            text = { Text("Remove this question from the quiz? Note: quizzes with existing submissions cannot be edited.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteQuestion(target.id)
                        questionToDelete = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { questionToDelete = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(quizTitle, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                        Text(
                            text = "${uiState.questions.size} question(s) • ${if (uiState.isPublished) "Published" else "Draft"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    OutlinedButton(
                        onClick = { viewModel.togglePublish() },
                        enabled = !uiState.isSaving,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("publish_quiz_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isPublished) Icons.Rounded.PublicOff else Icons.Rounded.Public,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (uiState.isPublished) "Unpublish" else "Publish")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddQuestionDialog = true },
                modifier = Modifier.testTag("add_question_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Question")
            }
        }
    ) { innerPadding ->
        AdaptiveCenteredColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            uiState.errorMessage?.let { err ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    ErrorBanner(message = err, onDismiss = { viewModel.clearMessages() })
                }
            }

            if (uiState.isLoading && uiState.questions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (uiState.questions.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        title = "No Questions Added",
                        subtitle = "Add MCQ or True/False questions before publishing this quiz.",
                        actionLabel = "Add First Question",
                        onAction = { showAddQuestionDialog = true }
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    itemsIndexed(uiState.questions, key = { _, q -> q.id }) { idx, question ->
                        BuilderQuestionCard(
                            index = idx + 1,
                            question = question,
                            onDelete = { questionToDelete = question }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BuilderQuestionCard(
    index: Int,
    question: QuestionDto,
    onDelete: () -> Unit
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Q$index • ${question.type.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "${question.points} pt${if (question.points == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_question),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Text(text = question.text, style = MaterialTheme.typography.titleMedium)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                question.options.forEach { opt ->
                    Surface(
                        color = if (opt.isCorrect) EmeraldContainerLight else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (opt.isCorrect) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Correct option",
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = opt.text,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (opt.isCorrect) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (opt.isCorrect) EmeraldSuccess else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddQuestionDialog(
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (text: String, type: String, points: Int, options: List<CreateOptionRequest>) -> Unit
) {
    var questionText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("mcq") }
    var pointsText by remember { mutableStateOf("2") }
    val mcqOptions = remember { mutableStateListOf("", "", "", "") }
    val tfOptions = remember { mutableStateListOf("True", "False") }
    var correctIndex by remember { mutableIntStateOf(0) }

    val activeOptions = if (type == "mcq") mcqOptions else tfOptions

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Question") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = type == "mcq",
                        onClick = {
                            type = "mcq"
                            if (correctIndex >= mcqOptions.size) correctIndex = 0
                        },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("MCQ") }
                    SegmentedButton(
                        selected = type == "tf",
                        onClick = {
                            type = "tf"
                            if (correctIndex >= 2) correctIndex = 0
                        },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("True / False") }
                }

                OutlinedTextField(
                    value = questionText,
                    onValueChange = { questionText = it },
                    label = { Text("Question Prompt") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("question_text_input")
                )

                OutlinedTextField(
                    value = pointsText,
                    onValueChange = { pointsText = it.filter(Char::isDigit) },
                    label = { Text("Points") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Options (tap radio button for the 1 correct answer)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                activeOptions.forEachIndexed { idx, optText ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RadioButton(
                            selected = correctIndex == idx,
                            onClick = { correctIndex = idx }
                        )
                        OutlinedTextField(
                            value = optText,
                            onValueChange = { newVal -> activeOptions[idx] = newVal },
                            label = { Text("Option ${idx + 1}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (type == "mcq" && mcqOptions.size > 2) {
                            IconButton(
                                onClick = {
                                    mcqOptions.removeAt(idx)
                                    if (correctIndex >= mcqOptions.size) correctIndex = 0
                                }
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove option")
                            }
                        }
                    }
                }

                if (type == "mcq" && mcqOptions.size < 6) {
                    TextButton(onClick = { mcqOptions.add("") }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Option (${mcqOptions.size}/6)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pts = pointsText.toIntOrNull() ?: 1
                    val payload = activeOptions.mapIndexed { idx, txt ->
                        CreateOptionRequest(text = txt, isCorrect = idx == correctIndex)
                    }
                    onSave(questionText, type, pts, payload)
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("save_question_button")
            ) {
                if (isSaving) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                else Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
