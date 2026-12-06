package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExtensionOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AriyaTheme

fun Modifier.ariyaBackground(): Modifier = composed {
    val extended = AriyaTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val gold = extended.goldLight

    this
        .background(
            Brush.verticalGradient(
                listOf(
                    extended.screenBgTop,
                    extended.screenBgMid,
                    extended.screenBgBottom
                )
            )
        )
        .drawBehind {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (extended.isLight) 0.08f else 0.15f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.08f),
                    radius = size.minDimension * 0.62f
                ),
                radius = size.minDimension * 0.62f,
                center = Offset(size.width * 0.15f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        gold.copy(alpha = if (extended.isLight) 0.07f else 0.11f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.14f),
                    radius = size.minDimension * 0.50f
                ),
                radius = size.minDimension * 0.50f,
                center = Offset(size.width * 0.88f, size.height * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondary.copy(alpha = if (extended.isLight) 0.06f else 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.85f),
                    radius = size.minDimension * 0.68f
                ),
                radius = size.minDimension * 0.68f,
                center = Offset(size.width * 0.5f, size.height * 0.85f)
            )
        }
}

@Composable
fun AriyaScreenBackground(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopCenter,
    content: @Composable BoxScope.() -> Unit
) {
    val extended = AriyaTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val gold = extended.goldLight

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        extended.screenBgTop,
                        extended.screenBgMid,
                        extended.screenBgBottom
                    )
                )
            ),
        contentAlignment = contentAlignment
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (extended.isLight) 0.08f else 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.08f),
                    radius = size.minDimension * 0.65f
                ),
                radius = size.minDimension * 0.65f,
                center = Offset(size.width * 0.15f, size.height * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        gold.copy(alpha = if (extended.isLight) 0.07f else 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.14f),
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = Offset(size.width * 0.88f, size.height * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondary.copy(alpha = if (extended.isLight) 0.06f else 0.11f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.85f),
                    radius = size.minDimension * 0.72f
                ),
                radius = size.minDimension * 0.72f,
                center = Offset(size.width * 0.5f, size.height * 0.85f)
            )
        }
        content()
    }
}

@Composable
fun AriyaOrbAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    isActive: Boolean = false,
    statusLabel: String? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ariya_orb")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.93f,
        targetValue = if (isActive) 1.12f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 950 else 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val haloBreath by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = if (isActive) 0.95f else 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 1100 else 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_halo_breath"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 4200 else 9500),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_rotation"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val goldColor = AriyaTheme.colors.goldLight

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .scale(pulse)
            ) {
                val radius = this.size.minDimension / 2f
                // Soft outer ambient halo
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            goldColor.copy(alpha = (if (isActive) 0.30f else 0.18f) * haloBreath),
                            secondaryColor.copy(alpha = (if (isActive) 0.28f else 0.16f) * haloBreath),
                            primaryColor.copy(alpha = (if (isActive) 0.20f else 0.10f) * haloBreath),
                            Color.Transparent
                        ),
                        center = Offset(center.x, center.y),
                        radius = radius
                    )
                )
                // Soft outer halo ring
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            goldColor.copy(alpha = 0.55f * haloBreath),
                            secondaryColor.copy(alpha = 0.5f * haloBreath),
                            primaryColor.copy(alpha = 0.45f * haloBreath),
                            goldColor.copy(alpha = 0.55f * haloBreath)
                        )
                    ),
                    radius = radius * 0.90f,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                // Active orbital sweep arc
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            goldColor,
                            secondaryColor,
                            primaryColor,
                            Color.Transparent,
                            goldColor
                        )
                    ),
                    startAngle = rotation,
                    sweepAngle = 265f,
                    useCenter = false,
                    topLeft = Offset(radius * 0.11f, radius * 0.11f),
                    size = androidx.compose.ui.geometry.Size(radius * 1.78f, radius * 1.78f),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            Image(
                painter = painterResource(id = R.drawable.img_ariya_avatar_1796400164956),
                contentDescription = "ARIYA AI Holographic Avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size * 0.72f)
                    .shadow(
                        elevation = if (isActive) 18.dp else 10.dp,
                        shape = CircleShape,
                        ambientColor = goldColor,
                        spotColor = secondaryColor
                    )
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(goldColor, secondaryColor, primaryColor)),
                        shape = CircleShape
                    )
            )
        }
        if (!statusLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.horizontalGradient(
                            if (isActive) listOf(goldColor, secondaryColor)
                            else listOf(AriyaTheme.colors.glassBorder, MaterialTheme.colorScheme.outline)
                        ),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) goldColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FuturisticCard(
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
    cornerRadius: Dp = 24.dp,
    contentPadding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val extended = AriyaTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (accentBorder) {
        Brush.linearGradient(
            listOf(
                extended.goldLight.copy(alpha = 0.90f),
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                extended.glassBorder,
                extended.gold.copy(alpha = 0.22f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
            )
        )
    }

    val glassBrush = Brush.linearGradient(
        colors = listOf(
            extended.glassTop.copy(alpha = if (accentBorder) 0.92f else 0.84f),
            extended.glassBottom.copy(alpha = if (accentBorder) 0.95f else 0.90f)
        )
    )

    val colors = CardDefaults.cardColors(
        containerColor = Color.Transparent
    )
    val border = BorderStroke(if (accentBorder) 1.35.dp else 1.dp, borderBrush)
    val shadowMod = Modifier.shadow(
        elevation = if (accentBorder) 14.dp else 7.dp,
        shape = shape,
        ambientColor = if (accentBorder) extended.accentGlow else MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
        spotColor = if (accentBorder) MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.45f)
    )

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.then(shadowMod),
            shape = shape,
            colors = colors,
            border = border
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(glassBrush)
                    .padding(contentPadding),
                content = content
            )
        }
    } else {
        Card(
            modifier = modifier.then(shadowMod),
            shape = shape,
            colors = colors,
            border = border
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(glassBrush)
                    .padding(contentPadding),
                content = content
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AriyaTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val extended = AriyaTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.76f),
                titleContentColor = MaterialTheme.colorScheme.onBackground
            ),
            navigationIcon = {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("top_bar_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.goldLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            actions = actions
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            extended.gold.copy(alpha = 0.45f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
fun ModuleDisabledCard(
    moduleTitle: String,
    onOpenPlugins: () -> Unit,
    modifier: Modifier = Modifier,
    language: com.example.model.AppLanguage = com.example.model.AppLanguage.BENGALI
) {
    val gold = AriyaTheme.colors.goldLight
    val strings = com.example.domain.LocalizedStrings.forLanguage(language)
    FuturisticCard(
        modifier = modifier.fillMaxWidth(),
        accentBorder = true
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ExtensionOff,
                contentDescription = null,
                tint = gold,
                modifier = Modifier.size(34.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$moduleTitle — ${strings.pluginDisabledTitle}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.pluginDisabledDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onOpenPlugins,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_plugin_manager_button")
        ) {
            Text(strings.pluginGoToManager)
        }
    }
}

@Composable
fun VoiceWaveformVisualizer(
    isListening: Boolean,
    isSpeaking: Boolean,
    rmsLevel: Float,
    modifier: Modifier = Modifier
) {
    val active = isListening || isSpeaking
    val transition = rememberInfiniteTransition(label = "voice_wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 850 else 2500),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val gold = AriyaTheme.colors.goldLight

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val barCount = 22
        val amplitudeBoost = when {
            isListening -> 0.35f + rmsLevel * 0.65f
            isSpeaking -> 0.74f
            else -> 0.22f
        }
        for (i in 0 until barCount) {
            val wave = kotlin.math.abs(kotlin.math.sin(phase + i * 0.48f))
            val centerBias = 1f - kotlin.math.abs((i - barCount / 2f) / (barCount / 2f)) * 0.35f
            val fraction = ((0.18f + wave * amplitudeBoost) * centerBias).coerceIn(0.16f, 1f)
            val gradientColors = when (i % 3) {
                0 -> listOf(gold, secondary)
                1 -> listOf(secondary, primary)
                else -> listOf(gold, primary)
            }
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(38.dp * fraction)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(gradientColors))
            )
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val extended = AriyaTheme.colors
    val tint = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
    val bg = if (active) MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    val border = if (active) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f) else extended.glassBorder
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = tint
        )
    }
}

