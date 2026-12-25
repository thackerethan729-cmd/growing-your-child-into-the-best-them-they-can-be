package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ContactRelation
import com.example.data.Pillar
import com.example.data.SUGGESTED_SOURCE_APPS
import com.example.data.SubjectTrack
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.todayDateKey

@Composable
fun SubjectEditorDialog(
    existing: SubjectTrack?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        pillar: Pillar,
        sourceApp: String,
        scorePercent: Long,
        teacherNote: String,
        lessonsTotal: Long,
        lessonsCompleted: Long,
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var pillar by remember { mutableStateOf(existing?.pillarEnum ?: Pillar.SCHOOL) }
    var sourceApp by remember { mutableStateOf(existing?.sourceApp ?: "Google Classroom") }
    var scoreFloat by remember { mutableFloatStateOf((existing?.scorePercent ?: 72L).toFloat()) }
    var totalLessonsText by remember { mutableStateOf((existing?.lessonsTotal ?: 10L).toString()) }
    var completedLessonsText by remember { mutableStateOf((existing?.lessonsCompleted ?: 4L).toString()) }
    var teacherNote by remember { mutableStateOf(existing?.teacherNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Add Learning Subject" else "Update Subject",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Subject Name") },
                    placeholder = { Text("e.g., Fractions, Reading, Scripture") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subject_title_input"),
                )
                Text("Learning Pillar", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    Pillar.entries.forEach { item ->
                        FilterChip(
                            selected = pillar == item,
                            onClick = { pillar = item },
                            label = { Text(item.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = sourceApp,
                    onValueChange = { sourceApp = it.take(60) },
                    label = { Text("Connected App / Program") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    SUGGESTED_SOURCE_APPS.take(8).forEach { app ->
                        FilterChip(
                            selected = sourceApp == app,
                            onClick = { sourceApp = app },
                            label = { Text(app) },
                        )
                    }
                }
                Text(
                    text = "Current Mastery Score: ${scoreFloat.toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                )
                Slider(
                    value = scoreFloat,
                    onValueChange = { scoreFloat = it },
                    valueRange = 0f..100f,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = completedLessonsText,
                        onValueChange = { completedLessonsText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Done") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = totalLessonsText,
                        onValueChange = { totalLessonsText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Total") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = teacherNote,
                    onValueChange = { teacherNote = it.take(300) },
                    label = { Text("Teacher or Focus Note") },
                    placeholder = { Text("Where should parents & AI Tutor focus?") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existing != null && onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text("Remove Subject")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val total = (totalLessonsText.toLongOrNull() ?: 10L).coerceAtLeast(1L)
                    val done = (completedLessonsText.toLongOrNull() ?: 0L).coerceIn(0L, total)
                    onSave(
                        title.ifBlank { "New Subject" },
                        pillar,
                        sourceApp.ifBlank { "Google Classroom" },
                        scoreFloat.toLong(),
                        teacherNote,
                        total,
                        done,
                    )
                },
                modifier = Modifier.testTag("save_subject_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun LogLessonDialog(
    subjects: List<SubjectTrack>,
    defaultDateKey: String,
    onDismiss: () -> Unit,
    onSave: (
        subject: SubjectTrack,
        title: String,
        dateKey: String,
        completed: Boolean,
        scorePercent: Long,
        minutesSpent: Long,
        note: String,
    ) -> Unit,
) {
    var selectedSubject by remember { mutableStateOf(subjects.firstOrNull()) }
    var title by remember { mutableStateOf("") }
    var scoreFloat by remember { mutableFloatStateOf((selectedSubject?.scorePercent ?: 75L).toFloat()) }
    var minutesText by remember { mutableStateOf("20") }
    var note by remember { mutableStateOf("") }
    var completed by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Log Daily Lesson", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text("Select Subject", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    subjects.forEach { subj ->
                        FilterChip(
                            selected = selectedSubject?.id == subj.id,
                            onClick = {
                                selectedSubject = subj
                                scoreFloat = subj.scorePercent.toFloat()
                            },
                            label = { Text("${subj.title} (${subj.pillarEnum.label})") },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Lesson / Assignment Title") },
                    placeholder = { Text("e.g., Worksheet #4 or Proverbs 3:5") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lesson_title_input"),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Mark Completed", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = completed, onCheckedChange = { completed = it })
                }
                Text("Score: ${scoreFloat.toInt()}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = scoreFloat,
                    onValueChange = { scoreFloat = it },
                    valueRange = 0f..100f,
                )
                OutlinedTextField(
                    value = minutesText,
                    onValueChange = { minutesText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Minutes Spent") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Quick Note for Parents & Teacher") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val subject = selectedSubject ?: return@Button
                    val mins = (minutesText.toLongOrNull() ?: 15L).coerceIn(0L, 480L)
                    onSave(
                        subject,
                        title.ifBlank { "${subject.title} Practice" },
                        defaultDateKey.ifBlank { todayDateKey() },
                        completed,
                        scoreFloat.toLong(),
                        mins,
                        note,
                    )
                },
                enabled = selectedSubject != null,
                modifier = Modifier.testTag("save_lesson_button"),
            ) {
                Text("Save Lesson")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun AddContactDialog(
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        relation: ContactRelation,
        email: String,
        notifyDaily: Boolean,
        notifyGrowthAlerts: Boolean,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var relation by remember { mutableStateOf(ContactRelation.MOM) }
    var email by remember { mutableStateOf("") }
    var notifyDaily by remember { mutableStateOf(true) }
    var notifyGrowth by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add to Care Circle", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Name") },
                    placeholder = { Text("e.g., Mom (Sarah) or Ms. Carter") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_name_input"),
                )
                Text("Relationship", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    ContactRelation.entries.forEach { rel ->
                        FilterChip(
                            selected = relation == rel,
                            onClick = { relation = rel },
                            label = { Text(rel.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it.take(120) },
                    label = { Text("Email (for one-tap digest send)") },
                    placeholder = { Text("name@example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Daily Progress Summary", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = notifyDaily, onCheckedChange = { notifyDaily = it })
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Growth Area Alerts", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = notifyGrowth, onCheckedChange = { notifyGrowth = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.ifBlank { relation.label },
                        relation,
                        email,
                        notifyDaily,
                        notifyGrowth,
                    )
                },
                modifier = Modifier.testTag("save_contact_button"),
            ) {
                Text("Add Contact")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun ProfileSettingsDialog(
    profile: UserProfile?,
    fallbackName: String,
    onDismiss: () -> Unit,
    onSave: (
        displayName: String,
        studentName: String,
        gradeLevel: String,
        role: UserRole,
        autoNotifyParents: Boolean,
        autoNotifyTeachers: Boolean,
        dailyDigestTime: String,
        focusThresholdPct: Long,
    ) -> Unit,
    onSignOut: () -> Unit,
) {
    var displayName by remember { mutableStateOf(profile?.displayName?.ifBlank { fallbackName } ?: fallbackName) }
    var studentName by remember { mutableStateOf(profile?.studentName?.ifBlank { "My Student" } ?: "My Student") }
    var gradeLevel by remember { mutableStateOf(profile?.gradeLevel?.ifBlank { "4th Grade" } ?: "4th Grade") }
    var role by remember { mutableStateOf(UserRole.fromRaw(profile?.role ?: UserRole.PARENT.name)) }
    var digestTime by remember { mutableStateOf(profile?.dailyDigestTime ?: "5:30 PM") }
    var notifyParents by remember { mutableStateOf(profile?.autoNotifyParents ?: true) }
    var notifyTeachers by remember { mutableStateOf(profile?.autoNotifyTeachers ?: true) }
    var thresholdFloat by remember { mutableFloatStateOf((profile?.focusThresholdPct ?: 75L).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Family & Alert Settings", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("Your Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = studentName,
                    onValueChange = { studentName = it.take(80) },
                    label = { Text("Student Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = gradeLevel,
                    onValueChange = { gradeLevel = it.take(40) },
                    label = { Text("Grade Level") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Your Role", style = MaterialTheme.typography.labelMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    UserRole.entries.forEach { item ->
                        FilterChip(
                            selected = role == item,
                            onClick = { role = item },
                            label = { Text(item.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = digestTime,
                    onValueChange = { digestTime = it.take(20) },
                    label = { Text("Daily Digest Time") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Growth Alert Threshold: Below ${thresholdFloat.toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                )
                Slider(
                    value = thresholdFloat,
                    onValueChange = { thresholdFloat = it },
                    valueRange = 40f..95f,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Auto-Notify Mom & Dad", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = notifyParents, onCheckedChange = { notifyParents = it })
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Auto-Notify Teachers", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = notifyTeachers, onCheckedChange = { notifyTeachers = it })
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button"),
                ) {
                    Text("Sign Out")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        displayName,
                        studentName,
                        gradeLevel,
                        role,
                        notifyParents,
                        notifyTeachers,
                        digestTime,
                        thresholdFloat.toLong(),
                    )
                },
                modifier = Modifier.testTag("save_settings_button"),
            ) {
                Text("Save Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
