package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.automation.ContactMatch
import com.example.data.ai.PlannedAction
import com.example.data.ai.PlannedActionType
import com.example.data.ai.ScreenAnalysisResult
import com.example.data.local.AiMemoryEntity
import com.example.data.local.AutomationLogEntity
import com.example.service.CapturedNotification
import com.example.service.ScreenSnapshot
import com.example.ui.components.KaziGlassCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.NeonCyanBlue
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorderNavy
import com.example.ui.theme.TextMutedSlate
import com.example.ui.theme.TextPrimaryWhite
import com.example.ui.theme.TextSecondarySlate

@Composable
fun ControlScreen(
    accessibilityConnected: Boolean,
    currentPackage: String,
    latestSnapshot: ScreenSnapshot?,
    lastScreenAnalysis: ScreenAnalysisResult?,
    recentNotifications: List<CapturedNotification>,
    contactResults: List<ContactMatch>,
    memories: List<AiMemoryEntity>,
    automationLogs: List<AutomationLogEntity>,
    controlFeedback: String?,
    onExecuteControl: (PlannedAction) -> Unit,
    onPrepareWhatsApp: (contact: String, message: String) -> Unit,
    onSearchContacts: (String) -> Unit,
    onAnalyzeScreen: (String) -> Unit,
    onAddMemory: (key: String, value: String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearFeedback: () -> Unit
) {
    var waContact by remember { mutableStateOf("") }
    var waMessage by remember { mutableStateOf("") }
    var contactQuery by remember { mutableStateOf("") }
    var screenQuery by remember { mutableStateOf("موجودہ اسکرین پر رابطے، نمبر اور بٹن شناخت کریں") }
    var memKey by remember { mutableStateOf("") }
    var memValue by remember { mutableStateOf("") }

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
                        text = "Mobile Control & Memory",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonCyanBlue
                    )
                    Text(
                        text = "واٹس ایپ آٹومیشن، رابطے، اطلاعات، اسکرین کنٹرول اور AI یادداشت",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondarySlate
                    )
                }
            }

            if (!controlFeedback.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NeonCyanBlue.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, NeonCyanBlue)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = controlFeedback,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimaryWhite,
                                modifier = Modifier.weight(1f)
                            )
                            TextButtonControl("ٹھیک", onClick = onClearFeedback)
                        }
                    }
                }
            }

            // WhatsApp AI Control Card
            item {
                KaziGlassCard(borderColor = BullishEmerald.copy(alpha = 0.5f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Chat, contentDescription = null, tint = BullishEmerald)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "WhatsApp AI کنٹرول (تصدیق کے ساتھ)",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimaryWhite
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "کسی بھی میسج کو بھیجنے سے پہلے Kazi AI آپ سے واضح تصدیق لے گا۔",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondarySlate
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onExecuteControl(PlannedAction(PlannedActionType.OPEN_APP, target = "WhatsApp"))
                            },
                            border = BorderStroke(1.dp, BullishEmerald),
                            modifier = Modifier.weight(1f).testTag("open_whatsapp_button")
                        ) {
                            Text("WhatsApp کھولیں", color = BullishEmerald)
                        }
                        OutlinedButton(
                            onClick = {
                                onExecuteControl(PlannedAction(PlannedActionType.READ_NOTIFICATIONS))
                            },
                            border = BorderStroke(1.dp, NeonCyanBlue),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("میسج پڑھیں", color = NeonCyanBlue)
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = waContact,
                        onValueChange = { waContact = it },
                        label = { Text("نام یا فون نمبر (مثلاً فرحان)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyanBlue,
                            unfocusedBorderColor = SubtleBorderNavy,
                            focusedTextColor = TextPrimaryWhite,
                            unfocusedTextColor = TextPrimaryWhite
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("wa_contact_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = waMessage,
                        onValueChange = { waMessage = it },
                        label = { Text("پیغام کا متن") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyanBlue,
                            unfocusedBorderColor = SubtleBorderNavy,
                            focusedTextColor = TextPrimaryWhite,
                            unfocusedTextColor = TextPrimaryWhite
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("wa_message_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onPrepareWhatsApp(waContact, waMessage) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BullishEmerald,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("wa_prepare_button")
                    ) {
                        Text("ڈرافٹ تیار کریں (تصدیق کے بعد)", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Device System Controls Grid
            item {
                KaziGlassCard {
                    Text(
                        text = "فوری موبائل کنٹرولز",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimaryWhite
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ControlGridButton(
                            label = "Wi-Fi پینل",
                            icon = Icons.Default.Wifi,
                            onClick = { onExecuteControl(PlannedAction(PlannedActionType.OPEN_WIFI_SETTINGS)) },
                            modifier = Modifier.weight(1f)
                        )
                        ControlGridButton(
                            label = "Bluetooth",
                            icon = Icons.Default.Bluetooth,
                            onClick = { onExecuteControl(PlannedAction(PlannedActionType.OPEN_BLUETOOTH_SETTINGS)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ControlGridButton(
                            label = "07:00 الارم",
                            icon = Icons.Default.AlarmAdd,
                            onClick = {
                                onExecuteControl(
                                    PlannedAction(PlannedActionType.SET_ALARM, target = "Kazi Reminder", payload = "07:00")
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ControlGridButton(
                            label = "System Settings",
                            icon = Icons.Default.Settings,
                            onClick = { onExecuteControl(PlannedAction(PlannedActionType.OPEN_SETTINGS)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Contacts Search Card
            item {
                KaziGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Contacts, contentDescription = null, tint = NeonCyanBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Contacts تلاش کریں", style = MaterialTheme.typography.titleMedium, color = TextPrimaryWhite)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = contactQuery,
                            onValueChange = { contactQuery = it },
                            placeholder = { Text("نام لکھیں (مثلاً Farhan)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyanBlue,
                                unfocusedBorderColor = SubtleBorderNavy,
                                focusedTextColor = TextPrimaryWhite,
                                unfocusedTextColor = TextPrimaryWhite
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onSearchContacts(contactQuery) },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyanBlue, contentColor = ObsidianBlack),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Text("تلاش", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (contactResults.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        contactResults.forEach { c ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ElevatedNavyCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(c.displayName, color = TextPrimaryWhite, style = MaterialTheme.typography.bodyMedium)
                                    Text(c.phoneNumber, color = NeonSkyBlue, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Live Screen Analysis & Accessibility Tree Inspector
            item {
                KaziGlassCard(borderColor = ElectricPurple.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = ElectricPurple)
                            Spacer(Modifier.width(8.dp))
                            Text("Screen Analysis Inspector", style = MaterialTheme.typography.titleMedium, color = TextPrimaryWhite)
                        }
                        StatusBadgePill(
                            label = if (accessibilityConnected) "فعال" else "بند",
                            active = accessibilityConnected
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "فعال ایپ: $currentPackage",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonSkyBlue
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = screenQuery,
                        onValueChange = { screenQuery = it },
                        label = { Text("اسکرین سے کیا پوچھنا ہے؟") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricPurple,
                            unfocusedBorderColor = SubtleBorderNavy,
                            focusedTextColor = TextPrimaryWhite,
                            unfocusedTextColor = TextPrimaryWhite
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onAnalyzeScreen(screenQuery) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricPurple, contentColor = TextPrimaryWhite),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("موجودہ اسکرین Analyze کریں")
                    }
                    if (lastScreenAnalysis != null) {
                        Spacer(Modifier.height(8.dp))
                        Surface(shape = RoundedCornerShape(10.dp), color = ElevatedNavyCard) {
                            Text(
                                text = lastScreenAnalysis.answerUrdu,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimaryWhite,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    if (latestSnapshot != null && latestSnapshot.summaryText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("پڑھے گئے اسکرین عناصر (Privacy-Redacted):", style = MaterialTheme.typography.labelSmall, color = TextMutedSlate)
                        Text(
                            text = latestSnapshot.summaryText.take(360),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondarySlate
                        )
                    }
                }
            }

            // Recent Notifications Card
            item {
                KaziGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, contentDescription = null, tint = NeonCyanBlue)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "حالیہ اطلاعات (${recentNotifications.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimaryWhite
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (recentNotifications.isEmpty()) {
                        Text(
                            text = "کوئی اطلاع موصول نہیں ہوئی۔ اگر آپ چاہتے ہیں کہ Kazi AI آنے والے پیغامات پڑھ کر سنائے تو Settings سے Notification Access فعال کریں۔",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondarySlate
                        )
                    } else {
                        recentNotifications.take(5).forEach { notif ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ElevatedNavyCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("${notif.appLabel} • ${notif.senderOrTitle}", style = MaterialTheme.typography.labelSmall, color = NeonSkyBlue)
                                    Text(notif.messageBody, style = MaterialTheme.typography.bodyMedium, color = TextPrimaryWhite)
                                }
                            }
                        }
                    }
                }
            }

            // AI Memory Manager
            item {
                KaziGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = ElectricPurple)
                        Spacer(Modifier.width(8.dp))
                        Text("AI Memory (یادداشت)", style = MaterialTheme.typography.titleMedium, color = TextPrimaryWhite)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = memKey,
                            onValueChange = { memKey = it },
                            placeholder = { Text("عنوان (مثلاً میرا نام)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyanBlue,
                                unfocusedBorderColor = SubtleBorderNavy,
                                focusedTextColor = TextPrimaryWhite,
                                unfocusedTextColor = TextPrimaryWhite
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = memValue,
                            onValueChange = { memValue = it },
                            placeholder = { Text("معلومات (مثلاً فرحان)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonCyanBlue,
                                unfocusedBorderColor = SubtleBorderNavy,
                                focusedTextColor = TextPrimaryWhite,
                                unfocusedTextColor = TextPrimaryWhite
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (memKey.isNotBlank() && memValue.isNotBlank()) {
                                    onAddMemory(memKey, memValue)
                                    memKey = ""
                                    memValue = ""
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Save memory", tint = NeonCyanBlue)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (memories.isEmpty()) {
                        Text("ابھی کوئی ذاتی یادداشت محفوظ نہیں۔", style = MaterialTheme.typography.bodyMedium, color = TextSecondarySlate)
                    } else {
                        memories.forEach { mem ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mem.memoryKey, style = MaterialTheme.typography.labelSmall, color = NeonSkyBlue)
                                    Text(mem.memoryValue, style = MaterialTheme.typography.bodyMedium, color = TextPrimaryWhite)
                                }
                                IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete memory", tint = BearishCrimson)
                                }
                            }
                        }
                    }
                }
            }

            // Automation Logs
            item {
                Text(
                    text = "آٹومیشن لاگز (${automationLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimaryWhite
                )
            }
            items(automationLogs.take(15), key = { it.id }) { log ->
                KaziGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(log.actionType, style = MaterialTheme.typography.labelSmall, color = NeonCyanBlue)
                        Text(log.status, style = MaterialTheme.typography.labelSmall, color = NeonSkyBlue)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(log.details.ifBlank { log.commandText }, style = MaterialTheme.typography.bodyMedium, color = TextPrimaryWhite)
                }
            }
        }
    }
}

@Composable
private fun ControlGridButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.dp, SubtleBorderNavy),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = ElevatedNavyCard,
            contentColor = TextPrimaryWhite
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.height(50.dp)
    ) {
        Icon(icon, contentDescription = null, tint = NeonCyanBlue, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun TextButtonControl(label: String, onClick: () -> Unit) {
    androidx.compose.material3.TextButton(onClick = onClick) {
        Text(label, color = NeonCyanBlue)
    }
}
