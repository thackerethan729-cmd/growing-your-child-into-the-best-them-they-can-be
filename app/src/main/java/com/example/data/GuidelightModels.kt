package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class Pillar(val label: String) {
    SCHOOL("School"),
    HOMEWORK("Homework"),
    CHURCH("Church");

    companion object {
        fun fromRaw(raw: String): Pillar =
            entries.firstOrNull { it.name == raw.uppercase(Locale.US) } ?: SCHOOL
    }
}

enum class UserRole(val label: String) {
    PARENT("Parent"),
    TEACHER("Teacher"),
    STUDENT("Student");

    companion object {
        fun fromRaw(raw: String): UserRole =
            entries.firstOrNull { it.name == raw.uppercase(Locale.US) } ?: PARENT
    }
}

enum class ContactRelation(val label: String) {
    MOM("Mom"),
    DAD("Dad"),
    TEACHER("Teacher"),
    CHURCH_MENTOR("Church Mentor");

    companion object {
        fun fromRaw(raw: String): ContactRelation =
            entries.firstOrNull { it.name == raw.uppercase(Locale.US) } ?: TEACHER
    }
}

enum class AlertCategory(val label: String) {
    DAILY_SUMMARY("Daily Summary"),
    GROWTH_ALERT("Growth Alert"),
    CELEBRATION("Celebration"),
    AI_TUTOR_NOTE("AI Tutor Note");

    companion object {
        fun fromRaw(raw: String): AlertCategory =
            entries.firstOrNull { it.name == raw.uppercase(Locale.US) } ?: DAILY_SUMMARY
    }
}

enum class TutorRole {
    USER,
    TUTOR;

    companion object {
        fun fromRaw(raw: String): TutorRole =
            entries.firstOrNull { it.name == raw.uppercase(Locale.US) } ?: TUTOR
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val studentName: String = "",
    val gradeLevel: String = "",
    val role: String = UserRole.PARENT.name,
    val autoNotifyParents: Boolean = true,
    val autoNotifyTeachers: Boolean = true,
    val dailyDigestTime: String = "5:30 PM",
    val focusThresholdPct: Long = 75L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SubjectTrack(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val pillar: String = Pillar.SCHOOL.name,
    val sourceApp: String = "Google Classroom",
    val scorePercent: Long = 0L,
    val previousScorePercent: Long = 0L,
    val focusNeeded: Boolean = false,
    val teacherNote: String = "",
    val lessonsCompleted: Long = 0L,
    val lessonsTotal: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val pillarEnum: Pillar get() = Pillar.fromRaw(pillar)
    val delta: Int get() = (scorePercent - previousScorePercent).toInt()
    val completionFraction: Float
        get() = if (lessonsTotal <= 0L) 0f else (lessonsCompleted.toFloat() / lessonsTotal.toFloat()).coerceIn(0f, 1f)
}

@Keep
@IgnoreExtraProperties
data class DailyLesson(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectId: String = "",
    val subjectTitle: String = "",
    val pillar: String = Pillar.SCHOOL.name,
    val title: String = "",
    val dateKey: String = todayDateKey(),
    val completed: Boolean = false,
    val scorePercent: Long = 0L,
    val minutesSpent: Long = 0L,
    val note: String = "",
    val sourceApp: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val pillarEnum: Pillar get() = Pillar.fromRaw(pillar)
}

@Keep
@IgnoreExtraProperties
data class CareContact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val relation: String = ContactRelation.MOM.name,
    val email: String = "",
    val channelLabel: String = "Daily Digest & Alert",
    val notifyDaily: Boolean = true,
    val notifyGrowthAlerts: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val relationEnum: ContactRelation get() = ContactRelation.fromRaw(relation)
}

@Keep
@IgnoreExtraProperties
data class ParentTeacherAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summary: String = "",
    val category: String = AlertCategory.DAILY_SUMMARY.name,
    val pillar: String = "ALL",
    val recipientsSummary: String = "",
    val sentCount: Long = 0L,
    val dateKey: String = todayDateKey(),
    val acknowledged: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: AlertCategory get() = AlertCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class TutorMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectId: String = "",
    val subjectTitle: String = "",
    val role: String = TutorRole.TUTOR.name,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val roleEnum: TutorRole get() = TutorRole.fromRaw(role)
}

data class DailyAiSummary(
    val headline: String,
    val overview: String,
    val topFocusArea: String,
    val parentTip: String,
    val teacherTip: String,
    val celebrationNote: String,
)

data class MicroLessonPlan(
    val title: String,
    val goal: String,
    val steps: List<String>,
    val parentCheckInQuestion: String,
)

val SUGGESTED_SOURCE_APPS = listOf(
    "Google Classroom",
    "Khan Academy",
    "IXL",
    "Clever",
    "Seesaw",
    "ClassDojo",
    "Canvas LMS",
    "Duolingo",
    "Church Kids",
    "RightNow Media",
    "Bible App for Kids",
    "Homework Sheet",
)

fun todayDateKey(offsetDays: Int = 0): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, offsetDays)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

fun formatDateChip(dateKey: String): Pair<String, String> {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(dateKey) ?: return "Day" to dateKey
        val dayName = if (dateKey == todayDateKey(0)) {
            "Today"
        } else {
            SimpleDateFormat("EEE", Locale.US).format(parsed)
        }
        val dayNum = SimpleDateFormat("MMM d", Locale.US).format(parsed)
        dayName to dayNum
    } catch (_: Exception) {
        "Day" to dateKey
    }
}

fun formatAlertTime(timestamp: Timestamp?): String {
    val date: Date = timestamp?.toDate() ?: return "Just now"
    return SimpleDateFormat("MMM d • h:mm a", Locale.US).format(date)
}

fun sanitizeDocId(raw: String): String {
    val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
    return cleaned.take(120).ifBlank { "id_default" }
}
