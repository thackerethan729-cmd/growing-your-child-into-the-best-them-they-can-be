package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MicroLessonPlan
import com.example.data.SubjectTrack
import com.example.data.TutorMessage
import com.example.data.TutorRole
import com.example.ui.AiPanelState
import com.example.ui.components.BundledImage
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.PillarBadge
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AlertCoralContainer

@Composable
fun AiTutorScreen(
    subjects: List<SubjectTrack>,
    selectedSubjectId: String?,
    allMessages: List<TutorMessage>,
    streamingText: String?,
    tutorError: String?,
    isTutorBusy: Boolean,
    microPlanState: AiPanelState<MicroLessonPlan>,
    onSelectSubject: (String) -> Unit,
    onSendMessage: (SubjectTrack, String) -> Unit,
    onGeneratePlan: (SubjectTrack) -> Unit,
    onShareTutorNote: (SubjectTrack, MicroLessonPlan?) -> Unit,
    onClearError: () -> Unit,
    onAddSubjectClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSubject = subjects.firstOrNull { it.id == selectedSubjectId }
        ?: subjects.firstOrNull { it.focusNeeded }
        ?: subjects.firstOrNull()

    val threadMessages = remember(allMessages, activeSubject?.id) {
        if (activeSubject == null) emptyList() else allMessages.filter { it.subjectId == activeSubject.id }
    }

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(threadMessages.size, streamingText) {
        val total = threadMessages.size + (if (streamingText != null) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem(total.coerceAtLeast(0))
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header with Owl Tutor Illustration
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        ) {
            BundledImage(
                resId = R.drawable.img_tutor_avatar,
                contentDescription = stringResource(R.string.cd_tutor_avatar),
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Focus Tutor",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Step-by-step coaching in weak areas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (activeSubject != null) {
                IconButton(
                    onClick = {
                        val readyPlan = (microPlanState as? AiPanelState.Ready)?.data
                        onShareTutorNote(activeSubject, readyPlan)
                    },
                    modifier = Modifier.testTag("share_tutor_note_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Send tutor update to parents and teacher",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (activeSubject == null) {
            BoxWithEmptyState(onAddSubjectClick)
            return@Column
        }

        // Subject selector chips (focus areas prioritized first)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            subjects.forEach { subj ->
                val isSelected = subj.id == activeSubject.id
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectSubject(subj.id) },
                    label = {
                        Text(
                            text = if (subj.focusNeeded) "★ ${subj.title} (${subj.scorePercent}%)" else "${subj.title} (${subj.scorePercent}%)",
                        )
                    },
                )
            }
        }

        // Scrollable Tutor Area
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            // Focus Context Card + 3-Step Plan
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (activeSubject.focusNeeded) AlertCoralContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PillarBadge(pillar = activeSubject.pillarEnum)
                            Text(
                                text = "${activeSubject.scorePercent}% • ${activeSubject.sourceApp}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (activeSubject.focusNeeded) AlertCoral else MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (activeSubject.teacherNote.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Focus note: ${activeSubject.teacherNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        when (microPlanState) {
                            is AiPanelState.Idle -> {
                                OutlinedButton(
                                    onClick = { onGeneratePlan(activeSubject) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("generate_micro_plan_btn"),
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Build 15-Minute 3-Step Focus Plan")
                                }
                            }
                            is AiPanelState.Loading -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Building personalized focus plan...", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            is AiPanelState.Error -> {
                                Text(
                                    text = microPlanState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                TextButton(onClick = { onGeneratePlan(activeSubject) }) { Text("Retry") }
                            }
                            is AiPanelState.Ready -> {
                                val plan = microPlanState.data
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(12.dp),
                                    ) {
                                        Text(plan.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        Text(plan.goal, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        plan.steps.forEachIndexed { idx, step ->
                                            Text(
                                                text = "${idx + 1}. $step",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Text(
                                            text = "Parent Check-in: ${plan.parentCheckInQuestion}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        TextButton(onClick = { onShareTutorNote(activeSubject, plan) }) {
                                            Text("Send Plan to Parents & Teacher")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (threadMessages.isEmpty() && streamingText == null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Ask Guidelight Tutor about ${activeSubject.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Try one of the quick starters below or type any homework question or tricky verse.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            items(threadMessages, key = { it.id }) { msg ->
                ChatBubble(isUser = msg.roleEnum == TutorRole.USER, text = msg.text)
            }

            if (streamingText != null) {
                item(key = "streaming_bubble") {
                    if (streamingText.isBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Thinking...", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        ChatBubble(isUser = false, text = streamingText)
                    }
                }
            }

            if (tutorError != null) {
                item(key = "tutor_error") {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(12.dp),
                        ) {
                            Text(
                                text = tutorError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onClearError) { Text("Dismiss") }
                        }
                    }
                }
            }
        }

        // Quick-prompt suggestions
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            listOf(
                "Explain simply with an example",
                "Give me 3 easy practice problems",
                "How can Mom & Dad help tonight?",
                "Make a fun memory trick",
            ).forEach { prompt ->
                SuggestionChip(
                    onClick = { if (!isTutorBusy) onSendMessage(activeSubject, prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        // Composer Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask about ${activeSubject.title}...") },
                maxLines = 3,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("tutor_message_input"),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    val toSend = inputText.trim()
                    if (toSend.isNotEmpty() && !isTutorBusy) {
                        inputText = ""
                        onSendMessage(activeSubject, toSend)
                    }
                },
                enabled = !isTutorBusy && inputText.isNotBlank(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("tutor_send_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send tutor question")
            }
        }
    }
}

@Composable
private fun BoxWithEmptyState(onAddSubjectClick: () -> Unit) {
    Column(modifier = Modifier.padding(16.dp)) {
        EmptyWorkspaceCard(
            title = "Add a subject to start tutoring",
            message = "Once you add school, homework, or church subjects, your AI tutor will focus right on the areas where extra help is needed.",
            primaryLabel = "Add First Subject",
            onPrimaryClick = onAddSubjectClick,
            testTagPrefix = "tutor_empty",
        )
    }
}

@Composable
private fun ChatBubble(isUser: Boolean, text: String) {
    Row(
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp,
            ),
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}
