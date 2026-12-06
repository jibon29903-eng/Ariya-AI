package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import kotlin.math.roundToInt

// V6.1 Color tokens requested: Dark navy #060916 + Purple #8B5CF6 / Cyan #22D3EE / Gold #D4AF37
private val GameNavy = Color(0xFF060916)
private val GamePurple = Color(0xFF8B5CF6)
private val GameCyan = Color(0xFF22D3EE)
private val GameGold = Color(0xFFD4AF37)
private val GameGoldLight = Color(0xFFF5C97B)
private val GameRedListening = Color(0xFFEF4444)

/**
 * FloatingGameBubble composable (V6.1).
 * Features:
 * - Draggable via detectDragGestures.
 * - Collapsed 64dp gold-bordered circle displaying "ARIYA".
 * - Expanded 300dp card with game name, minimize/close, text command field,
 *   voice button (red "শুনছি…" while listening), "📸 স্ক্রিনটা বুঝিয়ে বলো" analyze button,
 *   layout tips button, and a visible disclaimer that in-game placement is guided visually.
 */
@Composable
fun FloatingGameBubble(
    gameName: String = "",
    isListening: Boolean = false,
    language: AppLanguage = AppLanguage.BENGALI,
    onSendCommand: (String) -> Unit = {},
    onVoiceClick: () -> Unit = {},
    onExplainScreenClick: () -> Unit = {},
    onLayoutTipsClick: () -> Unit = {},
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var isExpanded by remember { mutableStateOf(false) }
    var inputCommand by remember { mutableStateOf("") }

    val listeningLabel = when (language) {
        AppLanguage.BENGALI -> "শুনছি…"
        AppLanguage.ENGLISH -> "Listening…"
        AppLanguage.ARABIC -> "جارٍ الاستماع…"
    }

    val voiceBtnLabel = when (language) {
        AppLanguage.BENGALI -> "🎙 ভয়েস কমান্ড"
        AppLanguage.ENGLISH -> "🎙 Voice Command"
        AppLanguage.ARABIC -> "🎙 أمر صوتي"
    }

    val explainLabel = when (language) {
        AppLanguage.BENGALI -> "📸 স্ক্রিনটা বুঝিয়ে বলো"
        AppLanguage.ENGLISH -> "📸 Explain Screen"
        AppLanguage.ARABIC -> "📸 اشرح الشاشة"
    }

    val layoutTipsLabel = when (language) {
        AppLanguage.BENGALI -> "🏰 লেআউট টিপস"
        AppLanguage.ENGLISH -> "🏰 Layout Tips"
        AppLanguage.ARABIC -> "🏰 نصائح التصميم"
    }

    val disclaimerText = when (language) {
        AppLanguage.BENGALI -> "ইন-গেম বিল্ডিং বা সাজসজ্জা ভিজ্যুয়াল গাইড দিয়ে সাহায্য করা হয়, কোনো অটোমেটিক ড্র্যাগ-ড্রপ বা ক্যানভাস অটোমেশন করা হয় না।"
        AppLanguage.ENGLISH -> "In-game placement and decoration is visually guided; no automatic canvas drag-and-drop is performed."
        AppLanguage.ARABIC -> "يتم توجيه ترتيب المباني بصريًا؛ لا يوجد وضع تلقائي أو سحب وإفلات على الشاشة."
    }

    val placeholderText = when (language) {
        AppLanguage.BENGALI -> "গেম সম্পর্কে জিজ্ঞাসা করুন…"
        AppLanguage.ENGLISH -> "Ask about this game…"
        AppLanguage.ARABIC -> "اسأل عن هذه اللعبة…"
    }

    Box(
        modifier = modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount.x
                    offsetY += dragAmount.y
                }
            }
    ) {
        if (!isExpanded) {
            // Collapsed 64dp gold circle with "ARIYA"
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .shadow(12.dp, CircleShape, ambientColor = GameGold)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                GamePurple.copy(alpha = 0.85f),
                                GameNavy,
                                Color.Black
                            )
                        )
                    )
                    .clickable { isExpanded = true }
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(GameNavy, Color(0xFF0C142E))
                        )
                    )
                    .testTag("floating_game_bubble_collapsed"),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(2.dp, GameGold),
                    modifier = Modifier.size(58.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "ARIYA",
                            color = GameGoldLight,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        } else {
            // Expanded 300dp card with game name, controls, and visual disclaimer
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                Surface(
                    modifier = Modifier
                        .width(300.dp)
                        .shadow(16.dp, RoundedCornerShape(24.dp), ambientColor = GamePurple)
                        .testTag("floating_game_bubble_expanded"),
                    shape = RoundedCornerShape(24.dp),
                    color = GameNavy,
                    border = BorderStroke(
                        1.2.dp,
                        Brush.horizontalGradient(
                            listOf(GameGold.copy(alpha = 0.8f), GamePurple.copy(alpha = 0.6f), GameCyan.copy(alpha = 0.8f))
                        )
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        // Header: Game Name + Minimize ("—") + Close ("✕")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SportsEsports,
                                    contentDescription = null,
                                    tint = GameGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = gameName.ifBlank { "ARIYA Game Assistant" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = GameGoldLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                IconButton(
                                    onClick = { isExpanded = false },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("floating_game_bubble_minimize")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Minimize,
                                        contentDescription = "Minimize",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        isExpanded = false
                                        onClose()
                                    },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("floating_game_bubble_close")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Voice Button (red "শুনছি…" while listening)
                        Button(
                            onClick = onVoiceClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isListening) GameRedListening else GamePurple,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("floating_game_bubble_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isListening) listeningLabel else voiceBtnLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Quick Action Buttons: "📸 স্ক্রিনটা বুঝিয়ে বলো" + "🏰 লেআউট টিপস"
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExplainScreenClick,
                                border = BorderStroke(1.dp, GameCyan),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("floating_game_bubble_explain_button")
                            ) {
                                Text(
                                    text = explainLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GameCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onLayoutTipsClick,
                                border = BorderStroke(1.dp, GameGold),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("floating_game_bubble_layout_button")
                            ) {
                                Text(
                                    text = layoutTipsLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GameGoldLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Text command input field + send button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = inputCommand,
                                onValueChange = { inputCommand = it },
                                placeholder = {
                                    Text(
                                        text = placeholderText,
                                        fontSize = 12.sp,
                                        color = Color(0xFF94A3B8),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = GameGold,
                                    unfocusedBorderColor = Color(0xFF334155),
                                    focusedContainerColor = Color(0xFF0F172A),
                                    unfocusedContainerColor = Color(0xFF0F172A),
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("floating_game_bubble_input")
                            )
                            IconButton(
                                onClick = {
                                    if (inputCommand.isNotBlank()) {
                                        val cmd = inputCommand
                                        inputCommand = ""
                                        onSendCommand(cmd)
                                    }
                                },
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GameGold)
                                    .testTag("floating_game_bubble_send")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = GameNavy,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Visible disclaimer note: in-game placement/decoration is guided visually, not auto-decorated
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0F172A),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = null,
                                    tint = GameGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = disclaimerText,
                                    fontSize = 10.sp,
                                    color = Color(0xFFCBD5E1),
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
