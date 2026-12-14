package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.GeminiTradingAiService
import com.example.data.firestore.TradingFirestoreRepository
import com.example.data.market.LiveMarketRepository
import com.example.domain.analysis.TechnicalAnalyzer
import com.example.model.ActiveSignalState
import com.example.model.AnalysisDurationOption
import com.example.model.AnalysisMode
import com.example.model.BrokerConnectionRecord
import com.example.model.BrokerType
import com.example.model.MarketFeedResponse
import com.example.model.SignalDirection
import com.example.model.SignalOutcome
import com.example.model.SignalStatistics
import com.example.model.Timeframe
import com.example.model.TradingPair
import com.example.model.TradingPairsCatalog
import com.example.model.TradingPreferencesRecord
import com.example.model.TradingSignalRecord
import com.example.model.UiState
import com.example.model.VoiceChatMessage
import com.example.security.SecureCredentialVault
import com.example.voice.UrduTtsStatus
import com.example.voice.UrduVoiceAssistant
import com.example.voice.VoicePreferencesStore
import com.example.voice.VoiceSettingsState
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

data class AnalysisSessionUiState(
    val selectedPair: TradingPair = TradingPairsCatalog.corePairs.first(), // XAU/USD
    val selectedTimeframe: Timeframe = Timeframe.FIFTEEN_MIN,
    val selectedDuration: AnalysisDurationOption = AnalysisDurationOption.THIRTY_MIN,
    val isAnalyzing: Boolean = false,
    val isFetchingOnce: Boolean = false,
    val isEnrichingAi: Boolean = false,
    val remainingSeconds: Long = 0L,
    val statusStep: String = "Ready — Select pair & tap START ANALYSIS",
    val latestFeed: MarketFeedResponse? = null,
    val activeSignal: ActiveSignalState? = null,
    val marketError: String? = null,
    val aiError: String? = null,
    val emergencyStopped: Boolean = false,
    val brokerMessage: String? = null,
    val isBrokerBusy: Boolean = false
)

class TradingViewModel(
    private val currentUserId: String,
    private val firestoreRepo: TradingFirestoreRepository,
    private val marketRepo: LiveMarketRepository,
    private val aiService: GeminiTradingAiService,
    private val voiceAssistant: UrduVoiceAssistant,
    private val voicePrefsStore: VoicePreferencesStore,
    private val credentialVault: SecureCredentialVault
) : ViewModel() {

    private val _session = MutableStateFlow(AnalysisSessionUiState())
    val session: StateFlow<AnalysisSessionUiState> = _session.asStateFlow()

    val ttsStatus: StateFlow<UrduTtsStatus> = voiceAssistant.status

    val voiceSettings: StateFlow<VoiceSettingsState> = voicePrefsStore.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = VoiceSettingsState()
        )

    val signalsState: StateFlow<UiState<List<TradingSignalRecord>>> = firestoreRepo.observeSignals(currentUserId)
        .map<List<TradingSignalRecord>, UiState<List<TradingSignalRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing signal history", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load signal history"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val signalStats: StateFlow<SignalStatistics> = signalsState
        .map { state ->
            if (state is UiState.Success) SignalStatistics.compute(state.data) else SignalStatistics()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = SignalStatistics()
        )

    val brokerState: StateFlow<BrokerConnectionRecord?> = firestoreRepo.observeBrokerConnection(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val preferencesState: StateFlow<TradingPreferencesRecord> = firestoreRepo.observePreferences(currentUserId)
        .map { it ?: TradingPreferencesRecord(userId = currentUserId) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(TradingPreferencesRecord(userId = currentUserId))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = TradingPreferencesRecord(userId = currentUserId)
        )

    val availablePairs: StateFlow<List<TradingPair>> = brokerState
        .map { broker ->
            if (broker != null && broker.connectionStatus == "CONNECTED" && broker.brokerId != BrokerType.MARKET_FEED_ONLY.id) {
                val extra = TradingPairsCatalog.brokerExtraPairs.filter { pair ->
                    broker.supportedSymbols.isEmpty() || broker.supportedSymbols.any { it.equals(pair.symbol, ignoreCase = true) }
                }
                TradingPairsCatalog.corePairs + extra
            } else {
                TradingPairsCatalog.corePairs
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = TradingPairsCatalog.corePairs
        )

    private val _chatMessages = MutableStateFlow<List<VoiceChatMessage>>(
        listOf(
            VoiceChatMessage(
                id = "welcome_ur",
                isUser = false,
                text = "السلام علیکم بلال صاحب! میں آپ کی اردو AI ٹریڈنگ اسسٹنٹ ہوں۔ آپ START ANALYSIS دبائیں یا مجھ سے مارکیٹ، انٹری، اسٹاپ لاس اور ٹیک پرافٹ کے بارے میں اردو میں سوال پوچھیں۔"
            )
        )
    )
    val chatMessages: StateFlow<List<VoiceChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val geminiHistory = mutableListOf<Content>()
    private var analysisJob: Job? = null
    private var countdownJob: Job? = null
    private var lastAnnouncedKey: String? = null

    init {
        viewModelScope.launch {
            combine(voiceSettings, preferencesState) { local, remote ->
                val enabled = local.enabled && remote.voiceEnabled
                val speed = local.speed
                val volume = local.volume
                Triple(enabled, speed, volume)
            }.collect { (enabled, speed, volume) ->
                voiceAssistant.applySettings(enabled, speed, volume)
            }
        }
    }

    fun selectPair(pair: TradingPair) {
        val wasAnalyzing = _session.value.isAnalyzing
        _session.value = _session.value.copy(selectedPair = pair, marketError = null)
        if (wasAnalyzing) {
            restartAnalysisForSelection()
        }
    }

    fun selectTimeframe(tf: Timeframe) {
        val wasAnalyzing = _session.value.isAnalyzing
        _session.value = _session.value.copy(selectedTimeframe = tf, marketError = null)
        if (wasAnalyzing) {
            restartAnalysisForSelection()
        }
    }

    fun selectDuration(duration: AnalysisDurationOption) {
        _session.value = _session.value.copy(selectedDuration = duration)
    }

    private fun restartAnalysisForSelection() {
        stopAnalysis()
        startAnalysis()
    }

    fun startAnalysis() {
        analysisJob?.cancel()
        countdownJob?.cancel()

        val durationOpt = _session.value.selectedDuration
        val totalSecs = if (durationOpt.durationMinutes > 0) durationOpt.durationMinutes * 60L else -1L

        _session.value = _session.value.copy(
            isAnalyzing = true,
            isFetchingOnce = true,
            remainingSeconds = totalSecs,
            marketError = null,
            aiError = null,
            emergencyStopped = false,
            statusStep = "Connecting to live market data feed..."
        )

        if (totalSecs > 0) {
            countdownJob = viewModelScope.launch {
                var rem = totalSecs
                while (isActive && rem > 0 && _session.value.isAnalyzing) {
                    delay(1000L)
                    rem -= 1L
                    _session.value = _session.value.copy(remainingSeconds = rem)
                    if (rem <= 0L) {
                        stopAnalysis("Monitoring duration completed.")
                    }
                }
            }
        }

        analysisJob = viewModelScope.launch {
            var cycle = 0
            while (isActive && _session.value.isAnalyzing) {
                runSingleAnalysisCycle(announceIfChanged = true, saveSignal = (cycle == 0 || cycle % 4 == 0))
                cycle++
                // Poll live market candles every 15 seconds while active
                delay(15_000L)
            }
        }
    }

    fun stopAnalysis(reason: String = "Analysis stopped by user.") {
        analysisJob?.cancel()
        countdownJob?.cancel()
        analysisJob = null
        countdownJob = null
        _session.value = _session.value.copy(
            isAnalyzing = false,
            isFetchingOnce = false,
            isEnrichingAi = false,
            remainingSeconds = 0L,
            statusStep = reason
        )
    }

    fun emergencyStop() {
        stopAnalysis("EMERGENCY STOP activated — monitoring & voice halted.")
        voiceAssistant.stop()
        _session.value = _session.value.copy(emergencyStopped = true)
        viewModelScope.launch {
            val prefs = preferencesState.value
            if (prefs.autoTradeAuthorized) {
                firestoreRepo.savePreferences(
                    currentUserId,
                    prefs.copy(autoTradeAuthorized = false)
                )
            }
        }
    }

    private suspend fun runSingleAnalysisCycle(announceIfChanged: Boolean, saveSignal: Boolean) {
        val current = _session.value
        val pair = current.selectedPair
        val tf = current.selectedTimeframe
        val prefs = preferencesState.value
        val broker = brokerState.value

        _session.value = _session.value.copy(
            isFetchingOnce = true,
            statusStep = "Retrieving live candles for ${pair.symbol} (${tf.code})..."
        )

        val brokerType = BrokerType.safeParse(broker?.brokerId ?: "MARKET_FEED_ONLY")
        val isBrokerActive = broker?.connectionStatus == "CONNECTED"
        val token = if (isBrokerActive) credentialVault.readSecret(currentUserId, SecureCredentialVault.KEY_BROKER_TOKEN) else null
        val acctId = if (isBrokerActive) credentialVault.readSecret(currentUserId, SecureCredentialVault.KEY_BROKER_ACCOUNT_ID) else null
        val bridgeUrl = if (isBrokerActive) credentialVault.readSecret(currentUserId, SecureCredentialVault.KEY_BRIDGE_URL) else null

        val feedResult = marketRepo.fetchLiveCandles(
            pair = pair,
            timeframe = tf,
            connectedBroker = if (isBrokerActive) brokerType else BrokerType.MARKET_FEED_ONLY,
            brokerToken = token,
            brokerAccountId = acctId,
            brokerEnvironment = broker?.environment ?: "MARKET_ONLY",
            bridgeBaseUrl = bridgeUrl
        )

        feedResult.fold(
            onSuccess = { feed ->
                _session.value = _session.value.copy(
                    latestFeed = feed,
                    marketError = null,
                    statusStep = "Analyzing EMA 20/50/200, RSI, MACD & Candlestick patterns..."
                )

                val mode = AnalysisMode.safeParse(prefs.analysisMode)
                val initialSignal = TechnicalAnalyzer.analyze(
                    feed = feed,
                    mode = mode,
                    minConfidenceThreshold = prefs.minConfidenceThreshold.toInt()
                )

                _session.value = _session.value.copy(
                    activeSignal = initialSignal,
                    isFetchingOnce = false,
                    isEnrichingAi = true,
                    statusStep = "Live ${feed.sourceName} • Generating AI & Urdu explanation..."
                )

                // Verify any PENDING history records for this pair against real live candles
                verifyPendingHistorySignals(pair, feed.candles)

                // Enrich via Firebase AI Logic (Gemini)
                val aiResult = aiService.generateSignalExplanation(initialSignal)
                val finalSignal = aiResult.fold(
                    onSuccess = { aiExp ->
                        _session.value = _session.value.copy(aiError = null)
                        initialSignal.copy(explanation = aiExp)
                    },
                    onFailure = { err ->
                        _session.value = _session.value.copy(
                            aiError = err.localizedMessage ?: "AI explanation fallback active."
                        )
                        initialSignal
                    }
                )

                _session.value = _session.value.copy(
                    activeSignal = finalSignal,
                    isEnrichingAi = false,
                    statusStep = "Live Monitoring (${feed.sourceName}) • ${finalSignal.direction.name} ${finalSignal.confidenceScore}%"
                )

                val signalKey = "${finalSignal.pair.symbol}_${finalSignal.timeframe.code}_${finalSignal.direction.name}_${finalSignal.technicals.candlestickPattern}"
                val shouldAnnounce = announceIfChanged && signalKey != lastAnnouncedKey

                if (saveSignal || shouldAnnounce) {
                    firestoreRepo.saveSignal(currentUserId, finalSignal)
                }

                if (shouldAnnounce) {
                    lastAnnouncedKey = signalKey
                    if (voiceSettings.value.enabled) {
                        voiceAssistant.speakUrdu(finalSignal.explanation.urduVoiceScript)
                    }
                }
            },
            onFailure = { err ->
                _session.value = _session.value.copy(
                    isFetchingOnce = false,
                    isEnrichingAi = false,
                    marketError = err.localizedMessage ?: "Live market connection failed.",
                    statusStep = "Feed error — check internet connection"
                )
            }
        )
    }

    private suspend fun verifyPendingHistorySignals(pair: TradingPair, candles: List<com.example.model.Candle>) {
        val state = signalsState.value
        if (state !is UiState.Success) return
        val pendingForPair = state.data.filter {
            it.pair.equals(pair.symbol, ignoreCase = true) && it.outcome == SignalOutcome.PENDING.name
        }
        for (rec in pendingForPair) {
            val verified = TechnicalAnalyzer.verifySignalOutcome(rec, candles) ?: continue
            firestoreRepo.updateSignalOutcome(currentUserId, rec.id, verified.first, verified.second)
        }
    }

    fun verifyAllPendingOutcomesNow() {
        viewModelScope.launch {
            val feed = _session.value.latestFeed ?: return@launch
            verifyPendingHistorySignals(feed.pair, feed.candles)
        }
    }

    fun deleteSignalRecord(signalId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteSignal(currentUserId, signalId)
        }
    }

    fun speakCurrentSignal() {
        val sig = _session.value.activeSignal
        val text = sig?.explanation?.urduVoiceScript
            ?: "بلال صاحب، ابھی کوئی فعال سگنل موجود نہیں ہے۔ براہ کرم START ANALYSIS دبائیں۔"
        voiceAssistant.speakUrdu(text)
    }

    fun explainSlTpInUrdu() {
        val sig = _session.value.activeSignal
        val text = if (sig == null) {
            "بلال صاحب، اسٹاپ لاس اور ٹیک پرافٹ جاننے کے لیے پہلے مارکیٹ تجزیہ شروع کریں۔"
        } else {
            val p = sig.pair
            "بلال صاحب، ${p.symbol} میں انٹری ${p.formatPrice(sig.entryPrice)} پر ہے، اسٹاپ لاس ${p.formatPrice(sig.stopLoss)} پر رکھا گیا ہے تاکہ نقصان محدود رہے، اور ٹیک پرافٹ ${p.formatPrice(sig.takeProfit)} پر ہے۔ رسک اور ریوارڈ تناسب ایک نسبت ${"%.1f".format(sig.riskRewardRatio)} ہے۔"
        }
        voiceAssistant.speakUrdu(text)
    }

    fun speakWhenNotToTradeInUrdu() {
        val text = "بلال صاحب، جب مارکیٹ میں واضح سمت نہ ہو اور سگنل WAIT آئے، یا بڑی خبر آنے والی ہو، یا روزانہ نقصان کی حد پوری ہوجائے، تو ٹریڈ بالکل نہ کریں۔ صبر بہترین حکمت عملی ہے۔"
        voiceAssistant.speakUrdu(text)
    }

    fun stopVoice() {
        voiceAssistant.stop()
    }

    fun updateVoiceSettings(enabled: Boolean, speed: Float, volume: Float) {
        voiceAssistant.applySettings(enabled, speed, volume)
        viewModelScope.launch {
            voicePrefsStore.saveSettings(enabled, speed, volume)
            val current = preferencesState.value
            firestoreRepo.savePreferences(
                currentUserId,
                current.copy(
                    voiceEnabled = enabled,
                    voiceSpeed = speed.toDouble(),
                    voiceVolume = volume.toDouble()
                )
            )
        }
    }

    fun updateAiAndRiskPreferences(
        mode: AnalysisMode,
        minConfidence: Int,
        maxDailyLossUsd: Double,
        autoTradeAuthorized: Boolean
    ) {
        viewModelScope.launch {
            val current = preferencesState.value
            firestoreRepo.savePreferences(
                currentUserId,
                current.copy(
                    analysisMode = mode.name,
                    minConfidenceThreshold = minConfidence.toLong(),
                    maxDailyLossUsd = maxDailyLossUsd,
                    autoTradeAuthorized = autoTradeAuthorized
                )
            )
        }
    }

    fun askUrduQuestion(question: String) {
        val trimmed = question.trim()
        if (trimmed.isBlank() || _isChatStreaming.value) return

        val userMsg = VoiceChatMessage(id = UUID.randomUUID().toString(), isUser = true, text = trimmed)
        _chatMessages.value = _chatMessages.value + userMsg
        _isChatStreaming.value = true
        _streamingReply.value = ""

        viewModelScope.launch {
            val result = aiService.askUrduAssistant(
                question = trimmed,
                chatHistory = geminiHistory.toList(),
                activeSignal = _session.value.activeSignal,
                onStreamChunk = { partial -> _streamingReply.value = partial }
            )

            _isChatStreaming.value = false
            _streamingReply.value = ""

            result.fold(
                onSuccess = { reply ->
                    geminiHistory.add(content("user") { text(trimmed) })
                    geminiHistory.add(content("model") { text(reply) })
                    if (geminiHistory.size > 16) {
                        geminiHistory.removeAt(0)
                        geminiHistory.removeAt(0)
                    }
                    _chatMessages.value = _chatMessages.value + VoiceChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = reply
                    )
                    if (voiceSettings.value.enabled) {
                        voiceAssistant.speakUrdu(reply)
                    }
                },
                onFailure = { err ->
                    _chatMessages.value = _chatMessages.value + VoiceChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = "معذرت بلال صاحب، AI جواب موصول نہیں ہوسکا: ${err.localizedMessage ?: "نیٹ ورک خرابی"}"
                    )
                }
            )
        }
    }

    fun connectBroker(
        brokerType: BrokerType,
        apiToken: String,
        accountId: String,
        environment: String,
        bridgeUrl: String
    ) {
        viewModelScope.launch {
            _session.value = _session.value.copy(isBrokerBusy = true, brokerMessage = null)

            if (brokerType == BrokerType.MT5_BRIDGE) {
                val urlCheck = SecureCredentialVault.validateSecureBridgeUrl(bridgeUrl)
                if (urlCheck.isFailure) {
                    _session.value = _session.value.copy(
                        isBrokerBusy = false,
                        brokerMessage = urlCheck.exceptionOrNull()?.message ?: "Invalid HTTPS bridge URL"
                    )
                    return@launch
                }
            }

            if (brokerType != BrokerType.MARKET_FEED_ONLY && apiToken.isBlank()) {
                _session.value = _session.value.copy(
                    isBrokerBusy = false,
                    brokerMessage = "Please enter your scoped API / OAuth token (never your broker master password)."
                )
                return@launch
            }

            val verifyResult = marketRepo.verifyBrokerConnection(
                brokerType = brokerType,
                apiToken = apiToken,
                accountId = accountId,
                environment = environment,
                bridgeUrl = bridgeUrl
            )

            verifyResult.fold(
                onSuccess = { verified ->
                    if (brokerType == BrokerType.MARKET_FEED_ONLY) {
                        credentialVault.clearUserSecrets(currentUserId)
                    } else {
                        credentialVault.saveSecret(currentUserId, SecureCredentialVault.KEY_BROKER_TOKEN, apiToken.trim())
                        if (accountId.isNotBlank()) {
                            credentialVault.saveSecret(currentUserId, SecureCredentialVault.KEY_BROKER_ACCOUNT_ID, accountId.trim())
                        }
                        if (bridgeUrl.isNotBlank()) {
                            credentialVault.saveSecret(currentUserId, SecureCredentialVault.KEY_BRIDGE_URL, bridgeUrl.trim())
                        }
                    }

                    val hostOnly = if (brokerType == BrokerType.MT5_BRIDGE) {
                        runCatching { java.net.URI(bridgeUrl.trim()).host.orEmpty() }.getOrDefault("")
                    } else if (brokerType == BrokerType.OANDA) {
                        if (environment == "LIVE") "api-fxtrade.oanda.com" else "api-fxpractice.oanda.com"
                    } else if (brokerType == BrokerType.DERIV) {
                        "api.deriv.com"
                    } else ""

                    val saveRes = firestoreRepo.saveBrokerConnection(
                        currentUserId,
                        BrokerConnectionRecord(
                            userId = currentUserId,
                            brokerId = brokerType.id,
                            brokerName = brokerType.displayName,
                            environment = verified.environment,
                            maskedAccountId = verified.maskedAccountId,
                            bridgeEndpointHost = hostOnly,
                            connectionStatus = "CONNECTED",
                            supportedSymbols = verified.supportedSymbols
                        )
                    )

                    _session.value = _session.value.copy(
                        isBrokerBusy = false,
                        brokerMessage = if (saveRes.isSuccess) {
                            "Connected: ${brokerType.displayName} (${verified.balanceSummary})"
                        } else {
                            "Verified broker, but failed to sync metadata: ${saveRes.exceptionOrNull()?.message}"
                        }
                    )
                },
                onFailure = { err ->
                    _session.value = _session.value.copy(
                        isBrokerBusy = false,
                        brokerMessage = err.localizedMessage ?: "Broker verification failed."
                    )
                }
            )
        }
    }

    fun disconnectBroker() {
        viewModelScope.launch {
            _session.value = _session.value.copy(isBrokerBusy = true)
            credentialVault.clearUserSecrets(currentUserId)
            val current = brokerState.value
            val updated = (current ?: BrokerConnectionRecord(userId = currentUserId)).copy(
                connectionStatus = "DISCONNECTED",
                brokerId = BrokerType.MARKET_FEED_ONLY.id,
                brokerName = BrokerType.MARKET_FEED_ONLY.displayName,
                environment = "MARKET_ONLY",
                maskedAccountId = "Disconnected"
            )
            firestoreRepo.saveBrokerConnection(currentUserId, updated)
            _session.value = _session.value.copy(
                isBrokerBusy = false,
                brokerMessage = "Broker account disconnected. Credentials wiped from Android Keystore."
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        analysisJob?.cancel()
        countdownJob?.cancel()
        voiceAssistant.shutdown()
    }

    companion object {
        private const val TAG = "TradingViewModel"
    }
}
