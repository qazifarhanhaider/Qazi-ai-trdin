package com.example.automation

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.ai.PlannedAction
import com.example.data.ai.PlannedActionType
import com.example.service.AccessibilityBridge
import com.example.service.NotificationBridge
import java.net.URLEncoder

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

data class ActionExecutionResult(
    val success: Boolean,
    val statusCode: String, // "EXECUTED", "BLOCKED_BY_PERMISSION", "FAILED", "INFO"
    val messageUrdu: String,
    val appTarget: String = ""
)

class DeviceControlExecutor(private val context: Context) {

    private val knownAppPackages = mapOf(
        "whatsapp" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "واٹس ایپ" to listOf("com.whatsapp", "com.whatsapp.w4b"),
        "youtube" to listOf("com.google.android.youtube"),
        "یوٹیوب" to listOf("com.google.android.youtube"),
        "chrome" to listOf("com.android.chrome"),
        "کروم" to listOf("com.android.chrome"),
        "tiktok" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        "ٹک ٹاک" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
        "instagram" to listOf("com.instagram.android"),
        "telegram" to listOf("org.telegram.messenger"),
        "settings" to listOf("com.android.settings"),
        "سیٹنگز" to listOf("com.android.settings")
    )

    fun executeAction(action: PlannedAction): ActionExecutionResult {
        return when (action.type) {
            PlannedActionType.NONE -> ActionExecutionResult(
                success = true,
                statusCode = "INFO",
                messageUrdu = ""
            )

            PlannedActionType.OPEN_APP -> launchApp(action.target)

            PlannedActionType.FIND_CONTACT -> {
                val matches = searchContacts(action.target)
                if (matches == null) {
                    ActionExecutionResult(
                        success = false,
                        statusCode = "BLOCKED_BY_PERMISSION",
                        messageUrdu = "Contacts پڑھنے کی اجازت نہیں ہے۔ Settings سے Contacts permission دیں۔",
                        appTarget = "Contacts"
                    )
                } else if (matches.isEmpty()) {
                    ActionExecutionResult(
                        success = false,
                        statusCode = "FAILED",
                        messageUrdu = "آپ کے فون میں '${action.target}' کا کوئی نمبر نہیں ملا۔",
                        appTarget = "Contacts"
                    )
                } else {
                    val formatted = matches.take(3).joinToString("\n") { "${it.displayName}: ${it.phoneNumber}" }
                    ActionExecutionResult(
                        success = true,
                        statusCode = "EXECUTED",
                        messageUrdu = "مجھے یہ نمبر ملے ہیں:\n$formatted",
                        appTarget = "Contacts"
                    )
                }
            }

            PlannedActionType.SEARCH_WHATSAPP -> searchOrOpenWhatsApp(action.target)

            PlannedActionType.PREPARE_WHATSAPP_MESSAGE -> prepareWhatsAppDraft(
                contactOrNumber = action.target,
                messageText = action.payload
            )

            PlannedActionType.FIND_ON_SCREEN -> {
                val acc = AccessibilityBridge.activeService
                if (acc == null) {
                    ActionExecutionResult(
                        success = false,
                        statusCode = "BLOCKED_BY_PERMISSION",
                        messageUrdu = "اسکرین عناصر تلاش کرنے کے لیے Accessibility Service آن کریں۔",
                        appTarget = "Accessibility"
                    )
                } else {
                    val bounds = acc.findBoundsByText(action.target)
                    if (bounds != null) {
                        ActionExecutionResult(
                            success = true,
                            statusCode = "EXECUTED",
                            messageUrdu = "'${action.target}' اسکرین پر (${bounds.centerX()}, ${bounds.centerY()}) پر موجود ہے اور ہائی لائٹ کر دیا گیا ہے۔",
                            appTarget = AccessibilityBridge.currentPackage.value
                        )
                    } else {
                        ActionExecutionResult(
                            success = false,
                            statusCode = "FAILED",
                            messageUrdu = "موجودہ اسکرین پر '${action.target}' نہیں ملا۔",
                            appTarget = AccessibilityBridge.currentPackage.value
                        )
                    }
                }
            }

            PlannedActionType.CLICK_ON_SCREEN -> {
                val acc = AccessibilityBridge.activeService
                if (acc == null) {
                    ActionExecutionResult(
                        success = false,
                        statusCode = "BLOCKED_BY_PERMISSION",
                        messageUrdu = "کلک کرنے کے لیے Accessibility Service درکار ہے۔",
                        appTarget = "Accessibility"
                    )
                } else {
                    val clicked = acc.clickNodeByText(action.target)
                    ActionExecutionResult(
                        success = clicked,
                        statusCode = if (clicked) "EXECUTED" else "FAILED",
                        messageUrdu = if (clicked) "'${action.target}' پر کلک کر دیا گیا۔" else "'${action.target}' بٹن اسکرین پر نہیں ملا۔",
                        appTarget = AccessibilityBridge.currentPackage.value
                    )
                }
            }

            PlannedActionType.SCROLL_DOWN -> performScroll(forward = true)
            PlannedActionType.SCROLL_UP -> performScroll(forward = false)

            PlannedActionType.TYPE_TEXT -> {
                val acc = AccessibilityBridge.activeService
                if (acc == null) {
                    ActionExecutionResult(
                        success = false,
                        statusCode = "BLOCKED_BY_PERMISSION",
                        messageUrdu = "ٹیکسٹ لکھنے کے لیے Accessibility Service آن کریں۔",
                        appTarget = "Accessibility"
                    )
                } else {
                    val typed = acc.typeText(action.payload, action.target.ifBlank { null })
                    ActionExecutionResult(
                        success = typed,
                        statusCode = if (typed) "EXECUTED" else "FAILED",
                        messageUrdu = if (typed) "ٹیکسٹ لکھ دیا گیا ہے۔" else "اسکرین پر لکھنے کے لیے کوئی ان پٹ فیلڈ نہیں ملی۔",
                        appTarget = AccessibilityBridge.currentPackage.value
                    )
                }
            }

            PlannedActionType.PRESS_BACK -> performGlobal(AccessibilityService.GLOBAL_ACTION_BACK, "پیچھے (Back)")
            PlannedActionType.PRESS_HOME -> performGlobal(AccessibilityService.GLOBAL_ACTION_HOME, "ہوم اسکرین")

            PlannedActionType.READ_NOTIFICATIONS -> readRecentNotifications()

            PlannedActionType.OPEN_SETTINGS -> openSystemIntent(Settings.ACTION_SETTINGS, "System Settings")
            PlannedActionType.OPEN_WIFI_SETTINGS -> openWifiPanelOrSettings()
            PlannedActionType.OPEN_BLUETOOTH_SETTINGS -> openSystemIntent(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings")
            PlannedActionType.SET_ALARM -> createAlarm(action.payload, action.target)
            PlannedActionType.ANALYZE_SCREEN, PlannedActionType.ANALYZE_TRADING_CHART -> ActionExecutionResult(
                success = true,
                statusCode = "INFO",
                messageUrdu = ""
            )
        }
    }

    fun launchApp(appNameOrPackage: String): ActionExecutionResult {
        val query = appNameOrPackage.trim().lowercase()
        val pm = context.packageManager

        // 1. Check known packages
        for ((key, pkgs) in knownAppPackages) {
            if (query.contains(key)) {
                for (pkg in pkgs) {
                    val intent = pm.getLaunchIntentForPackage(pkg)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                        return ActionExecutionResult(
                            success = true,
                            statusCode = "EXECUTED",
                            messageUrdu = "$appNameOrPackage کھولا جا رہا ہے۔",
                            appTarget = pkg
                        )
                    }
                }
            }
        }

        // 2. Dynamic search across launcher apps declared in <queries>
        val mainIntent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val matched = apps.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(pm).toString().lowercase()
            val pkg = resolveInfo.activityInfo.packageName.lowercase()
            label.contains(query) || pkg.contains(query)
        }
        if (matched != null) {
            val launch = pm.getLaunchIntentForPackage(matched.activityInfo.packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return ActionExecutionResult(
                    success = true,
                    statusCode = "EXECUTED",
                    messageUrdu = "${matched.loadLabel(pm)} کھولا جا رہا ہے۔",
                    appTarget = matched.activityInfo.packageName
                )
            }
        }

        return ActionExecutionResult(
            success = false,
            statusCode = "FAILED",
            messageUrdu = "یہ ایپ ($appNameOrPackage) اس ڈیوائس پر انسٹال نہیں ملی۔",
            appTarget = appNameOrPackage
        )
    }

    fun searchContacts(query: String): List<ContactMatch>? {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null

        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return emptyList()

        val matches = mutableListOf<ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("%$cleanQuery%")

        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext() && matches.size < 10) {
                val name = cursor.getString(nameIdx).orEmpty()
                val num = cursor.getString(numIdx).orEmpty()
                if (name.isNotBlank() && num.isNotBlank()) {
                    matches.add(ContactMatch(name, num))
                }
            }
        }
        return matches
    }

    private fun searchOrOpenWhatsApp(contactQuery: String): ActionExecutionResult {
        val contacts = searchContacts(contactQuery)
        val phone = contacts?.firstOrNull()?.phoneNumber
        if (!phone.isNullOrBlank()) {
            val digits = phone.replace(Regex("[^+0-9]"), "")
            val uri = Uri.parse("https://api.whatsapp.com/send?phone=$digits")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                context.startActivity(intent)
                return ActionExecutionResult(
                    success = true,
                    statusCode = "EXECUTED",
                    messageUrdu = "WhatsApp پر ${contacts.first().displayName} ($phone) کی چیٹ کھولی جا رہی ہے۔",
                    appTarget = "WhatsApp"
                )
            }
        }
        val launchRes = launchApp("WhatsApp")
        if (launchRes.success && contactQuery.isNotBlank()) {
            AccessibilityBridge.activeService?.typeText(contactQuery, "search")
        }
        return launchRes
    }

    fun prepareWhatsAppDraft(contactOrNumber: String, messageText: String): ActionExecutionResult {
        val contacts = searchContacts(contactOrNumber)
        val matchedNumber = contacts?.firstOrNull()?.phoneNumber
            ?: contactOrNumber.takeIf { it.count { ch -> ch.isDigit() } >= 7 }

        val encoded = URLEncoder.encode(messageText, "UTF-8")
        val uri = if (!matchedNumber.isNullOrBlank()) {
            val digits = matchedNumber.replace(Regex("[^0-9]"), "")
            Uri.parse("https://api.whatsapp.com/send?phone=$digits&text=$encoded")
        } else {
            null
        }

        if (uri != null) {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return ActionExecutionResult(
                    success = true,
                    statusCode = "EXECUTED",
                    messageUrdu = "WhatsApp میں میسج ڈرافٹ کھول دیا گیا ہے (آپ خود Send بٹن دبا کر حتمی منظوری دیں)۔",
                    appTarget = "WhatsApp"
                )
            }
        }

        // Fallback standard share intent to WhatsApp
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, messageText)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (sendIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(sendIntent)
            ActionExecutionResult(
                success = true,
                statusCode = "EXECUTED",
                messageUrdu = "WhatsApp شیئر اسکرین کھول دی گئی ہے، براہِ کرم رابطہ منتخب کر کے خود بھیجیں۔",
                appTarget = "WhatsApp"
            )
        } else {
            ActionExecutionResult(
                success = false,
                statusCode = "FAILED",
                messageUrdu = "اس ڈیوائس پر WhatsApp انسٹال نہیں ملا۔",
                appTarget = "WhatsApp"
            )
        }
    }

    private fun performScroll(forward: Boolean): ActionExecutionResult {
        val acc = AccessibilityBridge.activeService
            ?: return ActionExecutionResult(
                success = false,
                statusCode = "BLOCKED_BY_PERMISSION",
                messageUrdu = "اسکرول کرنے کے لیے Accessibility Service آن کریں۔",
                appTarget = "Accessibility"
            )
        val ok = acc.scroll(forward)
        return ActionExecutionResult(
            success = ok,
            statusCode = if (ok) "EXECUTED" else "FAILED",
            messageUrdu = if (ok) {
                if (forward) "نیچے سکرول کر دیا گیا۔" else "اوپر سکرول کر دیا گیا۔"
            } else {
                "موجودہ اسکرین سکرول نہیں ہو سکی۔"
            },
            appTarget = AccessibilityBridge.currentPackage.value
        )
    }

    private fun performGlobal(actionId: Int, label: String): ActionExecutionResult {
        val acc = AccessibilityBridge.activeService
            ?: return ActionExecutionResult(
                success = false,
                statusCode = "BLOCKED_BY_PERMISSION",
                messageUrdu = "$label کے لیے Accessibility Service آن کریں۔",
                appTarget = "Accessibility"
            )
        val ok = acc.performGlobalAction(actionId)
        return ActionExecutionResult(
            success = ok,
            statusCode = if (ok) "EXECUTED" else "FAILED",
            messageUrdu = if (ok) "$label کر دیا گیا۔" else "$label ممکن نہیں ہوا۔",
            appTarget = "System"
        )
    }

    fun readRecentNotifications(): ActionExecutionResult {
        val list = NotificationBridge.recentNotifications.value
        return if (list.isEmpty()) {
            ActionExecutionResult(
                success = true,
                statusCode = "INFO",
                messageUrdu = "ابھی کوئی نئی پڑھی جانے والی اطلاع موجود نہیں ہے (یقینی بنائیں Notification Access آن ہے)۔",
                appTarget = "Notifications"
            )
        } else {
            val summary = list.take(5).joinToString("\n") { item ->
                "• [${item.appLabel}] ${item.senderOrTitle}: ${item.messageBody}"
            }
            ActionExecutionResult(
                success = true,
                statusCode = "EXECUTED",
                messageUrdu = "تازہ اطلاعات:\n$summary",
                appTarget = "Notifications"
            )
        }
    }

    private fun openWifiPanelOrSettings(): ActionExecutionResult {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return runCatching {
            context.startActivity(intent)
            ActionExecutionResult(
                success = true,
                statusCode = "EXECUTED",
                messageUrdu = "Android پابندیوں کے باعث ایپس پس منظر میں Wi-Fi خود Toggle نہیں کر سکتیں، اس لیے Wi-Fi سیٹنگز پینل کھول دیا گیا ہے۔",
                appTarget = "Wi-Fi"
            )
        }.getOrElse {
            ActionExecutionResult(
                success = false,
                statusCode = "FAILED",
                messageUrdu = "Wi-Fi سیٹنگز کھولنے میں مسئلہ آیا: ${it.localizedMessage}",
                appTarget = "Wi-Fi"
            )
        }
    }

    private fun openSystemIntent(action: String, label: String): ActionExecutionResult {
        return runCatching {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            ActionExecutionResult(
                success = true,
                statusCode = "EXECUTED",
                messageUrdu = "$label کھول دیا گیا ہے۔",
                appTarget = label
            )
        }.getOrElse {
            ActionExecutionResult(
                success = false,
                statusCode = "FAILED",
                messageUrdu = "$label نہیں کھل سکا۔",
                appTarget = label
            )
        }
    }

    private fun createAlarm(timePayload: String, label: String): ActionExecutionResult {
        val parts = timePayload.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Kazi AI Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            ActionExecutionResult(
                success = true,
                statusCode = "EXECUTED",
                messageUrdu = String.format("%02d:%02d کا الارم کھولا جا رہا ہے۔", hour, minute),
                appTarget = "Clock"
            )
        }.getOrElse {
            ActionExecutionResult(
                success = false,
                statusCode = "FAILED",
                messageUrdu = "الارم سیٹ کرنے والی ایپ نہیں ملی۔",
                appTarget = "Clock"
            )
        }
    }
}
