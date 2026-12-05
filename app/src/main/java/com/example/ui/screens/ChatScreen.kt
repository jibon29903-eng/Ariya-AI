package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationSessionEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.AriyaModuleId
import com.example.ui.components.AriyaOrbAvatar
import com.example.ui.components.AriyaScreenBackground
import com.example.ui.components.AriyaTopBar
import com.example.ui.components.FuturisticCard
import com.example.ui.theme.AriyaTheme
import com.example.ui.viewmodel.ChatStreamState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    preferences: UserPreferences,
    activeModule: AriyaModuleId,
    sessions: List<ConversationSessionEntity>,
    activeSessionId: Long?,
    messages: List<ChatMessageEntity>,
    streamState: ChatStreamState,
    onSendMessage: (String) -> Unit,
    onRetry: () -> Unit,
    onClearConversation: () -> Unit,
    onNewSession: () -> Unit,
    onSelectSession: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalizedStrings.forLanguage(preferences.language)
    val extended = AriyaTheme.colors
    var inputText by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    AriyaScreenBackground(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AriyaTopBar(
                title = if (preferences.language == AppLanguage.BENGALI) activeModule.titleBn else activeModule.titleEn,
                subtitle = "ARIYA Brain • ${preferences.language.nativeName}",
                actions = {
                    IconButton(
                        onClick = onNewSession,
                        modifier = Modifier.testTag("chat_new_session_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "New Chat", tint = extended.goldLight)
                    }
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.testTag("chat_history_button")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = "Conversation History")
                    }
                    if (messages.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("chat_clear_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = strings.clearChat)
                        }
                    }
                }
            )

            // Language quick selector bar
            Row(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == preferences.language
                    FilterChip(
                        selected = selected,
                        onClick = { onLanguageChange(lang) },
                        shape = RoundedCornerShape(16.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extended.gold.copy(alpha = 0.22f),
                            selectedLabelColor = extended.goldLight
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            selectedBorderColor = extended.goldLight.copy(alpha = 0.7f),
                            borderColor = extended.glassBorder
                        ),
                        label = { Text(lang.nativeName, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("chat_lang_${lang.code}")
                    )
                }
            }

            // Messages area
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (messages.isEmpty() && streamState is ChatStreamState.Idle) {
                    item {
                        EmptyChatWelcomeCard(
                            language = preferences.language,
                            onPickStarter = { prompt -> onSendMessage(prompt) }
                        )
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    ChatBubbleItem(
                        message = msg,
                        copyLabel = strings.copy,
                        onCopy = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("ARIYA AI", msg.text))
                            Toast.makeText(context, strings.copiedMsg, Toast.LENGTH_SHORT).show()
                        },
                        onSpeak = { onSpeakText(msg.text) }
                    )
                }

                when (streamState) {
                    is ChatStreamState.Loading -> {
                        item {
                            FuturisticCard(accentBorder = true, cornerRadius = 24.dp) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = extended.goldLight
                                    )
                                    Text(
                                        text = when (preferences.language) {
                                            AppLanguage.BENGALI -> "আরিয়া চিন্তা করছে..."
                                            AppLanguage.ARABIC -> "أريا تفكر..."
                                            AppLanguage.ENGLISH -> "ARIYA is thinking..."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = extended.goldLight
                                    )
                                }
                            }
                        }
                    }

                    is ChatStreamState.Streaming -> {
                        item {
                            FuturisticCard(accentBorder = true, cornerRadius = 24.dp) {
                                Text(
                                    text = "ARIYA AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = extended.goldLight
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = streamState.partialText,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }

                    is ChatStreamState.Error -> {
                        item {
                            FuturisticCard(
                                cornerRadius = 24.dp,
                                modifier = Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.error,
                                    RoundedCornerShape(24.dp)
                                )
                            ) {
                                Text(
                                    text = streamState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = onRetry,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("chat_retry_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.retry)
                                }
                            }
                        }
                    }

                    ChatStreamState.Idle -> Unit
                }
            }

            // Soft glass Input Composer
            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(26.dp),
                color = extended.glassBottom.copy(alpha = 0.92f),
                shadowElevation = 10.dp,
                border = BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(extended.glassBorder, extended.gold.copy(alpha = 0.35f))
                    )
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(strings.askAriyaHint) },
                        maxLines = 4,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = extended.goldLight.copy(alpha = 0.85f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field")
                    )
                    IconButton(
                        onClick = {
                            val toSend = inputText
                            if (toSend.isNotBlank()) {
                                inputText = ""
                                onSendMessage(toSend)
                            }
                        },
                        enabled = inputText.isNotBlank() && streamState !is ChatStreamState.Loading,
                        modifier = Modifier
                            .size(52.dp)
                            .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = extended.gold)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        extended.gold
                                    )
                                )
                            )
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = strings.send,
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(strings.clearChat) },
            text = {
                Text(
                    if (preferences.language == AppLanguage.BENGALI)
                        "বর্তমান কথোপকথনের সব মেসেজ মুছে ফেলতে চান?"
                    else
                        "Clear all messages in the current conversation?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearConversation()
                    }
                ) { Text("হ্যাঁ / Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("বাতিল") }
            }
        )
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (preferences.language == AppLanguage.BENGALI) "কথোপকথনের ইতিহাস" else "Conversation History",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = {
                        showHistorySheet = false
                        onNewSession()
                    }) {
                        Text("+ নতুন চ্যাট")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (sessions.isEmpty()) {
                    Text(
                        text = "এখনো কোনো পুরোনো চ্যাট নেই।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.height(320.dp)
                    ) {
                        items(sessions, key = { it.id }) { session ->
                            val isSelected = session.id == activeSessionId
                            FuturisticCard(
                                accentBorder = isSelected,
                                onClick = {
                                    showHistorySheet = false
                                    onSelectSession(session.id)
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatTimestamp(session.updatedAt),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteSession(session.id) }) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete session",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun EmptyChatWelcomeCard(
    language: AppLanguage,
    onPickStarter: (String) -> Unit
) {
    val extended = AriyaTheme.colors
    val starters = when (language) {
        AppLanguage.BENGALI -> listOf(
            "আজকের দিনটি সুন্দরভাবে সাজাতে একটি সহজ পরিকল্পনা করে দাও",
            "সৌদি কর্মক্ষেত্রে ম্যানেজারের সাথে কথা বলার ৩টি ভদ্র আরবি বাক্য শেখাও",
            "ব্যক্তিগত সঞ্চয় শুরু করার সহজ নিয়মগুলো বাংলায় বুঝিয়ে বলো"
        )
        AppLanguage.ARABIC -> listOf(
            "ساعدني في تنظيم خطة يومي بشكل بسيط",
            "اكتب لي رسالة مهذبة لمدير العمل",
            "اقترح نصائح عملية لتوفير المال"
        )
        AppLanguage.ENGLISH -> listOf(
            "Help me plan a calm and productive day",
            "Teach me 3 polite Saudi workplace Arabic phrases",
            "Explain how to build a safe beginner daily budget"
        )
    }

    FuturisticCard(
        accentBorder = true,
        cornerRadius = 26.dp,
        contentPadding = 20.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AriyaOrbAvatar(size = 96.dp, statusLabel = "ARIYA Brain Ready")
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = when (language) {
                    AppLanguage.BENGALI -> "হ্যালো! আমি আরিয়া AI। আপনি কীভাবে সাহায্য চান?"
                    AppLanguage.ARABIC -> "أهلًا! أنا أريا AI. كيف يمكنني مساعدتك اليوم؟"
                    AppLanguage.ENGLISH -> "Hello! I am ARIYA AI. How can I assist you today?"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            starters.forEach { starter ->
                AssistChip(
                    onClick = { onPickStarter(starter) },
                    shape = RoundedCornerShape(18.dp),
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    ),
                    border = AssistChipDefaults.assistChipBorder(
                        enabled = true,
                        borderColor = extended.gold.copy(alpha = 0.35f)
                    ),
                    label = {
                        Text(
                            text = starter,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessageEntity,
    copyLabel: String,
    onCopy: () -> Unit,
    onSpeak: () -> Unit
) {
    val isUser = message.role == "user"
    val extended = AriyaTheme.colors
    val bubbleShape = RoundedCornerShape(
        topStart = 24.dp,
        topEnd = 24.dp,
        bottomStart = if (isUser) 24.dp else 6.dp,
        bottomEnd = if (isUser) 6.dp else 24.dp
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .shadow(
                    elevation = if (isUser) 10.dp else 8.dp,
                    shape = bubbleShape,
                    ambientColor = if (isUser) extended.gold else MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                )
                .clip(bubbleShape)
                .background(
                    if (isUser) {
                        Brush.linearGradient(
                            listOf(
                                extended.userBubbleStart,
                                extended.userBubbleEnd
                            )
                        )
                    } else {
                        Brush.linearGradient(
                            listOf(
                                extended.glassTop,
                                extended.glassBottom
                            )
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    brush = if (isUser) {
                        Brush.linearGradient(
                            listOf(
                                extended.goldLight.copy(alpha = 0.45f),
                                Color.White.copy(alpha = 0.18f)
                            )
                        )
                    } else {
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.38f),
                                extended.gold.copy(alpha = 0.28f)
                            )
                        )
                    },
                    shape = bubbleShape
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column {
                if (!isUser) {
                    Text(
                        text = "ARIYA AI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = extended.goldLight
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatTimestamp(message.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) Color.White.copy(alpha = 0.80f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isUser) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = onSpeak,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Speak",
                                    modifier = Modifier.size(18.dp),
                                    tint = extended.goldLight
                                )
                            }
                            IconButton(
                                onClick = onCopy,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = copyLabel,
                                    modifier = Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatTimestamp(millis: Long): String {
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(millis))
}
