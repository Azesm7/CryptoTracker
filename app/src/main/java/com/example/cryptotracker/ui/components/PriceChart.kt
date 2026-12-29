package com.example.cryptotracker.ui.components

import android.graphics.drawable.GradientDrawable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import com.example.cryptotracker.model.ChartPeriod
import com.example.cryptotracker.model.PricePoint
import com.example.cryptotracker.ui.theme.PriceDown
import com.example.cryptotracker.ui.theme.PriceUp
import com.example.cryptotracker.ui.theme.TextSecondary
import com.example.cryptotracker.util.PriceFormatter
import com.example.cryptotracker.util.TimeFormatter
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.components.YAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter

/**
 * График цены на MPAndroidChart (LineChart), встроенный в Compose через AndroidView.
 *
 * Особенности:
 *  - по оси X — не «сырые» миллисекунды (не влезают во Float), а секунды от первой точки;
 *    подписи восстанавливаются форматтером по стартовому времени;
 *  - линия и заливка зелёные, если цена за период выросла, и красные, если упала;
 *  - пределы оси Y считаются по данным с отступом, чтобы график не «прилипал» к краям.
 */
@Composable
fun PriceChart(
    points: List<PricePoint>,
    period: ChartPeriod,
    modifier: Modifier = Modifier,
) {
    val isPositive = remember(points) {
        val first = points.firstOrNull()?.price ?: 0.0
        val last = points.lastOrNull()?.price ?: 0.0
        last >= first
    }
    val lineColor: Color = if (isPositive) PriceUp else PriceDown
    val gridColor = MaterialTheme.colorScheme.outlineVariant.toArgb()
    val labelColor = TextSecondary.toArgb()
    val holder = remember { ChartStyleHolder() }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            LineChart(context).apply {
                description.isEnabled = false
                legend.isEnabled = false
                setTouchEnabled(false)
                isDragEnabled = false
                setScaleEnabled(false)
                setPinchZoom(false)
                setDrawGridBackground(false)
                setDrawBorders(false)
                setNoDataText("")
                setNoDataTextColor(android.graphics.Color.TRANSPARENT)
                setExtraOffsets(8f, 6f, 14f, 6f)

                axisRight.isEnabled = false
                axisLeft.apply {
                    setDrawAxisLine(false)
                    setDrawGridLines(true)
                    this.gridColor = gridColor
                    gridLineWidth = 1f
                    textColor = labelColor
                    textSize = 10f
                    setLabelCount(4, false)
                    setPosition(YAxis.YAxisLabelPosition.OUTSIDE_CHART)
                    xOffset = 6f
                    isGranularityEnabled = false
                    valueFormatter = object : ValueFormatter() {
                        override fun getFormattedValue(value: Float): String =
                            PriceFormatter.formatAxisUsd(value.toDouble())
                    }
                }

                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    setDrawGridLines(false)
                    setDrawAxisLine(false)
                    textColor = labelColor
                    textSize = 10f
                    // Ровно 4 равномерные подписи: иначе на 7Д/30Д даты налезают друг на друга.
                    setLabelCount(4, true)
                    isGranularityEnabled = false
                    setAvoidFirstLastClipping(true)
                }
            }
        },
        update = { chart ->
            if (points.size < 2) {
                chart.clear()
                chart.invalidate()
                return@AndroidView
            }

            val startTime = points.first().timestamp
            val entries = ArrayList<Entry>(points.size)
            points.forEach { point ->
                val xSeconds = ((point.timestamp - startTime) / 1000.0).toFloat()
                entries.add(Entry(xSeconds, point.price.toFloat()))
            }

            val gradient = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    lineColor.copy(alpha = 0.34f).toArgb(),
                    lineColor.copy(alpha = 0.0f).toArgb(),
                ),
            )

            val dataSet = LineDataSet(entries, "price").apply {
                color = lineColor.toArgb()
                lineWidth = 2.2f
                mode = LineDataSet.Mode.CUBIC_BEZIER
                cubicIntensity = 0.12f
                setDrawCircles(false)
                setDrawValues(false)
                setDrawHorizontalHighlightIndicator(false)
                setDrawVerticalHighlightIndicator(false)
                isHighlightEnabled = false
                setDrawFilled(true)
                setFillDrawable(gradient)
            }

            chart.xAxis.valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float): String =
                    TimeFormatter.formatAxisTime(startTime + (value * 1000.0).toLong(), period)
            }
            chart.xAxis.axisMinimum = 0f
            val lastX = entries.last().x
            chart.xAxis.axisMaximum = if (lastX > 0f) lastX else 1f

            val minY = entries.minOf { it.y }
            val maxY = entries.maxOf { it.y }
            val span = maxY - minY
            val padding = if (span > 0f) span * 0.12f else (maxY * 0.01f).coerceAtLeast(0.0001f)
            chart.axisLeft.axisMinimum = minY - padding
            chart.axisLeft.axisMaximum = maxY + padding

            // Анимируем только при смене данных (период/обновление), а не на каждый пересчёт UI.
            val dataKey = points.hashCode() * 31 + period.ordinal
            val shouldAnimate = holder.lastDataKey != dataKey
            holder.lastDataKey = dataKey

            chart.data = LineData(dataSet)
            chart.notifyDataSetChanged()
            if (shouldAnimate) chart.animateX(350) else chart.invalidate()
        },
    )
}

private class ChartStyleHolder {
    var lastDataKey: Int? = null
}
