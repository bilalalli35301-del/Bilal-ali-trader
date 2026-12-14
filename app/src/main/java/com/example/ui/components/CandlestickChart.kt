package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ActiveSignalState
import com.example.model.Candle
import com.example.model.SignalDirection
import com.example.model.TechnicalSnapshot
import com.example.model.TradingPair
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SignalBuyGreen
import com.example.ui.theme.SignalSellRed
import com.example.ui.theme.SignalWaitAmber
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun InteractiveTradingChart(
    pair: TradingPair,
    candles: List<Candle>,
    technicals: TechnicalSnapshot?,
    activeSignal: ActiveSignalState?,
    showEma20: Boolean = true,
    showEma50: Boolean = true,
    showEma200: Boolean = true,
    showSupportResistance: Boolean = true,
    showSignalLevels: Boolean = true,
    showOscillators: Boolean = true,
    chartHeight: Dp = 270.dp,
    modifier: Modifier = Modifier
) {
    if (candles.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(chartHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianCard)
                .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Tap START ANALYSIS to load live market candlesticks",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
        return
    }

    var visibleCount by remember(candles.size) { mutableIntStateOf(min(60, candles.size)) }
    var scrollOffsetFromEnd by remember(candles.size) { mutableFloatStateOf(0f) }
    var selectedCandleOffset by remember(candles.size) { mutableIntStateOf(-1) }

    val maxStart = (candles.size - visibleCount).coerceAtLeast(0)
    val startIndex = (maxStart - scrollOffsetFromEnd.roundToInt()).coerceIn(0, maxStart)
    val endIndex = (startIndex + visibleCount).coerceAtMost(candles.size)
    val slice = candles.subList(startIndex, endIndex)

    val transformState = rememberTransformableState { zoomChange, _, _ ->
        val nextCount = (visibleCount / zoomChange).roundToInt().coerceIn(18, candles.size.coerceAtLeast(18))
        visibleCount = nextCount
        val newMaxStart = (candles.size - visibleCount).coerceAtLeast(0)
        scrollOffsetFromEnd = scrollOffsetFromEnd.coerceIn(0f, newMaxStart.toFloat())
    }

    val textMeasurer = rememberTextMeasurer()

    val inspectedCandle = if (selectedCandleOffset in slice.indices) slice[selectedCandleOffset] else slice.last()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianVoid)
            .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp))
            .padding(10.dp)
    ) {
        // OHLC Readout Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OhlcTag("O", pair.formatPrice(inspectedCandle.open), TextSecondary)
                OhlcTag("H", pair.formatPrice(inspectedCandle.high), SignalBuyGreen)
                OhlcTag("L", pair.formatPrice(inspectedCandle.low), SignalSellRed)
                OhlcTag("C", pair.formatPrice(inspectedCandle.close), GoldBright)
            }
            if (technicals != null) {
                Text(
                    text = "RSI ${"%.1f".format(technicals.latestRsi14)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricBlueSoft
                )
            }
        }

        // Main Candlestick + Overlay Canvas
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .transformable(state = transformState)
                .pointerInput(candles.size, visibleCount) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        val candlesPerPx = visibleCount.toFloat() / size.width.coerceAtLeast(1)
                        val newMaxStart = (candles.size - visibleCount).coerceAtLeast(0).toFloat()
                        scrollOffsetFromEnd = (scrollOffsetFromEnd + dragAmount * candlesPerPx)
                            .coerceIn(0f, newMaxStart)
                    }
                }
                .pointerInput(slice.size) {
                    detectTapGestures { offset ->
                        val plotW = (size.width - 68.dp.toPx()).coerceAtLeast(1f)
                        val idx = ((offset.x / plotW) * slice.size).toInt().coerceIn(0, slice.size - 1)
                        selectedCandleOffset = if (selectedCandleOffset == idx) -1 else idx
                    }
                }
        ) {
            val rightAxisWidth = 68.dp.toPx()
            val plotWidth = (size.width - rightAxisWidth).coerceAtLeast(1f)
            val plotHeight = size.height

            var minPrice = slice.minOf { it.low }
            var maxPrice = slice.maxOf { it.high }

            if (showSignalLevels && activeSignal != null && activeSignal.pair.symbol == pair.symbol) {
                if (activeSignal.direction != SignalDirection.WAIT) {
                    minPrice = min(minPrice, activeSignal.stopLoss)
                    maxPrice = max(maxPrice, activeSignal.stopLoss)
                    minPrice = min(minPrice, activeSignal.takeProfit)
                    maxPrice = max(maxPrice, activeSignal.takeProfit)
                }
            }

            val priceSpan = (maxPrice - minPrice).coerceAtLeast(pair.pipSize * 5.0)
            val paddedMin = minPrice - priceSpan * 0.08
            val paddedMax = maxPrice + priceSpan * 0.08
            val totalRange = (paddedMax - paddedMin).coerceAtLeast(1e-9)

            fun priceToY(p: Double): Float {
                val ratio = ((p - paddedMin) / totalRange).toFloat()
                return plotHeight - (ratio * plotHeight)
            }

            // Horizontal price grid + right-axis labels
            val gridSteps = 4
            for (g in 0..gridSteps) {
                val frac = g.toFloat() / gridSteps
                val y = plotHeight * frac
                val gridPrice = paddedMax - (totalRange * frac)
                drawLine(
                    color = ObsidianBorder.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(plotWidth, y),
                    strokeWidth = 1f
                )
                drawPriceLabel(
                    textMeasurer = textMeasurer,
                    text = pair.formatPrice(gridPrice),
                    x = plotWidth + 4.dp.toPx(),
                    y = (y - 7.dp.toPx()).coerceIn(0f, plotHeight - 14.dp.toPx()),
                    color = TextTertiary
                )
            }

            // Support & Resistance dashed lines
            if (showSupportResistance && technicals != null) {
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                technicals.supportLevels.forEach { sup ->
                    if (sup in paddedMin..paddedMax) {
                        val y = priceToY(sup)
                        drawLine(
                            color = ElectricBlueSoft.copy(alpha = 0.6f),
                            start = Offset(0f, y),
                            end = Offset(plotWidth, y),
                            strokeWidth = 1.4f,
                            pathEffect = dashEffect
                        )
                    }
                }
                technicals.resistanceLevels.forEach { res ->
                    if (res in paddedMin..paddedMax) {
                        val y = priceToY(res)
                        drawLine(
                            color = GoldMutedAlpha,
                            start = Offset(0f, y),
                            end = Offset(plotWidth, y),
                            strokeWidth = 1.4f,
                            pathEffect = dashEffect
                        )
                    }
                }
            }

            // Candlesticks
            val stepX = plotWidth / slice.size.coerceAtLeast(1)
            val bodyWidth = (stepX * 0.62f).coerceIn(2.5f, 16f)

            slice.forEachIndexed { idx, candle ->
                val centerX = stepX * idx + stepX / 2f
                val isBull = candle.close >= candle.open
                val candleColor = if (isBull) SignalBuyGreen else SignalSellRed

                val highY = priceToY(candle.high)
                val lowY = priceToY(candle.low)
                val openY = priceToY(candle.open)
                val closeY = priceToY(candle.close)

                drawLine(
                    color = candleColor,
                    start = Offset(centerX, highY),
                    end = Offset(centerX, lowY),
                    strokeWidth = 1.6f
                )

                val topY = min(openY, closeY)
                val rectHeight = abs(closeY - openY).coerceAtLeast(2f)
                drawRect(
                    color = candleColor,
                    topLeft = Offset(centerX - bodyWidth / 2f, topY),
                    size = Size(bodyWidth, rectHeight)
                )
            }

            // EMA 20 / 50 / 200 lines
            if (technicals != null) {
                if (showEma20) {
                    drawSeriesLine(
                        series = technicals.ema20Series,
                        startIndex = startIndex,
                        count = slice.size,
                        stepX = stepX,
                        color = GoldBright,
                        priceToY = ::priceToY
                    )
                }
                if (showEma50) {
                    drawSeriesLine(
                        series = technicals.ema50Series,
                        startIndex = startIndex,
                        count = slice.size,
                        stepX = stepX,
                        color = ElectricBlue,
                        priceToY = ::priceToY
                    )
                }
                if (showEma200) {
                    drawSeriesLine(
                        series = technicals.ema200Series,
                        startIndex = startIndex,
                        count = slice.size,
                        stepX = stepX,
                        color = Color(0xFFB388FF),
                        priceToY = ::priceToY
                    )
                }
            }

            // Entry / Stop Loss / Take Profit Signal Levels
            if (showSignalLevels && activeSignal != null && activeSignal.pair.symbol == pair.symbol) {
                val entryY = priceToY(activeSignal.entryPrice)
                drawHorizontalTagLine(
                    plotWidth = plotWidth,
                    y = entryY,
                    color = ElectricBlueSoft,
                    label = "ENT",
                    textMeasurer = textMeasurer
                )
                if (activeSignal.direction != SignalDirection.WAIT) {
                    val slY = priceToY(activeSignal.stopLoss)
                    val tpY = priceToY(activeSignal.takeProfit)
                    drawHorizontalTagLine(plotWidth, slY, SignalSellRed, "SL", textMeasurer)
                    drawHorizontalTagLine(plotWidth, tpY, SignalBuyGreen, "TP", textMeasurer)
                }
            }

            // Live current price line
            val livePrice = slice.last().close
            val liveY = priceToY(livePrice)
            drawHorizontalTagLine(
                plotWidth = plotWidth,
                y = liveY,
                color = GoldPrimary,
                label = pair.formatPrice(livePrice),
                textMeasurer = textMeasurer,
                dashed = false
            )

            // Crosshair for tapped candle
            if (selectedCandleOffset in slice.indices) {
                val cx = stepX * selectedCandleOffset + stepX / 2f
                drawLine(
                    color = TextSecondary.copy(alpha = 0.55f),
                    start = Offset(cx, 0f),
                    end = Offset(cx, plotHeight),
                    strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
            }
        }

        // Indicator Legend
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showEma20) LegendDot("EMA20", GoldBright)
            if (showEma50) LegendDot("EMA50", ElectricBlue)
            if (showEma200) LegendDot("EMA200", Color(0xFFB388FF))
            if (showSignalLevels && activeSignal != null && activeSignal.direction != SignalDirection.WAIT) {
                LegendDot("TP", SignalBuyGreen)
                LegendDot("SL", SignalSellRed)
            }
        }

        // Synchronized RSI(14) & MACD(12,26,9) Sub-Panes
        if (showOscillators && technicals != null) {
            Spacer(modifier = Modifier.height(8.dp))
            RsiSubPane(
                rsiSeries = technicals.rsi14Series,
                startIndex = startIndex,
                count = slice.size,
                latestRsi = technicals.latestRsi14
            )
            Spacer(modifier = Modifier.height(6.dp))
            MacdSubPane(
                macdSeries = technicals.macdLineSeries,
                signalSeries = technicals.macdSignalSeries,
                histSeries = technicals.macdHistogramSeries,
                startIndex = startIndex,
                count = slice.size,
                latestHist = technicals.latestMacdHist
            )
        }
    }
}

@Composable
private fun RsiSubPane(
    rsiSeries: List<Double?>,
    startIndex: Int,
    count: Int,
    latestRsi: Double
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianCard)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("RSI (14)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            val rsiColor = when {
                latestRsi >= 70.0 -> SignalSellRed
                latestRsi <= 30.0 -> SignalBuyGreen
                else -> ElectricBlueSoft
            }
            Text("${"%.1f".format(latestRsi)}", style = MaterialTheme.typography.labelSmall, color = rsiColor)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        ) {
            val h = size.height
            val w = size.width
            val y70 = h * 0.30f
            val y30 = h * 0.70f
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            drawLine(SignalSellRed.copy(alpha = 0.45f), Offset(0f, y70), Offset(w, y70), 1f, pathEffect = dash)
            drawLine(SignalBuyGreen.copy(alpha = 0.45f), Offset(0f, y30), Offset(w, y30), 1f, pathEffect = dash)

            val stepX = w / count.coerceAtLeast(1)
            val path = Path()
            var started = false
            for (i in 0 until count) {
                val v = rsiSeries.getOrNull(startIndex + i) ?: continue
                val x = stepX * i + stepX / 2f
                val y = h - ((v.coerceIn(0.0, 100.0) / 100.0).toFloat() * h)
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
            }
            if (started) {
                drawPath(path = path, color = ElectricBlueSoft, style = Stroke(width = 2.2f))
            }
        }
    }
}

@Composable
private fun MacdSubPane(
    macdSeries: List<Double?>,
    signalSeries: List<Double?>,
    histSeries: List<Double?>,
    startIndex: Int,
    count: Int,
    latestHist: Double
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianCard)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("MACD (12, 26, 9)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(
                text = if (latestHist >= 0) "+${"%.5f".format(latestHist)}" else "${"%.5f".format(latestHist)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (latestHist >= 0) SignalBuyGreen else SignalSellRed
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        ) {
            val h = size.height
            val w = size.width
            val midY = h / 2f

            var maxAbs = 1e-6
            for (i in 0 until count) {
                val idx = startIndex + i
                macdSeries.getOrNull(idx)?.let { maxAbs = max(maxAbs, abs(it)) }
                signalSeries.getOrNull(idx)?.let { maxAbs = max(maxAbs, abs(it)) }
                histSeries.getOrNull(idx)?.let { maxAbs = max(maxAbs, abs(it)) }
            }

            fun valToY(v: Double): Float {
                val norm = (v / maxAbs).toFloat().coerceIn(-1f, 1f)
                return midY - norm * (midY * 0.85f)
            }

            drawLine(ObsidianBorder, Offset(0f, midY), Offset(w, midY), 1f)

            val stepX = w / count.coerceAtLeast(1)
            val barW = (stepX * 0.55f).coerceIn(2f, 10f)

            for (i in 0 until count) {
                val hv = histSeries.getOrNull(startIndex + i) ?: continue
                val cx = stepX * i + stepX / 2f
                val hy = valToY(hv)
                val barColor = if (hv >= 0) SignalBuyGreen.copy(alpha = 0.6f) else SignalSellRed.copy(alpha = 0.6f)
                drawRect(
                    color = barColor,
                    topLeft = Offset(cx - barW / 2f, min(midY, hy)),
                    size = Size(barW, abs(hy - midY).coerceAtLeast(1f))
                )
            }

            drawSeriesLine(macdSeries, startIndex, count, stepX, ElectricBlueSoft, ::valToY)
            drawSeriesLine(signalSeries, startIndex, count, stepX, SignalWaitAmber, ::valToY)
        }
    }
}

private val GoldMutedAlpha = GoldPrimary.copy(alpha = 0.55f)

private fun DrawScope.drawSeriesLine(
    series: List<Double?>,
    startIndex: Int,
    count: Int,
    stepX: Float,
    color: Color,
    priceToY: (Double) -> Float
) {
    val path = Path()
    var started = false
    for (i in 0 until count) {
        val v = series.getOrNull(startIndex + i) ?: continue
        val x = stepX * i + stepX / 2f
        val y = priceToY(v)
        if (!started) {
            path.moveTo(x, y)
            started = true
        } else {
            path.lineTo(x, y)
        }
    }
    if (started) {
        drawPath(path = path, color = color, style = Stroke(width = 2.2f))
    }
}

private fun DrawScope.drawHorizontalTagLine(
    plotWidth: Float,
    y: Float,
    color: Color,
    label: String,
    textMeasurer: TextMeasurer,
    dashed: Boolean = true
) {
    val clampedY = y.coerceIn(2f, size.height - 2f)
    drawLine(
        color = color,
        start = Offset(0f, clampedY),
        end = Offset(plotWidth, clampedY),
        strokeWidth = 1.6f,
        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) else null
    )
    drawRect(
        color = color.copy(alpha = 0.92f),
        topLeft = Offset(plotWidth + 2.dp.toPx(), (clampedY - 8.dp.toPx()).coerceIn(0f, size.height - 16.dp.toPx())),
        size = Size(64.dp.toPx(), 16.dp.toPx())
    )
    drawPriceLabel(
        textMeasurer = textMeasurer,
        text = label,
        x = plotWidth + 5.dp.toPx(),
        y = (clampedY - 6.dp.toPx()).coerceIn(1f, size.height - 15.dp.toPx()),
        color = ObsidianVoid
    )
}

private fun DrawScope.drawPriceLabel(
    textMeasurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    color: Color
) {
    val result = textMeasurer.measure(
        text = text,
        style = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            color = color
        )
    )
    drawText(result, topLeft = Offset(x, y))
}

@Composable
private fun OhlcTag(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label ", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Text(value, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .padding(end = 4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
                .height(6.dp)
                .padding(horizontal = 4.dp)
        )
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextSecondary)
    }
}
