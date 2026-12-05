package com.dugcanlift.coach.ui.adaptive
import com.dugcanlift.coach.str

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** The four places the rail leads. A client's page belongs to [ROSTER]. */
enum class TopLevel(private val labelId: Int) {
    ROSTER(R.string.nav_roster), TRAIN(R.string.nav_train), COOK(R.string.nav_cook), CONNECT(R.string.nav_connect);

    val label: String get() = str(labelId)
}

/**
 * The rail for medium and expanded windows, replacing the roster's bottom bar of text buttons.
 * A rail rather than a permanent drawer at expanded too: the roster's list and a client's page
 * already share that width, and a 240 dp drawer would take a chart column away to repeat four
 * words the rail already shows.
 */
@Composable
fun CoachNavigationRail(current: TopLevel?, onSelect: (TopLevel) -> Unit, modifier: Modifier = Modifier) {
    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Start + WindowInsetsSides.Bottom)
    ) {
        Spacer(Modifier.height(12.dp))
        TopLevel.entries.forEach { destination ->
            NavigationRailItem(
                selected = current == destination,
                onClick = { onSelect(destination) },
                icon = { Icon(railIcon(destination), contentDescription = null) },
                label = { Text(destination.label) }
            )
        }
    }
}

/**
 * The phone's navigation: the rail's four destinations as a Material NavigationBar, with the same
 * hand-drawn glyphs and selected state, so the information architecture no longer changes with
 * window width.
 */
@Composable
fun CoachNavigationBar(current: TopLevel?, onSelect: (TopLevel) -> Unit, modifier: Modifier = Modifier) {
    NavigationBar(modifier = modifier, containerColor = MaterialTheme.colorScheme.surface) {
        TopLevel.entries.forEach { destination ->
            NavigationBarItem(
                selected = current == destination,
                onClick = { onSelect(destination) },
                icon = { Icon(railIcon(destination), contentDescription = null) },
                label = { Text(destination.label) }
            )
        }
    }
}

/**
 * Up, as Android draws it: an arrow in the top bar's navigation slot rather than the word "Back".
 * Hand-drawn like the rail's glyphs, for the same no-icon-library reason.
 */
@Composable
fun BackArrowButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(BackArrowIcon, contentDescription = stringResource(R.string.back))
    }
}

/**
 * Items in rows of [columns] equal-width cells, each row as tall as its tallest cell. A plain
 * `Row` per line rather than `LazyVerticalGrid`, so it can sit inside the screens' existing
 * `LazyColumn`s next to headings and buttons that span the whole width.
 */
@Composable
fun <T> GridRow(cells: List<T>, columns: Int, modifier: Modifier = Modifier, gap: Float = AdaptiveLayout.GRID_GAP_DP,
                cell: @Composable (T) -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(gap.dp)
    ) {
        cells.forEach { item ->
            Box(Modifier.weight(1f).fillMaxHeight()) { cell(item) }
        }
        repeat(columns - cells.size) { Spacer(Modifier.weight(1f)) }
    }
}

// Drawn here rather than taken from material-icons: four glyphs do not justify a dependency, and
// this app already draws its own charts for the same reason.

private fun railIcon(destination: TopLevel): ImageVector = when (destination) {
    TopLevel.ROSTER -> RosterIcon
    TopLevel.TRAIN -> TrainIcon
    TopLevel.COOK -> CookIcon
    TopLevel.CONNECT -> ConnectIcon
}

private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(block).build()

private fun PathBuilder.rect(l: Float, t: Float, r: Float, b: Float) {
    moveTo(l, t); lineTo(r, t); lineTo(r, b); lineTo(l, b); close()
}

private fun PathBuilder.circle(cx: Float, cy: Float, radius: Float) {
    moveTo(cx - radius, cy)
    arcToRelative(radius, radius, 0f, true, true, radius * 2, 0f)
    arcToRelative(radius, radius, 0f, true, true, -radius * 2, 0f)
    close()
}

private val Ink = SolidColor(Color.Black)

/** A list of people: a dot and a line, three times. */
private val RosterIcon = icon("Roster") {
    path(fill = Ink) {
        listOf(6f, 12f, 18f).forEach { y ->
            circle(5f, y, 1.8f)
            rect(9f, y - 1f, 21f, y + 1f)
        }
    }
}

/** A dumbbell. */
private val TrainIcon = icon("Train") {
    path(fill = Ink) {
        rect(2f, 9.5f, 4f, 14.5f)
        rect(4.5f, 6.5f, 8f, 17.5f)
        rect(8f, 11f, 16f, 13f)
        rect(16f, 6.5f, 19.5f, 17.5f)
        rect(20f, 9.5f, 22f, 14.5f)
    }
}

/** A pot with a lid. */
private val CookIcon = icon("Cook") {
    path(fill = Ink) {
        rect(11f, 4.5f, 13f, 6.5f)
        rect(3f, 7.5f, 21f, 9.5f)
        rect(5f, 10.5f, 19f, 19.5f)
        rect(1.5f, 11.5f, 5f, 13f)
        rect(19f, 11.5f, 22.5f, 13f)
    }
}

/** Three joined nodes -- sharing, invites, a backup moving between devices. */
private val ConnectIcon = icon("Connect") {
    path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
        moveTo(6f, 12f); lineTo(18f, 5.5f)
        moveTo(6f, 12f); lineTo(18f, 18.5f)
    }
    path(fill = Ink) {
        circle(6f, 12f, 2.8f)
        circle(18f, 5.5f, 2.8f)
        circle(18f, 18.5f, 2.8f)
    }
}

// Declared after Ink: top-level vals initialise in file order.
/** A left arrow: a shaft and two strokes for the head. */
private val BackArrowIcon = icon("Back") {
    path(stroke = Ink, strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
        moveTo(20f, 12f); lineTo(4.5f, 12f)
        moveTo(11f, 5.5f); lineTo(4.5f, 12f); lineTo(11f, 18.5f)
    }
}
