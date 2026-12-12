package com.dugcanlift.coach.ui

import com.dugcanlift.coach.KitWords
import com.dugcanlift.coach.str

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dugcanlift.coach.data.CookModeHold
import com.dugcanlift.coach.data.CookPlanWeek
import com.dugcanlift.coach.data.Recipe
import com.dugcanlift.coach.data.cookIngredientLines
import com.dugcanlift.coach.data.cookModeFor
import com.dugcanlift.coach.ui.theme.DclAccentText
import com.dugcanlift.coach.ui.theme.dclOutlinedButtonColors
import com.dugcanlift.coach.ui.theme.dclTextButtonColors
import com.dugcanlift.kit.CookMode
import kotlinx.coroutines.launch

/**
 * Cook mode (spec section 2): a recipe one step at a time, in large type, full screen. Swipe or Back
 * and Next to move ("Step 3 of 8"; Next stops at the last step), and Ingredients for the recipe's
 * lines scaled to the servings set in its sheet. Numbers inside a step never scale. A recipe with no
 * steps says so and offers Edit, never an empty screen.
 *
 * The paging and scaling are the kit's [CookMode]; the screen hold is [CookModeHold]. A coach reading
 * a recipe aloud to a client is the use, so the screen stays on while this is open and in front.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookModeScreen(recipe: Recipe, onClose: () -> Unit, onEdit: () -> Unit) {
    // The step and the servings, saved with the screen so a rotation keeps the coach's place.
    val start = remember(recipe.id) { cookModeFor(recipe) }
    var index by rememberSaveable(recipe.id) { mutableIntStateOf(0) }
    var servings by rememberSaveable(recipe.id) { mutableDoubleStateOf(start.servings) }
    val mode: CookMode = remember(recipe, index, servings) {
        start.goTo(index).let { it.stepServings(servings - it.servings) }
    }
    var showingIngredients by rememberSaveable(recipe.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        HoldScreenOn()
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        recipe.name.ifBlank { stringResource(R.string.untitled) },
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).semantics { heading() }
                    )
                    TextButton(onClick = onClose, colors = dclTextButtonColors()) { Text(stringResource(R.string.cookmode_close)) }
                }

                if (!mode.hasSteps) {
                    Column(
                        Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(stringResource(R.string.kit_cook_no_steps), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onEdit) { Text(stringResource(R.string.cookmode_edit)) }
                    }
                    return@Column
                }

                val pager = rememberPagerState(initialPage = mode.index) { mode.steps.size }
                val scope = rememberCoroutineScope()
                // A swipe lands here; Back and Next move the pager, which lands here too.
                LaunchedEffect(pager.currentPage) { index = mode.goTo(pager.currentPage).index }
                val moveTo: (CookMode) -> Unit = { next -> scope.launch { pager.animateScrollToPage(next.index) } }

                Text(mode.stepLabel(KitWords.cookMode), style = MaterialTheme.typography.labelLarge, color = DclAccentText)
                Spacer(Modifier.height(8.dp))
                HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                    // A long step scrolls within its page rather than being cut off.
                    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        Text(
                            mode.steps[page],
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.widthIn(max = 720.dp).padding(vertical = 8.dp)
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { moveTo(mode.back()) },
                        enabled = mode.canGoBack,
                        colors = dclOutlinedButtonColors()
                    ) { Text(stringResource(R.string.cookmode_back)) }
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = { showingIngredients = true },
                        enabled = recipe.rawIngredients.isNotEmpty(),
                        colors = dclTextButtonColors()
                    ) { Text(stringResource(R.string.cookmode_ingredients)) }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = { moveTo(mode.next()) }, enabled = mode.canGoNext) { Text(stringResource(R.string.cookmode_next)) }
                }
            }
        }

        if (showingIngredients) {
            ModalBottomSheet(onDismissRequest = { showingIngredients = false }) {
                Column(
                    Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())
                ) {
                    Text(stringResource(R.string.cookmode_ingredients), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(8.dp))
                    // By 1, never below 1, from the recipe's own servings.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { servings = mode.stepServings(-CookMode.SERVINGS_STEP).servings },
                            enabled = mode.servings > CookMode.MIN_SERVINGS,
                            modifier = Modifier.semantics { contentDescription = str(R.string.fewer_servings) },
                            colors = dclOutlinedButtonColors()
                        ) { Text("−") }
                        Text(
                            CookPlanWeek.servingsLabel(mode.servings),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        OutlinedButton(
                            onClick = { servings = mode.stepServings(CookMode.SERVINGS_STEP).servings },
                            modifier = Modifier.semantics { contentDescription = str(R.string.more_servings) },
                            colors = dclOutlinedButtonColors()
                        ) { Text("+") }
                    }
                    Spacer(Modifier.height(12.dp))
                    cookIngredientLines(recipe, mode).forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
            }
        }
    }
}

/**
 * Keeps this window's screen on while Cook mode is open and the app is in front, through
 * [CookModeHold]: held on resume, let go on pause (the app leaving the foreground) and when Cook
 * mode closes.
 */
@Composable
private fun HoldScreenOn() {
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(view, lifecycle) {
        val hold = CookModeHold { view.keepScreenOn = it }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> hold.resumed()
                Lifecycle.Event.ON_PAUSE -> hold.paused()
                else -> Unit
            }
        }
        // Adding the observer replays the current state, so an already-resumed screen holds at once.
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            hold.closed()
        }
    }
}
