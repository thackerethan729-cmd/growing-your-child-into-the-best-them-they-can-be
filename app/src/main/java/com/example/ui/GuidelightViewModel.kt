package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiTutorService
import com.example.data.AlertCategory
import com.example.data.CareContact
import com.example.data.ContactRelation
import com.example.data.DailyAiSummary
import com.example.data.DailyLesson
import com.example.data.GuidelightRepository
import com.example.data.MicroLessonPlan
import com.example.data.NotificationHelper
import com.example.data.ParentTeacherAlert
import com.example.data.Pillar
import com.example.data.SubjectTrack
import com.example.data.TutorMessage
import com.example.data.TutorRole
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.todayDateKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    OVERVIEW("Overview"),
    LESSONS("Lessons"),
    TUTOR("AI Tutor"),
    ALERTS("Alerts"),
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiPanelState<out T> {
    data object Idle : AiPanelState<Nothing>
    data object Loading : AiPanelState<Nothing>
    data class Ready<T>(val data: T) : AiPanelState<T>
    data class Error(val message: String) : AiPanelState<Nothing>
}

class GuidelightViewModel(
    private val repository: GuidelightRepository,
    private val aiService: AiTutorService,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val appContext: Context,
) : ViewModel() {

    private companion object {
        const val TAG = "GuidelightVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> unwrapFirestoreErrors(
        source: kotlinx.coroutines.flow.Flow<T>,
        label: String,
        initial: UiState<T> = UiState.Loading,
    ): StateFlow<UiState<T>> = source
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $label", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = initial,
        )

    val profileState: StateFlow<UiState<UserProfile?>> =
        unwrapFirestoreErrors(repository.observeProfile(currentUserId), "profile")

    val subjectsState: StateFlow<UiState<List<SubjectTrack>>> =
        unwrapFirestoreErrors(repository.observeSubjects(currentUserId), "subjects")

    val lessonsState: StateFlow<UiState<List<DailyLesson>>> =
        unwrapFirestoreErrors(repository.observeLessons(currentUserId), "lessons")

    val contactsState: StateFlow<UiState<List<CareContact>>> =
        unwrapFirestoreErrors(repository.observeContacts(currentUserId), "contacts")

    val alertsState: StateFlow<UiState<List<ParentTeacherAlert>>> =
        unwrapFirestoreErrors(repository.observeAlerts(currentUserId), "alerts")

    val tutorMessagesState: StateFlow<UiState<List<TutorMessage>>> =
        unwrapFirestoreErrors(repository.observeTutorMessages(currentUserId), "tutor messages")

    private val _selectedTab = MutableStateFlow(AppTab.OVERVIEW)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _selectedPillarFilter = MutableStateFlow<Pillar?>(null)
    val selectedPillarFilter: StateFlow<Pillar?> = _selectedPillarFilter.asStateFlow()

    private val _selectedDateKey = MutableStateFlow(todayDateKey(0))
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _selectedTutorSubjectId = MutableStateFlow<String?>(null)
    val selectedTutorSubjectId: StateFlow<String?> = _selectedTutorSubjectId.asStateFlow()

    private val _aiSummaryState = MutableStateFlow<AiPanelState<DailyAiSummary>>(AiPanelState.Idle)
    val aiSummaryState: StateFlow<AiPanelState<DailyAiSummary>> = _aiSummaryState.asStateFlow()

    private val _microPlanState = MutableStateFlow<AiPanelState<MicroLessonPlan>>(AiPanelState.Idle)
    val microPlanState: StateFlow<AiPanelState<MicroLessonPlan>> = _microPlanState.asStateFlow()

    private val _streamingTutorText = MutableStateFlow<String?>(null)
    val streamingTutorText: StateFlow<String?> = _streamingTutorText.asStateFlow()

    private val _tutorError = MutableStateFlow<String?>(null)
    val tutorError: StateFlow<String?> = _tutorError.asStateFlow()

    private val _isTutorBusy = MutableStateFlow(false)
    val isTutorBusy: StateFlow<Boolean> = _isTutorBusy.asStateFlow()

    private val _isSeeding = MutableStateFlow(false)
    val isSeeding: StateFlow<Boolean> = _isSeeding.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfile(displayName = initialDisplayName)
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun selectPillarFilter(pillar: Pillar?) {
        _selectedPillarFilter.value = pillar
    }

    fun selectDateKey(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun openTutorForSubject(subjectId: String) {
        _selectedTutorSubjectId.value = subjectId
        _microPlanState.value = AiPanelState.Idle
        _tutorError.value = null
        _selectedTab.value = AppTab.TUTOR
    }

    fun selectTutorSubject(subjectId: String) {
        _selectedTutorSubjectId.value = subjectId
        _microPlanState.value = AiPanelState.Idle
        _tutorError.value = null
    }

    fun clearTutorError() {
        _tutorError.value = null
    }

    private fun currentProfile(): UserProfile? =
        (profileState.value as? UiState.Success)?.data

    private fun currentSubjects(): List<SubjectTrack> =
        (subjectsState.value as? UiState.Success)?.data.orEmpty()

    private fun currentLessons(): List<DailyLesson> =
        (lessonsState.value as? UiState.Success)?.data.orEmpty()

    private fun currentContacts(): List<CareContact> =
        (contactsState.value as? UiState.Success)?.data.orEmpty()

    private fun currentTutorMessages(): List<TutorMessage> =
        (tutorMessagesState.value as? UiState.Success)?.data.orEmpty()

    private fun thresholdPct(): Long = currentProfile()?.focusThresholdPct ?: 75L

    private fun recipientsFor(growthAlert: Boolean): Pair<String, Long> {
        val profile = currentProfile()
        val matching = currentContacts().filter { c ->
            val roleAllowed = when (c.relationEnum) {
                ContactRelation.MOM, ContactRelation.DAD -> profile?.autoNotifyParents ?: true
                ContactRelation.TEACHER, ContactRelation.CHURCH_MENTOR -> profile?.autoNotifyTeachers ?: true
            }
            roleAllowed && if (growthAlert) c.notifyGrowthAlerts else c.notifyDaily
        }
        return if (matching.isEmpty()) {
            "Family & Teacher Circle" to 0L
        } else {
            val names = matching.joinToString(", ") { it.name.substringBefore(" (") }
            names to matching.size.toLong()
        }
    }

    fun loadGuidedSample() {
        if (_isSeeding.value) return
        viewModelScope.launch {
            _isSeeding.value = true
            val result = repository.seedGuidedSampleWorkspace(thresholdPct())
            _isSeeding.value = false
            result.onSuccess {
                _snackbarEvents.tryEmit("Guided sample week loaded across School, Homework & Church.")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not load sample workspace.")
            }
        }
    }

    fun saveProfileSettings(
        displayName: String,
        studentName: String,
        gradeLevel: String,
        role: UserRole,
        autoNotifyParents: Boolean,
        autoNotifyTeachers: Boolean,
        dailyDigestTime: String,
        focusThresholdPct: Long,
    ) {
        viewModelScope.launch {
            repository.ensureProfile(displayName, studentName, gradeLevel)
            val result = repository.updateProfile(
                displayName = displayName,
                studentName = studentName,
                gradeLevel = gradeLevel,
                role = role,
                autoNotifyParents = autoNotifyParents,
                autoNotifyTeachers = autoNotifyTeachers,
                dailyDigestTime = dailyDigestTime,
                focusThresholdPct = focusThresholdPct,
            )
            result.onSuccess {
                _snackbarEvents.tryEmit("Profile & alert settings saved.")
            }.onFailure {
                _snackbarEvents.tryEmit("Failed to update settings: ${it.localizedMessage ?: "Try again."}")
            }
        }
    }

    fun addOrUpdateSubject(
        existing: SubjectTrack?,
        title: String,
        pillar: Pillar,
        sourceApp: String,
        scorePercent: Long,
        teacherNote: String,
        lessonsTotal: Long,
        lessonsCompleted: Long,
    ) {
        viewModelScope.launch {
            val threshold = thresholdPct()
            val prevScore = existing?.scorePercent ?: scorePercent
            val result = if (existing == null) {
                repository.addSubject(
                    title = title,
                    pillar = pillar,
                    sourceApp = sourceApp,
                    scorePercent = scorePercent,
                    previousScorePercent = prevScore,
                    teacherNote = teacherNote,
                    lessonsCompleted = lessonsCompleted,
                    lessonsTotal = lessonsTotal,
                    focusThresholdPct = threshold,
                ).map { Unit }
            } else {
                repository.updateSubject(
                    subjectId = existing.id,
                    title = title,
                    pillar = pillar,
                    sourceApp = sourceApp,
                    scorePercent = scorePercent,
                    previousScorePercent = prevScore,
                    teacherNote = teacherNote,
                    lessonsCompleted = lessonsCompleted,
                    lessonsTotal = lessonsTotal,
                    focusThresholdPct = threshold,
                )
            }
            result.onSuccess {
                if (scorePercent < threshold) {
                    autoDispatchGrowthAlert(
                        subjectTitle = title,
                        pillar = pillar,
                        scorePercent = scorePercent,
                        sourceApp = sourceApp,
                        teacherNote = teacherNote,
                    )
                }
                _snackbarEvents.tryEmit(if (existing == null) "Subject added." else "Subject updated.")
            }.onFailure {
                _snackbarEvents.tryEmit("Could not save subject: ${it.localizedMessage ?: "Try again."}")
            }
        }
    }

    fun deleteSubject(subjectId: String) {
        viewModelScope.launch {
            repository.deleteSubject(subjectId)
                .onSuccess { _snackbarEvents.tryEmit("Subject removed.") }
                .onFailure { _snackbarEvents.tryEmit("Failed to remove subject.") }
        }
    }

    fun logDailyLesson(
        subject: SubjectTrack,
        title: String,
        dateKey: String,
        completed: Boolean,
        scorePercent: Long,
        minutesSpent: Long,
        note: String,
    ) {
        viewModelScope.launch {
            val result = repository.addLesson(
                subject = subject,
                title = title,
                dateKey = dateKey,
                completed = completed,
                scorePercent = scorePercent,
                minutesSpent = minutesSpent,
                note = note,
            )
            result.onSuccess {
                val threshold = thresholdPct()
                val newCompleted = if (completed) (subject.lessonsCompleted + 1).coerceAtMost(subject.lessonsTotal) else subject.lessonsCompleted
                repository.updateSubject(
                    subjectId = subject.id,
                    title = subject.title,
                    pillar = subject.pillarEnum,
                    sourceApp = subject.sourceApp,
                    scorePercent = if (scorePercent > 0L) scorePercent else subject.scorePercent,
                    previousScorePercent = subject.scorePercent,
                    teacherNote = note.ifBlank { subject.teacherNote },
                    lessonsCompleted = newCompleted,
                    lessonsTotal = subject.lessonsTotal,
                    focusThresholdPct = threshold,
                )
                if (scorePercent in 1 until threshold) {
                    autoDispatchGrowthAlert(
                        subjectTitle = subject.title,
                        pillar = subject.pillarEnum,
                        scorePercent = scorePercent,
                        sourceApp = subject.sourceApp,
                        teacherNote = note.ifBlank { "Needs a short AI tutor check-in." },
                    )
                } else if (completed && scorePercent >= 90L) {
                    val (recipients, count) = recipientsFor(growthAlert = false)
                    val student = currentProfile()?.studentName ?: "Student"
                    val summary = "$student earned $scorePercent% on \"$title\" (${subject.sourceApp}). Great effort!"
                    repository.recordAlert(
                        title = "Celebration: ${subject.title} ($scorePercent%)",
                        summary = summary,
                        category = AlertCategory.CELEBRATION,
                        pillar = subject.pillarEnum.name,
                        recipientsSummary = recipients,
                        sentCount = count,
                    )
                }
                _snackbarEvents.tryEmit("Daily lesson logged & synced.")
            }.onFailure {
                _snackbarEvents.tryEmit("Could not log lesson: ${it.localizedMessage ?: "Try again."}")
            }
        }
    }

    fun toggleLessonComplete(lesson: DailyLesson) {
        viewModelScope.launch {
            val newCompleted = !lesson.completed
            repository.updateLesson(
                lessonId = lesson.id,
                title = lesson.title,
                completed = newCompleted,
                scorePercent = lesson.scorePercent,
                minutesSpent = lesson.minutesSpent,
                note = lesson.note,
            ).onSuccess {
                val parentSubject = currentSubjects().firstOrNull { it.id == lesson.subjectId }
                if (parentSubject != null) {
                    val delta = if (newCompleted) 1L else -1L
                    val updatedDone = (parentSubject.lessonsCompleted + delta).coerceIn(0L, parentSubject.lessonsTotal)
                    repository.updateSubject(
                        subjectId = parentSubject.id,
                        title = parentSubject.title,
                        pillar = parentSubject.pillarEnum,
                        sourceApp = parentSubject.sourceApp,
                        scorePercent = parentSubject.scorePercent,
                        previousScorePercent = parentSubject.previousScorePercent,
                        teacherNote = parentSubject.teacherNote,
                        lessonsCompleted = updatedDone,
                        lessonsTotal = parentSubject.lessonsTotal,
                        focusThresholdPct = thresholdPct(),
                    )
                }
            }.onFailure {
                _snackbarEvents.tryEmit("Failed to update lesson.")
            }
        }
    }

    fun deleteLesson(lessonId: String) {
        viewModelScope.launch {
            repository.deleteLesson(lessonId)
                .onSuccess { _snackbarEvents.tryEmit("Lesson removed.") }
                .onFailure { _snackbarEvents.tryEmit("Failed to remove lesson.") }
        }
    }

    fun addContact(
        name: String,
        relation: ContactRelation,
        email: String,
        notifyDaily: Boolean,
        notifyGrowthAlerts: Boolean,
    ) {
        viewModelScope.launch {
            val channelLabel = when (relation) {
                ContactRelation.MOM, ContactRelation.DAD -> "Parent Digest & Alert"
                ContactRelation.TEACHER -> "Classroom & Growth Alert"
                ContactRelation.CHURCH_MENTOR -> "Church Lesson Update"
            }
            repository.addContact(
                name = name,
                relation = relation,
                email = email,
                channelLabel = channelLabel,
                notifyDaily = notifyDaily,
                notifyGrowthAlerts = notifyGrowthAlerts,
            ).onSuccess {
                _snackbarEvents.tryEmit("${relation.label} contact added to care circle.")
            }.onFailure {
                _snackbarEvents.tryEmit("Could not save contact.")
            }
        }
    }

    fun toggleContactPreference(contact: CareContact, notifyDaily: Boolean, notifyGrowthAlerts: Boolean) {
        viewModelScope.launch {
            repository.updateContactPreferences(contact, notifyDaily, notifyGrowthAlerts)
                .onFailure { _snackbarEvents.tryEmit("Failed to update contact preference.") }
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteContact(contactId)
                .onSuccess { _snackbarEvents.tryEmit("Contact removed.") }
        }
    }

    fun toggleAlertAcknowledged(alert: ParentTeacherAlert) {
        viewModelScope.launch {
            repository.toggleAlertAcknowledged(alert.id, !alert.acknowledged)
        }
    }

    private suspend fun autoDispatchGrowthAlert(
        subjectTitle: String,
        pillar: Pillar,
        scorePercent: Long,
        sourceApp: String,
        teacherNote: String,
    ) {
        val (recipients, count) = recipientsFor(growthAlert = true)
        val student = currentProfile()?.studentName ?: "Student"
        val title = "Growth Alert: $subjectTitle ($scorePercent%)"
        val summary = "$student scored $scorePercent% on $subjectTitle ($sourceApp), below the ${thresholdPct()}% goal. " +
            (if (teacherNote.isNotBlank()) "Note: $teacherNote " else "") +
            "AI Tutor practice is ready."
        repository.recordAlert(
            title = title,
            summary = summary,
            category = AlertCategory.GROWTH_ALERT,
            pillar = pillar.name,
            recipientsSummary = recipients,
            sentCount = count,
        )
        NotificationHelper.showAlertNotification(
            context = appContext,
            notificationId = title.hashCode(),
            title = title,
            body = "Sent to $recipients — $summary",
        )
    }

    fun generateAiDailySummary() {
        val profile = currentProfile()
        val student = profile?.studentName ?: "Student"
        val grade = profile?.gradeLevel ?: "4th Grade"
        val today = todayDateKey(0)
        val todayLessons = currentLessons().filter { it.dateKey == today }
        viewModelScope.launch {
            _aiSummaryState.value = AiPanelState.Loading
            try {
                val summary = aiService.generateDailySummary(
                    studentName = student,
                    gradeLevel = grade,
                    subjects = currentSubjects(),
                    todayLessons = todayLessons,
                    thresholdPct = thresholdPct(),
                )
                _aiSummaryState.value = AiPanelState.Ready(summary)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Daily summary timed out", e)
                _aiSummaryState.value = AiPanelState.Error("Summary timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Daily summary failed", e)
                _aiSummaryState.value = AiPanelState.Error(e.localizedMessage ?: "Unable to generate AI summary right now.")
            }
        }
    }

    fun dispatchDailyDigestNow(onShareTextReady: (String, String, List<String>) -> Unit = { _, _, _ -> }) {
        val profile = currentProfile()
        val student = profile?.studentName ?: "Student"
        val grade = profile?.gradeLevel ?: "4th Grade"
        val subjects = currentSubjects()
        val today = todayDateKey(0)
        val todayLessons = currentLessons().filter { it.dateKey == today }
        val focusAreas = subjects.filter { it.focusNeeded }
        val aiReady = (_aiSummaryState.value as? AiPanelState.Ready)?.data
        val aiNote = aiReady?.let { "${it.overview}\nParent Tip: ${it.parentTip}\nTeacher Tip: ${it.teacherTip}" }

        val fullText = NotificationHelper.buildPlainDigestText(
            studentName = student,
            gradeLevel = grade,
            subjects = subjects,
            todayLessons = todayLessons,
            focusAreas = focusAreas,
            aiHighlight = aiNote,
        )
        val (recipients, count) = recipientsFor(growthAlert = false)
        val emails = currentContacts()
            .filter { it.notifyDaily && it.email.isNotBlank() }
            .map { it.email }
        val title = "Daily Digest: $student (${todayLessons.count { it.completed }}/${todayLessons.size} done)"
        val compactSummary = aiReady?.overview
            ?: "Avg ${if (subjects.isNotEmpty()) subjects.map { it.scorePercent }.average().toInt() else 0}% • " +
            "${focusAreas.size} growth area(s) highlighted • ${todayLessons.sumOf { it.minutesSpent }} min studied today."

        viewModelScope.launch {
            repository.recordAlert(
                title = title,
                summary = compactSummary,
                category = AlertCategory.DAILY_SUMMARY,
                pillar = "ALL",
                recipientsSummary = recipients,
                sentCount = count,
                dateKey = today,
            ).onSuccess {
                NotificationHelper.showAlertNotification(
                    context = appContext,
                    notificationId = System.currentTimeMillis().toInt(),
                    title = title,
                    body = "Queued for $recipients — $compactSummary",
                )
                _snackbarEvents.tryEmit("Daily digest logged & ready to send to $recipients.")
                onShareTextReady(title, fullText, emails)
            }.onFailure {
                _snackbarEvents.tryEmit("Failed to log daily digest.")
            }
        }
    }

    fun sendTutorMessage(subject: SubjectTrack, userText: String) {
        val clean = userText.trim()
        if (clean.isEmpty() || _isTutorBusy.value) return
        val profile = currentProfile()
        val student = profile?.studentName ?: "Student"
        val grade = profile?.gradeLevel ?: "4th Grade"
        val subjectHistory = currentTutorMessages().filter { it.subjectId == subject.id }

        viewModelScope.launch {
            _isTutorBusy.value = true
            _tutorError.value = null
            _streamingTutorText.value = ""
            repository.saveTutorMessage(subject.id, subject.title, TutorRole.USER, clean)
            try {
                val reply = aiService.streamTutorReply(
                    studentName = student,
                    gradeLevel = grade,
                    subject = subject,
                    history = subjectHistory,
                    userPrompt = clean,
                    onPartial = { partial ->
                        _streamingTutorText.value = partial
                    },
                )
                if (reply.isNotBlank()) {
                    repository.saveTutorMessage(subject.id, subject.title, TutorRole.TUTOR, reply)
                } else {
                    _tutorError.value = "Tutor returned an empty reply. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor stream timed out", e)
                _tutorError.value = "AI Tutor timed out. Check connection and try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor stream failed", e)
                _tutorError.value = e.localizedMessage ?: "AI Tutor could not respond."
            } finally {
                _streamingTutorText.value = null
                _isTutorBusy.value = false
            }
        }
    }

    fun generateMicroPlan(subject: SubjectTrack) {
        val profile = currentProfile()
        val student = profile?.studentName ?: "Student"
        val grade = profile?.gradeLevel ?: "4th Grade"
        viewModelScope.launch {
            _microPlanState.value = AiPanelState.Loading
            try {
                val plan = aiService.generateMicroLessonPlan(
                    studentName = student,
                    gradeLevel = grade,
                    subject = subject,
                )
                _microPlanState.value = AiPanelState.Ready(plan)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Micro plan timed out", e)
                _microPlanState.value = AiPanelState.Error("Focus plan timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Micro plan failed", e)
                _microPlanState.value = AiPanelState.Error(e.localizedMessage ?: "Failed to generate focus plan.")
            }
        }
    }

    fun shareTutorNoteWithCircle(subject: SubjectTrack, plan: MicroLessonPlan?) {
        viewModelScope.launch {
            val (recipients, count) = recipientsFor(growthAlert = true)
            val student = currentProfile()?.studentName ?: "Student"
            val summary = if (plan != null) {
                "AI Tutor plan for $student in ${subject.title}: ${plan.goal}. Steps: ${plan.steps.joinToString(" • ")}"
            } else {
                "$student practiced ${subject.title} (${subject.scorePercent}%) with Guidelight AI Tutor today."
            }
            val title = "AI Tutor Update: ${subject.title}"
            repository.recordAlert(
                title = title,
                summary = summary,
                category = AlertCategory.AI_TUTOR_NOTE,
                pillar = subject.pillarEnum.name,
                recipientsSummary = recipients,
                sentCount = count,
            ).onSuccess {
                NotificationHelper.showAlertNotification(
                    context = appContext,
                    notificationId = title.hashCode(),
                    title = title,
                    body = "Shared with $recipients",
                )
                _snackbarEvents.tryEmit("Tutor update shared with $recipients.")
            }
        }
    }
}
