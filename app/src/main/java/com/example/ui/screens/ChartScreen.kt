package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SignalBuyGreen
import com.example.ui.theme.SignalSellRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AnalysisSessionUiState

@Composable
fun ChartScreen(
    session: AnalysisSessionUiState,
    availablePairs: List<TradingPair>,
    onSelectPair: (TradingPair) -> Unit,
    onSelectTimeframe: (Timeframe) -> Unit,
    onRefreshAnalysis: () -> Unit
) {
    var showEma20 by remember { mutableStateOf(true) }
    var showEma50 by remember { mutableStateOf(true) }
    var showEma200 by remember { mutableStateOf(true) }
    var showSR by remember { mutableStateOf(true) }
    var showLevels by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 820.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${session.selectedPair.symbol} Live Chart",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GoldBright
                    )
                    Text(
                        text = session.latestFeed?.sourceName ?: "Tap Sync Live to load candles",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Button(
                    onClick = onRefreshAnalysis,
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianVoid),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("chart_sync_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Sync Live")
                    Text(" Sync Live", style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Pair + Timeframe quick bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availablePairs.forEach { p ->
                    val selected = p.symbol == session.selectedPair.symbol
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPair(p) },
                        label = { Text(p.symbol) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldContainer,
                            selectedLabelColor = GoldBright,
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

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
                        label = { Text(tf.code) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlueContainer,
                            selectedLabelColor = ElectricBlueSoft,
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Overlay toggles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OverlayToggleChip("EMA 20", showEma20) { showEma20 = it }
                OverlayToggleChip("EMA 50", showEma50) { showEma50 = it }
                OverlayToggleChip("EMA 200", showEma200) { showEma200 = it }
                OverlayToggleChip("S/R Lines", showSR) { showSR = it }
                OverlayToggleChip("Entry/SL/TP", showLevels) { showLevels = it }
            }

            Spacer(modifier = Modifier.height(10.dp))

            InteractiveTradingChart(
                pair = session.selectedPair,
                candles = session.latestFeed?.candles.orEmpty(),
                technicals = session.activeSignal?.technicals,
                activeSignal = session.activeSignal,
                showEma20 = showEma20,
                showEma50 = showEma50,
                showEma200 = showEma200,
                showSupportResistance = showSR,
                showSignalLevels = showLevels,
                showOscillators = true,
                chartHeight = 310.dp
            )

            Spacer(modifier = Modifier.height(12.dp))

            val tech = session.activeSignal?.technicals
            if (tech != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("TECHNICAL TELEMETRY", style = MaterialTheme.typography.labelLarge, color = GoldPrimary)
                        val p = session.selectedPair
                        TelemetryLine("EMA 20 / 50 / 200", "${p.formatPrice(tech.latestEma20)} / ${p.formatPrice(tech.latestEma50)} / ${p.formatPrice(tech.latestEma200)}")
                        TelemetryLine("Support Zones", tech.supportLevels.joinToString(", ") { p.formatPrice(it) }.ifBlank { "--" })
                        TelemetryLine("Resistance Zones", tech.resistanceLevels.joinToString(", ") { p.formatPrice(it) }.ifBlank { "--" })
                        TelemetryLine("Candlestick Pattern", tech.candlestickPattern)
                        TelemetryLine("Breakout / Reversal", tech.breakoutOrReversal)
                        TelemetryLine("ATR(14) Volatility", "${p.formatPrice(tech.atr14)} (${tech.volatilityLabel})")
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayToggleChip(label: String, active: Boolean, onToggle: (Boolean) -> Unit) {
    FilterChip(
        selected = active,
        onClick = { onToggle(!active) },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = ObsidianSurface,
            selectedLabelColor = SignalBuyGreen,
            containerColor = ObsidianVoid,
            labelColor = TextSecondary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = active,
            borderColor = ObsidianBorder,
            selectedBorderColor = SignalBuyGreen
        ),
        modifier = Modifier.height(40.dp)
    )
}

@Composable
private fun TelemetryLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
    }
}
