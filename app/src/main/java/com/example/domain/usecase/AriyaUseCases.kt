package com.example.domain.usecase

import android.content.Context
import com.example.core.AriyaResult
import com.example.core.DispatcherProvider
import com.example.data.local.PrivacyUsageLogEntity
import com.example.data.local.RoutineEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.PrivacyLogRepository
import com.example.data.repository.RoutineRepository
import com.example.data.repository.SecurityLogRepository
import com.example.domain.AndroidActionEngine
import com.example.domain.GameAssistantManager
import com.example.domain.LocalizedStrings
import com.example.domain.PrayerTimeCalculator
import com.example.domain.brain.CommandOrchestrator
import com.example.domain.model.BrainCommandEnvelope
import com.example.model.AppLanguage
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaFloatingBubbleService
import com.example.service.AriyaScreenCaptureService
import com.example.service.AriyaWakeWordService
import com.example.voice.AriyaSpeechManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class VoiceConfirmationDecision {
    CONFIRMED,
    CANCELLED,
    UNCLEAR
}

class VoiceConfirmationUseCase {
    private val yesTokens = setOf("হ্যাঁ", "হ্যা", "জি", "জ্বী", "করো", "দাও", "yes", "yeah", "confirm", "ok", "okay", "sure", "نعم", "أجل", "موافق")
    private val noTokens = setOf("না", "থাক", "বাতিল", "বন্ধ", "no", "cancel", "stop", "nope", "abort", "لا", "إلغاء", "توقف")

    fun promptForAction(actionSummary: String, language: AppLanguage): String = when (language) {
        AppLanguage.BENGALI -> "$actionSummary — নিশ্চিত করতে 'হ্যাঁ' বা 'না' বলুন।"
        AppLanguage.ENGLISH -> "$actionSummary — Say 'Yes' or 'No' to confirm."
        AppLanguage.ARABIC -> "$actionSummary — قل 'نعم' أو 'لا' للتأكيد."
    }

    fun parseDecision(transcript: String?): VoiceConfirmationDecision {
        val clean = transcript?.trim()?.lowercase().orEmpty()
        if (clean.isEmpty()) return VoiceConfirmationDecision.CANCELLED // Silence = cancel for safety
        if (noTokens.any { token -> clean == token || clean.contains(token) }) {
            return VoiceConfirmationDecision.CANCELLED
        }
        if (yesTokens.any { token -> clean == token || clean.contains(token) }) {
            return VoiceConfirmationDecision.CONFIRMED
        }
        return VoiceConfirmationDecision.UNCLEAR
    }

    fun canExecuteWithoutConfirmation(envelope: BrainCommandEnvelope): Boolean {
        val enforced = envelope.enforceRiskAndConfirmation()
        return !enforced.requiresConfirmation &&
            enforced.risk != com.example.domain.model.BrainRiskLevel.HIGH
    }
}

class ExecuteBrainCommandUseCase(
    private val orchestrator: CommandOrchestrator
) {
    suspend operator fun invoke(
        rawCommand: String,
        preferences: UserPreferences
    ): AriyaResult<BrainCommandEnvelope> = orchestrator.orchestrate(rawCommand, preferences)
}

class ManageRoutinesUseCase(
    private val routineRepository: RoutineRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val actionEngine: AndroidActionEngine,
    private val dispatchers: DispatcherProvider
) {
    val routines: Flow<List<RoutineEntity>> = routineRepository.routines

    suspend fun ensureSeeded() = withContext(dispatchers.io) {
        routineRepository.ensureSeeded()
    }

    suspend fun addRoutine(
        title: String,
        triggerPhrase: String,
        targetLanguageCode: String,
        readTimeAndWeatherInfo: Boolean,
        appNamesCsv: String
    ) = withContext(dispatchers.io) {
        routineRepository.addRoutine(
            title = title,
            triggerPhrase = triggerPhrase,
            targetLanguageCode = targetLanguageCode,
            readTimeAndWeatherInfo = readTimeAndWeatherInfo,
            appNamesCsv = appNamesCsv
        )
    }

    suspend fun updateRoutine(routine: RoutineEntity) = withContext(dispatchers.io) {
        routineRepository.updateRoutine(routine)
    }

    suspend fun toggleRoutine(id: Long, enabled: Boolean) = withContext(dispatchers.io) {
        routineRepository.setEnabled(id, enabled)
    }

    suspend fun deleteRoutine(id: Long) = withContext(dispatchers.io) {
        routineRepository.deleteRoutine(id)
    }

    suspend fun runRoutine(
        routine: RoutineEntity,
        currentPreferences: UserPreferences
    ): String = withContext(dispatchers.io) {
        val targetLang = AppLanguage.fromCode(routine.targetLanguageCode)
        preferencesRepository.setLanguage(targetLang)
        preferencesRepository.setAiResponseLanguage(targetLang)

        val summaryParts = mutableListOf<String>()
        if (routine.readTimeAndWeatherInfo) {
            val cal = Calendar.getInstance()
            val dateLine = LocalizedStrings.formatCurrentDateLine(targetLang, cal)
            val timeStr = String.format("%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
            val prayer = PrayerTimeCalculator.calculateToday(PrayerTimeCalculator.cityById(currentPreferences.prayerCityId))
            summaryParts += when (targetLang) {
                AppLanguage.BENGALI -> "$dateLine, সময় $timeStr। পরবর্তী নামাজ: ${prayer.nextPrayerNameBn} (${prayer.nextPrayerTime})।"
                AppLanguage.ENGLISH -> "$dateLine, time $timeStr. Next prayer: ${prayer.nextPrayerNameEn} (${prayer.nextPrayerTime})."
                AppLanguage.ARABIC -> "$dateLine، الساعة $timeStr. الصلاة القادمة: ${prayer.nextPrayerName(targetLang)} (${prayer.nextPrayerTime})."
            }
        }

        val apps = routine.appNamesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val openedApps = mutableListOf<String>()
        apps.forEach { appQuery ->
            val (ok, _) = actionEngine.openAppByQuery(appQuery, targetLang)
            if (ok) openedApps += appQuery
        }
        if (openedApps.isNotEmpty()) {
            summaryParts += when (targetLang) {
                AppLanguage.BENGALI -> "চালু অ্যাপ: ${openedApps.joinToString(", ")}।"
                AppLanguage.ENGLISH -> "Opened: ${openedApps.joinToString(", ")}."
                AppLanguage.ARABIC -> "التطبيقات المفتوحة: ${openedApps.joinToString(", ")}."
            }
        }

        summaryParts.joinToString(" ").ifBlank {
            when (targetLang) {
                AppLanguage.BENGALI -> "'${routine.title}' সম্পন্ন হয়েছে।"
                AppLanguage.ENGLISH -> "Completed '${routine.title}'."
                AppLanguage.ARABIC -> "تم تنفيذ '${routine.title}'."
            }
        }
    }
}

class PrivacyLogUseCase(
    private val privacyLogRepository: PrivacyLogRepository,
    private val dispatchers: DispatcherProvider
) {
    val logs: Flow<List<PrivacyUsageLogEntity>> = privacyLogRepository.logs

    suspend fun record(sensorType: String, reason: String, detail: String = "") = withContext(dispatchers.io) {
        privacyLogRepository.recordUsage(sensorType, reason, detail)
    }

    suspend fun deleteEntry(id: Long) = withContext(dispatchers.io) {
        privacyLogRepository.deleteEntry(id)
    }

    suspend fun clearAll() = withContext(dispatchers.io) {
        privacyLogRepository.clearAll()
    }
}

class EmergencyStopAllUseCase(
    private val context: Context,
    private val speechManager: AriyaSpeechManager,
    private val gameAssistantManager: GameAssistantManager,
    private val preferencesRepository: UserPreferencesRepository,
    private val securityLogRepository: SecurityLogRepository,
    private val privacyLogRepository: PrivacyLogRepository,
    private val dispatchers: DispatcherProvider
) {
    suspend operator fun invoke() = withContext(dispatchers.io) {
        AriyaAccessibilityService.triggerEmergencyStop()
        speechManager.interruptAll()
        AriyaWakeWordService.stop(context)
        AriyaScreenCaptureService.stopSharing(context)
        AriyaFloatingBubbleService.stop(context)
        gameAssistantManager.stopGameMode()
        preferencesRepository.setWakeWordEnabled(false)
        preferencesRepository.setFloatingBubbleEnabled(false)
        securityLogRepository.log(
            "EMERGENCY",
            "জরুরি স্টপ চালু (Emergency Stop)",
            "Wake word, mic, screen share, bubble, and accessibility automation stopped."
        )
        privacyLogRepository.recordUsage(
            sensorType = "SECURITY",
            reason = "Emergency Stop",
            detail = "All active mic/screen/bubble/accessibility services halted"
        )
    }
}
