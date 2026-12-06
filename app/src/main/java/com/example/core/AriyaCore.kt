package com.example.core

import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

sealed interface AriyaResult<out T> {
    data class Success<T>(val data: T) : AriyaResult<T>
    data class Error(
        val errorType: com.example.domain.model.ErrorType,
        val detail: String = "",
        val recoverable: Boolean = true
    ) : AriyaResult<Nothing>
    data object Loading : AriyaResult<Nothing>
}

interface DispatcherProvider {
    val main: CoroutineDispatcher
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}

class DefaultDispatcherProvider : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

object AriyaLogger {
    private val secretPattern = Regex(
        "(?i)(AIza[0-9A-Za-z_-]{16,}|password\\s*[:=]\\s*\\S+|pin\\s*[:=]\\s*\\d+|otp\\s*[:=]\\s*\\d+)"
    )

    fun sanitize(message: String): String =
        secretPattern.replace(message, "[REDACTED]")

    fun d(tag: String, message: String) {
        Log.d(tag, sanitize(message))
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.w(tag, sanitize(message), throwable)
        } else {
            Log.w(tag, sanitize(message))
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(tag, sanitize(message), throwable)
        } else {
            Log.e(tag, sanitize(message))
        }
    }
}

object AriyaConstants {
    const val VERSION_TAG = "V6.0"
    const val LOW_BATTERY_THRESHOLD_PERCENT = 15
    const val VOICE_CONFIRM_TIMEOUT_MS = 8_000L
    const val ACTION_EMERGENCY_STOP_ALL = "com.example.ariya.ACTION_EMERGENCY_STOP_ALL"
    const val PORCUPINE_DOCS_HINT = "Picovoice Console (console.picovoice.ai)"

    val HIGH_RISK_ACTIONS = setOf(
        "PUBLISH",
        "POST",
        "SEND",
        "SEND_MESSAGE",
        "SEND_WHATSAPP",
        "MAKE_CALL",
        "DELETE",
        "DELETE_DATA",
        "PAYMENT",
        "TRANSFER",
        "SHARE_PERSONAL_DATA",
        "CREATE_FACEBOOK_POST",
        "CREATE_INSTAGRAM_REEL"
    )
}
