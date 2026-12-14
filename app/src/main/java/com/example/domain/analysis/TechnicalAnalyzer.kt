package com.example.domain.analysis

import com.example.model.ActiveSignalState
import com.example.model.AnalysisMode
import com.example.model.Candle
import com.example.model.MarketFeedResponse
import com.example.model.SignalDirection
import com.example.model.SignalExplanation
import com.example.model.SignalOutcome
import com.example.model.TechnicalSnapshot
import com.example.model.TradingPair
import com.example.model.TradingPairsCatalog
import com.example.model.TradingSignalRecord
import com.example.model.TrendDirection
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

/**
 * Deterministic quantitative technical analysis engine.
 * Computes EMA(20/50/200), RSI(14), MACD(12,26,9), ATR(14), Support/Resistance,
 * Candlestick Patterns, and Breakout/Reversal structures purely from live OHLCV candles.
 */
object TechnicalAnalyzer {

    fun calculateEma(values: List<Double>, period: Int): List<Double?> {
        if (values.isEmpty() || period <= 0) return emptyList()
        val result = MutableList<Double?>(values.size) { null }
        if (values.size < period) {
            // If fewer candles than period (e.g. EMA200 on 140 candles), seed progressive SMA/EMA from available start
            val seedPeriod = min(values.size, max(5, values.size / 3))
            var ema = values.take(seedPeriod).average()
            val k = 2.0 / (period + 1.0)
            result[seedPeriod - 1] = ema
            for (i in seedPeriod until values.size) {
                ema = values[i] * k + ema * (1.0 - k)
                result[i] = ema
            }
            return result
        }
        val k = 2.0 / (period + 1.0)
        var ema = values.take(period).average()
        result[period - 1] = ema
        for (i in period until values.size) {
            ema = values[i] * k + ema * (1.0 - k)
            result[i] = ema
        }
        return result
    }

    fun calculateRsi(closes: List<Double>, period: Int = 14): List<Double?> {
        val result = MutableList<Double?>(closes.size) { null }
        if (closes.size <= period) return result

        var gainSum = 0.0
        var lossSum = 0.0
        for (i in 1..period) {
            val diff = closes[i] - closes[i - 1]
            if (diff > 0) gainSum += diff else lossSum += abs(diff)
        }
        var avgGain = gainSum / period
        var avgLoss = lossSum / period
        result[period] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))

        for (i in (period + 1) until closes.size) {
            val diff = closes[i] - closes[i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) abs(diff) else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
            result[i] = if (avgLoss == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + avgGain / avgLoss))
        }
        return result
    }

    fun calculateMacd(closes: List<Double>): Triple<List<Double?>, List<Double?>, List<Double?>> {
        val ema12 = calculateEma(closes, 12)
        val ema26 = calculateEma(closes, 26)
        val macdLine = MutableList<Double?>(closes.size) { null }
        val nonNullMacd = mutableListOf<Double>()
        val nonNullIndices = mutableListOf<Int>()

        for (i in closes.indices) {
            val fast = ema12.getOrNull(i)
            val slow = ema26.getOrNull(i)
            if (fast != null && slow != null) {
                val m = fast - slow
                macdLine[i] = m
                nonNullMacd.add(m)
                nonNullIndices.add(i)
            }
        }

        val signalLine = MutableList<Double?>(closes.size) { null }
        val histogram = MutableList<Double?>(closes.size) { null }
        if (nonNullMacd.size >= 9) {
            val sigRaw = calculateEma(nonNullMacd, 9)
            for (j in sigRaw.indices) {
                val idx = nonNullIndices[j]
                val s = sigRaw[j]
                if (s != null) {
                    signalLine[idx] = s
                    histogram[idx] = macdLine[idx]!! - s
                }
            }
        }
        return Triple(macdLine, signalLine, histogram)
    }

    fun calculateAtr(candles: List<Candle>, period: Int = 14): Double {
        if (candles.size < 2) return 0.0
        val trs = ArrayList<Double>(candles.size - 1)
        for (i in 1 until candles.size) {
            val c = candles[i]
            val prevClose = candles[i - 1].close
            val tr = max(c.high - c.low, max(abs(c.high - prevClose), abs(c.low - prevClose)))
            trs.add(tr)
        }
        if (trs.size < period) return trs.average()
        var atr = trs.take(period).average()
        for (i in period until trs.size) {
            atr = (atr * (period - 1) + trs[i]) / period
        }
        return atr
    }

    fun detectSupportResistance(candles: List<Candle>, currentPrice: Double): Pair<List<Double>, List<Double>> {
        if (candles.size < 10) return emptyList<Double>() to emptyList()
        val swingLows = mutableListOf<Double>()
        val swingHighs = mutableListOf<Double>()
        val window = 3
        for (i in window until (candles.size - window)) {
            val c = candles[i]
            val isLow = ((i - window)..(i + window)).all { candles[it].low >= c.low }
            val isHigh = ((i - window)..(i + window)).all { candles[it].high <= c.high }
            if (isLow) swingLows.add(c.low)
            if (isHigh) swingHighs.add(c.high)
        }

        val supports = swingLows
            .filter { it < currentPrice }
            .sortedDescending()
            .distinctClustered(currentPrice * 0.0015)
            .take(2)
            .ifEmpty { listOf(candles.takeLast(25).minOf { it.low }) }

        val resistances = swingHighs
            .filter { it > currentPrice }
            .sorted()
            .distinctClustered(currentPrice * 0.0015)
            .take(2)
            .ifEmpty { listOf(candles.takeLast(25).maxOf { it.high }) }

        return supports to resistances
    }

    private fun List<Double>.distinctClustered(tolerance: Double): List<Double> {
        val out = mutableListOf<Double>()
        for (level in this) {
            if (out.none { abs(it - level) <= tolerance }) {
                out.add(level)
            }
        }
        return out
    }

    fun detectCandlestickPattern(candles: List<Candle>): String {
        if (candles.size < 3) return "Neutral Price Action"
        val prev2 = candles[candles.size - 3]
        val prev = candles[candles.size - 2]
        val curr = candles[candles.size - 1]

        val currBody = abs(curr.close - curr.open)
        val currRange = max(curr.high - curr.low, 1e-9)
        val prevBody = abs(prev.close - prev.open)
        val upperWick = curr.high - max(curr.open, curr.close)
        val lowerWick = min(curr.open, curr.close) - curr.low

        val currBull = curr.close > curr.open
        val currBear = curr.close < curr.open
        val prevBull = prev.close > prev.open
        val prevBear = prev.close < prev.open

        return when {
            currBull && prevBear && curr.close >= prev.open && curr.open <= prev.close && currBody > prevBody ->
                "Bullish Engulfing"
            currBear && prevBull && curr.open >= prev.close && curr.close <= prev.open && currBody > prevBody ->
                "Bearish Engulfing"
            prev2.close < prev2.open && abs(prev.close - prev.open) < abs(prev2.close - prev2.open) * 0.35 &&
                currBull && curr.close > (prev2.open + prev2.close) / 2.0 ->
                "Morning Star Reversal"
            prev2.close > prev2.open && abs(prev.close - prev.open) < abs(prev2.close - prev2.open) * 0.35 &&
                currBear && curr.close < (prev2.open + prev2.close) / 2.0 ->
                "Evening Star Reversal"
            lowerWick >= currBody * 2.2 && upperWick <= currRange * 0.2 ->
                "Bullish Hammer / Pin Bar"
            upperWick >= currBody * 2.2 && lowerWick <= currRange * 0.2 ->
                "Bearish Shooting Star"
            currBody <= currRange * 0.12 ->
                "Indecision Doji"
            currBull && currBody >= currRange * 0.65 ->
                "Strong Bullish Marubozu"
            currBear && currBody >= currRange * 0.65 ->
                "Strong Bearish Marubozu"
            else -> "Consolidation Bar"
        }
    }

    fun analyze(
        feed: MarketFeedResponse,
        mode: AnalysisMode,
        minConfidenceThreshold: Int
    ): ActiveSignalState {
        val candles = feed.candles
        val closes = candles.map { it.close }
        val price = feed.latestPrice

        val ema20Series = calculateEma(closes, 20)
        val ema50Series = calculateEma(closes, 50)
        val ema200Series = calculateEma(closes, 200)
        val rsiSeries = calculateRsi(closes, 14)
        val (macdSeries, signalSeries, histSeries) = calculateMacd(closes)
        val atr14 = calculateAtr(candles, 14).coerceAtLeast(price * 0.0005)

        val ema20 = ema20Series.lastOrNull() ?: price
        val ema50 = ema50Series.lastOrNull() ?: price
        val ema200 = ema200Series.lastOrNull() ?: price
        val rsi = rsiSeries.lastOrNull() ?: 50.0
        val prevRsi = rsiSeries.getOrNull(rsiSeries.size - 2) ?: rsi
        val macd = macdSeries.lastOrNull() ?: 0.0
        val macdSig = signalSeries.lastOrNull() ?: 0.0
        val macdHist = histSeries.lastOrNull() ?: 0.0
        val prevMacdHist = histSeries.getOrNull(histSeries.size - 2) ?: macdHist

        val (supports, resistances) = detectSupportResistance(candles, price)
        val nearestSupport = supports.firstOrNull() ?: (price - atr14 * 1.5)
        val nearestResistance = resistances.firstOrNull() ?: (price + atr14 * 1.5)

        val pattern = detectCandlestickPattern(candles)
        val atrPct = (atr14 / price) * 100.0
        val volatilityLabel = when {
            atrPct >= 0.45 -> "High Volatility"
            atrPct >= 0.18 -> "Moderate Volatility"
            else -> "Low Volatility"
        }

        val trend = when {
            price > ema20 && ema20 > ema50 -> TrendDirection.BULLISH
            price < ema20 && ema20 < ema50 -> TrendDirection.BEARISH
            else -> TrendDirection.SIDEWAYS
        }

        // Breakout / Reversal detection
        val recentHigh = candles.dropLast(1).takeLast(20).maxOf { it.high }
        val recentLow = candles.dropLast(1).takeLast(20).minOf { it.low }
        val breakoutOrReversal = when {
            price > recentHigh && macdHist > 0 -> "Bullish Resistance Breakout"
            price < recentLow && macdHist < 0 -> "Bearish Support Breakdown"
            rsi < 35.0 && rsi > prevRsi && ("Bullish" in pattern || "Hammer" in pattern || "Morning" in pattern) ->
                "Oversold Bullish Reversal"
            rsi > 65.0 && rsi < prevRsi && ("Bearish" in pattern || "Shooting" in pattern || "Evening" in pattern) ->
                "Overbought Bearish Reversal"
            ema20 > ema50 && (ema20Series.getOrNull(ema20Series.size - 3) ?: ema20) <= (ema50Series.getOrNull(ema50Series.size - 3) ?: ema50) ->
                "EMA 20/50 Bullish Cross"
            ema20 < ema50 && (ema20Series.getOrNull(ema20Series.size - 3) ?: ema20) >= (ema50Series.getOrNull(ema50Series.size - 3) ?: ema50) ->
                "EMA 20/50 Bearish Cross"
            else -> "Range Structure / Continuation"
        }

        // Weighted confluence scoring (0-100)
        var bullPoints = 0
        var bearPoints = 0
        val bullReasons = mutableListOf<String>()
        val bearReasons = mutableListOf<String>()

        // 1. EMA Alignment (up to 30 pts)
        if (price > ema20 && ema20 > ema50) {
            bullPoints += 22
            bullReasons.add("Price above EMA 20 & EMA 50")
            if (price > ema200) {
                bullPoints += 8
                bullReasons.add("Above EMA 200 macro uptrend")
            }
        } else if (price < ema20 && ema20 < ema50) {
            bearPoints += 22
            bearReasons.add("Price below EMA 20 & EMA 50")
            if (price < ema200) {
                bearPoints += 8
                bearReasons.add("Below EMA 200 macro downtrend")
            }
        } else {
            if (price > ema200) bullPoints += 6 else bearPoints += 6
        }

        // 2. RSI Momentum (up to 22 pts)
        when {
            rsi in 50.0..72.0 && rsi >= prevRsi -> {
                bullPoints += 20
                bullReasons.add("RSI(14) bullish momentum at ${"%.1f".format(rsi)}")
            }
            rsi in 72.0..100.0 && rsi >= prevRsi -> {
                bullPoints += 14
                bullReasons.add("RSI(14) strong uptrend (${"%.1f".format(rsi)})")
            }
            rsi < 35.0 && rsi > prevRsi -> {
                bullPoints += 22
                bullReasons.add("RSI(14) oversold bounce from ${"%.1f".format(rsi)}")
            }
            rsi in 28.0..50.0 && rsi <= prevRsi -> {
                bearPoints += 20
                bearReasons.add("RSI(14) bearish momentum at ${"%.1f".format(rsi)}")
            }
            rsi in 0.0..28.0 && rsi <= prevRsi -> {
                bearPoints += 14
                bearReasons.add("RSI(14) strong downtrend (${"%.1f".format(rsi)})")
            }
            rsi > 65.0 && rsi < prevRsi -> {
                bearPoints += 22
                bearReasons.add("RSI(14) overbought rejection from ${"%.1f".format(rsi)}")
            }
        }

        // 3. MACD (up to 22 pts)
        when {
            macd > macdSig && macdHist > 0 -> {
                bullPoints += if (macdHist > prevMacdHist) 22 else 16
                bullReasons.add("MACD above signal line (+histogram)")
            }
            macd < macdSig && macdHist < 0 -> {
                bearPoints += if (macdHist < prevMacdHist) 22 else 16
                bearReasons.add("MACD below signal line (-histogram)")
            }
        }

        // 4. Candlestick Pattern (up to 14 pts)
        if ("Bullish" in pattern || "Hammer" in pattern || "Morning" in pattern) {
            bullPoints += 14
            bullReasons.add("Pattern: $pattern")
        } else if ("Bearish" in pattern || "Shooting" in pattern || "Evening" in pattern) {
            bearPoints += 14
            bearReasons.add("Pattern: $pattern")
        }

        // 5. Breakout / Support-Resistance Proximity (up to 12 pts)
        if ("Bullish" in breakoutOrReversal || abs(price - nearestSupport) <= atr14 * 0.9) {
            bullPoints += 12
            bullReasons.add(if ("Bullish" in breakoutOrReversal) breakoutOrReversal else "Near key Support ${feed.pair.formatPrice(nearestSupport)}")
        } else if ("Bearish" in breakoutOrReversal || abs(price - nearestResistance) <= atr14 * 0.9) {
            bearPoints += 12
            bearReasons.add(if ("Bearish" in breakoutOrReversal) breakoutOrReversal else "Near key Resistance ${feed.pair.formatPrice(nearestResistance)}")
        }

        // Determine raw direction and mode filter
        val dominantDiff = abs(bullPoints - bearPoints)
        val rawConfidence = max(bullPoints, bearPoints).coerceIn(15, 94)

        val effectiveThreshold = minConfidenceThreshold.coerceIn(30, 95)
        val macroAlignedBuy = price > ema200
        val macroAlignedSell = price < ema200

        val direction = when {
            dominantDiff < 14 -> SignalDirection.WAIT
            rawConfidence < effectiveThreshold -> SignalDirection.WAIT
            mode == AnalysisMode.CONSERVATIVE && bullPoints > bearPoints && !macroAlignedBuy -> SignalDirection.WAIT
            mode == AnalysisMode.CONSERVATIVE && bearPoints > bullPoints && !macroAlignedSell -> SignalDirection.WAIT
            atrPct < 0.02 -> SignalDirection.WAIT // Extremely dead/flat market
            bullPoints > bearPoints -> SignalDirection.BUY
            else -> SignalDirection.SELL
        }

        // Calculate realistic SL & TP anchored to ATR + S/R
        val entryPrice = price
        val slDistance = max(atr14 * 1.4, price * 0.0012)
        val tpDistance = slDistance * 2.1

        val (stopLoss, takeProfit) = when (direction) {
            SignalDirection.BUY -> {
                val sl = min(nearestSupport - atr14 * 0.3, entryPrice - slDistance)
                    .coerceAtLeast(entryPrice - atr14 * 2.5)
                val risk = (entryPrice - sl).coerceAtLeast(atr14 * 0.8)
                val tp = max(nearestResistance, entryPrice + risk * 2.0)
                sl to tp
            }
            SignalDirection.SELL -> {
                val sl = max(nearestResistance + atr14 * 0.3, entryPrice + slDistance)
                    .coerceAtMost(entryPrice + atr14 * 2.5)
                val risk = (sl - entryPrice).coerceAtLeast(atr14 * 0.8)
                val tp = min(nearestSupport, entryPrice - risk * 2.0)
                sl to tp
            }
            SignalDirection.WAIT -> {
                (entryPrice - slDistance) to (entryPrice + tpDistance)
            }
        }

        val risk = abs(entryPrice - stopLoss).coerceAtLeast(1e-9)
        val reward = abs(takeProfit - entryPrice)
        val rrRatio = round((reward / risk) * 100.0) / 100.0

        val reasonSummary = when (direction) {
            SignalDirection.BUY -> bullReasons.take(3).joinToString(" • ").ifBlank { "Bullish multi-indicator confluence." }
            SignalDirection.SELL -> bearReasons.take(3).joinToString(" • ").ifBlank { "Bearish multi-indicator confluence." }
            SignalDirection.WAIT -> "Mixed momentum (${bullPoints}B / ${bearPoints}S) below ${effectiveThreshold}% threshold. Waiting for clearer confirmation."
        }

        val technicals = TechnicalSnapshot(
            ema20Series = ema20Series,
            ema50Series = ema50Series,
            ema200Series = ema200Series,
            rsi14Series = rsiSeries,
            macdLineSeries = macdSeries,
            macdSignalSeries = signalSeries,
            macdHistogramSeries = histSeries,
            latestEma20 = ema20,
            latestEma50 = ema50,
            latestEma200 = ema200,
            latestRsi14 = rsi,
            latestMacd = macd,
            latestMacdSignal = macdSig,
            latestMacdHist = macdHist,
            atr14 = atr14,
            volatilityLabel = volatilityLabel,
            supportLevels = supports,
            resistanceLevels = resistances,
            candlestickPattern = pattern,
            breakoutOrReversal = breakoutOrReversal,
            trendDirection = trend
        )

        val defaultExplanation = buildDeterministicExplanation(
            pair = feed.pair,
            timeframeCode = feed.timeframe.code,
            direction = direction,
            entry = entryPrice,
            sl = stopLoss,
            tp = takeProfit,
            rr = rrRatio,
            confidence = rawConfidence,
            technicals = technicals,
            reasons = if (direction == SignalDirection.BUY) bullReasons else if (direction == SignalDirection.SELL) bearReasons else listOf(reasonSummary)
        )

        return ActiveSignalState(
            pair = feed.pair,
            timeframe = feed.timeframe,
            direction = direction,
            currentMarketPrice = price,
            entryPrice = entryPrice,
            stopLoss = stopLoss,
            takeProfit = takeProfit,
            riskRewardRatio = rrRatio,
            confidenceScore = rawConfidence,
            analysisMode = mode,
            generatedAtMillis = System.currentTimeMillis(),
            feedSource = feed.sourceName,
            reasonSummary = reasonSummary,
            technicals = technicals,
            explanation = defaultExplanation
        )
    }

    private fun buildDeterministicExplanation(
        pair: TradingPair,
        timeframeCode: String,
        direction: SignalDirection,
        entry: Double,
        sl: Double,
        tp: Double,
        rr: Double,
        confidence: Int,
        technicals: TechnicalSnapshot,
        reasons: List<String>
    ): SignalExplanation {
        val entryStr = pair.formatPrice(entry)
        val slStr = pair.formatPrice(sl)
        val tpStr = pair.formatPrice(tp)
        val supStr = technicals.supportLevels.firstOrNull()?.let { pair.formatPrice(it) } ?: slStr
        val resStr = technicals.resistanceLevels.firstOrNull()?.let { pair.formatPrice(it) } ?: tpStr

        val urduScript = when (direction) {
            SignalDirection.BUY ->
                "بلال صاحب، ${pair.symbol} کے ${timeframeCode} چارٹ کا تجزیہ مکمل ہوگیا ہے۔ اس وقت خریداری کا امکان نظر آرہا ہے اور ہمارا سگنل BUY ہے۔ انٹری $entryStr، اسٹاپ لاس $slStr اور ٹیک پرافٹ $tpStr اسکرین پر دیکھیں۔"
            SignalDirection.SELL ->
                "بلال صاحب، ${pair.symbol} کے ${timeframeCode} چارٹ میں مارکیٹ نیچے جانے کے اشارے دے رہی ہے۔ اس وقت ہمارا سگنل SELL ہے۔ فروخت کی ممکنہ انٹری $entryStr، اسٹاپ لاس $slStr اور ٹیک پرافٹ $tpStr اسکرین پر موجود ہیں۔"
            SignalDirection.WAIT ->
                "بلال صاحب، ${pair.symbol} میں ابھی مارکیٹ کی واضح سمت نہیں ہے۔ فی الحال کوئی ٹریڈ نہ کریں۔ مزید تصدیق کا انتظار کرتے ہیں۔"
        }

        val whySelected = when (direction) {
            SignalDirection.BUY -> "BUY triggered with $confidence% technical confluence on $timeframeCode: ${reasons.joinToString(", ")}."
            SignalDirection.SELL -> "SELL triggered with $confidence% technical confluence on $timeframeCode: ${reasons.joinToString(", ")}."
            SignalDirection.WAIT -> "WAIT issued because indicator confluence ($confidence%) did not pass directional threshold or trend filter."
        }

        val indicatorsList = listOf(
            "RSI(14): ${"%.1f".format(technicals.latestRsi14)}",
            "MACD: ${"%.5f".format(technicals.latestMacd)} vs Sig ${"%.5f".format(technicals.latestMacdSignal)}",
            "EMA 20: ${pair.formatPrice(technicals.latestEma20)} | EMA 50: ${pair.formatPrice(technicals.latestEma50)}",
            "EMA 200: ${pair.formatPrice(technicals.latestEma200)} | ${technicals.volatilityLabel}"
        )

        return SignalExplanation(
            whySelected = whySelected,
            supportingIndicators = indicatorsList,
            candlestickPatternAnalysis = "${technicals.candlestickPattern} (${technicals.breakoutOrReversal})",
            trendContext = "${technicals.trendDirection.name} trend on $timeframeCode with Support at $supStr and Resistance at $resStr.",
            entryRationale = "Entry reference at current market close ($entryStr).",
            slRationale = "Stop Loss placed at $slStr using ATR(14) volatility buffer beyond structure.",
            tpRationale = "Take Profit targeted at $tpStr yielding 1:${"%.2f".format(rr)} Risk/Reward.",
            invalidationConditions = if (direction == SignalDirection.BUY) {
                "A decisive $timeframeCode candle close below $slStr invalidates this bullish setup."
            } else if (direction == SignalDirection.SELL) {
                "A decisive $timeframeCode candle close above $slStr invalidates this bearish setup."
            } else {
                "Wait for a clean breakout above $resStr or breakdown below $supStr with MACD confirmation."
            },
            urduVoiceScript = urduScript
        )
    }

    /**
     * Evaluates a PENDING Firestore signal against subsequent real candles.
     * Returns updated (SignalOutcome, pnlPips) if TP or SL was verifiably touched, else null.
     */
    fun verifySignalOutcome(record: TradingSignalRecord, candles: List<Candle>): Pair<SignalOutcome, Double>? {
        if (record.outcome != SignalOutcome.PENDING.name) return null
        if (record.direction == SignalDirection.WAIT.name) {
            return SignalOutcome.NO_TRADE to 0.0
        }
        val signalSec = record.createdAt?.seconds ?: return null
        val subsequent = candles.filter { it.timestampSec > signalSec }
        if (subsequent.isEmpty()) return null

        val pair = TradingPairsCatalog.findBySymbol(record.pair)
        val isBuy = record.direction == SignalDirection.BUY.name

        for (c in subsequent) {
            if (isBuy) {
                if (c.low <= record.stopLoss) {
                    val pips = pair.toPips(record.stopLoss - record.entryPrice)
                    return SignalOutcome.SL_HIT to (round(pips * 10.0) / 10.0)
                }
                if (c.high >= record.takeProfit) {
                    val pips = pair.toPips(record.takeProfit - record.entryPrice)
                    return SignalOutcome.TP_HIT to (round(pips * 10.0) / 10.0)
                }
            } else {
                if (c.high >= record.stopLoss) {
                    val pips = pair.toPips(record.entryPrice - record.stopLoss)
                    return SignalOutcome.SL_HIT to (round(pips * 10.0) / 10.0)
                }
                if (c.low <= record.takeProfit) {
                    val pips = pair.toPips(record.entryPrice - record.takeProfit)
                    return SignalOutcome.TP_HIT to (round(pips * 10.0) / 10.0)
                }
            }
        }
        return null
    }
}
