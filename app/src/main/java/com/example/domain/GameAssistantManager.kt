package com.example.domain

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.model.AppLanguage
import com.example.model.InstalledGameApp
import com.example.service.AriyaAccessibilityService
import com.example.service.AriyaFloatingBubbleService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Universal Game Assistant manager (V5.0).
 * - Discovers installed launcher games cleanly via PackageManager CATEGORY_GAME / FLAG_IS_GAME.
 * - Detects active foreground package passively ONLY when user enables ARIYA AccessibilityService.
 * - Strictly enforces fair-play safety: zero anti-cheat bypass, zero memory/code injection, zero unfair automation.
 */
class GameAssistantManager(
    private val context: Context,
    private val actionEngine: AndroidActionEngine
) {
    private val _isGameModeActive = MutableStateFlow(false)
    val isGameModeActive: StateFlow<Boolean> = _isGameModeActive.asStateFlow()

    private val _installedGames = MutableStateFlow<List<InstalledGameApp>>(emptyList())
    val installedGames: StateFlow<List<InstalledGameApp>> = _installedGames.asStateFlow()

    private val _activeGame = MutableStateFlow<InstalledGameApp?>(null)
    val activeGame: StateFlow<InstalledGameApp?> = _activeGame.asStateFlow()

    private val _detectedForegroundApp = MutableStateFlow<InstalledGameApp?>(null)
    val detectedForegroundApp: StateFlow<InstalledGameApp?> = _detectedForegroundApp.asStateFlow()

    fun refreshInstalledGames() {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val games = resolveList
            .mapNotNull { ri ->
                val appInfo = ri.activityInfo?.applicationInfo ?: return@mapNotNull null
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val isGameCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    appInfo.category == ApplicationInfo.CATEGORY_GAME
                } else {
                    false
                }
                @Suppress("DEPRECATION")
                val isGameFlag = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                if (!isGameCategory && !isGameFlag) return@mapNotNull null
                val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                InstalledGameApp(label = label, packageName = pkg, isManualEntry = false)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }

        _installedGames.value = games
        refreshForegroundDetection()
    }

    fun refreshForegroundDetection() {
        val fgPkg = AriyaAccessibilityService.currentForegroundPackage.value.trim()
        if (fgPkg.isEmpty() || fgPkg == context.packageName) {
            _detectedForegroundApp.value = null
            return
        }
        val matched = _installedGames.value.firstOrNull { it.packageName == fgPkg }
        if (matched != null) {
            _detectedForegroundApp.value = matched
            return
        }
        val label = runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(fgPkg, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(fgPkg, 0)
            }
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(fgPkg)
        _detectedForegroundApp.value = InstalledGameApp(
            label = label,
            packageName = fgPkg,
            isManualEntry = false
        )
    }

    fun selectGame(game: InstalledGameApp) {
        _activeGame.value = game
        if (_isGameModeActive.value) {
            AriyaFloatingBubbleService.setGameModeActive(context, true, game.label)
        }
    }

    fun setManualGame(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val manual = InstalledGameApp(
            label = clean,
            packageName = "",
            isManualEntry = true
        )
        _activeGame.value = manual
        if (_isGameModeActive.value) {
            AriyaFloatingBubbleService.setGameModeActive(context, true, clean)
        }
    }

    fun startGameMode(optionalGame: InstalledGameApp? = null) {
        if (optionalGame != null) {
            _activeGame.value = optionalGame
        } else if (_activeGame.value == null) {
            _activeGame.value = _detectedForegroundApp.value ?: _installedGames.value.firstOrNull()
        }
        _isGameModeActive.value = true
        val label = _activeGame.value?.label.orEmpty()
        AriyaFloatingBubbleService.setGameModeActive(context, true, label)
    }

    fun stopGameMode() {
        _isGameModeActive.value = false
        AriyaFloatingBubbleService.setGameModeActive(context, false, "")
    }

    fun launchSelectedGame(language: AppLanguage): Pair<Boolean, String> {
        val game = _activeGame.value
            ?: return false to when (language) {
                AppLanguage.BENGALI -> "আগে তালিকা থেকে একটি গেম বেছে নিন।"
                AppLanguage.ENGLISH -> "Select an installed game first."
                AppLanguage.ARABIC -> "اختر لعبة مثبتة أولاً."
            }
        if (game.packageName.isBlank()) {
            return false to when (language) {
                AppLanguage.BENGALI -> "'${game.label}' ম্যানুয়াল নাম হিসেবে সেট করা হয়েছে। ডিভাইসে ইনস্টল থাকলে অ্যাপ তালিকা থেকে খুলুন।"
                AppLanguage.ENGLISH -> "'${game.label}' is set manually. Select an installed package to launch directly."
                AppLanguage.ARABIC -> "تم تعيين '${game.label}' يدويًا. اختر تطبيقًا مثبتًا للفتح المباشر."
            }
        }
        val launched = actionEngine.launchPackage(game.packageName)
        return launched to if (launched) {
            when (language) {
                AppLanguage.BENGALI -> "${game.label} চালু করা হয়েছে।"
                AppLanguage.ENGLISH -> "Launched ${game.label}."
                AppLanguage.ARABIC -> "تم فتح ${game.label}."
            }
        } else {
            when (language) {
                AppLanguage.BENGALI -> "${game.label} চালু করা যায়নি।"
                AppLanguage.ENGLISH -> "Unable to launch ${game.label}."
                AppLanguage.ARABIC -> "تعذر فتح ${game.label}."
            }
        }
    }

    fun buildScreenVisionPrompt(
        aiLanguage: AppLanguage,
        focusOnMission: Boolean
    ): String {
        val gameName = _activeGame.value?.label?.takeIf { it.isNotBlank() }
        val gameContext = if (gameName != null) "Active game context: $gameName. " else ""
        return if (focusOnMission) {
            when (aiLanguage) {
                AppLanguage.BENGALI -> "${gameContext}এই গেম স্ক্রিন দেখে ঠিক ৩টি অংশে সহজ বাংলায় গাইড দাও (কোনো চিট বা হ্যাক বলবে না):\nলক্ষ্য: (এই মুহূর্তে কী অর্জন করতে হবে)\nপরের ধাপ: (এখন নিরাপদভাবে কী করতে হবে)\nসতর্কতা: (কোনো বিপদ বা ভুল এড়ানোর পরামর্শ)"
                AppLanguage.ENGLISH -> "${gameContext}Analyze this game screen and answer strictly in 3 short labeled lines (never suggest cheats or hacks):\nGoal: (current objective)\nNext Step: (clear safe action)\nWarning: (hazard or caution)"
                AppLanguage.ARABIC -> "${gameContext}اقرأ شاشة اللعبة وأجب بالضبط في ٣ أسطر واضحة (دون أي غش):\nالهدف: (الهدف الحالي)\nالخطوة التالية: (أفضل خطوة آمنة الآن)\nتحذير: (تنبيه أو خطر يجب تجنبه)"
            }
        } else {
            when (aiLanguage) {
                AppLanguage.BENGALI -> "${gameContext}এই গেম স্ক্রিনের মেনু, লেখা ও বাটন বুঝে ঠিক ৩টি অংশে বলো:\nলক্ষ্য: (স্ক্রিনের মূল উদ্দেশ্য)\nপরের ধাপ: (কোন বাটন বা অপশন চাপলে কী হবে)\nসতর্কতা: (খেয়াল রাখার মতো বিষয় বা বিদেশি লেখার অর্থ)"
                AppLanguage.ENGLISH -> "${gameContext}Explain this game screen strictly in 3 labeled lines:\nGoal: (purpose of this screen)\nNext Step: (which menu or control to use)\nWarning: (key caution or translated text)"
                AppLanguage.ARABIC -> "${gameContext}اشرح شاشة اللعبة بالضبط في ٣ أسطر واضحة:\nالهدف: (الغرض من الشاشة)\nالخطوة التالية: (القائمة أو الزر المناسب)\nتحذير: (ملاحظة مهمة أو ترجمة النصوص)"
            }
        }
    }
}
