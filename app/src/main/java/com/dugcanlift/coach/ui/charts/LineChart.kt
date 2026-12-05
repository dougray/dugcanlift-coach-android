package com.dugcanlift.coach.ui.charts

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R
import com.dugcanlift.coach.str

import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dugcanlift.coach.ui.theme.DclAccent
import com.dugcanlift.coach.ui.theme.DclMuted

/**
 * The minimum fraction of the peak value ([yAxisBounds]'s `top`) the y-axis must span. Below this,
 * a series that barely varies (e.g. a bodyweight or e1RM line moving by a pound or two around a
 * couple hundred) would otherwise collapse into a hairline pinned to the top edge -- the same
 * value repeated maps to the same fraction-of-max, however close that fraction is to 1.0.
 */
private const val MIN_SPAN_FRACTION = 0.1

/**
 * The y-axis's bottom and top bounds for [LineChart]'s multi-point case. Ordinarily the same
 * `0.0..max(values, goal)` this chart has always used -- returned unchanged whenever the data
 * already spans at least [MIN_SPAN_FRACTION] of that ceiling, so a genuinely varying series (one
 * with real, visible spread) renders exactly as before. When it spans less than that -- a nearly
 * flat series -- the data would otherwise sit pinned to the top edge (every value maps close to
 * the same near-1.0 fraction of the max); instead the bounds are widened to that minimum span,
 * centered on the data's own midpoint, so the (nearly) flat line renders in the middle of the
 * chart instead of hugging one edge. [goal] only ever raises the top, never the bottom, matching
 * how the ceiling was already computed before this fix. Returns `0.0..0.0` for an empty list or a
 * non-positive top (the composable's own empty/zero check bails before this would matter, and the
 * single-point case intentionally never calls this -- see [LineChart]).
 */
internal fun yAxisBounds(values: List<Double>, goal: Double? = null): ClosedFloatingPointRange<Double> {
    val top = (values.maxOrNull() ?: 0.0).coerceAtLeast(goal ?: 0.0)
    if (top <= 0.0) return 0.0..0.0
    val dataMin = values.minOrNull() ?: 0.0
    val naturalSpan = top - dataMin
    val minSpan = top * MIN_SPAN_FRACTION
    if (naturalSpan >= minSpan) return 0.0..top
    val center = (dataMin + top) / 2.0
    val half = minSpan / 2.0
    return (center - half)..(center + half)
}

/**
 * Single-series line chart drawn directly on a Canvas -- same approach and palette as LIFT
 * Android's `LineChart.kt` -- plus an optional [goal] line for targets like a calorie goal.
 *
 * [points] is `label to value` pairs in left-to-right (typically chronological) order. A day or
 * week with nothing logged should simply be left out of [points] by the caller rather than
 * passed as a zero -- omitting a point leaves a gap instead of implying "logged zero".
 */
/**
 * What a chart says to TalkBack: the Canvas draws nothing a screen reader can read, so each chart
 * carries its story as one sentence built from the data it already has. "Bodyweight, 12 points,
 * from 182 on Jul 1 to 176 on Sep 20. High 183, low 175."
 *
 * [dateLabel] speaks a point's day key; on screen it is [rememberDayLabeler], the axis's own
 * formatter, so TalkBack reads the dates the axis shows rather than "2026-07-01" digit by digit.
 */
internal fun chartSummary(
    title: String,
    points: List<Pair<String, Double>>,
    unit: String = "",
    dateLabel: (String) -> String = { it }
): String {
    if (points.isEmpty()) return str(R.string.chart_summary_empty, title)
    fun v(x: Double) = (Math.round(x * 10) / 10.0).let { if (it == Math.floor(it)) it.toLong().toString() else it.toString() } +
        (if (unit.isBlank()) "" else " $unit")
    val first = points.first()
    val last = points.last()
    if (points.size == 1) return str(R.string.chart_summary_one, title, v(first.second), dateLabel(first.first))
    val high = points.maxOf { it.second }
    val low = points.minOf { it.second }
    return str(R.string.chart_summary, title, points.size, v(first.second), dateLabel(first.first),
        v(last.second), dateLabel(last.first), v(high), v(low))
}

@Composable
fun LineChart(
    points: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    lineColor: Color = DclAccent,
    goal: Double? = null,
    height: Dp = 160.dp,
    /**
     * Fit the y axis to the values ([ChartAxis.fittedBounds]) instead of drawing from zero, and
     * label its three guides with their values -- a fitted axis without numbers would make a
     * pound look like a cliff. Bodyweight, as on LIFT and Coach iPhone.
     */
    fitToData: Boolean = false,
    /** Spoken in place of the drawing; see [chartSummary]. Null for a plain one with dates. */
    description: String? = null
) {
    val dateLabel = rememberDayLabeler(points.map { it.first })
    val spokenDescription = description ?: chartSummary(stringResource(R.string.chart_default_title), points, dateLabel = dateLabel)
    val gridColor = MaterialTheme.colorScheme.outline
    // Captured here because the Canvas lambda below is not composition, and the
    // palette resolves against the current light or dark appearance.
    val goalColor = DclMuted
    val values = points.map { it.second }
    val maxValue = (values.maxOrNull() ?: 0.0).coerceAtLeast(goal ?: 0.0)
    val fitted = if (fitToData) ChartAxis.fittedBounds(values + listOfNotNull(goal)) else null
    // The single-point case keeps its original 0..maxValue scale unchanged (per review: leave
    // single-point rendering as-is) -- only the multi-point series gets the minimum-span floor.
    val bounds = when {
        fitted != null -> fitted.bottom..fitted.top
        points.size > 1 -> yAxisBounds(values, goal)
        else -> 0.0..maxValue
    }
    val bottom = bounds.start
    val top = bounds.endInclusive
    val guideStyle = MaterialTheme.typography.bodySmall
    val guideColor = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer = rememberTextMeasurer()
    val guideLabels = remember(fitted, guideStyle, measurer) {
        fitted?.guides?.map { measurer.measure(ChartAxis.guideLabel(it), guideStyle, softWrap = false, maxLines = 1) }
    }
    val density = LocalDensity.current
    // Room on the left for the guide values, so they never sit on the line.
    val gutter: Dp = guideLabels?.let { list -> with(density) { list.maxOf { it.size.width }.toDp() } + 6.dp } ?: 0.dp

    Column(modifier = modifier.fillMaxWidth()) {
        if (points.isEmpty() || maxValue <= 0.0) {
            Text(
                text = stringResource(R.string.chart_not_enough),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = spokenDescription }
        ) {
            val left = gutter.toPx()
            val w = size.width - left
            val h = size.height
            val count = points.size
            val span = top - bottom

            // Horizontal guides at 0, 50, 100% of the range -- for a fitted axis, at the values
            // printed beside them.
            listOf(0f, 0.5f, 1f).forEachIndexed { i, fraction ->
                val y = h - (h * fraction)
                drawLine(color = gridColor, start = Offset(left, y), end = Offset(left + w, y), strokeWidth = 1f)
                guideLabels?.get(i)?.let { text ->
                    val ty = (y - text.size.height / 2f).coerceIn(0f, h - text.size.height)
                    drawText(text, color = guideColor, topLeft = Offset(0f, ty))
                }
            }

            goal?.let { g ->
                val y = h - ((g - bottom) / span * h).toFloat()
                drawLine(
                    color = goalColor,
                    start = Offset(left, y),
                    end = Offset(left + w, y),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                )
            }

            if (count == 1) {
                val y = h - ((points[0].second - bottom) / span * h).toFloat()
                drawCircle(color = lineColor, radius = 5f, center = Offset(left + w / 2f, y))
            } else {
                val stepX = w / (count - 1)
                var previous: Offset? = null
                points.forEachIndexed { index, (_, value) ->
                    val x = left + stepX * index
                    val y = h - ((value - bottom) / span * h).toFloat()
                    val point = Offset(x, y)
                    previous?.let {
                        drawLine(
                            color = lineColor,
                            start = it,
                            end = point,
                            strokeWidth = 4f,
                            cap = StrokeCap.Round
                        )
                    }
                    drawCircle(color = lineColor, radius = 5f, center = point)
                    previous = point
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        DateAxis(points.map { it.first }, AxisLayout.LINE, Modifier.padding(start = gutter))
    }
}

/**
 * One named line of a [MultiLineChart]: `label to value` pairs, whose labels are the x-axis's own
 * (here, day keys), not positions. A series need not cover every label -- a lift trained on the
 * left alone one day simply has no right-hand point for it.
 */
data class LineSeries(val label: String, val points: List<Pair<String, Double>>, val color: Color)

/**
 * Several lines on one set of axes, sharing a y-scale and a **label-keyed** x-axis, so a point from
 * one series sits directly above the same day's point from another.
 *
 * That is the difference from [LineChart], which spaces its points evenly by position and is left
 * exactly as it was: a single series has nothing to line up against. Here two sides logged on
 * different days would otherwise be drawn as though they had been logged on the same ones.
 *
 * A series is joined through its own points in order, the way [LineChart] joins a single one: a day
 * a limb was not trained is a day that limb has nothing to say about, not a hole in its line. Its
 * *position* still comes from the shared axis, so the gap is visible as a wider step.
 *
 * A series with fewer than two points is not drawn and gets no legend entry -- one point is not a
 * trend. [legend] is off for a lift with nothing to distinguish, where the single line needs no
 * name; both rules are Coach web's.
 */
@Composable
fun MultiLineChart(
    series: List<LineSeries>,
    modifier: Modifier = Modifier,
    legend: Boolean = true,
    height: Dp = 160.dp,
    /** Spoken in place of the drawing; defaults to one [chartSummary] per drawn line. */
    description: String? = null
) {
    val gridColor = MaterialTheme.colorScheme.outline
    // Coach web's own filter: a series with a single point is not a trend, and a legend entry for
    // a line nobody can see is noise. It is a *drawing* rule only -- the session counts under the
    // chart still count that one session, because the client did train it.
    val drawn = series.filter { it.points.size >= 2 }
    val labels = drawn.flatMap { s -> s.points.map { it.first } }.distinct().sorted()
    val dateLabel = rememberDayLabeler(labels)
    val values = drawn.flatMap { s -> s.points.map { it.second } }
    val bounds = if (values.size > 1) yAxisBounds(values) else 0.0..(values.maxOrNull() ?: 0.0)
    val bottom = bounds.start
    val top = bounds.endInclusive

    Column(modifier = modifier.fillMaxWidth()) {
        if (drawn.isEmpty() || top <= 0.0) {
            Text(
                text = stringResource(R.string.chart_not_enough),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        if (legend) Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            drawn.forEach { s ->
                Text(
                    text = "— ${s.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = s.color,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }
        }

        val spoken = description ?: drawn.joinToString(" ") { chartSummary(it.label, it.points, dateLabel = dateLabel) }
        Canvas(modifier = Modifier.fillMaxWidth().height(height).semantics { contentDescription = spoken }) {
            val w = size.width
            val h = size.height
            val span = top - bottom

            listOf(0f, 0.5f, 1f).forEach { fraction ->
                val y = h - (h * fraction)
                drawLine(color = gridColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1f)
            }

            // A single shared label would put every point at x = 0; centre it instead, as the
            // single-point case of [LineChart] does.
            val stepX = if (labels.size > 1) w / (labels.size - 1) else 0f
            drawn.forEach { s ->
                var previous: Offset? = null
                s.points.sortedBy { it.first }.forEach { (label, value) ->
                    val x = if (labels.size > 1) stepX * labels.indexOf(label) else w / 2f
                    val point = Offset(x, h - ((value - bottom) / span * h).toFloat())
                    previous?.let { drawLine(color = s.color, start = it, end = point, strokeWidth = 4f, cap = StrokeCap.Round) }
                    drawCircle(color = s.color, radius = 5f, center = point)
                    previous = point
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        DateAxis(labels, AxisLayout.LINE)
    }
}
