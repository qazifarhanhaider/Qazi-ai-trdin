package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AssistantPhase
import com.example.data.local.TradingAnalysisEntity
import com.example.ui.components.KaziGlassCard
import com.example.ui.theme.BearishCrimson
import com.example.ui.theme.BullishEmerald
import com.example.ui.theme.ElectricPurple
import com.example.ui.theme.ElevatedNavyCard
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NeonCyanBlue
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.NeutralAmber
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleBorderNavy
import com.example.ui.theme.TextMutedSlate
import com.example.ui.theme.TextPrimaryWhite
import com.example.ui.theme.TextSecondarySlate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TradingScreen(
    selectedChartBitmap: Bitmap?,
    latestAnalysis: TradingAnalysisEntity?,
    tradingHistory: List<TradingAnalysisEntity>,
    assistantPhase: AssistantPhase,
    tradingError: String?,
    defaultTimeframe: String,
    hasScreenCaptureConsent: Boolean,
    onPickChartImage: () -> Unit,
    onCaptureLiveScreen: () -> Unit,
    onRequestScreenCapturePermission: () -> Unit,
    onAnalyzeChart: (question: String, timeframe: String) -> Unit,
    onClearHistory: () -> Unit
) {
    var question by remember {
        mutableStateOf("اگلی پانچ سیکنڈ کی کینڈل Up جائے گی یا Down؟ مکمل 15 نکاتی تجزیہ کریں۔")
    }
    var timeframe by remember(defaultTimeframe) { mutableStateOf(defaultTimeframe) }
    val timeframes = listOf("5s", "15s", "1m", "5m", "15m", "1h", "4h")
    val isAnalyzing = assistantPhase is AssistantPhase.AnalyzingChart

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
                        text = "Advanced Trading Chart Vision",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeonCyanBlue
                    )
                    Text(
                        text = "لائیو چارٹ اسکرین یا تصویر سے 15 تکنیکی پہلوؤں کا حقیقی AI تجزیہ",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondarySlate
                    )
                }
            }

            // Permanent Non-Guarantee / No Auto-Trade Risk Disclaimer
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NeutralAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, NeutralAmber.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "Trading risk warning",
                            tint = NeutralAmber
                        )
                        Text(
                            text = stringResource(id = R.string.trading_disclaimer),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimaryWhite
                        )
                    }
                }
            }

            // Chart Input Controls
            item {
                KaziGlassCard(borderColor = ElectricPurple.copy(alpha = 0.6f)) {
                    Text(
                        text = "1. چارٹ تصویر حاصل کریں",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimaryWhite
                    )
                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickChartImage,
                            border = BorderStroke(1.dp, NeonCyanBlue),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyanBlue),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_chart_image_button")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تصویر منتخب کریں")
                        }

                        Button(
                            onClick = {
                                if (hasScreenCaptureConsent) {
                                    onCaptureLiveScreen()
                                } else {
                                    onRequestScreenCapturePermission()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricPurple,
                                contentColor = TextPrimaryWhite
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("capture_chart_screen_button")
                        ) {
                            Icon(Icons.Default.ScreenshotMonitor, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (hasScreenCaptureConsent) "لائیو اسکرین لیں" else "اسکرین کیپچر آن")
                        }
                    }

                    if (selectedChartBitmap != null) {
                        Spacer(Modifier.height(12.dp))
                        Image(
                            bitmap = selectedChartBitmap.asImageBitmap(),
                            contentDescription = "Selected Trading Chart Preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MidnightNavy)
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "متعلقہ ٹائم فریم (Timeframe):",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondarySlate
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        timeframes.forEach { tf ->
                            FilterChip(
                                selected = timeframe == tf,
                                onClick = { timeframe = tf },
                                label = { Text(tf, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyanBlue,
                                    selectedLabelColor = ObsidianBlack,
                                    containerColor = ElevatedNavyCard,
                                    labelColor = TextSecondarySlate
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text("چارٹ سے متعلق سوال", color = NeonSkyBlue) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyanBlue,
                            unfocusedBorderColor = SubtleBorderNavy,
                            focusedTextColor = TextPrimaryWhite,
                            unfocusedTextColor = TextPrimaryWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("trading_question_input")
                    )

                    if (!tradingError.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = tradingError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = BearishCrimson
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onAnalyzeChart(question, timeframe) },
                        enabled = !isAnalyzing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyanBlue,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("analyze_chart_button")
                    ) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = ObsidianBlack,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("15 نکات کا تجزیہ جاری ہے...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.Analytics, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("چارٹ کا مکمل AI تجزیہ کریں", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Latest 15-Dimension Analysis Card
            if (latestAnalysis != null) {
                item {
                    TradingAnalysisDetailCard(analysis = latestAnalysis)
                }
            }

            // Trading Analysis History
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, contentDescription = null, tint = NeonCyanBlue)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "تجزیہ کی تاریخ (${tradingHistory.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimaryWhite
                        )
                    }
                    if (tradingHistory.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("صاف کریں")
                        }
                    }
                }
            }

            if (tradingHistory.isEmpty()) {
                item {
                    KaziGlassCard {
                        Text(
                            text = "ابھی تک کوئی چارٹ تجزیہ محفوظ نہیں ہوا۔ اوپر چارٹ تصویر منتخب کریں یا لائیو ٹریڈنگ ایپ کا اسکرین شاٹ لیں۔",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondarySlate
                        )
                    }
                }
            } else {
                items(tradingHistory, key = { it.id }) { item ->
                    TradingHistorySummaryRow(item)
                }
            }
        }
    }
}

@Composable
private fun TradingAnalysisDetailCard(analysis: TradingAnalysisEntity) {
    val (signalLabel, signalColor, signalIcon) = when (analysis.signal) {
        "POSSIBLE_UP" -> Triple("ممکنہ Up (ضمانت نہیں)", BullishEmerald, Icons.AutoMirrored.Filled.TrendingUp)
        "POSSIBLE_DOWN" -> Triple("ممکنہ Down (ضمانت نہیں)", BearishCrimson, Icons.AutoMirrored.Filled.TrendingDown)
        else -> Triple("کوئی واضح سگنل نہیں", NeutralAmber, Icons.Default.RemoveCircleOutline)
    }
    val timeText = remember(analysis.timestamp) {
        SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()).format(Date(analysis.timestamp))
    }

    KaziGlassCard(borderColor = signalColor) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(signalIcon, contentDescription = null, tint = signalColor, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = signalLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = signalColor
                    )
                    Text(
                        text = "${analysis.assetLabel} • TF: ${analysis.timeframe} • $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondarySlate
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = signalColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = "${analysis.confidencePercent}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = signalColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { analysis.confidencePercent / 100f },
            color = signalColor,
            trackColor = ElevatedNavyCard,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
        )

        Spacer(Modifier.height(10.dp))
        Text("وجوہات:", style = MaterialTheme.typography.labelLarge, color = NeonSkyBlue)
        Text(analysis.reasonsUrdu, style = MaterialTheme.typography.bodyMedium, color = TextPrimaryWhite)

        Spacer(Modifier.height(8.dp))
        Text("خطرات و انتباہ:", style = MaterialTheme.typography.labelLarge, color = NeutralAmber)
        Text(analysis.risksUrdu, style = MaterialTheme.typography.bodyMedium, color = TextSecondarySlate)

        Spacer(Modifier.height(12.dp))
        Text(
            text = "15 تکنیکی پہلوؤں کی تفصیل",
            style = MaterialTheme.typography.titleMedium,
            color = NeonCyanBlue
        )
        Spacer(Modifier.height(6.dp))

        val dimensions = listOf(
            "1. Candlestick Patterns" to analysis.candlestickPatterns,
            "2. Support & Resistance" to analysis.supportResistance,
            "3. Trend Direction" to analysis.trendDirection,
            "4. Moving Averages" to analysis.movingAverages,
            "5. RSI" to analysis.rsiStatus,
            "6. MACD" to analysis.macdStatus,
            "7. Bollinger Bands" to analysis.bollingerBands,
            "8. Trading Volume" to analysis.tradingVolume,
            "9. Price Action" to analysis.priceAction,
            "10. Market Structure" to analysis.marketStructure,
            "11. Breakout & Reversal" to analysis.breakoutReversal,
            "12. Previous Candles" to analysis.previousCandles,
            "13. Current Candle" to analysis.currentCandle,
            "14. Available Timeframes" to analysis.availableTimeframes,
            "15. Volatility" to analysis.volatility
        )

        dimensions.forEach { (title, value) ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ElevatedNavyCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(title, style = MaterialTheme.typography.labelSmall, color = NeonSkyBlue)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        value.ifBlank { "اس چارٹ تصویر میں نظر نہیں آ رہا" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimaryWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun TradingHistorySummaryRow(item: TradingAnalysisEntity) {
    val timeText = remember(item.timestamp) {
        SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(item.timestamp))
    }
    val badgeColor = when (item.signal) {
        "POSSIBLE_UP" -> BullishEmerald
        "POSSIBLE_DOWN" -> BearishCrimson
        else -> NeutralAmber
    }
    val signalText = when (item.signal) {
        "POSSIBLE_UP" -> "ممکنہ Up"
        "POSSIBLE_DOWN" -> "ممکنہ Down"
        else -> "کوئی واضح سگنل نہیں"
    }

    KaziGlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${item.assetLabel} (${item.timeframe})",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimaryWhite
                )
                Text(
                    text = "$timeText • ${item.sourceType}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMutedSlate
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
            ) {
                Text(
                    text = "$signalText (${item.confidencePercent}%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.reasonsUrdu,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondarySlate,
            maxLines = 2
        )
    }
}
