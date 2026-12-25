package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.DailyLesson
import com.example.data.Pillar
import com.example.data.SubjectTrack
import com.example.data.formatDateChip
import com.example.data.todayDateKey
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.PillarBadge
import com.example.ui.components.SourceAppChip
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AlertCoralContainer
import com.example.ui.theme.SuccessLeaf
import com.example.ui.theme.SuccessLeafTint

@Composable
fun DailyLessonsScreen(
    subjects: List<SubjectTrack>,
    lessons: List<DailyLesson>,
    selectedDateKey: String,
    selectedPillarFilter: Pillar?,
    focusThresholdPct: Long,
    onSelectDate: (String) -> Unit,
    onSelectPillar: (Pillar?) -> Unit,
    onToggleLesson: (DailyLesson) -> Unit,
    onDeleteLesson: (DailyLesson) -> Unit,
    onLogLessonClick: () -> Unit,
    onAddSubjectClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateWindow = remember { (-3..1).map { todayDateKey(it) } }
    val filtered = lessons.filter { lesson ->
        lesson.dateKey == selectedDateKey &&
            (selectedPillarFilter == null || lesson.pillarEnum == selectedPillarFilter)
    }
    val completedCount = filtered.count { it.completed }
    val totalMinutes = filtered.sumOf { it.minutesSpent }
    val progress = if (filtered.isEmpty()) 0f else completedCount.toFloat() / filtered.size.toFloat()

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text(
                        text = "Day-to-Day Tracker",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Daily Lessons",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Button(
                    onClick = if (subjects.isEmpty()) onAddSubjectClick else onLogLessonClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("log_lesson_header_btn"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (subjects.isEmpty()) "Subject" else "Log")
                }
            }
        }

        // Date Picker Strip
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                dateWindow.forEach { key ->
                    val (dayName, dateShort) = formatDateChip(key)
                    val isSelected = key == selectedDateKey
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectDate(key) }
                            .testTag("date_chip_$key"),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = dayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = dateShort,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Pillar Filter Chips
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = selectedPillarFilter == null,
                    onClick = { onSelectPillar(null) },
                    label = { Text("All Pillars") },
                )
                Pillar.entries.forEach { pillar ->
                    FilterChip(
                        selected = selectedPillarFilter == pillar,
                        onClick = { onSelectPillar(if (selectedPillarFilter == pillar) null else pillar) },
                        label = { Text(pillar.label) },
                    )
                }
            }
        }

        // Completion Summary Bar
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "$completedCount of ${filtered.size} completed",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "$totalMinutes min",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyWorkspaceCard(
                    title = "No lessons logged for this day",
                    message = if (subjects.isEmpty()) {
                        "Add a school, homework, or church subject first, then log daily lessons here."
                    } else {
                        "Log today's homework, school quiz, or church memory verse to keep parents and teachers updated."
                    },
                    primaryLabel = if (subjects.isEmpty()) "Add Subject" else "Log Lesson",
                    onPrimaryClick = if (subjects.isEmpty()) onAddSubjectClick else onLogLessonClick,
                    testTagPrefix = "lessons_empty",
                )
            }
        } else {
            items(filtered, key = { it.id }) { lesson ->
                val isLow = lesson.scorePercent in 1 until focusThresholdPct
                val scoreBg = if (isLow) AlertCoralContainer else SuccessLeafTint
                val scoreFg = if (isLow) AlertCoral else SuccessLeaf
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (lesson.completed) {
                            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.8f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier.padding(12.dp),
                    ) {
                        IconButton(
                            onClick = { onToggleLesson(lesson) },
                            modifier = Modifier.testTag("toggle_lesson_${lesson.id}"),
                        ) {
                            Icon(
                                imageVector = if (lesson.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = if (lesson.completed) "Mark incomplete" else "Mark completed",
                                tint = if (lesson.completed) SuccessLeaf else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PillarBadge(pillar = lesson.pillarEnum)
                                if (lesson.sourceApp.isNotBlank()) {
                                    SourceAppChip(sourceApp = lesson.sourceApp)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textDecoration = if (lesson.completed) TextDecoration.LineThrough else TextDecoration.None,
                            )
                            Text(
                                text = "${lesson.subjectTitle} • ${lesson.minutesSpent} min",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (lesson.note.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = lesson.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Surface(color = scoreBg, shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    text = if (isLow) "${lesson.scorePercent}% • Focus Needed" else "${lesson.scorePercent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scoreFg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteLesson(lesson) }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove lesson",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
