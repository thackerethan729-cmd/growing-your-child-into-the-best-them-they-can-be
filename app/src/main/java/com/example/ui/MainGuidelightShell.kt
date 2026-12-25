package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.AiTutorService
import com.example.data.GuidelightRepository
import com.example.data.NotificationHelper
import com.example.data.SubjectTrack
import com.example.data.signOutFromGuidelight
import com.example.ui.components.AddContactDialog
import com.example.ui.components.LogLessonDialog
import com.example.ui.components.ProfileSettingsDialog
import com.example.ui.components.SubjectEditorDialog
import com.example.ui.screens.AiTutorScreen
import com.example.ui.screens.CircleAlertsScreen
import com.example.ui.screens.DailyLessonsScreen
import com.example.ui.screens.DashboardScreen
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun MainGuidelightShell(
    currentUserId: String,
    userDisplayName: String,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: GuidelightViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GuidelightViewModel(
                    repository = GuidelightRepository(db),
                    aiService = AiTutorService(),
                    currentUserId = currentUserId,
                    initialDisplayName = userDisplayName,
                    appContext = app.applicationContext,
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val subjectsState by viewModel.subjectsState.collectAsStateWithLifecycle()
    val lessonsState by viewModel.lessonsState.collectAsStateWithLifecycle()
    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()
    val tutorMessagesState by viewModel.tutorMessagesState.collectAsStateWithLifecycle()

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedPillar by viewModel.selectedPillarFilter.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val selectedTutorSubjectId by viewModel.selectedTutorSubjectId.collectAsStateWithLifecycle()
    val aiSummaryState by viewModel.aiSummaryState.collectAsStateWithLifecycle()
    val microPlanState by viewModel.microPlanState.collectAsStateWithLifecycle()
    val streamingTutorText by viewModel.streamingTutorText.collectAsStateWithLifecycle()
    val tutorError by viewModel.tutorError.collectAsStateWithLifecycle()
    val isTutorBusy by viewModel.isTutorBusy.collectAsStateWithLifecycle()
    val isSeeding by viewModel.isSeeding.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val lessons = (lessonsState as? UiState.Success)?.data.orEmpty()
    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
    val alerts = (alertsState as? UiState.Success)?.data.orEmpty()
    val tutorMessages = (tutorMessagesState as? UiState.Success)?.data.orEmpty()
    val unreadAlerts = alerts.count { !it.acknowledged }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back handler returns secondary tabs to Overview
    BackHandler(enabled = selectedTab != AppTab.OVERVIEW) {
        viewModel.selectTab(AppTab.OVERVIEW)
    }

    var showSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectTrack?>(null) }
    var showLessonDialog by remember { mutableStateOf(false) }
    var showContactDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val isLoadingInitial = profileState is UiState.Loading && subjectsState is UiState.Loading

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { TabIcon(tab = tab, selected = selected, unreadAlerts = unreadAlerts) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (selectedTab == AppTab.OVERVIEW || selectedTab == AppTab.LESSONS) {
                    FloatingActionButton(
                        onClick = {
                            if (selectedTab == AppTab.LESSONS && subjects.isNotEmpty()) {
                                showLessonDialog = true
                            } else {
                                editingSubject = null
                                showSubjectDialog = true
                            }
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("main_fab"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = if (selectedTab == AppTab.LESSONS) "Log lesson" else "Add subject",
                        )
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { TabIcon(tab = tab, selected = selected, unreadAlerts = unreadAlerts) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (isLoadingInitial) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            CircularProgressIndicator()
                        }
                    } else {
                        val contentModifier = Modifier.widthIn(max = 760.dp)
                        when (selectedTab) {
                            AppTab.OVERVIEW -> DashboardScreen(
                                profile = profile,
                                subjects = subjects,
                                lessons = lessons,
                                unreadAlertCount = unreadAlerts,
                                aiSummaryState = aiSummaryState,
                                isSeeding = isSeeding,
                                selectedPillarFilter = selectedPillar,
                                onSelectPillar = { viewModel.selectPillarFilter(it) },
                                onOpenSettings = { showSettingsDialog = true },
                                onOpenAlerts = { viewModel.selectTab(AppTab.ALERTS) },
                                onAddSubject = {
                                    editingSubject = null
                                    showSubjectDialog = true
                                },
                                onEditSubject = { subj ->
                                    editingSubject = subj
                                    showSubjectDialog = true
                                },
                                onStartTutor = { subj -> viewModel.openTutorForSubject(subj.id) },
                                onGenerateAiSummary = { viewModel.generateAiDailySummary() },
                                onSendDigest = {
                                    viewModel.dispatchDailyDigestNow { subject, body, emails ->
                                        NotificationHelper.emailRecipients(context, emails, subject, body)
                                    }
                                },
                                onLoadSample = { viewModel.loadGuidedSample() },
                                modifier = contentModifier,
                            )
                            AppTab.LESSONS -> DailyLessonsScreen(
                                subjects = subjects,
                                lessons = lessons,
                                selectedDateKey = selectedDateKey,
                                selectedPillarFilter = selectedPillar,
                                focusThresholdPct = profile?.focusThresholdPct ?: 75L,
                                onSelectDate = { viewModel.selectDateKey(it) },
                                onSelectPillar = { viewModel.selectPillarFilter(it) },
                                onToggleLesson = { viewModel.toggleLessonComplete(it) },
                                onDeleteLesson = { viewModel.deleteLesson(it.id) },
                                onLogLessonClick = { showLessonDialog = true },
                                onAddSubjectClick = {
                                    editingSubject = null
                                    showSubjectDialog = true
                                },
                                modifier = contentModifier,
                            )
                            AppTab.TUTOR -> AiTutorScreen(
                                subjects = subjects,
                                selectedSubjectId = selectedTutorSubjectId,
                                allMessages = tutorMessages,
                                streamingText = streamingTutorText,
                                tutorError = tutorError,
                                isTutorBusy = isTutorBusy,
                                microPlanState = microPlanState,
                                onSelectSubject = { viewModel.selectTutorSubject(it) },
                                onSendMessage = { subj, text -> viewModel.sendTutorMessage(subj, text) },
                                onGeneratePlan = { subj -> viewModel.generateMicroPlan(subj) },
                                onShareTutorNote = { subj, plan -> viewModel.shareTutorNoteWithCircle(subj, plan) },
                                onClearError = { viewModel.clearTutorError() },
                                onAddSubjectClick = {
                                    editingSubject = null
                                    showSubjectDialog = true
                                },
                                modifier = contentModifier,
                            )
                            AppTab.ALERTS -> CircleAlertsScreen(
                                profile = profile,
                                contacts = contacts,
                                alerts = alerts,
                                onAddContact = { showContactDialog = true },
                                onDeleteContact = { viewModel.deleteContact(it.id) },
                                onToggleContactPref = { contact, daily, growth ->
                                    viewModel.toggleContactPreference(contact, daily, growth)
                                },
                                onToggleAlertAck = { viewModel.toggleAlertAcknowledged(it) },
                                onDispatchDigest = {
                                    viewModel.dispatchDailyDigestNow { subject, body, emails ->
                                        NotificationHelper.emailRecipients(context, emails, subject, body)
                                    }
                                },
                                onEmailContact = { contact ->
                                    val body = NotificationHelper.buildPlainDigestText(
                                        studentName = profile?.studentName ?: "Student",
                                        gradeLevel = profile?.gradeLevel ?: "4th Grade",
                                        subjects = subjects,
                                        todayLessons = lessons.filter { it.dateKey == selectedDateKey },
                                        focusAreas = subjects.filter { it.focusNeeded },
                                    )
                                    NotificationHelper.emailRecipients(
                                        context = context,
                                        emails = listOf(contact.email),
                                        subject = "Guidelight Update for ${profile?.studentName ?: "Student"}",
                                        body = body,
                                    )
                                },
                                modifier = contentModifier,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSubjectDialog) {
        SubjectEditorDialog(
            existing = editingSubject,
            onDismiss = { showSubjectDialog = false },
            onSave = { title, pillar, sourceApp, score, note, total, done ->
                viewModel.addOrUpdateSubject(
                    existing = editingSubject,
                    title = title,
                    pillar = pillar,
                    sourceApp = sourceApp,
                    scorePercent = score,
                    teacherNote = note,
                    lessonsTotal = total,
                    lessonsCompleted = done,
                )
                showSubjectDialog = false
            },
            onDelete = editingSubject?.let { target ->
                {
                    viewModel.deleteSubject(target.id)
                    showSubjectDialog = false
                }
            },
        )
    }

    if (showLessonDialog) {
        LogLessonDialog(
            subjects = subjects,
            defaultDateKey = selectedDateKey,
            onDismiss = { showLessonDialog = false },
            onSave = { subject, title, dateKey, completed, score, minutes, note ->
                viewModel.logDailyLesson(subject, title, dateKey, completed, score, minutes, note)
                showLessonDialog = false
            },
        )
    }

    if (showContactDialog) {
        AddContactDialog(
            onDismiss = { showContactDialog = false },
            onSave = { name, rel, email, daily, growth ->
                viewModel.addContact(name, rel, email, daily, growth)
                showContactDialog = false
            },
        )
    }

    if (showSettingsDialog) {
        ProfileSettingsDialog(
            profile = profile,
            fallbackName = userDisplayName,
            onDismiss = { showSettingsDialog = false },
            onSave = { dName, sName, grade, role, nParents, nTeachers, dTime, threshold ->
                viewModel.saveProfileSettings(dName, sName, grade, role, nParents, nTeachers, dTime, threshold)
                showSettingsDialog = false
            },
            onSignOut = {
                showSettingsDialog = false
                signOutFromGuidelight(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onSignedOut,
                )
            },
        )
    }
}

@Composable
private fun TabIcon(tab: AppTab, selected: Boolean, unreadAlerts: Int) {
    val icon = when (tab) {
        AppTab.OVERVIEW -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
        AppTab.LESSONS -> if (selected) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth
        AppTab.TUTOR -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
        AppTab.ALERTS -> if (selected) Icons.Filled.Notifications else Icons.Outlined.Notifications
    }
    if (tab == AppTab.ALERTS && unreadAlerts > 0) {
        BadgedBox(badge = { Badge { Text(unreadAlerts.coerceAtMost(9).toString()) } }) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
