package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.KaziPermissionStatus
import com.example.data.preferences.KaziSettings
import com.example.data.preferences.VoiceLanguageMode
import com.example.ui.components.KaziGlassCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.NeonCyanBlue
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorderNavy
import com.example.ui.theme.TextPrimaryWhite
import com.example.ui.theme.TextSecondarySlate

@Composable
fun SettingsScreen(
    settings: KaziSettings,
    permissionStatus: KaziPermissionStatus,
    isFloatingRunning: Boolean,
    onRequestMicPermission: () -> Unit,
    onRequestPostNotificationsPermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenNotificationListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onToggleFloating: (Boolean) -> Unit,
    onWakeWordChanged: (Boolean) -> Unit,
    onVoiceLanguageChanged: (VoiceLanguageMode) -> Unit,
    onTtsChanged: (Boolean) -> Unit,
    onSpeechRateChanged: (Float) -> Unit,
    onContinuousChanged: (Boolean) -> Unit,
    onConfirmSendChanged: (Boolean) -> Unit,
    onRedactSensitiveChanged: (Boolean) -> Unit,
    onDefaultTimeframeChanged: (String) -> Unit,
    onClearAllData: () -> Unit
) {
    var showBuildGuide by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Permissions & Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonCyanBlue
                    )
                    Text(
                        text = "ہر اجازت کی ضرورت، پرائیویسی تحفظ، آواز اور Floating Icon کا مکمل کنٹرول",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondarySlate
                    )
                }
            }

            // Permissions Center
            item {
                KaziGlassCard(borderColor = NeonCyanBlue.copy(alpha = 0.5f)) {
                    Text(
                        text = "Permissions Center (اجازات سینٹر)",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimaryWhite
                    )
                    Spacer(Modifier.height(10.dp))

                    PermissionRowItem(
                        title = "1. Microphone (مائیکروفون)",
                        explanationUrdu = "آواز سننے، اردو/English حکم لینے اور 'Kazi AI' Wake Word کے لیے ضروری ہے۔",
                        granted = permissionStatus.microphoneGranted,
                        icon = Icons.Default.Mic,
                        actionLabel = "اجازت دیں",
                        onAction = onRequestMicPermission
                    )
                    PermissionRowItem(
                        title = "2. Floating Window (اسکرین اوورلے)",
                        explanationUrdu = "WhatsApp، YouTube یا Trading ایپس کے اوپر چھوٹا Floating Kazi Icon دکھانے کے لیے ضروری ہے۔",
                        granted = permissionStatus.overlayGranted,
                        icon = Icons.Default.Layers,
                        actionLabel = "سیٹنگ کھولیں",
                        onAction = onOpenOverlaySettings
                    )
                    PermissionRowItem(
                        title = "3. Accessibility Service",
                        explanationUrdu = "اسکرین پر موجود نام/نمبر تلاش کرنے، Scroll کرنے، اور آپ کی تصدیق کے بعد کلک یا ٹائپ کرنے کے لیے۔",
                        granted = permissionStatus.accessibilityEnabled,
                        icon = Icons.Default.AccessibilityNew,
                        actionLabel = "آن کریں",
                        onAction = onOpenAccessibilitySettings
                    )
                    PermissionRowItem(
                        title = "4. Screen Capture (اسکرین کیپچر)",
                        explanationUrdu = "صرف آپ کے کہنے پر موجودہ اسکرین یا ٹریڈنگ چارٹ کا AI Vision تجزیہ کرنے کے لیے۔",
                        granted = permissionStatus.screenCaptureReady,
                        icon = Icons.Default.ScreenshotMonitor,
                        actionLabel = "اجازت دیں",
                        onAction = onRequestScreenCapture
                    )
                    PermissionRowItem(
                        title = "5. Notification Access",
                        explanationUrdu = "تازہ WhatsApp اور سسٹم اطلاعات پڑھ کر سنانے کے لیے ('کس کا میسج آیا؟')۔",
                        granted = permissionStatus.notificationListenerEnabled,
                        icon = Icons.Default.Notifications,
                        actionLabel = "سیٹنگ کھولیں",
                        onAction = onOpenNotificationListenerSettings
                    )
                    PermissionRowItem(
                        title = "6. Contacts (رابطے)",
                        explanationUrdu = "فرحان یا کسی بھی رابطے کا فون نمبر آپ کے فون سے تلاش کرنے کے لیے۔",
                        granted = permissionStatus.contactsGranted,
                        icon = Icons.Default.Contacts,
                        actionLabel = "اجازت دیں",
                        onAction = onRequestContactsPermission
                    )
                    PermissionRowItem(
                        title = "7. Post Notifications",
                        explanationUrdu = "پس منظر میں Floating AI Foreground Service چلانے کے لیے Android کی لازمی اطلاع۔",
                        granted = permissionStatus.postNotificationsGranted,
                        icon = Icons.Default.Notifications,
                        actionLabel = "اجازت دیں",
                        onAction = onRequestPostNotificationsPermission
                    )
                    PermissionRowItem(
                        title = "8. Battery Optimization",
                        explanationUrdu = "بیک گراؤنڈ میں Floating Icon اور سروس کو سسٹم کے بند کرنے سے بچانے کے لیے۔",
                        granted = permissionStatus.batteryOptimizationIgnored,
                        icon = Icons.Default.BatteryChargingFull,
                        actionLabel = "مستثنیٰ کریں",
                        onAction = onOpenBatterySettings
                    )
                }
            }

            // Voice & Wake Word Settings
            item {
                KaziGlassCard(borderColor = ElectricPurple.copy(alpha = 0.55f)) {
                    Text("Voice & Wake Word (آواز اور زبان)", style = MaterialTheme.typography.titleLarge, color = TextPrimaryWhite)
                    Spacer(Modifier.height(10.dp))

                    SettingsToggleRow(
                        title = "Wake Word ('Kazi AI')",
                        subtitle = "آن ڈیوائس ترجیحی شناخت کے ساتھ 'Kazi AI' سن کر خود فعال ہو",
                        checked = settings.wakeWordEnabled,
                        onCheckedChange = onWakeWordChanged,
                        testTag = "wake_word_switch"
                    )
                    SettingsToggleRow(
                        title = "مسلسل گفتگو (Continuous)",
                        subtitle = "جواب بولنے کے بعد اگلا حکم سننے کے لیے تیار رہے",
                        checked = settings.continuousConversation,
                        onCheckedChange = onContinuousChanged
                    )
                    SettingsToggleRow(
                        title = "AI آواز (Text-to-Speech)",
                        subtitle = "جوابات اردو / English آواز میں سنائے",
                        checked = settings.ttsEnabled,
                        onCheckedChange = onTtsChanged
                    )
                    SettingsToggleRow(
                        title = "Floating AI Icon سروس",
                        subtitle = "ایپ بند کرنے کے بعد بھی اسکرین پر آئیکن موجود رہے",
                        checked = isFloatingRunning,
                        onCheckedChange = onToggleFloating
                    )

                    Spacer(Modifier.height(8.dp))
                    Text("آواز کی زبان (Voice Language):", style = MaterialTheme.typography.labelLarge, color = NeonSkyBlue)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceLanguageMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.voiceLanguage == mode,
                                onClick = { onVoiceLanguageChanged(mode) },
                                label = { Text(mode.labelUrdu) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyanBlue,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = ElevatedNavyCard,
                                    labelColor = TextSecondarySlate
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "آواز کی رفتار (TTS Speed): ${String.format("%.1fx", settings.ttsSpeechRate)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonSkyBlue
                    )
                    Slider(
                        value = settings.ttsSpeechRate,
                        onValueChange = onSpeechRateChanged,
                        valueRange = 0.7f..1.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyanBlue,
                            activeTrackColor = NeonCyanBlue
                        )
                    )
                }
            }

            // Security & Privacy Settings
            item {
                KaziGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = NeonCyanBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Security & Privacy (سیکیورٹی و پرائیویسی)", style = MaterialTheme.typography.titleLarge, color = TextPrimaryWhite)
                    }
                    Spacer(Modifier.height(10.dp))

                    SettingsToggleRow(
                        title = "میسج بھیجنے سے پہلے تصدیق",
                        subtitle = "آپ کی اجازت کے بغیر کوئی WhatsApp یا SMS نہیں بھیجا جائے گا",
                        checked = settings.requireConfirmationBeforeSend,
                        onCheckedChange = onConfirmSendChanged
                    )
                    SettingsToggleRow(
                        title = "OTP اور Password تحفظ",
                        subtitle = "پاس ورڈ فیلڈز، OTP کوڈز اور بینکنگ ایپس کا مواد AI کو نہیں بھیجا جائے گا",
                        checked = settings.privacyRedactSensitive,
                        onCheckedChange = onRedactSensitiveChanged
                    )

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Trading Analysis Default Timeframe:",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonSkyBlue
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("5s / 1m", "15s", "1m", "5m", "15m").forEach { tf ->
                            FilterChip(
                                selected = settings.defaultTradingTimeframe == tf,
                                onClick = { onDefaultTimeframeChanged(tf) },
                                label = { Text(tf) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricPurple,
                                    selectedLabelColor = TextPrimaryWhite,
                                    containerColor = ElevatedNavyCard,
                                    labelColor = TextSecondarySlate
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onClearAllData,
                        border = BorderStroke(1.dp, BearishCrimson),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BearishCrimson),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("تمام مقامی گفتگو، یادداشت اور چارٹ ہسٹری صاف کریں")
                    }
                }
            }

            // Honest Android Restrictions & APK Build Guide
            item {
                KaziGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Build, contentDescription = null, tint = ElectricPurple)
                        Spacer(Modifier.width(8.dp))
                        Text("Android پابندیاں اور APK Build گائیڈ", style = MaterialTheme.typography.titleMedium, color = TextPrimaryWhite)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "• Android 10+ میں کوئی بھی غیر سسٹم ایپ Wi-Fi/Bluetooth کو پس منظر میں خود Toggle نہیں کر سکتی، اس لیے Kazi AI فوری سسٹم پینل کھولتا ہے۔\n" +
                            "• Android پر تھرڈ پارٹی ایپس کو Always-On Hardware DSP Wake Word تک سسٹم رسائی نہیں ملتی، اس لیے Kazi AI فعال سروس کے دوران آن ڈیوائس speech matching استعمال کرتا ہے۔\n" +
                            "• WhatsApp پرائیویسی تحفظ کے تحت پیغام صرف آپ کی تصدیق اور Send منظوری سے بھیجا جاتا ہے۔",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondarySlate
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { showBuildGuide = !showBuildGuide },
                        colors = ButtonDefaults.buttonColors(containerColor = ElevatedNavyCard, contentColor = NeonCyanBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (showBuildGuide) "Build گائیڈ چھپائیں" else "APK اور Signed Release کی ہدایات دیکھیں")
                    }
                    if (showBuildGuide) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "1. Debug APK: gradle :app:assembleDebug\n" +
                                "2. Unit & Robolectric Tests: gradle :app:testDebugUnitTest\n" +
                                "3. Signed Release APK/AAB:\n" +
                                "   Android Studio -> Build -> Generate Signed Bundle / APK -> APK -> Create Keystore (.jks) -> Release build.\n" +
                                "   یا CLI پر KEYSTORE_PATH, STORE_PASSWORD, KEY_PASSWORD env سیٹ کر کے gradle :app:assembleRelease چلائیں۔",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonSkyBlue
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRowItem(
    title: String,
    explanationUrdu: String,
    granted: Boolean,
    icon: ImageVector,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = NeonCyanBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimaryWhite)
            }
            StatusBadgePill(label = if (granted) "فعال" else "درکار", active = granted)
        }
        Spacer(Modifier.height(4.dp))
        Text(explanationUrdu, style = MaterialTheme.typography.bodyMedium, color = TextSecondarySlate)
        if (!granted) {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onAction,
                border = BorderStroke(1.dp, NeonCyanBlue),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyanBlue),
                modifier = Modifier.height(40.dp)
            ) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimaryWhite)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondarySlate)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = NeonCyanBlue
            ),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}
