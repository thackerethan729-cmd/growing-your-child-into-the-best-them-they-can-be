package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyAiSummary
import com.example.data.DailyLesson
import com.example.data.Pillar
import com.example.data.SubjectTrack
import com.example.data.UserProfile
import com.example.data.todayDateKey
import com.example.ui.AiPanelState
import com.example.ui.components.BundledImage
import com.example.ui.components.EmptyWorkspaceCard
import com.example.ui.components.PillarBadge
import com.example.ui.components.ScoreRing
import com.example.ui.components.SourceAppChip
import com.example.ui.components.pillarColors
import com.example.ui.components.pillarIcon
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AlertCoralContainer
import com.example.ui.theme.AlertCoralOnContainer
import com.example.ui.theme.SuccessLeaf
import com.example.ui.theme.SuccessLeafTint

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    subjects: List<SubjectTrack>,
    lessons: List<DailyLesson>,
    unreadAlertCount: Int,
    aiSummaryState: AiPanelState<DailyAiSummary>,
    isSeeding: Boolean,
    selectedPillarFilter: Pillar?,
    onSelectPillar: (Pillar?) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAlerts: () -> Unit,
    onAddSubject: () -> Unit,
    onEditSubject: (SubjectTrack) -> Unit,
    onStartTutor: (SubjectTrack) -> Unit,
    onGenerateAiSummary: () -> Unit,
    onSendDigest: () -> Unit,
    onLoadSample: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val studentName = profile?.studentName?.ifBlank { "My Student" } ?: "My Student"
    val gradeLevel = profile?.gradeLevel?.ifBlank { "4th Grade" } ?: "4th Grade"
    val threshold = profile?.focusThresholdPct ?: 75L
    val todayKey = todayDateKey(0)
    val todayLessons = lessons.filter { it.dateKey == todayKey }
    val doneToday = todayLessons.count { it.completed }
    val minutesToday = todayLessons.sumOf { it.minutesSpent }
    val avgScore = if (subjects.isNotEmpty()) subjects.map { it.scorePercent }.average().toInt() else 0
    val focusSubjects = subjects.filter { it.focusNeeded }
    val visibleSubjects = if (selectedPillarFilter == null) subjects else subjects.filter { it.pillarEnum == selectedPillarFilter }
    val connectedApps = subjects.map { it.sourceApp }.distinct().sorted()

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // Editorial Top Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$studentName • $gradeLevel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Guidelight Hub",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenAlerts,
                        modifier = Modifier.testTag("header_alerts_btn"),
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = "Open parent and teacher alerts",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                            if (unreadAlertCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(AlertCoral),
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("header_settings_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Open family settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Hero Banner
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    BundledImage(
                        resId = R.drawable.img_dashboard_hero,
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 7.5f),
                        contentScale = ContentScale.Crop,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "School, Homework & Church",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (focusSubjects.isEmpty()) {
                                    "All tracked subjects meet the $threshold% goal"
                                } else {
                                    "${focusSubjects.size} growth area(s) flagged for support"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (focusSubjects.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else AlertCoral,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onSendDigest,
                            modifier = Modifier.testTag("send_digest_top_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Send,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_send_digest))
                        }
                    }
                }
            }
        }

        if (subjects.isEmpty()) {
            item {
                EmptyWorkspaceCard(
                    title = "Bring every learning app together",
                    message = "Add subjects from school, homework, and church to track daily progress, spot weak areas, and launch personalized AI tutors.",
                    primaryLabel = stringResource(R.string.action_add_subject),
                    onPrimaryClick = onAddSubject,
                    secondaryLabel = if (isSeeding) "Loading..." else stringResource(R.string.action_load_sample),
                    onSecondaryClick = { if (!isSeeding) onLoadSample() },
                    testTagPrefix = "dashboard_empty",
                )
            }
        } else {
            // Daily Performance Summary Card
            item {
                DailyPerformanceCard(
                    avgScore = avgScore,
                    doneToday = doneToday,
                    totalToday = todayLessons.size,
                    minutesToday = minutesToday,
                    threshold = threshold,
                    focusCount = focusSubjects.size,
                    aiSummaryState = aiSummaryState,
                    onGenerateAiSummary = onGenerateAiSummary,
                )
            }

            // Three-Pillar Balance Cards
            item {
                Text(
                    text = "Three-Pillar Balance",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Pillar.entries.forEach { pillar ->
                        val pillarSubjects = subjects.filter { it.pillarEnum == pillar }
                        val pillarAvg = if (pillarSubjects.isNotEmpty()) {
                            pillarSubjects.map { it.scorePercent }.average().toInt()
                        } else {
                            0
                        }
                        val isSelected = selectedPillarFilter == pillar
                        val (fg, bg) = pillarColors(pillar)
                        Surface(
                            color = if (isSelected) bg else MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(18.dp),
                            tonalElevation = if (isSelected) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    onSelectPillar(if (isSelected) null else pillar)
                                }
                                .testTag("pillar_card_${pillar.name.lowercase()}"),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = pillarIcon(pillar),
                                        contentDescription = null,
                                        tint = fg,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "${pillarSubjects.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = if (pillarSubjects.isEmpty()) "—" else "$pillarAvg%",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = pillar.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fg,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { (pillarAvg / 100f).coerceIn(0f, 1f) },
                                    color = fg,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Highlighted Growth Areas
            if (focusSubjects.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = null,
                            tint = AlertCoral,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Priority Growth Areas",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
                items(focusSubjects, key = { "focus_${it.id}" }) { subject ->
                    GrowthAreaCard(
                        subject = subject,
                        onStartTutor = { onStartTutor(subject) },
                        onEdit = { onEditSubject(subject) },
                    )
                }
            }

            // Connected Apps & Programs Strip
            if (connectedApps.isNotEmpty()) {
                item {
                    Text(
                        text = "Unified Programs & Apps",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        connectedApps.forEach { app ->
                            SourceAppChip(sourceApp = app)
                        }
                    }
                }
            }

            // All Subjects Heading
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (selectedPillarFilter == null) {
                            "All Subjects (${visibleSubjects.size})"
                        } else {
                            "${selectedPillarFilter.label} (${visibleSubjects.size})"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    TextButton(
                        onClick = onAddSubject,
                        modifier = Modifier.testTag("add_subject_inline_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            items(visibleSubjects, key = { it.id }) { subject ->
                SubjectTrackCard(
                    subject = subject,
                    onEdit = { onEditSubject(subject) },
                    onStartTutor = { onStartTutor(subject) },
                )
            }
        }
    }
}

@Composable
private fun DailyPerformanceCard(
    avgScore: Int,
    doneToday: Int,
    totalToday: Int,
    minutesToday: Long,
    threshold: Long,
    focusCount: Int,
    aiSummaryState: AiPanelState<DailyAiSummary>,
    onGenerateAiSummary: () -> Unit,
) {
    val ringColor = when {
        avgScore < threshold -> AlertCoral
        avgScore >= 85 -> SuccessLeaf
        else -> MaterialTheme.colorScheme.secondary
    }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ScoreRing(
                    scorePercent = avgScore,
                    size = 86.dp,
                    ringColor = ringColor,
                )
                Spacer(Modifier.width(18.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "Today's Snapshot",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    MetricMiniRow("Lessons Done", "$doneToday / $totalToday")
                    MetricMiniRow("Study Time", "$minutesToday min")
                    MetricMiniRow("Focus Goal", "Above $threshold% ($focusCount flagged)")
                }
            }
            Spacer(Modifier.height(14.dp))

            when (aiSummaryState) {
                is AiPanelState.Idle -> {
                    Button(
                        onClick = onGenerateAiSummary,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_ai_summary_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Generate AI Daily Performance Summary")
                    }
                }
                is AiPanelState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Analyzing School, Homework & Church progress...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                is AiPanelState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = aiSummaryState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            TextButton(onClick = onGenerateAiSummary) {
                                Text("Retry Summary")
                            }
                        }
                    }
                }
                is AiPanelState.Ready -> {
                    val data = aiSummaryState.data
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = data.headline,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = data.overview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "For Mom & Dad: ${data.parentTip}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "For Teachers: ${data.teacherTip}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Medium,
                            )
                            if (data.celebrationNote.isNotBlank()) {
                                Text(
                                    text = "Win: ${data.celebrationNote}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuccessLeaf,
                                )
                            }
                            TextButton(onClick = onGenerateAiSummary) {
                                Text("Refresh Summary")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricMiniRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun GrowthAreaCard(
    subject: SubjectTrack,
    onStartTutor: () -> Unit,
    onEdit: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AlertCoralContainer.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                PillarBadge(pillar = subject.pillarEnum)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val isUp = subject.delta >= 0
                    Icon(
                        imageVector = if (isUp) Icons.AutoMirrored.Outlined.TrendingUp else Icons.AutoMirrored.Outlined.TrendingDown,
                        contentDescription = null,
                        tint = if (isUp) SuccessLeaf else AlertCoral,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${subject.scorePercent}% (${if (isUp) "+${subject.delta}" else "${subject.delta}"}%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = AlertCoralOnContainer,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = subject.title,
                style = MaterialTheme.typography.titleMedium,
                color = AlertCoralOnContainer,
            )
            if (subject.teacherNote.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subject.teacherNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = AlertCoralOnContainer.copy(alpha = 0.85f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                SourceAppChip(sourceApp = subject.sourceApp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit ${subject.title}",
                            tint = AlertCoralOnContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Button(
                        onClick = onStartTutor,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("start_tutor_${subject.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("AI Tutor")
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectTrackCard(
    subject: SubjectTrack,
    onEdit: () -> Unit,
    onStartTutor: () -> Unit,
) {
    val (fg, _) = pillarColors(subject.pillarEnum)
    val badgeBg = if (subject.focusNeeded) AlertCoralContainer else SuccessLeafTint
    val badgeFg = if (subject.focusNeeded) AlertCoral else SuccessLeaf
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    PillarBadge(pillar = subject.pillarEnum)
                    Spacer(Modifier.width(8.dp))
                    SourceAppChip(sourceApp = subject.sourceApp)
                }
                Surface(color = badgeBg, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = "${subject.scorePercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = subject.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subject.teacherNote.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = subject.teacherNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    LinearProgressIndicator(
                        progress = { subject.completionFraction },
                        color = fg,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${subject.lessonsCompleted} of ${subject.lessonsTotal} lessons completed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                TextButton(onClick = onStartTutor) {
                    Text("Tutor")
                }
            }
        }
    }
}
