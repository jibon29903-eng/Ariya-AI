package com.example.domain.model

import com.example.model.AppLanguage
import com.example.model.InstalledGameApp

enum class GameModeStatus {
    IDLE,
    STARTING,
    ACTIVE,
    PAUSED,
    STOPPED,
    ERROR
}

data class GameActionLogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val timeFormatted: String = "",
    val message: String
)

data class GameAssistantUiState(
    val status: GameModeStatus = GameModeStatus.IDLE,
    val detectedGameName: String? = null,
    val selectedGameName: String? = null,
    val selectedPackageName: String? = null,
    val selectedGame: InstalledGameApp? = null,
    val detectedGame: InstalledGameApp? = null,
    val guide: GameVisualGuide? = null,
    val spokenReply: String = "",
    val actionLog: List<GameActionLogEntry> = emptyList(),
    val errorMessage: String? = null,
    val limitationNotice: String? = null,
    val isListening: Boolean = false,
    val isAnalyzingScreen: Boolean = false,
    val isFloatingHelperEnabled: Boolean = false
) {
    val currentGameName: String?
        get() = selectedGame?.label?.takeIf { it.isNotBlank() }
            ?: selectedGameName?.takeIf { it.isNotBlank() }
            ?: detectedGame?.label?.takeIf { it.isNotBlank() }
            ?: detectedGameName?.takeIf { it.isNotBlank() }
}

data class ScreenSummary(
    val packageName: String = "",
    val gameName: String = "",
    val visibleTexts: List<String> = emptyList(),
    val hasSecureFlag: Boolean = false,
    val capturedAtMillis: Long = System.currentTimeMillis(),
    val hasScreenCapture: Boolean = false,
    val hasAccessibility: Boolean = false,
    val activityTitle: String? = null
)

enum class GameGuidanceIntent {
    START_GAME_MODE,
    STOP_GAME_MODE,
    EXPLAIN_SCREEN,
    SHOW_SETTINGS,
    LAYOUT_TIPS,
    OPEN_GAME,
    UNKNOWN
}

enum class GamePermittedAction {
    OPEN_GAME,
    OPEN_GAME_SETTINGS,
    EXPLAIN_CURRENT_SCREEN,
    SHOW_LAYOUT_TIPS,
    NONE
}

data class GameGuidance(
    val language: AppLanguage,
    val intent: GameGuidanceIntent,
    val spokenReply: String,
    val guide: GameVisualGuide?,
    val permittedAction: GamePermittedAction,
    val actionParam: String = "",
    val limitationNotice: String? = null
) {
    val detectedLanguage: AppLanguage get() = language
}
