package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.abs

enum class PairCategory { METALS, FOREX, CRYPTO }

data class TradingPair(
    val symbol: String,
    val displayName: String,
    val category: PairCategory,
    val yahooTicker: String,
    val oandaInstrument: String,
    val coinbaseProduct: String? = null,
    val pipSize: Double,
    val decimals: Int,
    val isBrokerExtra: Boolean = false
) {
    fun formatPrice(value: Double): String {
        return String.format(Locale.US, "%.${decimals}f", value)
    }

    fun toPips(priceDelta: Double): Double {
        return priceDelta / pipSize
    }
}

object TradingPairsCatalog {
    val corePairs: List<TradingPair> = listOf(
        TradingPair("XAU/USD", "Gold Spot", PairCategory.METALS, "GC=F", "XAU_USD", null, 0.10, 2),
        TradingPair("EUR/USD", "Euro / US Dollar", PairCategory.FOREX, "EURUSD=X", "EUR_USD", null, 0.0001, 5),
        TradingPair("GBP/USD", "Pound / US Dollar", PairCategory.FOREX, "GBPUSD=X", "GBP_USD", null, 0.0001, 5),
        TradingPair("USD/JPY", "US Dollar / Yen", PairCategory.FOREX, "USDJPY=X", "USD_JPY", null, 0.01, 3),
        TradingPair("AUD/USD", "Aussie / US Dollar", PairCategory.FOREX, "AUDUSD=X", "AUD_USD", null, 0.0001, 5),
        TradingPair("USD/CAD", "US Dollar / Loonie", PairCategory.FOREX, "USDCAD=X", "USD_CAD", null, 0.0001, 5),
        TradingPair("NZD/USD", "Kiwi / US Dollar", PairCategory.FOREX, "NZDUSD=X", "NZD_USD", null, 0.0001, 5),
        TradingPair("BTC/USD", "Bitcoin / US Dollar", PairCategory.CRYPTO, "BTC-USD", "BTC_USD", "BTC-USD", 1.0, 2)
    )

    val brokerExtraPairs: List<TradingPair> = listOf(
        TradingPair("EUR/GBP", "Euro / British Pound", PairCategory.FOREX, "EURGBP=X", "EUR_GBP", null, 0.0001, 5, isBrokerExtra = true),
        TradingPair("USD/CHF", "US Dollar / Swiss Franc", PairCategory.FOREX, "USDCHF=X", "USD_CHF", null, 0.0001, 5, isBrokerExtra = true),
        TradingPair("EUR/JPY", "Euro / Japanese Yen", PairCategory.FOREX, "EURJPY=X", "EUR_JPY", null, 0.01, 3, isBrokerExtra = true),
        TradingPair("GBP/JPY", "Pound / Japanese Yen", PairCategory.FOREX, "GBPJPY=X", "GBP_JPY", null, 0.01, 3, isBrokerExtra = true),
        TradingPair("XAG/USD", "Silver Spot", PairCategory.METALS, "SI=F", "XAG_USD", null, 0.01, 3, isBrokerExtra = true),
        TradingPair("ETH/USD", "Ethereum / US Dollar", PairCategory.CRYPTO, "ETH-USD", "ETH_USD", "ETH-USD", 0.1, 2, isBrokerExtra = true)
    )

    fun findBySymbol(symbol: String): TradingPair {
        return (corePairs + brokerExtraPairs).firstOrNull { it.symbol.equals(symbol, ignoreCase = true) }
            ?: corePairs.first()
    }
}

enum class Timeframe(
    val code: String,
    val label: String,
    val yahooInterval: String,
    val yahooRange: String,
    val oandaGranularity: String,
    val coinbaseGranularitySec: Int,
    val needs4hAggregation: Boolean = false
) {
    ONE_MIN("1m", "1 Min", "1m", "1d", "M1", 60),
    FIVE_MIN("5m", "5 Min", "5m", "5d", "M5", 300),
    FIFTEEN_MIN("15m", "15 Min", "15m", "5d", "M15", 900),
    THIRTY_MIN("30m", "30 Min", "30m", "1mo", "M30", 1800),
    ONE_HOUR("1h", "1 Hour", "60m", "1mo", "H1", 3600),
    FOUR_HOURS("4h", "4 Hours", "60m", "3mo", "H4", 3600, needs4hAggregation = true),
    DAILY("1d", "Daily", "1d", "1y", "D", 86400);

    companion object {
        fun fromCode(code: String): Timeframe =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FIFTEEN_MIN
    }
}

enum class AnalysisDurationOption(val label: String, val durationMinutes: Int) {
    FIVE_MIN("5 Min", 5),
    FIFTEEN_MIN("15 Min", 15),
    THIRTY_MIN("30 Min", 30),
    ONE_HOUR("1 Hour", 60),
    FOUR_HOURS("4 Hours", 240),
    CONTINUOUS("Continuous", 0)
}

enum class SignalDirection {
    BUY, SELL, WAIT;

    companion object {
        fun safeParse(raw: String): SignalDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WAIT
    }
}

enum class AnalysisMode(val label: String, val defaultThreshold: Int, val description: String) {
    CONSERVATIVE("Conservative", 75, "Requires strict EMA 200 trend alignment + multi-indicator confluence."),
    BALANCED("Balanced", 65, "Standard institutional confluence across momentum, trend, and S/R."),
    ADVANCED("Advanced", 55, "High-sensitivity breakout, divergence, and candlestick reversal detection.");

    companion object {
        fun safeParse(raw: String): AnalysisMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

enum class TrendDirection {
    BULLISH, BEARISH, SIDEWAYS;

    companion object {
        fun safeParse(raw: String): TrendDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SIDEWAYS
    }
}

enum class SignalOutcome {
    PENDING, TP_HIT, SL_HIT, NO_TRADE, EXPIRED;

    companion object {
        fun safeParse(raw: String): SignalOutcome =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class BrokerType(
    val id: String,
    val displayName: String,
    val authMethodLabel: String,
    val subtitle: String
) {
    MARKET_FEED_ONLY(
        "MARKET_FEED_ONLY",
        "Live Public Feed (No Broker)",
        "Zero-Credential Live Market Data",
        "Real-time spot & candle analysis without connecting a trading account."
    ),
    OANDA(
        "OANDA",
        "OANDA v20 (Official REST API)",
        "Scoped Personal Access Token",
        "Official encrypted REST v20 integration for Practice & Live accounts."
    ),
    DERIV(
        "DERIV",
        "Deriv (OAuth / API Token)",
        "Scoped Read-Only / Trade API Token",
        "Official Deriv API integration with instant account status verification."
    ),
    MT5_BRIDGE(
        "MT5_BRIDGE",
        "MetaTrader 5 (Secure HTTPS Bridge)",
        "Encrypted Bridge Bearer Token",
        "Connects to your authorized MT5 HTTPS gateway. Never asks for MT5 master password."
    );

    companion object {
        fun safeParse(raw: String): BrokerType =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: MARKET_FEED_ONLY
    }
}

data class Candle(
    val timestampSec: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double = 0.0
)

data class MarketFeedResponse(
    val pair: TradingPair,
    val timeframe: Timeframe,
    val candles: List<Candle>,
    val latestPrice: Double,
    val previousClose: Double,
    val sourceName: String,
    val fetchedAtMillis: Long,
    val marketNote: String? = null
) {
    val changePercent: Double
        get() = if (previousClose > 0.0) ((latestPrice - previousClose) / previousClose) * 100.0 else 0.0
}

data class TechnicalSnapshot(
    val ema20Series: List<Double?>,
    val ema50Series: List<Double?>,
    val ema200Series: List<Double?>,
    val rsi14Series: List<Double?>,
    val macdLineSeries: List<Double?>,
    val macdSignalSeries: List<Double?>,
    val macdHistogramSeries: List<Double?>,
    val latestEma20: Double,
    val latestEma50: Double,
    val latestEma200: Double,
    val latestRsi14: Double,
    val latestMacd: Double,
    val latestMacdSignal: Double,
    val latestMacdHist: Double,
    val atr14: Double,
    val volatilityLabel: String,
    val supportLevels: List<Double>,
    val resistanceLevels: List<Double>,
    val candlestickPattern: String,
    val breakoutOrReversal: String,
    val trendDirection: TrendDirection
)

data class SignalExplanation(
    val whySelected: String,
    val supportingIndicators: List<String>,
    val candlestickPatternAnalysis: String,
    val trendContext: String,
    val entryRationale: String,
    val slRationale: String,
    val tpRationale: String,
    val invalidationConditions: String,
    val urduVoiceScript: String
)

data class ActiveSignalState(
    val pair: TradingPair,
    val timeframe: Timeframe,
    val direction: SignalDirection,
    val currentMarketPrice: Double,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit: Double,
    val riskRewardRatio: Double,
    val confidenceScore: Int,
    val analysisMode: AnalysisMode,
    val generatedAtMillis: Long,
    val feedSource: String,
    val reasonSummary: String,
    val technicals: TechnicalSnapshot,
    val explanation: SignalExplanation
)

data class VoiceChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

// --- FIRESTORE DATA MODELS (1:1 parity with firestore.rules & firebase-blueprint.json) ---

@Keep
@IgnoreExtraProperties
data class TradingSignalRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pair: String = "",
    val timeframe: String = "",
    val direction: String = "WAIT",
    val marketPrice: Double = 0.0,
    val entryPrice: Double = 0.0,
    val stopLoss: Double = 0.0,
    val takeProfit: Double = 0.0,
    val riskRewardRatio: Double = 0.0,
    val confidenceScore: Long = 0L,
    val analysisMode: String = "BALANCED",
    val candlestickPattern: String = "Neutral",
    val trendDirection: String = "SIDEWAYS",
    val reasonSummary: String = "",
    val urduSummary: String = "",
    val whySelected: String = "",
    val supportingIndicators: List<String> = emptyList(),
    val entryRationale: String = "",
    val slRationale: String = "",
    val tpRationale: String = "",
    val invalidationConditions: String = "",
    val outcome: String = "PENDING",
    val verifiedPnlPips: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BrokerConnectionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brokerId: String = "MARKET_FEED_ONLY",
    val brokerName: String = "Live Public Feed",
    val environment: String = "MARKET_ONLY",
    val maskedAccountId: String = "Public",
    val bridgeEndpointHost: String = "",
    val connectionStatus: String = "CONNECTED",
    val supportedSymbols: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TradingPreferencesRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val analysisMode: String = "BALANCED",
    val minConfidenceThreshold: Long = 65L,
    val maxDailyLossUsd: Double = 250.0,
    val autoTradeAuthorized: Boolean = false,
    val voiceEnabled: Boolean = true,
    val voiceSpeed: Double = 1.0,
    val voiceVolume: Double = 1.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SignalStatistics(
    val totalSignals: Int = 0,
    val buyCount: Int = 0,
    val sellCount: Int = 0,
    val waitCount: Int = 0,
    val verifiedResolvedCount: Int = 0,
    val tpHitCount: Int = 0,
    val slHitCount: Int = 0,
    val verifiedAccuracyPercent: Double? = null,
    val netVerifiedPips: Double = 0.0
) {
    companion object {
        fun compute(records: List<TradingSignalRecord>): SignalStatistics {
            val buy = records.count { it.direction == "BUY" }
            val sell = records.count { it.direction == "SELL" }
            val wait = records.count { it.direction == "WAIT" }
            val tpHit = records.count { it.outcome == "TP_HIT" }
            val slHit = records.count { it.outcome == "SL_HIT" }
            val resolved = tpHit + slHit
            val accuracy = if (resolved > 0) (tpHit.toDouble() / resolved.toDouble()) * 100.0 else null
            val netPips = records
                .filter { it.outcome == "TP_HIT" || it.outcome == "SL_HIT" }
                .sumOf { it.verifiedPnlPips }
            return SignalStatistics(
                totalSignals = records.size,
                buyCount = buy,
                sellCount = sell,
                waitCount = wait,
                verifiedResolvedCount = resolved,
                tpHitCount = tpHit,
                slHitCount = slHit,
                verifiedAccuracyPercent = accuracy,
                netVerifiedPips = (abs(netPips * 10.0).let { kotlin.math.round(netPips * 10.0) / 10.0 })
            )
        }
    }
}
