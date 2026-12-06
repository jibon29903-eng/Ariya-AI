package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PluginStateEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.ExtendedLocalizedStrings
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.components.ariyaBackground
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.viewmodel.ChatStreamState
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.ExpenseViewModel
import java.util.Locale

@Composable
fun ModulesHubScreen(
    preferences: UserPreferences,
    pluginStates: List<PluginStateEntity>,
    onOpenModule: (AriyaModuleId) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val ext = ExtendedLocalizedStrings.forLanguage(lang)
    val enabledMap = pluginStates.associate { it.pluginId to it.isEnabled }
    val allModules = AriyaModuleId.entries

    val onText = when (lang) {
        AppLanguage.BENGALI -> "চালু"
        AppLanguage.ENGLISH -> "On"
        AppLanguage.ARABIC -> "مفعّل"
    }
    val offText = when (lang) {
        AppLanguage.BENGALI -> "বন্ধ"
        AppLanguage.ENGLISH -> "Off"
        AppLanguage.ARABIC -> "متوقف"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = strings.automationTitle,
            subtitle = ext.hubSubtitle
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(allModules, key = { it.id }) { module ->
                val isEnabled = enabledMap[module.id] ?: true
                FuturisticCard(
                    accentBorder = isEnabled,
                    onClick = { onOpenModule(module) },
                    modifier = Modifier.testTag("hub_module_${module.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = moduleIcon(module),
                            contentDescription = module.title(lang),
                            tint = if (isEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = module.title(lang),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = module.description(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (isEnabled) onText else offText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEnabled) EmeraldSuccess else CrimsonError
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseManagerScreen(
    preferences: UserPreferences,
    viewModel: ExpenseViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val records by viewModel.expenses.collectAsStateWithLifecycle()
    val aiInsight by viewModel.aiInsight.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzing.collectAsStateWithLifecycle()

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember(lang) { mutableStateOf(loc("খাবার", "Food", "طعام")) }
    var isIncome by remember { mutableStateOf(false) }

    val totalIncome = records.filter { it.isIncome }.sumOf { it.amount }
    val totalExpense = records.filter { !it.isIncome }.sumOf { it.amount }
    val balance = totalIncome - totalExpense

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = AriyaModuleId.EXPENSE_MANAGER.title(lang),
            subtitle = AriyaModuleId.EXPENSE_MANAGER.description(lang),
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FuturisticCard(modifier = Modifier.weight(1f)) {
                        Text(loc("আয়", "Income", "الدخل"), style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = String.format(Locale.US, "%.0f", totalIncome),
                            style = MaterialTheme.typography.titleLarge,
                            color = EmeraldSuccess,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FuturisticCard(modifier = Modifier.weight(1f)) {
                        Text(loc("ব্যয়", "Expense", "المصروف"), style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = String.format(Locale.US, "%.0f", totalExpense),
                            style = MaterialTheme.typography.titleLarge,
                            color = CrimsonError,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FuturisticCard(modifier = Modifier.weight(1f), accentBorder = true) {
                        Text(loc("অবশিষ্ট", "Balance", "الرصيد"), style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = String.format(Locale.US, "%.0f", balance),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            item {
                FuturisticCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isIncome,
                            onClick = { isIncome = false },
                            label = { Text(loc("খরচ (-)", "Expense (-)", "مصروف (-)")) }
                        )
                        FilterChip(
                            selected = isIncome,
                            onClick = { isIncome = true },
                            label = { Text(loc("আয় (+)", "Income (+)", "دخل (+)")) }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(loc("বিবরণ (যেমন: বাজার, বাসা ভাড়া, বেতন)", "Description (e.g. Groceries, Rent, Salary)", "الوصف (مثل: تسوق، إيجار، راتب)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amount,
                            onValueChange = { amount = it },
                            label = { Text(loc("পরিমাণ", "Amount", "المبلغ")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text(loc("ক্যাটাগরি", "Category", "الفئة")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val amt = amount.toDoubleOrNull() ?: 0.0
                                if (title.isNotBlank() && amt > 0.0) {
                                    viewModel.addRecord(title, amt, category, isIncome, "")
                                    title = ""
                                    amount = ""
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("expense_add_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(loc("যোগ করুন", "Add", "إضافة"))
                        }
                        OutlinedButton(
                            onClick = { viewModel.generateBudgetInsight() },
                            enabled = records.isNotEmpty() && !isAnalyzing,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("expense_ai_insight_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(loc("AI পরামর্শ", "AI Insight", "نصيحة ذكية"))
                        }
                    }
                }
            }

            if (isAnalyzing || !aiInsight.isNullOrBlank()) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isAnalyzing) CircularProgressIndicator(modifier = Modifier.size(18.dp))
                            Text(
                                text = loc("ARIYA বাজেট বিশ্লেষণ", "ARIYA Budget Insight", "تحليل أريا للميزانية"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(aiInsight.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            items(records, key = { it.id }) { item ->
                FuturisticCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(item.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = "${if (item.isIncome) "+" else "-"}${String.format(Locale.US, "%.0f", item.amount)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (item.isIncome) EmeraldSuccess else CrimsonError
                        )
                        IconButton(onClick = { viewModel.deleteRecord(item.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = strings.delete)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AssistantStudioScreen(
    moduleId: AriyaModuleId,
    preferences: UserPreferences,
    chatViewModel: ChatViewModel,
    onBack: () -> Unit,
    onOpenInChat: () -> Unit,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = preferences.language
    val strings = LocalizedStrings.forLanguage(lang)
    val messages by chatViewModel.messages.collectAsStateWithLifecycle()
    val streamState by chatViewModel.streamState.collectAsStateWithLifecycle()

    LaunchedEffect(moduleId) {
        chatViewModel.startNewSession(moduleId)
    }

    fun loc(bn: String, en: String, ar: String): String = when (lang) {
        AppLanguage.BENGALI -> bn
        AppLanguage.ENGLISH -> en
        AppLanguage.ARABIC -> ar
    }

    var promptInput by remember { mutableStateOf("") }
    val presets = when (moduleId) {
        AriyaModuleId.LEARNING_TUTOR -> when (lang) {
            AppLanguage.BENGALI -> listOf(
                "ইংরেজি গ্রামারের Tense খুব সহজ বাংলায় উদাহরণসহ শেখাও",
                "মোবাইল থেকে অনলাইন নিরাপত্তা ও ফিশিং চেনার উপায় শেখাও",
                "সৌদি আরবে দৈনন্দিন কথোপকথনের ৫টি গুরুত্বপূর্ণ শব্দ শেখাও"
            )
            AppLanguage.ENGLISH -> listOf(
                "Teach me English tenses simply with everyday examples",
                "Explain how to spot phishing links and stay safe on Android",
                "Teach me 5 useful everyday Arabic phrases"
            )
            AppLanguage.ARABIC -> listOf(
                "علمني قواعد اللغة الإنجليزية ببساطة مع أمثلة",
                "كيف أكتشف الروابط الاحتيالية وأحمي هاتفي؟",
                "علمني ٥ عبارات يومية مفيدة في العمل"
            )
        }
        AriyaModuleId.JOB_ASSISTANT -> when (lang) {
            AppLanguage.BENGALI -> listOf(
                "একজন ইলেকট্রিশিয়ান/টেকনিশিয়ানের জন্য সুন্দর ইংরেজি CV সারাংশ লিখে দাও",
                "চাকরির ইন্টারভিউতে 'Tell me about yourself' প্রশ্নের সহজ উত্তর দাও",
                "ছুটির আবেদন করার জন্য একটি ভদ্র কর্মক্ষেত্র মেসেজ তৈরি করো"
            )
            AppLanguage.ENGLISH -> listOf(
                "Write a clean technician CV profile summary",
                "Give a strong simple answer to 'Tell me about yourself'",
                "Draft a polite 2-day leave request message for my manager"
            )
            AppLanguage.ARABIC -> listOf(
                "اكتب ملخص سيرة ذاتية احترافي لفني كهرباء أو صيانة",
                "كيف أجيب على سؤال تحدث عن نفسك في المقابلة؟",
                "اكتب رسالة مهذبة لطلب إجازة يومين من المدير"
            )
        }
        AriyaModuleId.TRAVEL_ASSISTANT -> when (lang) {
            AppLanguage.BENGALI -> listOf(
                "সৌদি আরব বা বিদেশ যাত্রার আগে জরুরি প্যাকিং ও ডকুমেন্ট চেকলিস্ট দাও",
                "বিমানবন্দরে ইমিগ্রেশনে ব্যবহৃত ৫টি প্রয়োজনীয় ইংরেজি ও আরবি বাক্য দাও",
                "ঢাকা থেকে কক্সবাজার ২ দিনের সাশ্রয়ী ভ্রমণ পরিকল্পনা করে দাও"
            )
            AppLanguage.ENGLISH -> listOf(
                "Create a pre-flight packing and passport document checklist",
                "Give 5 polite airport immigration phrases in English and Arabic",
                "Plan a budget 2-day weekend travel itinerary"
            )
            AppLanguage.ARABIC -> listOf(
                "أعطني قائمة مراجعة للحقيبة ووثائق السفر قبل الرحلة",
                "أعطني ٥ جمل مهمة في المطار والجوازات",
                "خطط لي رحلة اقتصادية ليومين في عطلة نهاية الأسبوع"
            )
        }
        AriyaModuleId.SMART_WRITER -> when (lang) {
            AppLanguage.BENGALI -> listOf(
                "বসের কাছে ২ দিনের ছুটির জন্য ভদ্র বাংলা ও ইংরেজি মেসেজ লিখে দাও",
                "ক্লায়েন্টকে কাজের আপডেট দেওয়ার একটি পেশাদার হোয়াটসঅ্যাপ মেসেজ লেখো",
                "জন্মদিনের শুভেচ্ছা জানিয়ে আন্তরিক একটি বাংলা বার্তা লিখে দাও"
            )
            AppLanguage.ENGLISH -> listOf(
                "Write a polite 2-day leave message to my manager",
                "Write a professional WhatsApp project update for a client",
                "Write a warm birthday greeting message"
            )
            AppLanguage.ARABIC -> listOf(
                "اكتب رسالة مهذبة لمديري لطلب إجازة ليومين",
                "اكتب تحديث عمل احترافي لعميل عبر واتساب",
                "اكتب تهنئة عيد ميلاد دافئة ومهذبة"
            )
        }
        else -> emptyList()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .ariyaBackground(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AriyaTopBar(
            title = moduleId.title(lang),
            subtitle = "ARIYA Brain Studio",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                FuturisticCard(accentBorder = true) {
                    Text(
                        text = moduleId.description(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it },
                        label = { Text(loc("আপনার বিষয় বা নির্দেশনা লিখুন...", "Enter your topic or prompt...", "أدخل موضوعك أو طلبك...")) },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_prompt_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (promptInput.isNotBlank()) {
                                    chatViewModel.sendMessage(promptInput)
                                }
                            },
                            enabled = promptInput.isNotBlank() && streamState !is ChatStreamState.Loading,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("studio_generate_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(loc("তৈরি করুন", "Generate", "إنشاء"))
                        }
                        OutlinedButton(
                            onClick = onOpenInChat,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("studio_open_chat_button")
                        ) {
                            Text(loc("চ্যাটে দেখুন", "Open in Chat", "عرض في الدردشة"))
                        }
                    }
                }
            }

            if (presets.isNotEmpty()) {
                item {
                    Text(
                        text = loc("দ্রুত উদাহরণ:", "Quick Examples:", "أمثلة سريعة:"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    presets.forEach { preset ->
                        AssistChip(
                            onClick = {
                                promptInput = preset
                                chatViewModel.sendMessage(preset)
                            },
                            label = { Text(preset) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }

            if (streamState is ChatStreamState.Loading) {
                item {
                    FuturisticCard {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text(strings.thinkingNow)
                        }
                    }
                }
            } else if (streamState is ChatStreamState.Streaming) {
                item {
                    FuturisticCard(accentBorder = true) {
                        Text((streamState as ChatStreamState.Streaming).partialText, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            } else if (streamState is ChatStreamState.Error) {
                item {
                    FuturisticCard {
                        Text((streamState as ChatStreamState.Error).message, color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(onClick = { chatViewModel.retryLastFailed() }) { Text(strings.retry) }
                    }
                }
            }

            val modelReplies = messages.filter { it.role == "model" }.reversed()
            items(modelReplies, key = { it.id }) { reply ->
                FuturisticCard(accentBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = loc("ARIYA ফলাফল", "ARIYA Result", "نتيجة أريا"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Row {
                            IconButton(onClick = { onSpeakText(reply.text) }) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = strings.speakNow)
                            }
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("ARIYA Studio", reply.text))
                                Toast.makeText(context, strings.copiedMsg, Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = strings.copy)
                            }
                        }
                    }
                    Text(reply.text, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}
