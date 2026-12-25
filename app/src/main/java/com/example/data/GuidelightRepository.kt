package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GuidelightRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing Guidelight data.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error -> logFlowError(error, OperationType.GET, path, userId); throw error }
        )
    }

    fun observeSubjects(userId: String): Flow<List<SubjectTrack>> = flow {
        val path = "users/$userId/subjects"
        emitAll(
            userDoc(userId).collection("subjects")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SubjectTrack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<SubjectTrack> { it.focusNeeded }.thenBy { it.scorePercent })
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeLessons(userId: String): Flow<List<DailyLesson>> = flow {
        val path = "users/$userId/lessons"
        emitAll(
            userDoc(userId).collection("lessons")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DailyLesson::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<DailyLesson> { it.dateKey }.thenBy { it.completed })
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeContacts(userId: String): Flow<List<CareContact>> = flow {
        val path = "users/$userId/contacts"
        emitAll(
            userDoc(userId).collection("contacts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CareContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.relationEnum.ordinal }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeAlerts(userId: String): Flow<List<ParentTeacherAlert>> = flow {
        val path = "users/$userId/alerts"
        emitAll(
            userDoc(userId).collection("alerts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ParentTeacherAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    fun observeTutorMessages(userId: String): Flow<List<TutorMessage>> = flow {
        val path = "users/$userId/tutorSessions"
        emitAll(
            userDoc(userId).collection("tutorSessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TutorMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error -> logFlowError(error, OperationType.LIST, path, userId); throw error }
        )
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    suspend fun ensureProfile(displayName: String, studentName: String = "My Student", gradeLevel: String = "4th Grade"): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.trim().take(80).ifBlank { "Guidelight Member" },
                    "studentName" to studentName.trim().take(80).ifBlank { "My Student" },
                    "gradeLevel" to gradeLevel.trim().take(40).ifBlank { "4th Grade" },
                    "role" to UserRole.PARENT.name,
                    "autoNotifyParents" to true,
                    "autoNotifyTeachers" to true,
                    "dailyDigestTime" to "5:30 PM",
                    "focusThresholdPct" to 75L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        studentName: String,
        gradeLevel: String,
        role: UserRole,
        autoNotifyParents: Boolean,
        autoNotifyTeachers: Boolean,
        dailyDigestTime: String,
        focusThresholdPct: Long,
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val safeThreshold = focusThresholdPct.coerceIn(40L, 95L)
            ref.update(
                mapOf(
                    "displayName" to displayName.trim().take(80).ifBlank { "Guidelight Member" },
                    "studentName" to studentName.trim().take(80).ifBlank { "My Student" },
                    "gradeLevel" to gradeLevel.trim().take(40).ifBlank { "4th Grade" },
                    "role" to role.name,
                    "autoNotifyParents" to autoNotifyParents,
                    "autoNotifyTeachers" to autoNotifyTeachers,
                    "dailyDigestTime" to dailyDigestTime.trim().take(20).ifBlank { "5:30 PM" },
                    "focusThresholdPct" to safeThreshold,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addSubject(
        title: String,
        pillar: Pillar,
        sourceApp: String,
        scorePercent: Long,
        previousScorePercent: Long,
        teacherNote: String,
        lessonsCompleted: Long,
        lessonsTotal: Long,
        focusThresholdPct: Long,
    ): Result<String> {
        var path = "users/unknown/subjects"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("subjects").document()
            path = ref.path
            val safeScore = scorePercent.coerceIn(0L, 100L)
            val safePrev = previousScorePercent.coerceIn(0L, 100L)
            val safeTotal = lessonsTotal.coerceIn(1L, 10000L)
            val safeCompleted = lessonsCompleted.coerceIn(0L, safeTotal)
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(80).ifBlank { "Untitled Subject" },
                "pillar" to pillar.name,
                "sourceApp" to sourceApp.trim().take(60).ifBlank { "Google Classroom" },
                "scorePercent" to safeScore,
                "previousScorePercent" to safePrev,
                "focusNeeded" to (safeScore < focusThresholdPct),
                "teacherNote" to teacherNote.trim().take(300),
                "lessonsCompleted" to safeCompleted,
                "lessonsTotal" to safeTotal,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSubject(
        subjectId: String,
        title: String,
        pillar: Pillar,
        sourceApp: String,
        scorePercent: Long,
        previousScorePercent: Long,
        teacherNote: String,
        lessonsCompleted: Long,
        lessonsTotal: Long,
        focusThresholdPct: Long,
    ): Result<Unit> {
        var path = "users/unknown/subjects/$subjectId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeDocId(subjectId)
            val ref = userDoc(uid).collection("subjects").document(safeId)
            path = ref.path
            val safeScore = scorePercent.coerceIn(0L, 100L)
            val safePrev = previousScorePercent.coerceIn(0L, 100L)
            val safeTotal = lessonsTotal.coerceIn(1L, 10000L)
            val safeCompleted = lessonsCompleted.coerceIn(0L, safeTotal)
            ref.update(
                mapOf(
                    "title" to title.trim().take(80).ifBlank { "Untitled Subject" },
                    "pillar" to pillar.name,
                    "sourceApp" to sourceApp.trim().take(60).ifBlank { "Google Classroom" },
                    "scorePercent" to safeScore,
                    "previousScorePercent" to safePrev,
                    "focusNeeded" to (safeScore < focusThresholdPct),
                    "teacherNote" to teacherNote.trim().take(300),
                    "lessonsCompleted" to safeCompleted,
                    "lessonsTotal" to safeTotal,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(subjectId: String): Result<Unit> {
        var path = "users/unknown/subjects/$subjectId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("subjects").document(subjectId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addLesson(
        subject: SubjectTrack,
        title: String,
        dateKey: String,
        completed: Boolean,
        scorePercent: Long,
        minutesSpent: Long,
        note: String,
    ): Result<String> {
        var path = "users/unknown/lessons"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("lessons").document()
            path = ref.path
            val safeDate = if (dateKey.length == 10) dateKey else todayDateKey()
            val payload = mapOf(
                "userId" to uid,
                "subjectId" to sanitizeDocId(subject.id),
                "subjectTitle" to subject.title.trim().take(80),
                "pillar" to subject.pillarEnum.name,
                "title" to title.trim().take(120).ifBlank { "Daily Lesson" },
                "dateKey" to safeDate,
                "completed" to completed,
                "scorePercent" to scorePercent.coerceIn(0L, 100L),
                "minutesSpent" to minutesSpent.coerceIn(0L, 480L),
                "note" to note.trim().take(300),
                "sourceApp" to subject.sourceApp.trim().take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLesson(
        lessonId: String,
        title: String,
        completed: Boolean,
        scorePercent: Long,
        minutesSpent: Long,
        note: String,
    ): Result<Unit> {
        var path = "users/unknown/lessons/$lessonId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("lessons").document(lessonId)
            path = ref.path
            ref.update(
                mapOf(
                    "title" to title.trim().take(120).ifBlank { "Daily Lesson" },
                    "completed" to completed,
                    "scorePercent" to scorePercent.coerceIn(0L, 100L),
                    "minutesSpent" to minutesSpent.coerceIn(0L, 480L),
                    "note" to note.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLesson(lessonId: String): Result<Unit> {
        var path = "users/unknown/lessons/$lessonId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("lessons").document(lessonId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addContact(
        name: String,
        relation: ContactRelation,
        email: String,
        channelLabel: String,
        notifyDaily: Boolean,
        notifyGrowthAlerts: Boolean,
    ): Result<Unit> {
        var path = "users/unknown/contacts"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("contacts").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "name" to name.trim().take(80).ifBlank { relation.label },
                "relation" to relation.name,
                "email" to email.trim().take(120),
                "channelLabel" to channelLabel.trim().take(60).ifBlank { "Daily Digest & Alert" },
                "notifyDaily" to notifyDaily,
                "notifyGrowthAlerts" to notifyGrowthAlerts,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateContactPreferences(
        contact: CareContact,
        notifyDaily: Boolean,
        notifyGrowthAlerts: Boolean,
    ): Result<Unit> {
        var path = "users/unknown/contacts/${contact.id}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("contacts").document(contact.id)
            path = ref.path
            ref.update(
                mapOf(
                    "notifyDaily" to notifyDaily,
                    "notifyGrowthAlerts" to notifyGrowthAlerts,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactId: String): Result<Unit> {
        var path = "users/unknown/contacts/$contactId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("contacts").document(contactId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAlert(
        title: String,
        summary: String,
        category: AlertCategory,
        pillar: String,
        recipientsSummary: String,
        sentCount: Long,
        dateKey: String = todayDateKey(),
    ): Result<Unit> {
        var path = "users/unknown/alerts"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("alerts").document()
            path = ref.path
            val safePillar = if (pillar in listOf("ALL", "SCHOOL", "HOMEWORK", "CHURCH")) pillar else "ALL"
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(120).ifBlank { "Guidelight Update" },
                "summary" to summary.trim().take(1200).ifBlank { "Daily progress logged." },
                "category" to category.name,
                "pillar" to safePillar,
                "recipientsSummary" to recipientsSummary.trim().take(240).ifBlank { "Family & Teacher Circle" },
                "sentCount" to sentCount.coerceIn(0L, 100L),
                "dateKey" to (if (dateKey.length == 10) dateKey else todayDateKey()),
                "acknowledged" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAlertAcknowledged(alertId: String, acknowledged: Boolean): Result<Unit> {
        var path = "users/unknown/alerts/$alertId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("alerts").document(alertId)
            path = ref.path
            ref.update(
                mapOf(
                    "acknowledged" to acknowledged,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTutorMessage(
        subjectId: String,
        subjectTitle: String,
        role: TutorRole,
        text: String,
    ): Result<Unit> {
        var path = "users/unknown/tutorSessions"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("tutorSessions").document()
            path = ref.path
            val payload = mapOf(
                "userId" to uid,
                "subjectId" to sanitizeDocId(subjectId),
                "subjectTitle" to subjectTitle.trim().take(80).ifBlank { "Subject" },
                "role" to role.name,
                "text" to text.trim().take(4000).ifBlank { "..." },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun seedGuidedSampleWorkspace(thresholdPct: Long = 75L): Result<Unit> {
        return try {
            val uid = requireUserId()
            val s1 = addSubject(
                title = "Fractions & Decimals",
                pillar = Pillar.SCHOOL,
                sourceApp = "Khan Academy",
                scorePercent = 64L,
                previousScorePercent = 58L,
                teacherNote = "Struggles finding common denominators on word problems.",
                lessonsCompleted = 7L,
                lessonsTotal = 12L,
                focusThresholdPct = thresholdPct,
            ).getOrThrow()
            val s2 = addSubject(
                title = "Reading Comprehension",
                pillar = Pillar.HOMEWORK,
                sourceApp = "Google Classroom",
                scorePercent = 71L,
                previousScorePercent = 76L,
                teacherNote = "Practice finding the main idea after each chapter.",
                lessonsCompleted = 9L,
                lessonsTotal = 14L,
                focusThresholdPct = thresholdPct,
            ).getOrThrow()
            val s3 = addSubject(
                title = "Science Ecosystems",
                pillar = Pillar.SCHOOL,
                sourceApp = "IXL",
                scorePercent = 88L,
                previousScorePercent = 83L,
                teacherNote = "Great curiosity during lab discussions!",
                lessonsCompleted = 8L,
                lessonsTotal = 10L,
                focusThresholdPct = thresholdPct,
            ).getOrThrow()
            val s4 = addSubject(
                title = "Scripture Memory",
                pillar = Pillar.CHURCH,
                sourceApp = "Church Kids",
                scorePercent = 68L,
                previousScorePercent = 62L,
                teacherNote = "Review Proverbs 3:5–6 together before Sunday class.",
                lessonsCompleted = 4L,
                lessonsTotal = 8L,
                focusThresholdPct = thresholdPct,
            ).getOrThrow()
            val s5 = addSubject(
                title = "Kindness & Service",
                pillar = Pillar.CHURCH,
                sourceApp = "Bible App for Kids",
                scorePercent = 94L,
                previousScorePercent = 90L,
                teacherNote = "Volunteered to help younger students stack books.",
                lessonsCompleted = 6L,
                lessonsTotal = 6L,
                focusThresholdPct = thresholdPct,
            ).getOrThrow()

            val today = todayDateKey(0)
            val yesterday = todayDateKey(-1)
            val subTracks = listOf(
                Triple(s1, "Fractions & Decimals", Pillar.SCHOOL to "Khan Academy"),
                Triple(s2, "Reading Comprehension", Pillar.HOMEWORK to "Google Classroom"),
                Triple(s3, "Science Ecosystems", Pillar.SCHOOL to "IXL"),
                Triple(s4, "Scripture Memory", Pillar.CHURCH to "Church Kids"),
                Triple(s5, "Kindness & Service", Pillar.CHURCH to "Bible App for Kids"),
            )
            val mathTrack = SubjectTrack(id = subTracks[0].first, userId = uid, title = "Fractions & Decimals", pillar = Pillar.SCHOOL.name, sourceApp = "Khan Academy")
            val readingTrack = SubjectTrack(id = subTracks[1].first, userId = uid, title = "Reading Comprehension", pillar = Pillar.HOMEWORK.name, sourceApp = "Google Classroom")
            val scienceTrack = SubjectTrack(id = subTracks[2].first, userId = uid, title = "Science Ecosystems", pillar = Pillar.SCHOOL.name, sourceApp = "IXL")
            val verseTrack = SubjectTrack(id = subTracks[3].first, userId = uid, title = "Scripture Memory", pillar = Pillar.CHURCH.name, sourceApp = "Church Kids")

            addLesson(mathTrack, "Equivalent Fractions Practice", today, true, 66L, 22L, "Used fraction strips — getting clearer.")
            addLesson(readingTrack, "Chapter 4 Summary Worksheet", today, false, 70L, 15L, "Two inference questions left for tonight.")
            addLesson(scienceTrack, "Food Web Diagram Quiz", today, true, 90L, 18L, "Mastered producer & consumer roles.")
            addLesson(verseTrack, "Proverbs 3:5–6 Recitation", today, false, 68L, 10L, "Practice verse 6 with Mom after dinner.")
            addLesson(mathTrack, "Comparing Mixed Numbers", yesterday, true, 60L, 25L, "Flagged for quick AI tutor review.")

            addContact("Mom (Sarah)", ContactRelation.MOM, "mom@family.org", "Daily Digest & Alerts", true, true)
            addContact("Dad (David)", ContactRelation.DAD, "dad@family.org", "Daily Digest & Alerts", true, true)
            addContact("Ms. Carter", ContactRelation.TEACHER, "carter@school.edu", "Classroom & Growth Alerts", true, true)
            addContact("Pastor Caleb", ContactRelation.CHURCH_MENTOR, "caleb@church.org", "Sunday & Verse Updates", false, true)

            recordAlert(
                title = "Growth Alert: Fractions & Decimals",
                summary = "Current score is 64% on Khan Academy (below 75% goal). Teacher recommends fraction-strip visuals and a 10-minute AI Tutor check-in tonight.",
                category = AlertCategory.GROWTH_ALERT,
                pillar = Pillar.SCHOOL.name,
                recipientsSummary = "Mom, Dad, Ms. Carter",
                sentCount = 3L,
                dateKey = today,
            )
            recordAlert(
                title = "Celebration: Science Ecosystems 90%",
                summary = "Scored 90% on today's Food Web Diagram Quiz on IXL — up +5% from last week!",
                category = AlertCategory.CELEBRATION,
                pillar = Pillar.SCHOOL.name,
                recipientsSummary = "Mom, Dad, Ms. Carter",
                sentCount = 3L,
                dateKey = today,
            )
            recordAlert(
                title = "Church Check-In: Proverbs 3:5–6",
                summary = "Scripture Memory is at 68%. A quick 10-minute read-aloud with Mom & Dad before Sunday will boost confidence.",
                category = AlertCategory.DAILY_SUMMARY,
                pillar = Pillar.CHURCH.name,
                recipientsSummary = "Mom, Dad, Pastor Caleb",
                sentCount = 3L,
                dateKey = today,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/seed")
            Result.failure(e)
        }
    }
}
