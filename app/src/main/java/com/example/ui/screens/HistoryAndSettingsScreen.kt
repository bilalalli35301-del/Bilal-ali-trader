package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AnalysisMode
import com.example.model.BrokerConnectionRecord
import com.example.model.BrokerType
import com.example.model.SignalOutcome
import com.example.model.SignalStatistics
import com.example.model.TradingPairsCatalog
import com.example.model.TradingPreferencesRecord
import com.example.model.TradingSignalRecord
import com.example.model.UiState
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
import com.example.ui.theme.SignalBuyContainer
import com.example.ui.theme.SignalBuyGreen
import com.example.ui.theme.SignalSellContainer
import com.example.ui.theme.SignalSellRed
import com.example.ui.theme.SignalWaitAmber
import com.example.ui.theme.SignalWaitContainer
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HistoryAndSettingsScreen(
    initialSubTab: Int = 0,
    userEmail: String?,
    signalsState: UiState<List<TradingSignalRecord>>,
    stats: SignalStatistics,
    broker: BrokerConnectionRecord?,
    brokerMessage: String?,
    isBrokerBusy: Boolean,
    preferences: TradingPreferencesRecord,
    onVerifyPendingOutcomes: () -> Unit,
    onDeleteSignal: (String) -> Unit,
    onConnectBroker: (BrokerType, token: String, accountId: String, env: String, bridgeUrl: String) -> Unit,
    onDisconnectBroker: () -> Unit,
    onSaveAiPreferences: (AnalysisMode, Int, Double, Boolean) -> Unit,
    onEmergencyStop: () -> Unit,
    onSignOut: () -> Unit
) {
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab) }
    val tabs = listOf("History", "Broker", "AI & Safety")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianSurface,
            contentColor = GoldBright,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = GoldPrimary
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selectedTab == index) GoldBright else TextSecondary
                        )
                    },
                    modifier = Modifier.testTag("subtab_${title.lowercase().replace(" ", "_")}")
                )
            }
        }

        when (selectedTab) {
            0 -> SignalHistoryTab(
                signalsState = signalsState,
                stats = stats,
                onVerifyPendingOutcomes = onVerifyPendingOutcomes,
                onDeleteSignal = onDeleteSignal
            )
            1 -> BrokerConnectionTab(
                broker = broker,
                brokerMessage = brokerMessage,
                isBrokerBusy = isBrokerBusy,
                onConnectBroker = onConnectBroker,
                onDisconnectBroker = onDisconnectBroker
            )
            else -> AiAndSafetyTab(
                userEmail = userEmail,
                preferences = preferences,
                onSaveAiPreferences = onSaveAiPreferences,
                onEmergencyStop = onEmergencyStop,
                onSignOut = onSignOut
            )
        }
    }
}

@Composable
private fun SignalHistoryTab(
    signalsState: UiState<List<TradingSignalRecord>>,
    stats: SignalStatistics,
    onVerifyPendingOutcomes: () -> Unit,
    onDeleteSignal: (String) -> Unit
) {
    var filterDir by remember { mutableStateOf("ALL") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Verified Accuracy Stats Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("VERIFIED PERFORMANCE", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                        OutlinedButton(
                            onClick = onVerifyPendingOutcomes,
                            border = BorderStroke(1.dp, ElectricBlue),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, null, tint = ElectricBlueSoft, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Verify Outcomes", style = MaterialTheme.typography.labelSmall, color = ElectricBlueSoft)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("TOTAL", "${stats.totalSignals}", TextPrimary, Modifier.weight(1f))
                        StatTile(
                            "ACCURACY*",
                            stats.verifiedAccuracyPercent?.let { "${"%.1f".format(it)}%" } ?: "N/A",
                            GoldBright,
                            Modifier.weight(1f)
                        )
                        StatTile(
                            "NET PIPS*",
                            if (stats.verifiedResolvedCount > 0) "${"%.1f".format(stats.netVerifiedPips)}" else "--",
                            if (stats.netVerifiedPips >= 0) SignalBuyGreen else SignalSellRed,
                            Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "BUY: ${stats.buyCount} • SELL: ${stats.sellCount} • WAIT: ${stats.waitCount} • Verified TP: ${stats.tpHitCount} / SL: ${stats.slHitCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "*Calculated strictly from recorded & candle-verified outcomes only.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = TextTertiary
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "BUY", "SELL", "WAIT").forEach { dir ->
                    FilterChip(
                        selected = filterDir == dir,
                        onClick = { filterDir = dir },
                        label = { Text(dir) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldContainer,
                            selectedLabelColor = GoldBright,
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary
                        ),
                        modifier = Modifier.height(44.dp)
                    )
                }
            }
        }

        when (signalsState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = GoldPrimary)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(signalsState.message, color = SignalSellRed, style = MaterialTheme.typography.bodyMedium)
                }
            }
            is UiState.Success -> {
                val filtered = signalsState.data.filter { filterDir == "ALL" || it.direction == filterDir }
                if (filtered.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = BorderStroke(1.dp, ObsidianBorder),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No recorded signals yet. Start live market analysis on the Terminal tab to log verified signals.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { rec ->
                        SignalHistoryCard(rec = rec, onDelete = { onDeleteSignal(rec.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianVoid)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextTertiary)
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun SignalHistoryCard(rec: TradingSignalRecord, onDelete: () -> Unit) {
    val pair = TradingPairsCatalog.findBySymbol(rec.pair)
    val dirColor = when (rec.direction) {
        "BUY" -> SignalBuyGreen
        "SELL" -> SignalSellRed
        else -> SignalWaitAmber
    }
    val outcomeColor = when (rec.outcome) {
        SignalOutcome.TP_HIT.name -> SignalBuyGreen
        SignalOutcome.SL_HIT.name -> SignalSellRed
        SignalOutcome.PENDING.name -> ElectricBlueSoft
        else -> TextSecondary
    }
    val dateStr = rec.createdAt?.toDate()?.let {
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(it)
    } ?: "Just now"

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = dirColor.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = rec.direction,
                            style = MaterialTheme.typography.labelLarge,
                            color = dirColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text("${rec.pair} • ${rec.timeframe}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = outcomeColor.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = if (rec.outcome == "TP_HIT" || rec.outcome == "SL_HIT") {
                                "${rec.outcome} (${"%.1f".format(rec.verifiedPnlPips)}p)"
                            } else rec.outcome,
                            style = MaterialTheme.typography.labelSmall,
                            color = outcomeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Signal", tint = TextTertiary)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Entry ${pair.formatPrice(rec.entryPrice)} | SL ${pair.formatPrice(rec.stopLoss)} | TP ${pair.formatPrice(rec.takeProfit)} | Score ${rec.confidenceScore}%",
                style = MaterialTheme.typography.labelSmall,
                color = GoldBright
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(rec.reasonSummary, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 2)
            Spacer(modifier = Modifier.height(4.dp))
            Text(dateStr, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
    }
}

@Composable
private fun BrokerConnectionTab(
    broker: BrokerConnectionRecord?,
    brokerMessage: String?,
    isBrokerBusy: Boolean,
    onConnectBroker: (BrokerType, String, String, String, String) -> Unit,
    onDisconnectBroker: () -> Unit
) {
    var selectedBroker by remember(broker?.brokerId) {
        mutableStateOf(BrokerType.safeParse(broker?.brokerId ?: "MARKET_FEED_ONLY"))
    }
    var environment by remember(broker?.environment) {
        mutableStateOf(if (broker?.environment == "LIVE") "LIVE" else "PRACTICE")
    }
    var accountId by remember { mutableStateOf("") }
    var apiToken by remember { mutableStateOf("") }
    var bridgeUrl by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Current Connection Status Card
        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.55f)),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AccountBalance, null, tint = GoldBright)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("BROKER CONNECTION STATUS", style = MaterialTheme.typography.labelLarge, color = GoldBright)
                }
                Spacer(modifier = Modifier.height(8.dp))
                val isConnected = broker != null && broker.connectionStatus == "CONNECTED"
                Text(
                    text = if (isConnected) "${broker.brokerName} • ${broker.environment} (${broker.maskedAccountId})" else "Not Connected (Using Live Public Market Feed)",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isConnected) SignalBuyGreen else TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, null, tint = ElectricBlueSoft, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "API tokens are encrypted with Android Keystore AES-256-GCM. Master passwords are never requested or stored.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = TextSecondary
                    )
                }
                if (broker != null && broker.connectionStatus == "CONNECTED" && broker.brokerId != BrokerType.MARKET_FEED_ONLY.id) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onDisconnectBroker,
                        border = BorderStroke(1.dp, SignalSellRed),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("disconnect_broker_button")
                    ) {
                        Icon(Icons.Filled.LinkOff, null, tint = SignalSellRed)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Disconnect Account", color = SignalSellRed)
                    }
                }
            }
        }

        // Select Broker
        Text("Select Supported Broker / Bridge", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BrokerType.entries.forEach { b ->
                val isSelected = selectedBroker == b
                Card(
                    onClick = { selectedBroker = b },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) ElectricBlueContainer.copy(alpha = 0.6f) else ObsidianCard
                    ),
                    border = BorderStroke(1.dp, if (isSelected) ElectricBlue else ObsidianBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(b.displayName, style = MaterialTheme.typography.titleMedium, color = if (isSelected) GoldBright else TextPrimary)
                        Text(b.authMethodLabel, style = MaterialTheme.typography.labelSmall, color = ElectricBlueSoft)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(b.subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }

        if (selectedBroker != BrokerType.MARKET_FEED_ONLY) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("PRACTICE", "LIVE").forEach { env ->
                    FilterChip(
                        selected = environment == env,
                        onClick = { environment = env },
                        label = { Text(env) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GoldContainer,
                            selectedLabelColor = GoldBright
                        ),
                        modifier = Modifier.height(44.dp)
                    )
                }
            }

            if (selectedBroker == BrokerType.MT5_BRIDGE) {
                OutlinedTextField(
                    value = bridgeUrl,
                    onValueChange = { bridgeUrl = it },
                    label = { Text("MT5 Secure HTTPS Bridge URL") },
                    placeholder = { Text("https://bridge.yourdomain.com") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = accountId,
                onValueChange = { accountId = it },
                label = { Text("Account ID (e.g. 101-004-XXXX)") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldPrimary,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = apiToken,
                onValueChange = { apiToken = it },
                label = { Text("Scoped OAuth / API Access Token (Not Master Password)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GoldPrimary,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (brokerMessage != null) {
            Text(
                text = brokerMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = if ("Connected" in brokerMessage) SignalBuyGreen else SignalWaitAmber
            )
        }

        Button(
            onClick = {
                onConnectBroker(
                    selectedBroker,
                    apiToken,
                    accountId,
                    if (selectedBroker == BrokerType.MARKET_FEED_ONLY) "MARKET_ONLY" else environment,
                    bridgeUrl
                )
            },
            enabled = !isBrokerBusy,
            colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianVoid),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("connect_broker_button")
        ) {
            if (isBrokerBusy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ObsidianVoid, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Filled.CheckCircle, null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (selectedBroker == BrokerType.MARKET_FEED_ONLY) "Activate Live Public Feed" else "Verify & Connect Encrypted Broker",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun AiAndSafetyTab(
    userEmail: String?,
    preferences: TradingPreferencesRecord,
    onSaveAiPreferences: (AnalysisMode, Int, Double, Boolean) -> Unit,
    onEmergencyStop: () -> Unit,
    onSignOut: () -> Unit
) {
    var mode by remember(preferences.analysisMode) { mutableStateOf(AnalysisMode.safeParse(preferences.analysisMode)) }
    var confidence by remember(preferences.minConfidenceThreshold) {
        mutableFloatStateOf(preferences.minConfidenceThreshold.toFloat().coerceIn(30f, 95f))
    }
    var maxLossText by remember(preferences.maxDailyLossUsd) {
        mutableStateOf(preferences.maxDailyLossUsd.toInt().toString())
    }
    var autoTrade by remember(preferences.autoTradeAuthorized) {
        mutableStateOf(preferences.autoTradeAuthorized)
    }
    var showAutoTradeDialog by remember { mutableStateOf(false) }

    if (showAutoTradeDialog) {
        AlertDialog(
            onDismissRequest = { showAutoTradeDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Explicit Trade Execution Warning", color = SignalSellRed) },
            text = {
                Text(
                    "Automatic real-money trading carries high financial risk. By default, BILAL AI TRADER operates in Signal-Only mode. Only enable explicit execution authorization if you have connected an official API account and verified your Max Daily Loss limit.",
                    color = TextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        autoTrade = true
                        showAutoTradeDialog = false
                        val lossVal = maxLossText.toDoubleOrNull()?.coerceIn(10.0, 1000000.0) ?: 250.0
                        onSaveAiPreferences(mode, confidence.toInt(), lossVal, true)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalSellRed)
                ) {
                    Text("Authorize")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoTradeDialog = false }) {
                    Text("Keep Signal-Only", color = GoldBright)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("AI ANALYSIS MODE", style = MaterialTheme.typography.labelLarge, color = GoldBright)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnalysisMode.entries.forEach { m ->
                val selected = m == mode
                Card(
                    onClick = {
                        mode = m
                        confidence = m.defaultThreshold.toFloat()
                    },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) GoldContainer.copy(alpha = 0.55f) else ObsidianCard
                    ),
                    border = BorderStroke(1.dp, if (selected) GoldPrimary else ObsidianBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${m.label} Analysis (Default ${m.defaultThreshold}%)", style = MaterialTheme.typography.titleMedium, color = if (selected) GoldBright else TextPrimary)
                        Text(m.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
            border = BorderStroke(1.dp, ObsidianBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Minimum Confluence Threshold: ${confidence.toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricBlueSoft
                )
                Text(
                    text = "Signals below this confluence threshold automatically emit WAIT. Never treated as guaranteed win probability.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = TextSecondary
                )
                Slider(
                    value = confidence,
                    onValueChange = { confidence = it },
                    valueRange = 30f..95f,
                    colors = SliderDefaults.colors(thumbColor = GoldPrimary, activeTrackColor = GoldPrimary)
                )
            }
        }

        // Risk & Safety Guardrails
        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
            border = BorderStroke(1.dp, SignalSellRed.copy(alpha = 0.45f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Security, null, tint = SignalSellRed)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SAFETY & RISK CONTROLS", style = MaterialTheme.typography.labelLarge, color = SignalSellRed)
                }

                OutlinedTextField(
                    value = maxLossText,
                    onValueChange = { maxLossText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Maximum Daily Loss Limit (USD)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Explicit Trade Execution Authorization", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = if (autoTrade) "Explicitly Authorized (Subject to Daily Loss Cap)" else "OFF by default (Signal-Only Safety Mode)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = if (autoTrade) SignalWaitAmber else SignalBuyGreen
                        )
                    }
                    Switch(
                        checked = autoTrade,
                        onCheckedChange = { checked ->
                            if (checked) {
                                showAutoTradeDialog = true
                            } else {
                                autoTrade = false
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = SignalSellRed)
                    )
                }

                Button(
                    onClick = {
                        val lossVal = maxLossText.toDoubleOrNull()?.coerceIn(10.0, 1000000.0) ?: 250.0
                        onSaveAiPreferences(mode, confidence.toInt(), lossVal, autoTrade)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary, contentColor = ObsidianVoid),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_ai_settings_button")
                ) {
                    Text("Save AI & Safety Settings", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }

                OutlinedButton(
                    onClick = onEmergencyStop,
                    border = BorderStroke(1.dp, SignalSellRed),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Warning, null, tint = SignalSellRed)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("EMERGENCY STOP ALL", color = SignalSellRed)
                }
            }
        }

        // Account Card
        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
            border = BorderStroke(1.dp, ObsidianBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Signed-in Google Trader", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(userEmail ?: "Authenticated Account", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, null, tint = TextPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign Out", color = TextPrimary)
                }
            }
        }
    }
}
