package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AssistantPhase
import com.example.core.KaziPermissionStatus
import com.example.core.PendingConfirmation
import com.example.data.local.ConversationMessageEntity
import com.example.data.preferences.KaziSettings
import com.example.ui.components.ConfirmationSecurityCard
import com.example.ui.components.KaziGlassCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.VoiceAssistantOrb
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonCyanBlue
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorderNavy
import com.example.ui.theme.TextMutedSlate
import com.example.ui.theme.TextPrimaryWhite
import com.example.ui.theme.TextSecondarySlate
import com.example.voice.VoiceState

@Composable
fun DashboardScreen(
    settings: KaziSettings,
    permissionStatus: KaziPermissionStatus,
    assistantPhase: AssistantPhase,
    voiceState: VoiceState,
    rmsLevel: Float,
    partialTranscript: String,
    latestReply: String,
    messages: List<ConversationMessageEntity>,
    pendingConfirmation: PendingConfirmation?,
    isFloatingRunning: Boolean,
    onToggleVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onSendCommand: (String) -> Unit,
    onConfirmAction: () -> Unit,
    onCancelAction: () -> Unit,
    onToggleFloatingService: (Boolean) -> Unit,
    onAnalyzeScreen: () -> Unit,
    onNavigateToTrading: () -> Unit,
    onNavigateToPermissions: () -> Unit,
    onClearHistory: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Welcome Header
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(MidnightNavy)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_kazi_hero),
                            contentDescription = "Kazi AI Neural Wave Banner",
                            contentScale = ContentScale.Crop,
                            alpha = 0.42f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            ObsidianBlack.copy(alpha = 0.35f),
                                            MidnightNavy.copy(alpha = 0.92f)
                                        )
                                    )
                                )
                                .padding(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.align(Alignment.CenterStart)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "KAZI AI",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = NeonCyanBlue,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = ElectricPurple.copy(alpha = 0.28f),
                                        border = BorderStroke(1.dp, ElectricPurple)
                                    ) {
                                        Text(
                                            text = "Voice • Vision • Control",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimaryWhite,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "آپ کا ذاتی ذہین Android اسسٹنٹ — 'Kazi AI' کہیں یا مائیک دبائیں",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimaryWhite
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    StatusBadgePill("Wake Word", settings.wakeWordEnabled && permissionStatus.microphoneGranted)
                                    StatusBadgePill("Floating Icon", isFloatingRunning)
                                    StatusBadgePill("Accessibility", permissionStatus.accessibilityEnabled)
                                }
                            }
                        }
                    }
                }

                // Floating Icon Quick Control Card
                item {
                    KaziGlassCard(borderColor = if (isFloatingRunning) NeonCyanBlue else SubtleBorderNavy) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Layers,
                                    contentDescription = "Floating AI Icon",
                                    tint = NeonCyanBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Floating AI Icon (اسکرین اوورلے)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimaryWhite
                                    )
                                    Text(
                                        text = if (permissionStatus.overlayGranted) {
                                            "WhatsApp، YouTube اور Trading ایپس پر بھی دستیاب رہے گا"
                                        } else {
                                            "فعال کرنے کے لیے Display over other apps اجازت دیں"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondarySlate
                                    )
                                }
                            }
                            Switch(
                                checked = isFloatingRunning,
                                onCheckedChange = { wantOn ->
                                    if (wantOn && !permissionStatus.overlayGranted) {
                                        onNavigateToPermissions()
                                    } else {
                                        onToggleFloatingService(wantOn)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianBlack,
                                    checkedTrackColor = NeonCyanBlue
                                ),
                                modifier = Modifier.testTag("floating_icon_switch")
                            )
                        }
                    }
                }

                // Interactive Voice Assistant Core + Live Visualizer
                item {
                    KaziGlassCard(
                        borderColor = ElectricPurple.copy(alpha = 0.55f),
                        containerColor = MidnightNavy
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val statusText = when {
                                assistantPhase is AssistantPhase.Thinking -> "Kazi AI سوچ رہا ہے..."
                                assistantPhase is AssistantPhase.AnalyzingScreen -> "اسکرین کا تجزیہ ہو رہا ہے..."
                                assistantPhase is AssistantPhase.AnalyzingChart -> "ٹریڈنگ چارٹ کا تجزیہ جاری ہے..."
                                voiceState == VoiceState.COMMAND_LISTENING -> "سن رہا ہوں... اردو یا English میں بولیں"
                                voiceState == VoiceState.WAKE_LISTENING -> "آن ڈیوائس Wake Word فعال: 'Kazi AI' بولیں"
                                voiceState == VoiceState.SPEAKING -> "Kazi AI جواب دے رہا ہے (روکنے کے لیے مائیک دبائیں)"
                                else -> "مائیک دبائیں یا نیچے حکم ٹائپ کریں"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (assistantPhase !is AssistantPhase.Idle && assistantPhase !is AssistantPhase.Error) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = NeonCyanBlue,
                                        strokeWidth = 2.dp
                                    )
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonSkyBlue
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            VoiceAssistantOrb(
                                voiceState = voiceState,
                                rmsLevel = rmsLevel,
                                isProcessing = assistantPhase !is AssistantPhase.Idle,
                                onToggleListen = onToggleVoice,
                                onStopVoice = onStopVoice
                            )

                            if (partialTranscript.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "\"$partialTranscript\"",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = NeonCyanBlue
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ElevatedNavyCard,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = latestReply,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimaryWhite,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }

                // Pending Confirmation Banner (Mandatory before WhatsApp/Sensitive Actions)
                if (pendingConfirmation != null) {
                    item {
                        ConfirmationSecurityCard(
                            pending = pendingConfirmation,
                            onConfirm = onConfirmAction,
                            onCancel = onCancelAction
                        )
                    }
                }

                // Quick Voice/Action Suggestions
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickCommandChip(
                            label = "WhatsApp کھولو",
                            icon = Icons.Default.Chat,
                            onClick = { onSendCommand("میرا WhatsApp کھولو") }
                        )
                        QuickCommandChip(
                            label = "اسکرین Analyze کرو",
                            icon = Icons.Default.Visibility,
                            onClick = onAnalyzeScreen
                        )
                        QuickCommandChip(
                            label = "ٹریڈنگ چارٹ چیک",
                            icon = Icons.Default.CandlestickChart,
                            onClick = onNavigateToTrading
                        )
                        QuickCommandChip(
                            label = "کس کا میسج آیا؟",
                            icon = Icons.Default.NotificationsActive,
                            onClick = { onSendCommand("مجھے بتاؤ کس کا میسج آیا ہے؟") }
                        )
                        QuickCommandChip(
                            label = "اجازات سینٹر (${permissionStatus.coreGrantedCount}/7)",
                            icon = Icons.Default.CenterFocusStrong,
                            onClick = onNavigateToPermissions
                        )
                    }
                }

                // Conversation History Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = ElectricPurple,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "گفتگو کا ریکارڈ (History)",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimaryWhite
                            )
                        }
                        if (messages.isNotEmpty()) {
                            TextButton(onClick = onClearHistory) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("صاف کریں", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                if (messages.isEmpty()) {
                    item {
                        KaziGlassCard {
                            Text(
                                text = "ابھی کوئی گفتگو محفوظ نہیں ہے۔ مثال کے طور پر بولیں یا لکھیں:\n• \"میرا WhatsApp کھولو\"\n• \"فرحان کا نمبر تلاش کرو\"\n• \"Wi-Fi سیٹنگز کھولو\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondarySlate
                            )
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        ConversationBubble(msg)
                    }
                }
            }

            // Bottom Command Input Bar
            Surface(
                color = MidnightNavy,
                tonalElevation = 6.dp,
                border = BorderStroke(1.dp, SubtleBorderNavy)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                "اردو، Roman Urdu یا English میں حکم لکھیں...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMutedSlate
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (inputText.isNotBlank()) {
                                    onSendCommand(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyanBlue,
                            unfocusedBorderColor = SubtleBorderNavy,
                            focusedTextColor = TextPrimaryWhite,
                            unfocusedTextColor = TextPrimaryWhite,
                            cursorColor = NeonCyanBlue
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_text_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onSendCommand(inputText)
                                inputText = ""
                            }
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = NeonCyanBlue,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send command"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCommandChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = NeonCyanBlue, modifier = Modifier.size(16.dp))
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = ElevatedNavyCard,
            labelColor = TextPrimaryWhite
        ),
        border = BorderStroke(1.dp, SubtleBorderNavy)
    )
}

@Composable
private fun ConversationBubble(message: ConversationMessageEntity) {
    val isUser = message.role == "user"
    val bg = when (message.role) {
        "user" -> ElectricPurple.copy(alpha = 0.24f)
        "system" -> Color(0xFF331424)
        else -> DeepSpaceSurface
    }
    val border = when (message.role) {
        "user" -> ElectricPurple.copy(alpha = 0.6f)
        "system" -> Color(0xFFF43F5E).copy(alpha = 0.5f)
        else -> SubtleBorderNavy
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = bg,
            border = BorderStroke(1.dp, border),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = when (message.role) {
                        "user" -> "آپ"
                        "system" -> "سسٹم اطلاع"
                        else -> "Kazi AI"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) NeonSkyBlue else NeonCyanBlue
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimaryWhite
                )
                if (message.actionSummary.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "عمل: ${message.actionSummary}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondarySlate
                    )
                }
            }
        }
    }
}
