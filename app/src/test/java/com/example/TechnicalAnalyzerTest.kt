package com.example

import com.example.domain.analysis.TechnicalAnalyzer
import com.example.model.AnalysisMode
import com.example.model.Candle
import com.example.model.MarketFeedResponse
import com.example.model.SignalDirection
import com.example.model.SignalOutcome
import com.example.model.Timeframe
import com.example.model.TradingPair
import com.example.model.TradingPairsCatalog
import com.example.model.TradingSignalRecord
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TechnicalAnalyzerTest {

    private fun buildTrendingCandles(
        count: Int,
        startPrice: Double,
        stepPerCandle: Double
    ): List<Candle> {
        var price = startPrice
        return (0 until count).map { i ->
            val delta = if (i % 3 == 1 && i < count - 2) -stepPerCandle * 0.65 else stepPerCandle * 1.1
            val open = price
            val close = price + delta
            val high = maxOf(open, close) + kotlin.math.abs(stepPerCandle) * 0.5
            val low = minOf(open, close) - kotlin.math.abs(stepPerCandle) * 0.3
            price = close
            Candle(
                timestampSec = 1700000000L + i * 900L,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = 1200.0 + i * 10
            )
        }
    }

    @Test
    fun bullishUptrendProducesBuySignalWithValidSlAndTp() {
        val pair = TradingPairsCatalog.findBySymbol("EUR/USD")
        val candles = buildTrendingCandles(count = 80, startPrice = 1.07500, stepPerCandle = 0.00035)
        val feed = MarketFeedResponse(
            pair = pair,
            timeframe = Timeframe.FIFTEEN_MIN,
            candles = candles,
            latestPrice = candles.last().close,
            previousClose = candles.first().open,
            sourceName = "UnitTest",
            fetchedAtMillis = System.currentTimeMillis()
        )

        val result = TechnicalAnalyzer.analyze(feed, AnalysisMode.BALANCED, minConfidenceThreshold = 55)
        assertEquals(SignalDirection.BUY, result.direction)
        assertTrue(result.stopLoss < result.entryPrice)
        assertTrue(result.takeProfit > result.entryPrice)
        assertTrue(result.riskRewardRatio >= 1.5)
        assertTrue(result.technicals.latestEma20 > result.technicals.latestEma50)
    }

    @Test
    fun bearishDowntrendProducesSellSignalWithValidSlAndTp() {
        val pair = TradingPairsCatalog.findBySymbol("XAU/USD")
        val candles = buildTrendingCandles(count = 80, startPrice = 2720.0, stepPerCandle = -1.25)
        val feed = MarketFeedResponse(
            pair = pair,
            timeframe = Timeframe.ONE_HOUR,
            candles = candles,
            latestPrice = candles.last().close,
            previousClose = candles.first().open,
            sourceName = "UnitTest",
            fetchedAtMillis = System.currentTimeMillis()
        )

        val result = TechnicalAnalyzer.analyze(feed, AnalysisMode.CONSERVATIVE, minConfidenceThreshold = 60)
        assertEquals(SignalDirection.SELL, result.direction)
        assertTrue(result.stopLoss > result.entryPrice)
        assertTrue(result.takeProfit < result.entryPrice)
    }

    @Test
    fun verifySignalOutcomeDetectsTpHitAccurately() {
        val signalTimeSec = 1700001000L
        val record = TradingSignalRecord(
            id = "sig_1",
            pair = "XAU/USD",
            direction = "BUY",
            entryPrice = 2650.0,
            stopLoss = 2640.0,
            takeProfit = 2670.0,
            outcome = "PENDING",
            createdAt = Timestamp(signalTimeSec, 0)
        )
        val subsequentCandles = listOf(
            Candle(signalTimeSec + 900L, 2651.0, 2662.0, 2648.0, 2660.0),
            Candle(signalTimeSec + 1800L, 2660.0, 2672.5, 2659.0, 2671.0)
        )
        val verified = TechnicalAnalyzer.verifySignalOutcome(record, subsequentCandles)
        assertNotNull(verified)
        assertEquals(SignalOutcome.TP_HIT, verified!!.first)
        assertEquals(200.0, verified.second, 0.1)
    }
}
