package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ActiveSignalState
import com.example.model.AnalysisDurationOption
import com.example.model.BrokerConnectionRecord
import com.example.model.SignalDirection
import com.example.model.Timeframe
import com.example.model.TradingPair
import com.example.ui.components.InteractiveTradingChart
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SignalBuyContainer
import com.example.ui.theme.SignalBuyGreen
import com.example.ui.theme.SignalSellContainer
import com.example.ui.theme.SignalSellRed
import com.example.ui.theme.SignalWaitAmber
import com.example.ui.theme.SignalWaitContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.UrduNastaliqFontFamily
import com.example.ui.viewmodel.AnalysisSessionUiState
import com.example.voice.UrduTtsStatus
import com.example.voice.VoiceSettingsState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TerminalScreen(
    session: AnalysisSessionUiState,
    availablePairs: List<TradingPair>,
    broker: BrokerConnectionRecord?,
    voiceSettings: VoiceSettingsState,
    ttsStatus: UrduTtsStatus,
    onSelectPair: (TradingPair) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onSelectDuration: (AnalysisDurationOption) -> Unit,
    onStartAnalysis: () -> Unit,
    onStopAnalysis: () -> Unit,
    onEmergencyStop: () -> Unit,
    onToggleVoice: (Boolean) -> Unit,
    onSpeakSignal: () -> Unit,
    onOpenChartTab: () -> Unit,
    onOpenBrokerTab: () -> Unit,
    onOpenVoiceTab: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Top Terminal Header + Broker Chip + Emergency Stop
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "BILAL AI TRADER",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = GoldBright
                    )
                    val brokerConnected = broker != null && broker.connectionStatus == "CONNECTED" && broker.brokerId != "MARKET_FEED_ONLY"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenBrokerTab)
                            .padding(vertical = 4.dp)
                            .testTag("broker_status_badge")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (brokerConnected) SignalBuyGreen else ElectricBlueSoft)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (brokerConnected) {
                                "${broker.brokerId} (${broker.maskedAccountId})"
                            } else {
                                "Live Public Feed • Connect Broker"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Button(
                    onClick = onEmergencyStop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalSellContainer,
                        contentColor = SignalSellRed
                    ),
                    border = BorderStroke(1.dp, SignalSellRed.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("emergency_stop_button")
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = "Emergency Stop", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("E-STOP", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Error Banner (transparent real feed/AI error reporting)
        if (session.marketError != null || session.emergencyStopped) {
            item {
                val isEmergency = session.emergencyStopped
                Surface(
                    color = if (isEmergency) SignalWaitContainer else SignalSellContainer,
                    border = BorderStroke(1.dp, if (isEmergency) SignalWaitAmber else SignalSellRed),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = if (isEmergency) SignalWaitAmber else SignalSellRed
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isEmergency) {
                                "Emergency Stop active: live monitoring & voice stopped. Auto-trading locked OFF."
                            } else {
                                session.marketError.orEmpty()
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // 2. BIG PROMINENT BUY / SELL / WAIT SIGNAL BANNER
        item {
            BigSignalBannerCard(
                session = session,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            )
        }

        // 3. MAIN CONTROL PANEL
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CONTROL PANEL",
                            style = MaterialTheme.typography.labelLarge,
                            color = GoldPrimary
                        )
                        if (session.isAnalyzing && session.remainingSeconds > 0) {
                            val mins = session.remainingSeconds / 60
                            val secs = session.remainingSeconds % 60
                            Text(
                                text = "TIMER ${"%02d:%02d".format(mins, secs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalBuyGreen
                            )
                        } else if (session.isAnalyzing) {
                            Text(
                                text = "CONTINUOUS LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalBuyGreen
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Trading Pair Selection
                    Text("Trading Pair", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(availablePairs, key = { it.symbol }) { pair ->
                            val selected = pair.symbol == session.selectedPair.symbol
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectPair(pair) },
                                label = {
                                    Text(
                                        text = pair.symbol,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldContainer,
                                    selectedLabelColor = GoldBright,
                                    containerColor = ObsidianSurface,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorder,
                                    selectedBorderColor = GoldPrimary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("pair_chip_${pair.symbol.replace("/", "_")}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Timeframe Selection
                    Text("Timeframe", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Timeframe.entries.forEach { tf ->
                            val selected = tf == session.selectedTimeframe
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectTimeframe(tf) },
                                label = { Text(tf.label, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ElectricBlueContainer,
                                    selectedLabelColor = ElectricBlueSoft,
                                    containerColor = ObsidianSurface,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorder,
                                    selectedBorderColor = ElectricBlue
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("timeframe_chip_${tf.code}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Analysis Monitoring Duration
                    Text("Monitoring Duration", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnalysisDurationOption.entries.forEach { dur ->
                            val selected = dur == session.selectedDuration
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectDuration(dur) },
                                label = { Text(dur.label, style = MaterialTheme.typography.bodyMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = GoldContainer,
                                    selectedLabelColor = GoldBright,
                                    containerColor = ObsidianSurface,
                                    labelColor = TextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorder,
                                    selectedBorderColor = GoldPrimary
                                ),
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // START ANALYSIS & STOP ANALYSIS Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onStartAnalysis,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalBuyGreen,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("start_analysis_button")
                        ) {
                            if (session.isFetchingOnce) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = ObsidianVoid,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (session.isAnalyzing) "REFRESH LIVE" else "START ANALYSIS",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        OutlinedButton(
                            onClick = onStopAnalysis,
                            enabled = session.isAnalyzing,
                            border = BorderStroke(
                                1.5.dp,
                                if (session.isAnalyzing) SignalSellRed else ObsidianBorder
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = SignalSellRed,
                                disabledContentColor = TextTertiary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.75f)
                                .height(54.dp)
                                .testTag("stop_analysis_button")
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("STOP", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = session.statusStep,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (session.isAnalyzing) ElectricBlueSoft else TextSecondary
                    )
                    if (session.isFetchingOnce || session.isEnrichingAi) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = GoldPrimary,
                            trackColor = ObsidianSurface
                        )
                    }
                }
            }
        }

        // 4. Quick Urdu Voice Assistant Bar + Broker Shortcut
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenVoiceTab)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(GoldContainer)
                                .border(1.dp, GoldPrimary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = "Urdu Voice Assistant",
                                tint = GoldBright
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Urdu Female Voice Assistant",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (ttsStatus.isSpeaking) "Speaking Pakistani Urdu..." else ttsStatus.selectedVoiceLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = GoldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onSpeakSignal,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("speak_signal_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Speak Signal in Urdu",
                                tint = SignalBuyGreen
                            )
                        }
                        IconButton(
                            onClick = { onToggleVoice(!voiceSettings.enabled) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("toggle_voice_button")
                        ) {
                            Icon(
                                imageVector = if (voiceSettings.enabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "Toggle Urdu Voice",
                                tint = if (voiceSettings.enabled) GoldBright else TextTertiary
                            )
                        }
                    }
                }
            }
        }

        // 5. Live Market Chart Preview
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CandlestickChart, contentDescription = null, tint = ElectricBlueSoft)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Live Market Chart (${session.selectedPair.symbol} • ${session.selectedTimeframe.code})",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenChartTab,
                            border = BorderStroke(1.dp, ElectricBlue),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Full Chart", style = MaterialTheme.typography.labelSmall, color = ElectricBlueSoft)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    InteractiveTradingChart(
                        pair = session.selectedPair,
                        candles = session.latestFeed?.candles.orEmpty(),
                        technicals = session.activeSignal?.technicals,
                        activeSignal = session.activeSignal,
                        showOscillators = false,
                        chartHeight = 200.dp
                    )
                }
            }
        }

        // 6. AI TRADING EXPLANATION (All 8 Required Points + Urdu Script)
        if (session.activeSignal != null) {
            item {
                AiExplanationCard(
                    signal = session.activeSignal,
                    isEnrichingAi = session.isEnrichingAi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                )
            }
        }
    }
}

@Composable
private fun BigSignalBannerCard(
    session: AnalysisSessionUiState,
    modifier: Modifier = Modifier
) {
    val signal = session.activeSignal
    val direction = signal?.direction ?: SignalDirection.WAIT

    val accentColor by animateColorAsState(
        targetValue = when (direction) {
            SignalDirection.BUY -> SignalBuyGreen
            SignalDirection.SELL -> SignalSellRed
            SignalDirection.WAIT -> SignalWaitAmber
        },
        label = "signalAccent"
    )
    val bgColor = when (direction) {
        SignalDirection.BUY -> SignalBuyContainer
        SignalDirection.SELL -> SignalSellContainer
        SignalDirection.WAIT -> SignalWaitContainer
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.8f)),
        shape = RoundedCornerShape(22.dp),
        modifier = modifier.testTag("big_signal_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(accentColor.copy(alpha = 0.16f), Color.Transparent)
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${session.selectedPair.symbol} • ${session.selectedTimeframe.label}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    val priceText = signal?.let { it.pair.formatPrice(it.currentMarketPrice) }
                        ?: session.latestFeed?.let { it.pair.formatPrice(it.latestPrice) }
                        ?: "--"
                    Text(
                        text = "Market: $priceText",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = GoldBright
                    )
                }

                Surface(
                    color = accentColor,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("signal_direction_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (direction) {
                                SignalDirection.BUY -> Icons.AutoMirrored.Filled.TrendingUp
                                SignalDirection.SELL -> Icons.AutoMirrored.Filled.TrendingDown
                                SignalDirection.WAIT -> Icons.Filled.PauseCircle
                            },
                            contentDescription = direction.name,
                            tint = ObsidianVoid,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (signal == null) "READY" else direction.name,
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                            color = ObsidianVoid
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (signal == null) {
                Text(
                    text = "Press START ANALYSIS to stream live market prices and compute BUY / SELL / WAIT signals.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                val p = signal.pair
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LevelMetricBox("ENTRY", p.formatPrice(signal.entryPrice), ElectricBlueSoft, Modifier.weight(1f))
                    LevelMetricBox("STOP LOSS", p.formatPrice(signal.stopLoss), SignalSellRed, Modifier.weight(1f))
                    LevelMetricBox("TAKE PROFIT", p.formatPrice(signal.takeProfit), SignalBuyGreen, Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LevelMetricBox("R:R RATIO", "1 : ${"%.2f".format(signal.riskRewardRatio)}", GoldBright, Modifier.weight(1f))
                    LevelMetricBox("CONFLUENCE*", "${signal.confidenceScore}%", accentColor, Modifier.weight(1f))
                    val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(signal.generatedAtMillis))
                    LevelMetricBox("SIGNAL TIME", timeStr, TextPrimary, Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Reason: ${signal.reasonSummary}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "*Confluence score measures indicator alignment (${signal.analysisMode.label}), not a guaranteed win rate.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun LevelMetricBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianVoid.copy(alpha = 0.72f))
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = TextTertiary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AiExplanationCard(
    signal: ActiveSignalState,
    isEnrichingAi: Boolean,
    modifier: Modifier = Modifier
) {
    val exp = signal.explanation
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = GoldBright)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("AI TRADING EXPLANATION", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                }
                if (isEnrichingAi) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ElectricBlueSoft, strokeWidth = 2.dp)
                }
            }

            // Urdu Voice Announcement Script (RTL)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Surface(
                    color = GoldContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = exp.urduVoiceScript,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = UrduNastaliqFontFamily,
                            fontSize = 16.sp,
                            lineHeight = 32.sp
                        ),
                        color = TextPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            ExplanationRow("Why ${signal.direction.name} Selected", exp.whySelected)
            ExplanationRow("Supporting Indicators", exp.supportingIndicators.joinToString(" • "))
            ExplanationRow("Candlestick & Structure", exp.candlestickPatternAnalysis)
            ExplanationRow("Market Trend & S/R", exp.trendContext)
            ExplanationRow("Entry Location", exp.entryRationale)
            ExplanationRow("Stop Loss Placement", exp.slRationale)
            ExplanationRow("Take Profit Selection", exp.tpRationale)
            ExplanationRow("Signal Invalidation", exp.invalidationConditions)
        }
    }
}

@Composable
private fun ExplanationRow(title: String, body: String) {
    Column {
        Text(text = title, style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp), color = ElectricBlueSoft)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = ObsidianBorder.copy(alpha = 0.4f))
    }
}
