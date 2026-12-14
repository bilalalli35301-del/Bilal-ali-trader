package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.GeminiTradingAiService
import com.example.data.firestore.TradingFirestoreRepository
import com.example.data.market.LiveMarketRepository
import com.example.security.SecureCredentialVault
import com.example.security.configureAppCheck
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.ChartScreen
import com.example.ui.screens.HistoryAndSettingsScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.BilalTraderTheme
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.TradingViewModel
import com.example.voice.UrduVoiceAssistant
import com.example.voice.VoicePreferencesStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            BilalTraderTheme {
                BilalAiTraderApp()
            }
        }
    }
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private enum class TraderTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    TERMINAL("Terminal", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "nav_terminal"),
    CHART("Chart", Icons.Filled.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_chart"),
    VOICE("Voice AI", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_voice"),
    HISTORY("History", Icons.Filled.History, Icons.Outlined.History, "nav_history")
}

@Composable
fun BilalAiTraderApp(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedTradingTerminal(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun AuthenticatedTradingTerminal(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TradingViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TradingViewModel(
                    currentUserId = currentUserId,
                    firestoreRepo = TradingFirestoreRepository(db),
                    marketRepo = LiveMarketRepository(),
                    aiService = GeminiTradingAiService(),
                    voiceAssistant = UrduVoiceAssistant(app),
                    voicePrefsStore = VoicePreferencesStore(app),
                    credentialVault = SecureCredentialVault(app)
                )
            }
        }
    )

    val session by viewModel.session.collectAsStateWithLifecycle()
    val availablePairs by viewModel.availablePairs.collectAsStateWithLifecycle()
    val broker by viewModel.brokerState.collectAsStateWithLifecycle()
    val signalsState by viewModel.signalsState.collectAsStateWithLifecycle()
    val signalStats by viewModel.signalStats.collectAsStateWithLifecycle()
    val preferences by viewModel.preferencesState.collectAsStateWithLifecycle()
    val ttsStatus by viewModel.ttsStatus.collectAsStateWithLifecycle()
    val voiceSettings by viewModel.voiceSettings.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var historySubTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = TraderTab.entries

    androidx.activity.compose.BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    selectedTab = idx
                                    if (idx == 3) historySubTab = 0
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = GoldBright,
                                    selectedTextColor = GoldBright,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = ObsidianSurface) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    selectedTab = idx
                                    if (idx == 3) historySubTab = 0
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = GoldBright,
                                    selectedTextColor = GoldBright,
                                    indicatorColor = GoldContainer,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (tabs[selectedTab]) {
                        TraderTab.TERMINAL -> TerminalScreen(
                            session = session,
                            availablePairs = availablePairs,
                            broker = broker,
                            voiceSettings = voiceSettings,
                            ttsStatus = ttsStatus,
                            onSelectPair = viewModel::selectPair,
                            onSelectTimeframe = viewModel::selectTimeframe,
                            onSelectDuration = viewModel::selectDuration,
                            onStartAnalysis = viewModel::startAnalysis,
                            onStopAnalysis = { viewModel.stopAnalysis() },
                            onEmergencyStop = viewModel::emergencyStop,
                            onToggleVoice = { enabled ->
                                viewModel.updateVoiceSettings(enabled, voiceSettings.speed, voiceSettings.volume)
                            },
                            onSpeakSignal = viewModel::speakCurrentSignal,
                            onOpenChartTab = { selectedTab = 1 },
                            onOpenBrokerTab = {
                                historySubTab = 1
                                selectedTab = 3
                            },
                            onOpenVoiceTab = { selectedTab = 2 }
                        )

                        TraderTab.CHART -> ChartScreen(
                            session = session,
                            availablePairs = availablePairs,
                            onSelectPair = viewModel::selectPair,
                            onSelectTimeframe = viewModel::selectTimeframe,
                            onRefreshAnalysis = viewModel::startAnalysis
                        )

                        TraderTab.VOICE -> VoiceAssistantScreen(
                            ttsStatus = ttsStatus,
                            voiceSettings = voiceSettings,
                            chatMessages = chatMessages,
                            isChatStreaming = isChatStreaming,
                            streamingReply = streamingReply,
                            onUpdateVoiceSettings = viewModel::updateVoiceSettings,
                            onSpeakCurrentSignal = viewModel::speakCurrentSignal,
                            onExplainSlTp = viewModel::explainSlTpInUrdu,
                            onExplainWhenNotToTrade = viewModel::speakWhenNotToTradeInUrdu,
                            onStopVoice = viewModel::stopVoice,
                            onAskQuestion = viewModel::askUrduQuestion
                        )

                        TraderTab.HISTORY -> HistoryAndSettingsScreen(
                            initialSubTab = historySubTab,
                            userEmail = userEmail,
                            signalsState = signalsState,
                            stats = signalStats,
                            broker = broker,
                            brokerMessage = session.brokerMessage,
                            isBrokerBusy = session.isBrokerBusy,
                            preferences = preferences,
                            onVerifyPendingOutcomes = viewModel::verifyAllPendingOutcomesNow,
                            onDeleteSignal = viewModel::deleteSignalRecord,
                            onConnectBroker = viewModel::connectBroker,
                            onDisconnectBroker = viewModel::disconnectBroker,
                            onSaveAiPreferences = viewModel::updateAiAndRiskPreferences,
                            onEmergencyStop = viewModel::emergencyStop,
                            onSignOut = {
                                viewModel.stopAnalysis("Signed out.")
                                signOutUser(credentialManager, scope)
                            }
                        )
                    }
                }
            }
        }
    }
}
