package com.shieldnotify.app.presentation.security

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shieldnotify.app.R
import com.shieldnotify.app.data.PinManager
import kotlin.math.PI
import kotlin.math.sin

private val KeySize = 66.dp
private val KeyGap = 22.dp

/**
 * Shared PIN surface used by the app lock gate, the protected-app lock screen and
 * the PIN setup flow. Purely presentational - the caller owns verification.
 */
@Composable
fun PinScreen(
    title: String,
    subtitle: String,
    entered: String,
    errorText: String?,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    biometricEnabled: Boolean = false,
    onBiometric: () -> Unit = {},
    footer: @Composable ColumnScope.() -> Unit = {}
) {
    val shake = remember { Animatable(0f) }

    LaunchedEffect(errorText) {
        if (errorText != null) {
            shake.snapTo(0f)
            shake.animateTo(1f, animationSpec = tween(durationMillis = 450, easing = LinearEasing))
            shake.snapTo(0f)
        }
    }
    val shakeX = (sin(shake.value * 5f * PI.toFloat()) * 9f * (1f - shake.value)).dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.24f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(26.dp))

        PinDots(filled = entered.length, isError = errorText != null, modifier = Modifier.offset(x = shakeX))

        Spacer(Modifier.height(12.dp))

        Text(
            text = errorText.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.height(18.dp)
        )

        Spacer(Modifier.height(14.dp))

        PinKeypad(
            enabled = enabled,
            onDigit = onDigit,
            onBackspace = onBackspace,
            biometricEnabled = biometricEnabled,
            onBiometric = onBiometric
        )

        Spacer(Modifier.height(18.dp))

        footer()
    }
}

@Composable
fun PinDots(filled: Int, isError: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(PinManager.PIN_LENGTH) { index ->
            val active = index < filled
            val color by animateColorAsState(
                targetValue = when {
                    active && isError -> MaterialTheme.colorScheme.error
                    active -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                animationSpec = tween(durationMillis = 160),
                label = "pinDotColor"
            )
            val scale by animateFloatAsState(
                targetValue = if (active) 1f else 0.8f,
                animationSpec = spring(dampingRatio = 0.5f, stiffness = 700f),
                label = "pinDotScale"
            )
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(color)
                    .then(
                        if (active) Modifier else Modifier.border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            shape = CircleShape
                        )
                    )
            )
        }
    }
}

@Composable
private fun PinKeypad(
    enabled: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    biometricEnabled: Boolean,
    onBiometric: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf("123", "456", "789").forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                row.forEach { digit ->
                    DigitKey(digit = digit, enabled = enabled, onDigit = onDigit)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
            if (biometricEnabled) {
                BiometricKey(enabled = enabled, onClick = onBiometric)
            } else {
                Spacer(Modifier.size(KeySize))
            }
            DigitKey(digit = '0', enabled = enabled, onDigit = onDigit)
            BackspaceKey(enabled = enabled, onBackspace = onBackspace)
        }
    }
}

@Composable
private fun DigitKey(digit: Char, enabled: Boolean, onDigit: (Char) -> Unit) {
    KeySurface(enabled = enabled, onClick = { onDigit(digit) }) {
        Text(
            text = digit.toString(),
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            }
        )
    }
}

@Composable
private fun BackspaceKey(enabled: Boolean, onBackspace: () -> Unit) {
    KeySurface(enabled = enabled, onClick = onBackspace) {
        Icon(
            painter = painterResource(R.drawable.ic_backspace),
            contentDescription = "Delete",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun KeySurface(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 900f),
        label = "keyScale"
    )

    Box(
        modifier = Modifier
            .size(KeySize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.85f else 0.35f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            },
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
private fun BiometricKey(enabled: Boolean, onClick: () -> Unit) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 900f),
        label = "biometricScale"
    )

    Box(
        modifier = Modifier
            .size(KeySize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        FingerprintGlyph(modifier = Modifier.size(28.dp))
    }
}

@Composable
fun FingerprintGlyph(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = size.minDimension * 0.08f, cap = StrokeCap.Round)
        val arcs = listOf(
            Triple(0.00f, 136f, 268f),
            Triple(0.15f, 146f, 248f),
            Triple(0.30f, 156f, 228f),
            Triple(0.45f, 168f, 204f)
        )
        arcs.forEach { (insetFraction, startAngle, sweepAngle) ->
            val inset = size.minDimension * insetFraction
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2f, size.height - inset * 2f),
                style = stroke
            )
        }
    }
}
