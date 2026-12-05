package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.StreamChunkEvent
import com.example.data.local.ExpenseEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.PlannerTaskEntity
import com.example.data.local.PluginStateEntity
import com.example.data.local.SecurityAuditLogEntity
import com.example.data.local.TradingEntryEntity
import com.example.data.repository.MemorySaveResult
import com.example.di.AppContainer
import com.example.domain.PrayerTimeCalculator
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.model.AriyaPluginSpec
import com.example.model.PrayerTimesSummary
import com.example.model.TranslationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "ToolsViewModels"

// 1. TRANSLATOR VIEWMODEL
sealed interface TranslatorUiState {
    data object Idle : TranslatorUiState
    data object Loading : TranslatorUiState
    data class Success(val result: TranslationResult) : TranslatorUiState
    data class Error(val message: String) : TranslatorUiState
}

class TranslatorViewModel(private val container: AppContainer) : ViewModel() {
    private val _uiState = MutableStateFlow<TranslatorUiState>(TranslatorUiState.Idle)
    val uiState: StateFlow<TranslatorUiState> = _uiState.asStateFlow()

    private val _isArabicToBengali = MutableStateFlow(true)
    val isArabicToBengali: StateFlow<Boolean> = _isArabicToBengali.asStateFlow()

    private val _isSaudiWorkplaceMode = MutableStateFlow(true)
    val isSaudiWorkplaceMode: StateFlow<Boolean> = _isSaudiWorkplaceMode.asStateFlow()

    fun toggleDirection() {
        _isArabicToBengali.value = !_isArabicToBengali.value
    }

    fun setSaudiWorkplaceMode(enabled: Boolean) {
        _isSaudiWorkplaceMode.value = enabled
    }

    fun translate(sourceText: String) {
        val text = sourceText.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            _uiState.value = TranslatorUiState.Loading
            val lang = container.preferencesRepository.preferences.first().language
            try {
                val res = container.ariyaBrain.translateArabicBengali(
                    sourceText = text,
                    isArabicToBengali = _isArabicToBengali.value,
                    isSaudiWorkplaceMode = _isSaudiWorkplaceMode.value
                )
                _uiState.value = TranslatorUiState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Translation timed out", e)
                _uiState.value = TranslatorUiState.Error("অনুবাদ করতে সময় বেশি লাগছে। আবার চেষ্টা করুন।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _uiState.value = TranslatorUiState.Error(
                    container.ariyaBrain.formatUserFriendlyError(e, lang)
                )
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = TranslatorViewModel(container) as T
    }
}

// 2. CAMERA AI VIEWMODEL
sealed interface CameraAiUiState {
    data object Idle : CameraAiUiState
    data object Loading : CameraAiUiState
    data class Streaming(val text: String) : CameraAiUiState
    data class Success(val text: String) : CameraAiUiState
    data class Error(val message: String) : CameraAiUiState
}

class CameraAiViewModel(private val container: AppContainer) : ViewModel() {
    private val _uiState = MutableStateFlow<CameraAiUiState>(CameraAiUiState.Idle)
    val uiState: StateFlow<CameraAiUiState> = _uiState.asStateFlow()

    fun analyzeImage(bitmap: Bitmap, question: String) {
        viewModelScope.launch {
            _uiState.value = CameraAiUiState.Loading
            val language = container.preferencesRepository.preferences.first().language
            try {
                var finalResult = ""
                container.ariyaBrain.explainImageStream(
                    bitmap = bitmap,
                    userQuestion = question,
                    language = language
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> _uiState.value = CameraAiUiState.Streaming(event.accumulatedText)
                        is StreamChunkEvent.Completed -> finalResult = event.fullText
                    }
                }
                _uiState.value = if (finalResult.isNotBlank()) {
                    CameraAiUiState.Success(finalResult)
                } else {
                    CameraAiUiState.Error("ছবি থেকে কোনো ব্যাখ্যা পাওয়া যায়নি।")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Camera AI timed out", e)
                _uiState.value = CameraAiUiState.Error("ছবি বিশ্লেষণ করতে সময় বেশি লাগছে। আবার চেষ্টা করুন।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Camera AI failed", e)
                _uiState.value = CameraAiUiState.Error(
                    container.ariyaBrain.formatUserFriendlyError(e, language)
                )
            }
        }
    }

    fun reset() {
        _uiState.value = CameraAiUiState.Idle
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = CameraAiViewModel(container) as T
    }
}

// 3. MEMORY VIEWMODEL
class MemoryViewModel(private val container: AppContainer) : ViewModel() {
    val memories: StateFlow<List<MemoryEntity>> = container.memoryRepository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun addMemory(title: String, content: String, category: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            val guard = container.preferencesRepository.preferences.first().sensitiveDataGuardEnabled
            when (val res = container.memoryRepository.addMemory(title, content, category, guard)) {
                MemorySaveResult.Saved -> _feedbackMessage.value = "মেমোরি নিরাপদে সংরক্ষিত হয়েছে।"
                is MemorySaveResult.Blocked -> _feedbackMessage.value = res.reason
            }
        }
    }

    fun updateMemory(memory: MemoryEntity, title: String, content: String, category: String) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            val guard = container.preferencesRepository.preferences.first().sensitiveDataGuardEnabled
            when (val res = container.memoryRepository.updateMemory(memory, title, content, category, guard)) {
                MemorySaveResult.Saved -> _feedbackMessage.value = "মেমোরি আপডেট হয়েছে।"
                is MemorySaveResult.Blocked -> _feedbackMessage.value = res.reason
            }
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { container.memoryRepository.deleteMemory(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            container.memoryRepository.clearAllMemories()
            _feedbackMessage.value = "সব সংরক্ষিত মেমোরি মুছে ফেলা হয়েছে।"
        }
    }

    fun dismissFeedback() {
        _feedbackMessage.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MemoryViewModel(container) as T
    }
}

// 4. DAILY PLANNER & PRAYER VIEWMODEL
class PlannerViewModel(private val container: AppContainer) : ViewModel() {
    val tasks: StateFlow<List<PlannerTaskEntity>> = container.plannerRepository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val prayerSummary: StateFlow<PrayerTimesSummary> = combine(
        container.preferencesRepository.preferences,
        tasks
    ) { prefs, _ ->
        PrayerTimeCalculator.calculateToday(PrayerTimeCalculator.cityById(prefs.prayerCityId))
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        PrayerTimeCalculator.calculateToday(PrayerTimeCalculator.cityById("dhaka"))
    )

    fun selectCity(cityId: String) {
        viewModelScope.launch { container.preferencesRepository.setPrayerCityId(cityId) }
    }

    fun addTask(title: String, category: String, scheduledTime: String) {
        if (title.isBlank()) return
        viewModelScope.launch { container.plannerRepository.addTask(title, category, scheduledTime) }
    }

    fun toggleTask(task: PlannerTaskEntity) {
        viewModelScope.launch { container.plannerRepository.toggleTask(task.id, !task.isCompleted) }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch { container.plannerRepository.deleteTask(id) }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = PlannerViewModel(container) as T
    }
}

// 5. TRADING GUARD VIEWMODEL
data class TradingGuardUiState(
    val todayKey: String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
    val todayEntries: List<TradingEntryEntity> = emptyList(),
    val recentEntries: List<TradingEntryEntity> = emptyList(),
    val dailyLossLimit: Double = 50.0,
    val maxEntriesPerDay: Int = 5,
    val strictMode: Boolean = true,
    val otcEnabled: Boolean = false,
    val todayNetPnl: Double = 0.0,
    val todayLossTotal: Double = 0.0,
    val entriesRemaining: Int = 5,
    val isLockedByEntryCap: Boolean = false,
    val isLockedByLossLimit: Boolean = false,
    val guardMessage: String? = null
)

class TradingGuardViewModel(private val container: AppContainer) : ViewModel() {
    private val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private val _guardMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TradingGuardUiState> = combine(
        container.tradingRepository.observeDayEntries(todayKey),
        container.tradingRepository.recentEntries,
        container.preferencesRepository.preferences,
        _guardMessage
    ) { todayList, recentList, prefs, msg ->
        val netPnl = todayList.sumOf { it.pnlAmount }
        val lossSum = todayList.filter { it.pnlAmount < 0 }.sumOf { -it.pnlAmount }
        val maxCap = prefs.tradingMaxEntriesPerDay.coerceIn(1, 5)
        val remaining = (maxCap - todayList.size).coerceAtLeast(0)
        val entryCapLocked = prefs.tradingStrictMode && todayList.size >= maxCap
        val lossLocked = prefs.tradingStrictMode && lossSum >= prefs.tradingDailyLossLimit

        TradingGuardUiState(
            todayKey = todayKey,
            todayEntries = todayList,
            recentEntries = recentList,
            dailyLossLimit = prefs.tradingDailyLossLimit,
            maxEntriesPerDay = maxCap,
            strictMode = prefs.tradingStrictMode,
            otcEnabled = prefs.tradingOtcEnabled,
            todayNetPnl = netPnl,
            todayLossTotal = lossSum,
            entriesRemaining = remaining,
            isLockedByEntryCap = entryCapLocked,
            isLockedByLossLimit = lossLocked,
            guardMessage = msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TradingGuardUiState(todayKey = todayKey))

    fun logPracticeEntry(
        assetName: String,
        marketType: String,
        direction: String,
        stakeAmount: Double,
        isWin: Boolean,
        payoutPercent: Double,
        notes: String
    ) {
        val current = uiState.value
        if (marketType == "OTC" && !current.otcEnabled) {
            _guardMessage.value = "OTC মার্কেট বর্তমানে বন্ধ আছে। সেটিংসে গিয়ে স্পষ্টভাবে চালু না করলে শুধু Quotex Real Market অনুশীলন করা যাবে।"
            return
        }
        if (current.strictMode && (current.isLockedByEntryCap || current.isLockedByLossLimit)) {
            _guardMessage.value = "Strict Mode সক্রিয়: আজকের দৈনিক এন্ট্রি সীমা বা লস লিমিট পূর্ণ হয়েছে। আপনার মূলধন সুরক্ষায় আজ আর এন্ট্রি যোগ করা যাবে না।"
            return
        }
        if (assetName.isBlank() || stakeAmount <= 0.0) {
            _guardMessage.value = "অনুগ্রহ করে সঠিক অ্যাসেট নাম এবং স্টেক পরিমাণ দিন।"
            return
        }

        val pnl = if (isWin) stakeAmount * (payoutPercent / 100.0) else -stakeAmount
        viewModelScope.launch {
            container.tradingRepository.logEntry(
                TradingEntryEntity(
                    assetName = assetName.trim(),
                    marketType = marketType,
                    direction = direction,
                    stakeAmount = stakeAmount,
                    pnlAmount = pnl,
                    outcome = if (isWin) "WIN" else "LOSS",
                    notes = notes.trim(),
                    dayKey = todayKey
                )
            )
            _guardMessage.value = if (isWin) "শিক্ষামূলক অনুশীলন এন্ট্রি সংরক্ষিত (WIN)" else "শিক্ষামূলক অনুশীলন এন্ট্রি সংরক্ষিত (LOSS — রিস্ক লিমিট খেয়াল রাখুন)"
        }
    }

    fun updateRiskSettings(dailyLossLimit: Double, strictMode: Boolean, otcEnabled: Boolean, maxEntries: Int) {
        viewModelScope.launch {
            container.preferencesRepository.updateTradingSettings(
                dailyLossLimit = dailyLossLimit,
                strictMode = strictMode,
                otcEnabled = otcEnabled,
                maxEntriesPerDay = maxEntries
            )
        }
    }

    fun deleteEntry(id: Long) {
        viewModelScope.launch { container.tradingRepository.deleteEntry(id) }
    }

    fun dismissMessage() {
        _guardMessage.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = TradingGuardViewModel(container) as T
    }
}

// 6. EXPENSE MANAGER VIEWMODEL
class ExpenseViewModel(private val container: AppContainer) : ViewModel() {
    val expenses: StateFlow<List<ExpenseEntity>> = container.expenseRepository.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _aiInsight = MutableStateFlow<String?>(null)
    val aiInsight: StateFlow<String?> = _aiInsight.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    fun addRecord(title: String, amount: Double, category: String, isIncome: Boolean, note: String) {
        if (title.isBlank() || amount <= 0.0) return
        viewModelScope.launch {
            container.expenseRepository.addExpense(title, amount, category, isIncome, note)
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch { container.expenseRepository.deleteExpense(id) }
    }

    fun generateBudgetInsight() {
        val list = expenses.value
        if (list.isEmpty()) return
        viewModelScope.launch {
            _isAnalyzing.value = true
            val prefs = container.preferencesRepository.preferences.first()
            val totalIncome = list.filter { it.isIncome }.sumOf { it.amount }
            val totalExpense = list.filter { !it.isIncome }.sumOf { it.amount }
            val topItems = list.take(12).joinToString(", ") {
                "${it.title} (${if (it.isIncome) "+" else "-"}${it.amount}, ${it.category})"
            }
            val prompt = "আমার সাম্প্রতিক আয়: $totalIncome এবং খরচ: $totalExpense। এন্ট্রিগুলো: $topItems। " +
                "সহজ ভাষায় ৩টি সংক্ষিপ্ত বাজেট ও সঞ্চয় পরামর্শ দাও।"
            try {
                var result = ""
                container.ariyaBrain.streamChatReply(
                    userMessage = prompt,
                    historyMessages = emptyList(),
                    moduleId = AriyaModuleId.EXPENSE_MANAGER,
                    language = prefs.language,
                    userName = prefs.userName
                ).collect { ev ->
                    if (ev is StreamChunkEvent.Delta) _aiInsight.value = ev.accumulatedText
                    if (ev is StreamChunkEvent.Completed) result = ev.fullText
                }
                if (result.isNotBlank()) _aiInsight.value = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiInsight.value = container.ariyaBrain.formatUserFriendlyError(e, prefs.language)
            } finally {
                _isAnalyzing.value = false
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = ExpenseViewModel(container) as T
    }
}

// 7. SECURITY & PLUGINS VIEWMODEL
class SecurityPluginViewModel(private val container: AppContainer) : ViewModel() {
    val catalog: List<AriyaPluginSpec> = container.pluginRepository.catalog

    val pluginStates: StateFlow<List<PluginStateEntity>> = container.pluginRepository.pluginStates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val securityLogs: StateFlow<List<SecurityAuditLogEntity>> = container.securityLogRepository.logs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val isKeystoreReady: Boolean by lazy { container.secureVault.isKeystoreReady() }

    fun hasAppLockPin(): Boolean = container.secureVault.hasAppLockPin()

    fun enableAppLockWithPin(pin: String): Boolean {
        val ok = container.secureVault.setAppLockPin(pin)
        if (!ok) {
            _statusBanner.value = "কমপক্ষে ৪ সংখ্যার (0-9) পিন দিন।"
            return false
        }
        viewModelScope.launch {
            container.preferencesRepository.setAppLockEnabled(true)
            container.securityLogRepository.log(
                category = "LOCK",
                titleBn = "অ্যাপ লক পিন চালু",
                detailBn = "হ্যাশকৃত পিন দিয়ে অ্যাপ লক সক্রিয় করা হয়েছে।"
            )
            _statusBanner.value = "অ্যাপ লক পিন নিরাপদে সংরক্ষিত ও চালু হয়েছে।"
        }
        return true
    }

    fun disableAppLock() {
        viewModelScope.launch {
            container.preferencesRepository.setAppLockEnabled(false)
            container.securityLogRepository.log(
                category = "LOCK",
                titleBn = "অ্যাপ লক বন্ধ",
                detailBn = "ব্যবহারকারী অ্যাপ লক বন্ধ করেছেন।"
            )
            _statusBanner.value = "অ্যাপ লক বন্ধ করা হয়েছে।"
        }
    }

    fun clearSecurityLogs() {
        viewModelScope.launch {
            container.securityLogRepository.clearLogs()
            _statusBanner.value = "সিকিউরিটি অডিট লগ মুছে ফেলা হয়েছে।"
        }
    }

    fun togglePlugin(spec: AriyaPluginSpec, enable: Boolean, permissionApproved: Boolean) {
        if (spec.isCoreAlwaysOn) return
        viewModelScope.launch {
            container.pluginRepository.setPluginState(
                pluginId = spec.moduleId.id,
                enabled = enable,
                permissionApproved = permissionApproved
            )
        }
    }

    fun clearAllChatHistory() {
        viewModelScope.launch {
            container.chatRepository.deleteAllSessions()
            _statusBanner.value = "সমস্ত কথোপকথনের ইতিহাস মুছে ফেলা হয়েছে।"
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            container.memoryRepository.clearAllMemories()
            _statusBanner.value = "সব সংরক্ষিত মেমোরি মুছে ফেলা হয়েছে।"
        }
    }

    fun wipeAllLocalData() {
        viewModelScope.launch {
            container.chatRepository.deleteAllSessions()
            container.memoryRepository.clearAllMemories()
            container.plannerRepository.clearAllTasks()
            container.tradingRepository.clearAll()
            container.expenseRepository.clearAll()
            container.shortcutRepository.clearAll()
            container.securityLogRepository.clearLogs()
            container.preferencesRepository.resetAll()
            container.secureVault.clearAll()
            _statusBanner.value = "অ্যাপের সমস্ত লোকাল ডেটা নিরাপদে রিসেট করা হয়েছে।"
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SecurityPluginViewModel(container) as T
    }
}
