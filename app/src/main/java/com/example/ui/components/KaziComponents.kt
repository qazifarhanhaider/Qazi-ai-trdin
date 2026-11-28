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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.PendingConfirmation
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonCyanBlue
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorderNavy
import com.example.ui.theme.TextPrimaryWhite
import com.example.ui.theme.TextSecondarySlate
import com.example.ui.theme.VividViolet
import com.example.voice.VoiceState
import kotlin.math.sin

@Composable
fun KaziGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = SubtleBorderNavy,
    containerColor: Color = DeepSpaceSurface.copy(alpha = 0.92f),
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusBadgePill(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (active) NeonCyanBlue.copy(alpha = 0.14f) else ElevatedNavyCard
    val stroke = if (active) NeonCyanBlue.copy(alpha = 0.6f) else SubtleBorderNavy
    val txtColor = if (active) NeonCyanBlue else TextSecondarySlate
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, stroke)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (active) BullishEmerald else TextSecondarySlate)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = txtColor
            )
        }
    }
}

@Composable
fun VoiceAssistantOrb(
    voiceState: VoiceState,
    rmsLevel: Float,
    isProcessing: Boolean,
    onToggleListen: () -> Unit,
    onStopVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val isListening = voiceState == VoiceState.COMMAND_LISTENING
    val isSpeaking = voiceState == VoiceState.SPEAKING
    val dynamicScale = if (isListening) 1f + (rmsLevel * 0.14f) else if (isSpeaking || isProcessing) pulse else 1f

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(164.dp)
                .scale(dynamicScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            NeonCyanBlue.copy(alpha = if (isListening) 0.45f else 0.22f),
                            ElectricPurple.copy(alpha = if (isListening) 0.35f else 0.14f),
                            Color.Transparent
                        )
                    )
                )
                .clickable(onClick = onToggleListen)
                .testTag("voice_orb_button")
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_kazi_avatar),
                contentDescription = "Kazi AI Voice Assistant Orb",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(124.dp)
                    .clip(CircleShape)
                    .border(
                        width = if (isListening) 3.dp else 1.5.dp,
                        brush = Brush.linearGradient(listOf(NeonCyanBlue, VividViolet)),
                        shape = CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (isListening) BearishCrimson else NeonCyanBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isListening) "Stop listening" else "Start voice command",
                    tint = ObsidianBlack,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Live Listening Waveform Canvas
        Canvas(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(34.dp)
        ) {
            val barCount = 28
            val spacing = size.width / barCount
            val barWidth = spacing * 0.52f
            val centerY = size.height / 2f
            for (i in 0 until barCount) {
                val base = when {
                    isListening -> (0.2f + rmsLevel * 0.8f) * (0.45f + 0.55f * kotlin.math.abs(sin(wavePhase + i * 0.45f)))
                    isSpeaking || isProcessing -> 0.25f + 0.55f * kotlin.math.abs(sin(wavePhase + i * 0.4f))
                    voiceState == VoiceState.WAKE_LISTENING -> 0.14f + 0.12f * kotlin.math.abs(sin(wavePhase + i * 0.3f))
                    else -> 0.12f
                }
                val barHeight = (size.height * base).coerceAtLeast(4f)
                val x = i * spacing + (spacing - barWidth) / 2f
                drawRoundRect(
                    color = if (i % 2 == 0) NeonCyanBlue else ElectricPurple,
                    topLeft = Offset(x, centerY - barHeight / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        if (voiceState != VoiceState.IDLE) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onStopVoice,
                border = BorderStroke(1.dp, BearishCrimson.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BearishCrimson),
                modifier = Modifier.testTag("stop_voice_button")
            ) {
                Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("آواز روکیں / Interrupt", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun ConfirmationSecurityCard(
    pending: PendingConfirmation,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    KaziGlassCard(
        modifier = modifier,
        borderColor = NeutralAmber,
        containerColor = MidnightNavy
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = "Confirmation required",
                tint = NeutralAmber
            )
            Text(
                text = "حساس کارروائی کی تصدیق درکار ہے",
                style = MaterialTheme.typography.titleMedium,
                color = NeutralAmber
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = pending.promptUrdu,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimaryWhite
        )
        if (pending.action.payload.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ElevatedNavyCard
            ) {
                Text(
                    text = "${pending.action.target}: ${pending.action.payload}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonSkyBlue,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BullishEmerald,
                    contentColor = ObsidianBlack
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("confirm_action_button")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("جی ہاں، آگے بڑھیں", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onCancel,
                border = BorderStroke(1.dp, BearishCrimson),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BearishCrimson),
                modifier = Modifier
                    .weight(0.8f)
                    .testTag("cancel_action_button")
            ) {
                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("منسوخ")
            }
        }
    }
}
