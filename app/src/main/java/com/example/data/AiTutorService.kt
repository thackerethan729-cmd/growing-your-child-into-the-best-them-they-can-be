package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "AiTutorService"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiTutorService {

    private fun tutorSystemInstruction(): Content = content {
        text(
            "You are Guidelight Tutor, a warm, patient, encouraging AI tutor supporting a student " +
                "across School, Homework, and Church learning. Explain concepts simply step by step " +
                "matching the student's grade level. Ask one short check-in question at the end to " +
                "build confidence. Keep replies concise (under 140 words), practical, and supportive " +
                "for both the student and parents/teachers helping them."
        )
    }

    private fun buildTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = tutorSystemInstruction(),
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryTutorModel by lazy {
        buildTextModel(PRIMARY_MODEL_NAME, ThinkingLevel.LOW)
    }

    private val fallbackTutorModel by lazy {
        buildTextModel(FALLBACK_MODEL_NAME, ThinkingLevel.MINIMAL)
    }

    private val dailySummarySchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short warm headline summarizing today's learning"),
            "overview" to Schema.string(description = "2-sentence plain-language summary across school, homework, and church"),
            "topFocusArea" to Schema.string(description = "Single highest-priority subject or habit to focus on"),
            "parentTip" to Schema.string(description = "Specific 1-sentence way Mom or Dad can help tonight"),
            "teacherTip" to Schema.string(description = "Specific 1-sentence classroom or church follow-up tip"),
            "celebrationNote" to Schema.string(description = "Positive encouragement highlighting effort or strength"),
        )
    )

    private fun summaryConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dailySummarySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySummaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = summaryConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackSummaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = summaryConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val microPlanSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Encouraging title for the 15-minute focus plan"),
            "goal" to Schema.string(description = "Clear achievable learning goal"),
            "steps" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 short actionable learning steps",
            ),
            "parentCheckInQuestion" to Schema.string(description = "One warm dinner-table question parents can ask"),
        )
    )

    private fun microPlanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = microPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryMicroPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = microPlanConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackMicroPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = microPlanConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamTutorReply(
        studentName: String,
        gradeLevel: String,
        subject: SubjectTrack,
        history: List<TutorMessage>,
        userPrompt: String,
        onPartial: (String) -> Unit,
    ): String {
        val chatHistory = mutableListOf<Content>()
        chatHistory.add(
            content("user") {
                text(
                    "Context: Student is $studentName ($gradeLevel). Subject: ${subject.title} " +
                        "(Pillar: ${subject.pillarEnum.label}, Program: ${subject.sourceApp}, " +
                        "Current score: ${subject.scorePercent}%, Focus needed: ${subject.focusNeeded}, " +
                        "Teacher note: '${subject.teacherNote.ifBlank { "None" }}')."
                )
            }
        )
        chatHistory.add(
            content("model") {
                text("Got it! I'm ready to help $studentName grow in ${subject.title} step by step.")
            }
        )
        history.takeLast(10).forEach { msg ->
            val role = if (msg.roleEnum == TutorRole.USER) "user" else "model"
            chatHistory.add(content(role) { text(msg.text) })
        }

        return runWithFallback(primaryTutorModel, fallbackTutorModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartial(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateDailySummary(
        studentName: String,
        gradeLevel: String,
        subjects: List<SubjectTrack>,
        todayLessons: List<DailyLesson>,
        thresholdPct: Long,
    ): DailyAiSummary {
        val subjectLines = if (subjects.isEmpty()) {
            "No subjects added yet."
        } else {
            subjects.joinToString("\n") {
                "- [${it.pillarEnum.label}] ${it.title} (${it.sourceApp}): ${it.scorePercent}% " +
                    "(prev ${it.previousScorePercent}%), lessons ${it.lessonsCompleted}/${it.lessonsTotal}, " +
                    "note: ${it.teacherNote.ifBlank { "none" }}"
            }
        }
        val lessonLines = if (todayLessons.isEmpty()) {
            "No lessons logged today."
        } else {
            todayLessons.joinToString("\n") {
                "- [${it.pillarEnum.label}] ${it.title} (${it.subjectTitle}): " +
                    "${if (it.completed) "Done" else "Pending"}, ${it.scorePercent}%, ${it.minutesSpent} min"
            }
        }

        val prompt = """
            Create a caring, practical daily learning summary for parents (Mom and Dad) and teachers.
            Student: $studentName ($gradeLevel)
            Focus alert threshold: $thresholdPct%
            Subjects:
            $subjectLines
            Today's Lessons:
            $lessonLines
        """.trimIndent()

        val jsonText = runWithFallback(primarySummaryModel, fallbackSummaryModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty daily summary.")
        }
        val json = JSONObject(jsonText)
        return DailyAiSummary(
            headline = json.optString("headline", "Daily Learning Summary"),
            overview = json.optString("overview", ""),
            topFocusArea = json.optString("topFocusArea", "Keep steady progress"),
            parentTip = json.optString("parentTip", ""),
            teacherTip = json.optString("teacherTip", ""),
            celebrationNote = json.optString("celebrationNote", ""),
        )
    }

    suspend fun generateMicroLessonPlan(
        studentName: String,
        gradeLevel: String,
        subject: SubjectTrack,
    ): MicroLessonPlan {
        val prompt = """
            Build a gentle 15-minute 3-step micro-lesson plan for $studentName ($gradeLevel)
            who is working to improve in ${subject.title} (${subject.pillarEnum.label}, via ${subject.sourceApp}).
            Current score: ${subject.scorePercent}% (previous ${subject.previousScorePercent}%).
            Teacher note: ${subject.teacherNote.ifBlank { "Needs encouraging reinforcement." }}
        """.trimIndent()

        val jsonText = runWithFallback(primaryMicroPlanModel, fallbackMicroPlanModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty focus plan.")
        }
        val json = JSONObject(jsonText)
        val stepsArray = json.optJSONArray("steps")
        val steps = buildList {
            if (stepsArray != null) {
                for (i in 0 until stepsArray.length()) {
                    add(stepsArray.getString(i))
                }
            }
        }
        return MicroLessonPlan(
            title = json.optString("title", "15-Minute Focus Plan"),
            goal = json.optString("goal", "Build confidence in ${subject.title}"),
            steps = steps.ifEmpty { listOf("Review key example together", "Try 2 guided questions", "Celebrate one win") },
            parentCheckInQuestion = json.optString("parentCheckInQuestion", "What part felt easiest today?"),
        )
    }
}
