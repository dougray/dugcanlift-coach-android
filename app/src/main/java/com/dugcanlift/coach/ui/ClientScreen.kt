package com.dugcanlift.coach.ui

import com.dugcanlift.coach.str

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R

import com.dugcanlift.coach.ui.adaptive.BackArrowButton

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import com.dugcanlift.coach.ui.adaptive.AdaptiveLayout
import com.dugcanlift.coach.ui.adaptive.rowMajor
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.dugcanlift.coach.data.Client
import com.dugcanlift.coach.data.ClientRepository
import com.dugcanlift.coach.data.ExerciseSet
import com.dugcanlift.coach.data.LiftSeries
import com.dugcanlift.coach.data.PlanLog
import com.dugcanlift.coach.data.SentPlan
import com.dugcanlift.coach.data.SentPlanRepository
import com.dugcanlift.coach.data.SetSide
import com.dugcanlift.coach.data.EffortStore
import com.dugcanlift.coach.data.Tape
import com.dugcanlift.coach.data.LastRoute
import com.dugcanlift.coach.data.OutdoorBest
import com.dugcanlift.coach.data.RemovalOutcome
import com.dugcanlift.coach.data.Stats
import com.dugcanlift.coach.data.TrainingDay
import com.dugcanlift.coach.data.WeekStats
import com.dugcanlift.coach.ui.charts.BarChart
import com.dugcanlift.coach.ui.charts.LineChart
import com.dugcanlift.coach.ui.charts.chartSummary
import com.dugcanlift.coach.ui.charts.rememberDayLabeler
import com.dugcanlift.coach.ui.charts.LineSeries
import com.dugcanlift.coach.ui.charts.MultiLineChart
import com.dugcanlift.coach.ui.charts.RouteCanvas
import com.dugcanlift.coach.ui.theme.DclAccent
import com.dugcanlift.coach.ui.theme.DclAccentText
import com.dugcanlift.coach.ui.theme.DclAccent2Text
import com.dugcanlift.coach.ui.theme.DclMuted
import com.dugcanlift.coach.ui.theme.dclCardBorder
import com.dugcanlift.coach.ui.theme.dclOutlinedButtonColors
import com.dugcanlift.coach.ui.theme.dclTextButtonColors
import com.dugcanlift.kit.EffortScale
import com.dugcanlift.kit.OutdoorShare
import com.dugcanlift.liftmap.MapBounds
import com.dugcanlift.liftmap.RouteMap
import com.dugcanlift.liftmap.RouteMapDecision
import com.dugcanlift.liftmap.StreetAreaPlan
import com.dugcanlift.liftmap.StreetStore
import com.dugcanlift.liftmap.StreetsSheet
import com.dugcanlift.kit.DayKey
import kotlinx.coroutines.Dispatchers
import kotlin.math.floor
import kotlinx.coroutines.withContext

/**
 * Minimum on-screen width per weekly bar/point in the volume and fuel charts. A fixed slot width
 * (rather than squeezing every bucket into the screen's width) is what keeps a two-year, 104-bucket
 * history legible instead of compressing into an unreadable smear -- the same
 * scroll-instead-of-squeeze choice [WeeklySummaryTable] already makes with [TABLE_COLUMN_WIDTH].
 */
private val CHART_WEEK_SLOT_WIDTH = 28.dp

/**
 * One client's detail: a weekly summary table covering the client's entire history, training
 * volume, fuel-vs-goal, bodyweight and per-lift e1RM charts, outdoor activity, and an expandable
 * session log.
 * Everything here is read from [Stats] over the client loaded fresh from [repo] -- never
 * recomputed here -- so re-opening this screen after a re-import always shows the latest numbers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientScreen(clientId: String, repo: ClientRepository, onBack: () -> Unit,
                 onCook: () -> Unit = {}, showBack: Boolean = true, reloadKey: Any? = null,
                 onRemoved: (RemovalOutcome) -> Unit = {}) {
    val context = LocalContext.current
    var client by remember(clientId) { mutableStateOf<Client?>(null) }
    // What this device sent this client. Read with the client, off the main thread, because the
    // Booked card puts it beside what came back -- see PlanLog.
    var sentPlans by remember(clientId) { mutableStateOf<List<SentPlan>>(emptyList()) }
    var loaded by remember(clientId) { mutableStateOf(false) }
    var confirmingRemove by rememberSaveable(clientId) { mutableStateOf(false) }
    var removalError by remember(clientId) { mutableStateOf<String?>(null) }

    // Loads off the main thread; keyed on clientId so navigating between clients (or back to the
    // same one) always re-reads the latest saved data rather than reusing stale state. [reloadKey]
    // changes when the roster beside this page (two-pane) reloads, e.g. after an import.
    LaunchedEffect(clientId, reloadKey) {
        client = withContext(Dispatchers.IO) { repo.get(clientId) }
        sentPlans = withContext(Dispatchers.IO) {
            runCatching { SentPlanRepository(context.filesDir).load().rows }.getOrDefault(emptyList())
        }
        loaded = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(client?.name ?: clientId) },
                // No Back in the roster's detail pane: the list is right there beside it.
                navigationIcon = { if (showBack) BackArrowButton(onClick = onBack) },
                // Cook is reached from a client rather than from the roster: a
                // week is planned for someone, and the recipe library is shared
                // across clients but the week is never.
                actions = { TextButton(onClick = onCook, colors = dclTextButtonColors()) { Text(stringResource(R.string.client_cook)) } }
            )
        }
    ) { padding ->
        when {
            // Brief IO read in flight -- nothing to show yet, and nothing was shown at this point
            // before either; avoids a spurious flash of the "couldn't be loaded" message below.
            !loaded -> Unit
            client == null -> Column(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                Text(stringResource(R.string.client_this_client_s_data_couldn), style = MaterialTheme.typography.bodyLarge)
            }
            else -> ClientDetail(
                client = client!!,
                sentPlans = sentPlans,
                onRemove = { confirmingRemove = true },
                modifier = Modifier.padding(padding).fillMaxSize()
            )
        }
    }

    if (confirmingRemove) {
        RemoveClientDialog(
            clientId = clientId,
            repo = repo,
            onDismiss = { confirmingRemove = false },
            onDone = { outcome ->
                confirmingRemove = false
                // A removal that did not happen stays on this page and says so; one that did is the
                // caller's to leave (back to the roster, or an empty detail pane).
                if (outcome.removed) onRemoved(outcome) else removalError = outcome.message
            }
        )
    }

    removalError?.let { message ->
        AlertDialog(
            onDismissRequest = { removalError = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { removalError = null }, colors = dclTextButtonColors()) { Text(stringResource(R.string.client_ok)) } }
        )
    }
}

/**
 * One lift's chart, ready to draw: [com.dugcanlift.coach.data.LiftProgression] with the weights
 * already converted into the client's display unit and the imbalance already worded.
 *
 * [series] is web's order -- left, right, then the unmarked sets. [sided] is what turns the labels
 * and the legend on; [imbalance] is null unless both limbs exist. Neither is ever decided from the
 * exercise's name.
 */
private data class LiftChartData(
    val key: String,
    val series: List<LiftSeries>,
    val sided: Boolean,
    val imbalance: ImbalanceLines?
)

@Composable
private fun ClientDetail(
    client: Client,
    sentPlans: List<SentPlan>,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    // The page's own width, not the screen's: in the roster's two-pane layout this page is a pane.
    BoxWithConstraints(modifier) {
        ClientDetailContent(client = client, sentPlans = sentPlans, paneWidth = maxWidth, onRemove = onRemove)
    }
}

@Composable
private fun ClientDetailContent(
    client: Client,
    sentPlans: List<SentPlan>,
    paneWidth: Dp,
    onRemove: () -> Unit
) {
    val today = remember { DayKey.today() }
    val unit = client.displayUnit
    // Connect's "Show effort as RIR": how a logged set and a Booked row say effort. Display only.
    val context = LocalContext.current
    val effort by remember(context) { EffortStore.get(context) }.scale.collectAsState()

    // Past MAX_CONTENT_DP the page stops growing and centres, so text lines stay readable.
    val contentWidth = AdaptiveLayout.clientContentWidth(paneWidth.value).dp
    val columns = AdaptiveLayout.clientColumns(contentWidth.value)
    val columnWidth = contentWidth / columns

    // The client's whole history, in whole weeks: from their oldest logged day through today
    // (capped -- see Stats.MAX_HISTORY_SPAN_WEEKS), zero for a client with no days at all.
    val spanWeeks = remember(client, today) { Stats.historySpanWeeks(client, today) }

    // Oldest-first for charts (left-to-right reads as time passing); the table itself is
    // newest-first below so a coach sees the most recent week without scrolling.
    val weeksChronological = remember(client, spanWeeks, today) {
        Stats.weeklyBuckets(client, spanWeeks, today)
    }

    // A wide history needs a wide canvas -- see CHART_WEEK_SLOT_WIDTH -- rather than squeezing
    // every bucket into the available width, which is what turns 104 weekly bars into a smear.
    // ...but never narrower than the column it sits in. At 28 dp a week, five weeks of history drew
    // a 140 dp chart in the corner with its first and last dates printed on top of each other. The
    // column is the pane's, not the screen's: beside the roster list, the screen's width would
    // push the chart's last weeks out of sight behind a scroll.
    val weeklyChartWidth = remember(weeksChronological, columnWidth) {
        // Whole dp, as `screenWidthDp` was, so a full-screen phone chart measures as it always did.
        maxOf(CHART_WEEK_SLOT_WIDTH * weeksChronological.size.coerceAtLeast(1), floor(columnWidth.value).dp)
    }

    val volumeBars = remember(weeksChronological, unit) {
        weeksChronological.map { it.endKey to displayWeightValue(it.volume, unit) }
    }

    val fuelPoints = remember(weeksChronological) {
        // Weeks with nothing logged are left out entirely, not plotted as a zero.
        weeksChronological.mapNotNull { week -> week.kcalAvg?.let { week.endKey to it.toDouble() } }
    }
    val goalCalories = client.goal?.calories?.toDouble()
    val avgProteinHitRate = remember(weeksChronological) { Stats.avgProteinHitRate(weeksChronological) }

    // Saturated fat, sugar and sodium: the newest day that recorded any, and averages over the
    // last week and four weeks counting only days that recorded each one. No goal exists for them.
    val latestNutrientDay = remember(client) {
        client.days.filter { it.nutrientTotals != null }.maxByOrNull { it.dayKey }
    }
    val nutrientWeek = remember(client, today) { Stats.nutrientAverages(client, 7, today) }
    val nutrientFourWeeks = remember(client, today) { Stats.nutrientAverages(client, 28, today) }

    val bodyweightPoints = remember(client, unit) {
        Stats.bodyweightSeries(client).map { (day, lb) -> day to displayWeightValue(lb, unit) }
    }

    // One entry per lift, its sides kept apart underneath (Stats.liftKey). The pounds on the wire
    // are converted for display here and nowhere else; the imbalance is a ratio and is unit-free.
    // One entry per lift, its sides kept apart underneath (Stats.liftKey). The pounds on the wire
    // are converted for display here and nowhere else; the imbalance is a ratio and is unit-free.
    val e1rmByLift = remember(client, unit) {
        Stats.perLiftProgressions(client)
            .filterNot { it.isEmpty }
            .sortedBy { liftDisplayName(it.key) }
            .map { progression ->
                LiftChartData(
                    key = progression.key,
                    series = progression.series.map { line ->
                        line.copy(points = line.points.map { (day, lb) -> day to displayWeightValue(lb, unit) })
                    },
                    sided = progression.sided,
                    imbalance = imbalanceLines(progression)
                )
            }
    }

    // What was booked, beside what came back. The rules -- which day joins which, which lift
    // answers which, and every sentence on screen -- are PlanLog, which the unit tests read; this
    // page draws what it returns and decides nothing of its own. Absent entirely for a client
    // never sent a plan: plans sent before this existed cannot be reconstructed, and a line saying
    // so is a line every coach reads once and never again.
    val booked = remember(client, sentPlans, today, effort) {
        PlanLog.compare(
            clientId = client.id,
            sentPlans = sentPlans,
            days = client.days.associateBy { it.dayKey },
            coverage = client.coveredFrom?.let { from -> client.coveredTo?.let { from to it } },
            unit = unit,
            today = today,
            effort = effort
        )
    }
    var bookedByLift by rememberSaveable(client.id) { mutableStateOf(false) }

    // A run is a session too: a day holding only an outdoor activity belongs in the log.
    val sessionDays = remember(client) { client.days.filter { it.sets.isNotEmpty() || it.outdoor.isNotEmpty() }.sortedByDescending { it.dayKey } }
    val recentOutdoor = remember(client) { recentOutdoorDays(client.days) }
    val hasOutdoor = client.lastRoute != null || client.outdoorBests != null || recentOutdoor.isNotEmpty()

    // Tape measurements, beside body weight, when any day the client sent has them. The date is the
    // reader's short date, as the chart axes write one.
    val tapeLines = remember(client, unit) { Tape.lines(client.days, unit) { formatShortDay(it) } }

    val volumeSection: @Composable () -> Unit = {
        SectionTitle(stringResource(R.string.client_training_volume))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            BarChart(
                values = volumeBars,
                barColor = DclAccent,
                description = chartSummary(
                    stringResource(R.string.client_volume_by_week), volumeBars,
                    dateLabel = rememberDayLabeler(volumeBars.map { it.first })
                ),
                modifier = Modifier.width(weeklyChartWidth).padding(horizontal = 16.dp)
            )
        }
    }

    // Saturated fat, sugar and sodium: stacked under the fuel chart on a phone, and side by side
    // under both charts when there are two columns, rather than lengthening one column alone.
    val nutrientBlocks: List<Pair<String, List<String>>> = listOfNotNull(
        latestNutrientDay?.let { day -> stringResource(R.string.client_latest_day, day.dayKey) to dayNutrientLines(day.nutrientTotals) },
        nutrientWeek.takeIf { it.isNotEmpty() }?.let { str(R.string.client_last_7_days) to it.map(::nutrientAverageLine) },
        nutrientFourWeeks.takeIf { it.isNotEmpty() }?.let { str(R.string.client_last_4_weeks) to it.map(::nutrientAverageLine) }
    ).filter { it.second.isNotEmpty() }

    val fuelSection: @Composable (Boolean) -> Unit = { withNutrients ->
        SectionTitle(stringResource(R.string.client_fuel_vs_goal))
        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            LineChart(
                points = fuelPoints,
                lineColor = DclAccent,
                goal = goalCalories,
                description = chartSummary(
                    stringResource(R.string.client_calories_by_week), fuelPoints, "kcal",
                    dateLabel = rememberDayLabeler(fuelPoints.map { it.first })
                ) +
                    (goalCalories?.let { " " + str(R.string.client_goal_kcal, Math.round(it)) } ?: ""),
                modifier = Modifier.width(weeklyChartWidth).padding(horizontal = 16.dp)
            )
        }
        Text(
            text = stringResource(R.string.client_protein_goal_hit, formatPercentOrDash(avgProteinHitRate)),
            style = MaterialTheme.typography.bodyMedium,
            color = DclMuted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        if (withNutrients) nutrientBlocks.forEach { (heading, lines) -> NutrientBlock(heading, lines) }
    }

    val bodyweightSection: @Composable () -> Unit = {
        SectionTitle(stringResource(R.string.client_bodyweight))
        // Fitted to the weights, not drawn from zero: from zero, a few pounds over a month is a
        // flat line. The guides carry their values so the fit cannot exaggerate unseen.
        LineChart(
            points = bodyweightPoints,
            lineColor = DclAccent,
            fitToData = true,
            description = chartSummary(
                stringResource(R.string.client_bodyweight), bodyweightPoints, unit,
                dateLabel = rememberDayLabeler(bodyweightPoints.map { it.first })
            ),
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }

    val e1rmHeading: @Composable () -> Unit = {
        SectionTitle(stringResource(R.string.client_e1rm_title))
        if (e1rmByLift.isEmpty()) {
            Text(
                text = stringResource(R.string.chart_not_enough),
                style = MaterialTheme.typography.bodyMedium,
                color = DclMuted,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }

    val liftChart: @Composable (LiftChartData) -> Unit = { lift ->
        Text(
            text = liftDisplayName(lift.key),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        // Left, right and the unmarked sets as separate lines, never merged -- averaging them hides
        // the one thing they are here to show. Coach web's seriesColour: the unmarked line is muted
        // when it sits beside a limb and the ordinary accent when it is the only line there is.
        // The legend names each line in its own colour, so the rust and the sage here are the
        // readable ones, ACCENT_TEXT and ACCENT2_TEXT (dugcanlift-lift's charts do the same).
        MultiLineChart(
            series = lift.series.map { line ->
                LineSeries(
                    label = if (lift.sided) sideSeriesLabel(line.side) else "e1RM",
                    points = line.points,
                    color = when (line.side) {
                        SetSide.LEFT -> DclAccentText
                        SetSide.RIGHT -> DclAccent2Text
                        null -> if (lift.sided) DclMuted else DclAccentText
                    }
                )
            },
            legend = lift.sided,
            description = lift.series.filter { it.points.size >= 2 }.let { drawn ->
                // The axis's own formatter, over the same days the chart draws.
                val dateLabel = rememberDayLabeler(drawn.flatMap { l -> l.points.map { it.first } }.distinct().sorted())
                drawn.joinToString(" ") { line ->
                    chartSummary(
                        "${liftDisplayName(lift.key)} e1RM" + (if (lift.sided) ", ${sideSeriesLabel(line.side)}" else ""),
                        line.points, unit, dateLabel
                    )
                }
            }.ifBlank { null },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        lift.imbalance?.let { lines ->
            Text(
                text = lines.headline,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp).padding(top = 2.dp)
            )
            Text(
                text = lines.detail,
                style = MaterialTheme.typography.bodySmall,
                color = DclMuted,
                modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp)
            )
        }
    }

    // Every wide row is capped at the content width and centred; on a phone the cap is wider
    // than the screen and changes nothing.
    val wide = Modifier.widthIn(max = contentWidth).fillMaxWidth()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(wide) {
                SectionTitle(stringResource(R.string.client_weekly_summary))
                WeeklySummaryTable(weeks = weeksChronological.sortedByDescending { it.endKey }, unit = unit)
            }
        }

        if (columns == 1) {
            item { Column(wide) { volumeSection() } }
            item { Column(wide) { fuelSection(true) } }
            item { Column(wide) { bodyweightSection() } }
            if (tapeLines.isNotEmpty()) item { Column(wide) { TapeCard(tapeLines) } }
            item { Column(wide) { e1rmHeading() } }
            items(e1rmByLift, key = { it.key }) { lift ->
                Column(wide) { liftChart(lift) }
            }
        } else {
            // Two columns: Training Volume | Fuel, their nutrients side by side, then Bodyweight | lifts.
            item {
                Row(wide, verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) { volumeSection() }
                    Column(Modifier.weight(1f)) { fuelSection(false) }
                }
            }
            if (nutrientBlocks.isNotEmpty()) {
                item {
                    Row(wide, verticalAlignment = Alignment.Top) {
                        nutrientBlocks.forEach { (heading, lines) ->
                            Column(Modifier.weight(1f)) { NutrientBlock(heading, lines) }
                        }
                    }
                }
            }
            // Bodyweight beside the first lift, then the rest of the lifts two by two, so a client
            // with eight lifts does not leave the left column empty for a whole screen.
            item {
                Row(wide, verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        bodyweightSection()
                        if (tapeLines.isNotEmpty()) TapeCard(tapeLines)
                    }
                    Column(Modifier.weight(1f)) {
                        e1rmHeading()
                        e1rmByLift.firstOrNull()?.let { lift -> liftChart(lift) }
                    }
                }
            }
            items(rowMajor(e1rmByLift.drop(1), 2), key = { row -> "lifts-${row.first().key}" }) { row ->
                Row(wide, verticalAlignment = Alignment.Top) {
                    row.forEach { lift -> Column(Modifier.weight(1f)) { liftChart(lift) } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        // Shown only when there is something: most clients never record a run, and an empty
        // stringResource(R.string.client_outdoor) heading would read as though they had and it was lost.
        if (hasOutdoor) {
            item { Column(wide) { SectionTitle(stringResource(R.string.client_outdoor)) } }
            if (columns == 1) {
                client.lastRoute?.let { route -> item { Column(wide) { LastRouteCard(route, distanceUnitFor(unit), client.name) } } }
                client.outdoorBests?.let { bests -> item { Column(wide) { PersonalBestsCard(bests, distanceUnitFor(unit)) } } }
                if (recentOutdoor.isNotEmpty()) item { Column(wide) { RecentOutdoorCard(recentOutdoor, distanceUnitFor(unit)) } }
            } else {
                // The route gets the larger share, and a taller canvas than on a phone.
                item {
                    Row(wide, verticalAlignment = Alignment.Top) {
                        client.lastRoute?.let { route ->
                            Column(Modifier.weight(1.25f)) { LastRouteCard(route, distanceUnitFor(unit), client.name, aspectRatio = 4f / 3f) }
                        }
                        Column(Modifier.weight(1f)) {
                            client.outdoorBests?.let { PersonalBestsCard(it, distanceUnitFor(unit)) }
                            if (recentOutdoor.isNotEmpty()) RecentOutdoorCard(recentOutdoor, distanceUnitFor(unit))
                        }
                    }
                }
            }
        }

        if (booked.groups.isNotEmpty()) {
            // By lift is about lifts. A send that booked only meals has none, so the chip would
            // open an empty card -- one mode is no choice, so no chips.
            val byLiftMode = bookedByLift && booked.byLift.isNotEmpty()
            item {
                Column(wide) {
                    SectionTitle(stringResource(R.string.client_booked))
                    if (booked.byLift.isNotEmpty()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !byLiftMode,
                                onClick = { bookedByLift = false },
                                label = { Text(stringResource(R.string.client_by_day)) }
                            )
                            FilterChip(
                                selected = byLiftMode,
                                onClick = { bookedByLift = true },
                                label = { Text(stringResource(R.string.client_by_lift)) }
                            )
                        }
                    }
                }
            }
            if (byLiftMode) {
                items(booked.byLift, key = { "lift-${it.key}" }) { lift ->
                    Column(wide) { BookedLiftCard(lift) }
                }
            } else {
                items(booked.groups, key = { "sent-${it.id}" }) { group ->
                    Column(wide) { BookedGroupCard(group) }
                }
            }
            // What a meal row does not claim, once, under the card that has one.
            booked.mealFooter?.let { note ->
                item {
                    Column(wide) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = DclMuted,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            // Permanently, whatever is above it: Coach knows what it handed to a chooser and
            // nothing after that.
            item {
                Column(wide) {
                    Text(
                        text = booked.footer,
                        style = MaterialTheme.typography.bodySmall,
                        color = DclMuted,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        item {
            Column(wide) {
                SectionTitle(stringResource(R.string.client_session_log))
                if (sessionDays.isEmpty()) {
                    Text(
                        text = stringResource(R.string.client_no_sessions),
                        style = MaterialTheme.typography.bodyMedium,
                        color = DclMuted,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
        items(sessionDays, key = { it.dayKey }) { day ->
            Column(wide) {
                DayLogCard(day = day, unit = unit, effort = effort)
                HorizontalDivider()
            }
        }

        // At the foot of the page, as Coach web has it: out of the way of reading a client, and
        // behind a confirmation that says what goes.
        item {
            Column(wide) {
                OutlinedButton(
                    onClick = onRemove,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
                    colors = dclOutlinedButtonColors()
                ) { Text(stringResource(R.string.client_remove_this_client)) }
            }
        }
    }
}

/** A heading and its lines; shown only when a caller has lines to show. */
/* ---------------- booked ----------------
 *
 * **Counting, never grading.** Every day row is the same weight and the same colour, whichever of
 * the four states it is in. The nearest precedent on this page goes the other way -- a chart's
 * muted series, a nutrient line's grey -- and this deliberately does not follow it. A booked day
 * nobody logged is a person's week, not a number on a dial.
 */

/* One block of the card, drawn as it always was and **said as one sentence**.
 *
 * Compose gives every `Text` its own accessibility node, so the seven lines of a lift arrive as
 * seven stops with the word that named the numbers two swipes behind them.
 * `clearAndSetSemantics` rather than `semantics(mergeDescendants = true)`: it leaves the subtree
 * with exactly one source of text, so there is no question of whether the drawn lines are still
 * announced beneath the sentence. Only ever used on a block of plain `Text`s -- it would clear an
 * action too, and a block that holds one says so where it is applied. The sentence is [PlanLog]'s;
 * this only decides that the block is one thing.
 */
private fun Modifier.saidAs(sentence: String): Modifier =
    clearAndSetSemantics { contentDescription = sentence }

/** A glyph drawn as an affordance is not a word. `▸` announced is junk; the state it stands for
 *  is on the row itself, as `stateDescription`. */
private fun Modifier.drawnOnly(): Modifier = clearAndSetSemantics { }

@Composable
private fun BookedSetRow(row: PlanLog.SetRow) {
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        Text(
            text = "${row.label} ",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
        // The groups and the clause. "each side" is what makes three rows six, so a view that
        // draws the groups and forgets the suffix prints a plan nobody wrote.
        Text(text = row.text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun BookedExercise(ex: PlanLog.ExerciseLines, heading: String) {
    Column(Modifier.padding(vertical = 4.dp).saidAs(ex.spoken)) {
        Text(text = heading, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        ex.sideLine?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium, color = DclMuted) }
        ex.countLine?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium, color = DclMuted) }
        ex.asked?.let { BookedSetRow(it) }
        ex.logged?.let { BookedSetRow(it) }
        ex.substitution?.let { Text(text = it, style = MaterialTheme.typography.bodyMedium, color = DclMuted) }
    }
}

/**
 * The meals a day booked, and what the log holds at each slot.
 *
 * Two separate statements, never one: the bold row is Coach's own record of what it booked, the
 * muted row under it is what the client's log holds at that meal, and nothing anywhere says they
 * are the same dish. The context line above them all is what stops "Nothing logged at lunch" being
 * read as "they ate nothing" -- see `PlanLog.MEAL_NOTE`, which sits under the card saying so in
 * words.
 */
@Composable
private fun BookedMeals(day: PlanLog.DayRow) {
    if (day.meals.isEmpty()) return
    Column(Modifier.padding(top = 8.dp)) {
        Text(
            text = stringResource(R.string.plan_log_meals),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        day.foodContext?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = DclMuted,
                modifier = Modifier.saidAs(day.spokenFoodContext.orEmpty())
            )
        }
        day.meals.forEach { meal ->
            // The booked row and the logged row stay two announcements, as they are two
            // statements: one node joining them would claim the join this card exists to refuse.
            Column(Modifier.padding(top = 6.dp)) {
                Text(
                    text = meal.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.saidAs(meal.spokenTitle)
                )
                meal.logged?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DclMuted,
                        modifier = Modifier.saidAs(meal.spokenLogged.orEmpty())
                    )
                }
            }
        }
    }
}

@Composable
private fun BookedDay(day: PlanLog.DayRow) {
    val hasDetail = day.exercises.isNotEmpty() || day.alsoLogged.isNotEmpty() || day.meals.isNotEmpty()
    var expanded by rememberSaveable(day.key) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            Modifier.fillMaxWidth()
                // The row is one thing to a reader: its four clauses as one sentence, and the
                // open/closed state it drew with a glyph said as a state rather than a character.
                //
                // **The two `Text`s carry no semantics of their own** (`drawnOnly`), so this
                // subtree has exactly one source of text however Compose splits it into nodes.
                // Measured on the emulator: a `clickable` emits a node of its own around the row,
                // and leaving the drawn text in place beneath it left a reader hearing the `·`
                // line after the sentence.
                .then(
                    if (hasDetail) Modifier.clickable(
                        onClickLabel = if (expanded) stringResource(R.string.client_close_day) else stringResource(R.string.client_open_day)
                    ) { expanded = !expanded } else Modifier
                )
                .semantics(mergeDescendants = true) {
                    contentDescription = day.spoken
                    if (hasDetail) {
                        stateDescription = if (expanded) str(R.string.expanded) else str(R.string.collapsed)
                    }
                },
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // The same weight and the same colour in all four states.
            Text(
                text = day.text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.drawnOnly()
            )
            if (hasDetail) {
                Text(
                    text = if (expanded) "▾" else "▸",
                    style = MaterialTheme.typography.bodyLarge,
                    color = DclMuted,
                    modifier = Modifier.drawnOnly()
                )
            }
        }
        if (expanded) {
            day.exercises.forEach { BookedExercise(it, it.title) }
            if (day.alsoLogged.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.plan_log_also_logged),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
                day.alsoLogged.forEach {
                    Text(
                        text = it.text,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.saidAs(it.spoken)
                    )
                }
            }
            BookedMeals(day)
        }
    }
}

@Composable
private fun BookedGroupCard(group: PlanLog.Group) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), border = dclCardBorder()) {
        Column(Modifier.padding(16.dp)) {
            // One head line per send. Two sends are two records -- see PlanLog.Group -- so a week
            // a coach booked to train in one link and to eat in another says both, above the one
            // list of days they made between them. **A screen that draws only the first leaves
            // rows under a head line that does not account for them**, which is the quiet lie the
            // grouping exists to avoid.
            group.sends.forEachIndexed { index, send ->
                if (index > 0) Spacer(Modifier.height(3.dp))
                Text(
                    text = send.head,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.saidAs(send.spokenHead)
                )
            }
            Spacer(Modifier.height(8.dp))
            group.days.forEach { BookedDay(it) }
        }
    }
}

@Composable
private fun BookedLiftCard(lift: PlanLog.LiftRows) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), border = dclCardBorder()) {
        Column(Modifier.padding(16.dp)) {
            Text(text = lift.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            lift.entries.forEach { entry ->
                Column(Modifier.padding(top = 8.dp).saidAs(
                    listOf(entry.spokenWhen, entry.exercise.spoken).joinToString(". ")
                )) {
                    Text(text = entry.whenText, style = MaterialTheme.typography.bodyMedium, color = DclMuted)
                    // A day with nothing logged against this lift says so in the rule's own words.
                    if (entry.exercise.state != "logged") {
                        Text(text = entry.exercise.title, style = MaterialTheme.typography.bodyMedium)
                    }
                    entry.exercise.sideLine?.let {
                        Text(text = it, style = MaterialTheme.typography.bodyMedium, color = DclMuted)
                    }
                    entry.exercise.countLine?.let {
                        Text(text = it, style = MaterialTheme.typography.bodyMedium, color = DclMuted)
                    }
                    entry.exercise.asked?.let { BookedSetRow(it) }
                    entry.exercise.logged?.let { BookedSetRow(it) }
                    entry.exercise.substitution?.let {
                        Text(text = it, style = MaterialTheme.typography.bodyMedium, color = DclMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun NutrientBlock(heading: String, lines: List<String>) {
    if (lines.isEmpty()) return
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(text = heading, style = MaterialTheme.typography.titleSmall)
        lines.forEach { line ->
            Text(text = line, style = MaterialTheme.typography.bodyMedium, color = DclMuted)
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

private val TABLE_COLUMN_WIDTH = 76.dp

@Composable
private fun WeeklySummaryTable(weeks: List<WeekStats>, unit: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(horizontal = 16.dp).horizontalScroll(rememberScrollState())) {
        TableRow(
            listOf(
                stringResource(R.string.table_week), stringResource(R.string.table_sessions),
                stringResource(R.string.table_sets), stringResource(R.string.table_volume),
                stringResource(R.string.table_kcal), stringResource(R.string.table_protein),
                stringResource(R.string.table_protein_percent), stringResource(R.string.table_steps)
            ),
            bold = true
        )
        HorizontalDivider()
        weeks.forEach { week ->
            TableRow(
                listOf(
                    week.endKey,
                    week.sessions.toString(),
                    week.sets.toString(),
                    formatWeight(week.volume, unit),
                    formatOrDash(week.kcalAvg),
                    formatOrDash(week.proteinAvg),
                    formatPercentOrDash(week.proteinHitRate),
                    formatOrDash(week.stepsAvg)
                )
            )
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, bold: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        cells.forEach { cell ->
            Text(
                text = cell,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(TABLE_COLUMN_WIDTH)
            )
        }
    }
}

@Composable
private fun DayLogCard(day: TrainingDay, unit: String, effort: EffortScale, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable(day.dayKey) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(text = day.dayKey, style = MaterialTheme.typography.titleMedium)
                (day.sessionName ?: day.focus ?: day.outdoor.firstOrNull()?.let { outdoorTypeLabel(it.type) })?.let {
                    Text(text = it, style = MaterialTheme.typography.bodyMedium, color = DclMuted)
                }
            }
            Text(
                text = if (expanded) "▾" else "▸",
                style = MaterialTheme.typography.titleMedium,
                color = DclMuted
            )
        }

        if (expanded) {
            Spacer(modifier = Modifier.height(8.dp))
            day.sets.forEach { set -> SetLine(set = set, unit = unit, effort = effort) }
            day.outdoor.forEach { activity ->
                Text(
                    text = "${outdoorTypeLabel(activity.type) ?: stringResource(R.string.outdoor_activity)} · ${activitySummary(activity, distanceUnitFor(unit))}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
            dayNutrientLines(day.nutrientTotals).forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DclMuted,
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SetLine(set: ExerciseSet, unit: String, effort: EffortScale, modifier: Modifier = Modifier) {
    Text(
        text = formatSetLine(set, unit, effort),
        style = MaterialTheme.typography.bodyMedium,
        color = if (set.isWarmup) DclMuted else MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(vertical = 2.dp)
    )
}

/**
 * A client's tape measurements: the latest per site and the earliest beside it, in their unit
 * ([Tape.lines]). Shown, never graded -- plain text in the ordinary text style, with nothing saying
 * which way a measurement went, and no roster column anywhere.
 */
@Composable
private fun TapeCard(lines: List<String>) {
    SectionTitle(stringResource(R.string.client_tape))
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), border = dclCardBorder()) {
        Column(Modifier.padding(16.dp)) {
            lines.forEach { line ->
                Text(text = line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp))
            }
        }
    }
}

@Composable
private fun OutdoorCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), border = dclCardBorder()) {
        Column(Modifier.padding(16.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

/** Label over value, evenly across the card -- Distance / Time / Pace, and each type's bests. */
@Composable
private fun OutdoorStats(stats: List<Pair<String, String>>) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        stats.forEach { (label, value) ->
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.bodySmall, color = DclMuted)
                Text(text = value, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun LastRouteCard(route: LastRoute, distanceUnit: String, clientName: String, aspectRatio: Float = 2f) {
    val points = remember(route.polyline) { OutdoorShare.decodePolyline(route.polyline) }
    val context = LocalContext.current
    // The kit's one way to a store; null (a file that will not open) leaves the plain line.
    val store = remember(context) { runCatching { StreetStore.standard(context) }.getOrNull() }
    val revision = store?.revision?.collectAsState()?.value
    val writing = store?.writing?.collectAsState()?.value ?: false
    var downloading by rememberSaveable { mutableStateOf(false) }
    OutdoorCard(stringResource(R.string.client_last_route)) {
        // The route over streets the coach downloaded; the hand-drawn line when no area covers it.
        RouteMap(points, aspectRatio = aspectRatio, fallback = { m -> RouteCanvas(points, m, aspectRatio) })
        // Offered only while the route is the plain line, and never while a write has maps paused.
        val bounds = remember(points) { MapBounds.around(points) }
        val decision = remember(points, store, revision, writing) {
            if (store == null) RouteMapDecision.LINE
            else RouteMapDecision.decide(points, writing) { store.covers(it) }
        }
        if (store != null && offersStreetDownload(points.size, bounds != null, decision == RouteMapDecision.LINE, writing)) {
            TextButton(onClick = { downloading = true }, colors = dclTextButtonColors()) {
                Text(stringResource(R.string.client_download_streets_for_this_route))
            }
        }
        if (downloading && store != null && bounds != null) {
            StreetsSheet(
                plan = StreetAreaPlan.forRoute(bounds),
                name = stringResource(R.string.client_route_name, clientName),
                store = store,
                note = stringResource(R.string.client_route_note),
                onDone = { downloading = false },
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = outdoorTypeLabel(route.type) ?: stringResource(R.string.outdoor_activity), style = MaterialTheme.typography.bodyMedium)
            Text(text = formatRouteDate(route.startedAtEpochSec), style = MaterialTheme.typography.bodyMedium, color = DclMuted)
        }
        OutdoorStats(listOf(
            stringResource(R.string.client_distance) to formatActivityDistance(route.distanceMeters, distanceUnit),
            stringResource(R.string.client_time) to formatActivityDuration(route.durationSec),
            stringResource(R.string.client_pace) to (activityPace(route.distanceMeters, route.durationSec, distanceUnit) ?: "—")
        ))
        Text(
            text = stringResource(R.string.client_route_trimmed),
            style = MaterialTheme.typography.bodySmall,
            color = DclMuted
        )
    }
}

@Composable
private fun PersonalBestsCard(bests: List<OutdoorBest>, distanceUnit: String) {
    OutdoorCard(stringResource(R.string.client_personal_bests)) {
        bests.forEach { best ->
            Text(text = bestHeading(best), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            OutdoorStats(bestStats(best, distanceUnit))
        }
    }
}

@Composable
private fun RecentOutdoorCard(days: List<TrainingDay>, distanceUnit: String) {
    OutdoorCard(stringResource(R.string.client_recent)) {
        days.forEach { day ->
            day.outdoor.forEach { activity ->
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = "${formatShortDay(day.dayKey)} · ${outdoorTypeLabel(activity.type) ?: stringResource(R.string.outdoor_activity)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(text = activitySummary(activity, distanceUnit), style = MaterialTheme.typography.bodyMedium, color = DclMuted)
                }
            }
        }
    }
}
