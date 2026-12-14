package com.example.data.ai

import android.util.Log
import com.example.model.ActiveSignalState
import com.example.model.SignalDirection
import com.example.model.SignalExplanation
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiTradingAi"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiTradingAiService {

    private val explanationSchema = Schema.obj(
        properties = mapOf(
            "whySelected" to Schema.string("Clear explanation of why BUY, SELL, or WAIT was selected from these indicators."),
            "supportingIndicators" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 concise bullet strings describing exact supporting indicators."
            ),
            "candlestickPatternAnalysis" to Schema.string("Explanation of the detected candlestick pattern and breakout/reversal."),
            "trendContext" to Schema.string("Current trend and support/resistance structure."),
            "entryRationale" to Schema.string("Where and why the entry level is located."),
            "slRationale" to Schema.string("Why stop loss is placed at that exact price."),
            "tpRationale" to Schema.string("Why take profit is placed at that exact target."),
            "invalidationConditions" to Schema.string("Exact price action or indicator change that invalidates this signal."),
            "urduVoiceScript" to Schema.string(
                "Natural, simple Pakistani Urdu spoken announcement addressing 'بلال صاحب' for a female AI voice assistant. Mention the pair, signal direction (BUY/SELL/WAIT), brief reason, and entry/SL/TP guidance without promising guaranteed profit."
            )
        )
    )

    private fun explanationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = explanationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryExplanationModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = explanationConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are the institutional Forex AI analyst and female Pakistani Urdu assistant inside BILAL AI TRADER. " +
                        "Never fabricate numbers, never guarantee win rates or profits, and always cite the exact price and indicator data provided. " +
                        "Write urduVoiceScript in clean, conversational Pakistani Urdu script (اردو) addressing بلال صاحب politely."
                )
            }
        )
    }

    private val fallbackExplanationModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = explanationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are the institutional Forex AI analyst and female Pakistani Urdu assistant inside BILAL AI TRADER. " +
                        "Never fabricate numbers, never guarantee win rates or profits, and always cite the exact price and indicator data provided. " +
                        "Write urduVoiceScript in clean, conversational Pakistani Urdu script (اردو) addressing بلال صاحب politely."
                )
            }
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = chatConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are a polite, knowledgeable female Pakistani Urdu Forex assistant in BILAL AI TRADER. " +
                        "Always respond in simple, natural Pakistani Urdu script (اردو) addressing the user as بلال صاحب. " +
                        "Explain technical signals, stop loss, take profit, and risk discipline clearly. Never guarantee profits."
                )
            }
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are a polite, knowledgeable female Pakistani Urdu Forex assistant in BILAL AI TRADER. " +
                        "Always respond in simple, natural Pakistani Urdu script (اردو) addressing the user as بلال صاحب. " +
                        "Explain technical signals, stop loss, take profit, and risk discipline clearly. Never guarantee profits."
                )
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateSignalExplanation(signal: ActiveSignalState): Result<SignalExplanation> {
        return try {
            val pair = signal.pair
            val tech = signal.technicals
            val prompt = """
                Analyze this real-time technical snapshot for ${pair.symbol} (${signal.timeframe.label}):
                - Signal Direction: ${signal.direction.name}
                - Analysis Mode: ${signal.analysisMode.label}
                - Confluence Score: ${signal.confidenceScore}% (technical score only, not a guarantee)
                - Current Price: ${pair.formatPrice(signal.currentMarketPrice)}
                - Entry Price: ${pair.formatPrice(signal.entryPrice)}
                - Stop Loss: ${pair.formatPrice(signal.stopLoss)}
                - Take Profit: ${pair.formatPrice(signal.takeProfit)}
                - Risk/Reward Ratio: 1:${"%.2f".format(signal.riskRewardRatio)}
                - Trend: ${tech.trendDirection.name}
                - EMA 20: ${pair.formatPrice(tech.latestEma20)}
                - EMA 50: ${pair.formatPrice(tech.latestEma50)}
                - EMA 200: ${pair.formatPrice(tech.latestEma200)}
                - RSI(14): ${"%.1f".format(tech.latestRsi14)}
                - MACD: ${"%.5f".format(tech.latestMacd)}, Signal: ${"%.5f".format(tech.latestMacdSignal)}, Hist: ${"%.5f".format(tech.latestMacdHist)}
                - ATR(14): ${pair.formatPrice(tech.atr14)} (${tech.volatilityLabel})
                - Support Levels: ${tech.supportLevels.joinToString(", ") { pair.formatPrice(it) }}
                - Resistance Levels: ${tech.resistanceLevels.joinToString(", ") { pair.formatPrice(it) }}
                - Candlestick Pattern: ${tech.candlestickPattern}
                - Structure / Breakout: ${tech.breakoutOrReversal}
                - Quantitative Reason: ${signal.reasonSummary}

                ${if (signal.direction == SignalDirection.WAIT) "For urduVoiceScript, advise بلال صاحب clearly not to trade right now and wait for confirmation." else "For urduVoiceScript, explain clearly why ${signal.direction.name} was generated and mention checking entry, stop loss, and take profit on screen."}
            """.trimIndent()

            val jsonString = runWithFallback(primaryExplanationModel, fallbackExplanationModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { buffer.append(it) }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty explanation."))
            }

            val obj = JSONObject(jsonString)
            val indicatorsArr = obj.getJSONArray("supportingIndicators")
            val indicators = (0 until indicatorsArr.length()).map { indicatorsArr.getString(it) }

            Result.success(
                SignalExplanation(
                    whySelected = obj.getString("whySelected"),
                    supportingIndicators = indicators,
                    candlestickPatternAnalysis = obj.getString("candlestickPatternAnalysis"),
                    trendContext = obj.getString("trendContext"),
                    entryRationale = obj.getString("entryRationale"),
                    slRationale = obj.getString("slRationale"),
                    tpRationale = obj.getString("tpRationale"),
                    invalidationConditions = obj.getString("invalidationConditions"),
                    urduVoiceScript = obj.getString("urduVoiceScript")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini explanation timed out", e)
            Result.failure(IllegalStateException("AI explanation timed out. Quantitative explanation shown."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini explanation failed", e)
            Result.failure(e)
        }
    }

    suspend fun askUrduAssistant(
        question: String,
        chatHistory: List<Content>,
        activeSignal: ActiveSignalState?,
        onStreamChunk: (String) -> Unit
    ): Result<String> {
        return try {
            val contextHeader = if (activeSignal != null) {
                val p = activeSignal.pair
                "Current Market Context -> Pair: ${p.symbol} (${activeSignal.timeframe.code}), " +
                    "Price: ${p.formatPrice(activeSignal.currentMarketPrice)}, " +
                    "Signal: ${activeSignal.direction.name}, Entry: ${p.formatPrice(activeSignal.entryPrice)}, " +
                    "SL: ${p.formatPrice(activeSignal.stopLoss)}, TP: ${p.formatPrice(activeSignal.takeProfit)}, " +
                    "RSI: ${"%.1f".format(activeSignal.technicals.latestRsi14)}, " +
                    "Trend: ${activeSignal.technicals.trendDirection.name}, " +
                    "Pattern: ${activeSignal.technicals.candlestickPattern}."
            } else {
                "No active signal is currently running."
            }

            val fullUserPrompt = "$contextHeader\n\nUser question: $question\n\nAnswer concisely in simple Pakistani Urdu (2-4 sentences) addressing بلال صاحب."

            val reply = runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val chat = model.startChat(history = chatHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(fullUserPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onStreamChunk(buffer.toString())
                    }
                }
                buffer.toString()
            }

            if (reply.isBlank()) {
                Result.failure(IllegalStateException("Empty Urdu AI response."))
            } else {
                Result.success(reply)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Urdu Q&A timed out", e)
            Result.failure(IllegalStateException("AI assistant timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Urdu Q&A failed", e)
            Result.failure(e)
        }
    }
}
