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
                AppLanguage.BENGALI -> "${gameContext}এই গেম স্ক্রিনের মিশন, উদ্দেশ্য, সতর্কতা বা মেনুগুলো সহজ বাংলায় বুঝিয়ে বলো এবং এখন কী করলে ভালো হবে তা নিরাপদভাবে বলো। কোনো চিট বা অনৈতিক হ্যাক পরামর্শ দেবে না।"
                AppLanguage.ENGLISH -> "${gameContext}Read the current game screen mission, objectives, HUD, and menus, and explain clearly what the player should do next. Never suggest cheats, hacks, or anti-cheat bypasses."
                AppLanguage.ARABIC -> "${gameContext}اقرأ مهمة اللعبة الحالية والأهداف والقوائم على الشاشة واشرح بوضوح ماذا يجب على اللاعب فعله الآن، دون أي غش أو اختراق."
            }
        } else {
            when (aiLanguage) {
                AppLanguage.BENGALI -> "${gameContext}এই গেম স্ক্রিনে থাকা সকল লেখা, বাটন, সেটিংস ও আইকন সহজ বাংলায় বুঝিয়ে বলো। বিদেশি বা আরবি লেখা থাকলে অনুবাদ করো।"
                AppLanguage.ENGLISH -> "${gameContext}Explain everything visible on this game screen—menus, HUD indicators, settings, and text—in clear simple steps."
                AppLanguage.ARABIC -> "${gameContext}اشرح كل ما يظهر على شاشة اللعبة من قوائم وعناصر وإعدادات ونصوص بوضوح."
            }
        }
    }
}
