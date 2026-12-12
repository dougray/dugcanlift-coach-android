package com.dugcanlift.coach.ui

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.KitWords
import com.dugcanlift.coach.R

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dugcanlift.coach.data.Client
import com.dugcanlift.coach.data.CookPlanWeek
import com.dugcanlift.coach.data.FillSuggestion
import com.dugcanlift.coach.data.FillWeekInput
import com.dugcanlift.coach.data.FillWeekReview
import com.dugcanlift.coach.data.PlanWeek
import com.dugcanlift.coach.data.PlannedMeal
import com.dugcanlift.coach.data.Recipe
import com.dugcanlift.coach.ui.adaptive.AdaptiveLayout
import com.dugcanlift.coach.ui.theme.dclCardBorder
import com.dugcanlift.coach.ui.theme.dclOutlinedButtonColors
import com.dugcanlift.coach.ui.theme.dclTextButtonColors
import com.dugcanlift.kit.DayKey
import com.dugcanlift.kit.FillWeek
import com.dugcanlift.kit.RecipeTags

/**
 * Fill this week (Cook week tools, spec 19): the settings and Suggest, then the review, in one
 * full-screen dialog. Nothing is booked until "Add N meals to the plan"; Back drops the suggestions
 * and Cancel closes. The rules are `FillWeekInput` / `FillWeekReview` and the kit's `FillWeek`.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FillWeekDialog(
    client: Client,
    clients: List<Client>,
    week: PlanWeek,
    recipes: List<Recipe>,
    /** Every planned meal in the library; only this client's in [week] are read. */
    meals: List<PlannedMeal>,
    onCancel: () -> Unit,
    onAdd: (List<PlannedMeal>) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("cook", android.content.Context.MODE_PRIVATE) }
    var slots by remember { mutableStateOf(FillWeekInput.slotsFrom(prefs.getString(FillWeekInput.SLOTS_KEY, null))) }
    var chip by rememberSaveable { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<FillWeek.Result?>(null) }
    var suggestions by remember { mutableStateOf<List<FillSuggestion>>(emptyList()) }

    val recipesById = recipes.associateBy { it.id }
    val goal = FillWeekInput.goal(clients, client.id)
    val planned = CookPlanWeek.inWeek(meals.filter { it.clientId == client.id }, week)
    val tagChips = RecipeTags.chips(recipes.map { it.tags })
    val shown = result

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        title = { Text(FillWeekInput.BUTTON) },
                        navigationIcon = {
                            TextButton(onClick = onCancel, colors = dclTextButtonColors()) { Text(FillWeekReview.CANCEL) }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                    )
                }
            ) { padding ->
                Column(
                    Modifier.padding(padding).padding(horizontal = 16.dp).fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .widthIn(max = AdaptiveLayout.MAX_CONTENT_DP.dp)
                ) {
                    if (shown == null) {
                        FillWeekInput.intro(client.name).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        Spacer(Modifier.height(16.dp))
                        Text(FillWeekInput.MEALS_TO_FILL, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FillWeek.MEAL_WORDS.forEach { slot ->
                                val on = slot in slots
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.toggleable(on, role = Role.Checkbox, onValueChange = { now ->
                                        slots = FillWeek.MEAL_WORDS.filter { if (it == slot) now else it in slots }
                                        // Remembered on this device, not per client and not in a backup.
                                        prefs.edit().putString(FillWeekInput.SLOTS_KEY, FillWeekInput.slotsToStore(slots)).apply()
                                    })
                                ) {
                                    Checkbox(checked = on, onCheckedChange = null)
                                    Text(CookPlanWeek.slotLabel(slot))
                                }
                            }
                        }
                        if (tagChips.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text(FillWeekInput.RECIPES, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                FilterChip(selected = chip == null, onClick = { chip = null }, label = { Text(stringResource(R.string.fill_all)) })
                                tagChips.forEach { tag ->
                                    FilterChip(selected = chip == tag, onClick = { chip = if (chip == tag) null else tag }, label = { Text(tag) })
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        FillWeekInput.RULES.forEach {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                val r = FillWeek.suggest(
                                    FillWeekInput.request(DayKey.today(), week, slots, chip, clients, client.id, recipes, meals)
                                )
                                result = r
                                suggestions = FillWeekReview.suggestions(r)
                            },
                            enabled = slots.isNotEmpty()
                        ) { Text(FillWeekInput.SUGGEST) }
                    } else {
                        FillWeek.summary(shown, KitWords.fillWeek).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        Spacer(Modifier.height(12.dp))
                        FillWeekReview.days(shown).forEach { day ->
                            ReviewDay(
                                day = day,
                                planned = planned,
                                suggestions = suggestions,
                                recipes = recipes,
                                recipesById = recipesById,
                                goal = goal,
                                onSuggestions = { suggestions = it }
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FillWeekReview.addLabel(suggestions.size)?.let { label ->
                                Button(onClick = { onAdd(FillWeekReview.book(suggestions, recipesById, client.id)) }) { Text(label) }
                            }
                            // Back drops the suggestions: Suggest runs again from the plan as it is.
                            OutlinedButton(
                                onClick = { result = null; suggestions = emptyList() },
                                colors = dclOutlinedButtonColors()
                            ) { Text(FillWeekReview.BACK) }
                            TextButton(onClick = onCancel, colors = dclTextButtonColors()) { Text(FillWeekReview.CANCEL) }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

/** One day of the review: its heading and lines as they would read, then each slot's meals. */
@Composable
private fun ReviewDay(
    day: String,
    planned: List<PlannedMeal>,
    suggestions: List<FillSuggestion>,
    recipes: List<Recipe>,
    recipesById: Map<String, Recipe>,
    goal: com.dugcanlift.kit.PlanDayTotals.Figures?,
    onSuggestions: (List<FillSuggestion>) -> Unit
) {
    val dayLabel = formatShortDay(day)
    Card(Modifier.fillMaxWidth(), border = dclCardBorder()) {
        Column(Modifier.padding(12.dp)) {
            Text(dayLabel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            FillWeekReview.dayLines(day, planned, suggestions, recipesById, goal).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = true)
            }
            CookPlanWeek.SLOTS.forEach { slot ->
                val here = CookPlanWeek.at(planned, day, slot)
                val picked = suggestions.filter { it.day == day && it.slot == slot }
                if (here.isEmpty() && picked.isEmpty()) return@forEach
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Text(
                    CookPlanWeek.slotLabel(slot),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                here.forEach { meal ->
                    val name = meal.recipeName.ifBlank { recipesById[meal.recipeId]?.name ?: stringResource(R.string.deleted_recipe) }
                    Text("${FillWeekReview.ALREADY_PLANNED} $name", style = MaterialTheme.typography.bodyMedium)
                }
                picked.forEach { s ->
                    val name = recipesById[s.recipeId]?.name?.ifBlank { stringResource(R.string.untitled) } ?: stringResource(R.string.deleted_recipe)
                    Text(name, style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SuggestionServingsMenu(s.servings, name) { onSuggestions(FillWeekReview.withServings(suggestions, s.key, it)) }
                        Spacer(Modifier.weight(1f))
                        // The plan's own picker; what it returns is what is booked.
                        AddMealMenu(
                            recipes = recipes,
                            description = FillWeekReview.changeName(dayLabel, slot),
                            label = stringResource(R.string.change),
                            onBook = { onSuggestions(FillWeekReview.withRecipe(suggestions, s.key, it.id)) }
                        )
                        TextButton(
                            onClick = { onSuggestions(FillWeekReview.without(suggestions, s.key)) },
                            modifier = Modifier.semantics { contentDescription = FillWeekReview.removeName(name) },
                            colors = dclTextButtonColors()
                        ) { Text(stringResource(R.string.fill_remove)) }
                    }
                }
            }
        }
    }
}

/** A suggestion's servings: the plan's menu, 0.5 to 4. */
@Composable
private fun SuggestionServingsMenu(servings: Double, recipeName: String, onServings: (Double) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.semantics { contentDescription = FillWeekReview.servingsName(recipeName) },
            colors = dclOutlinedButtonColors()
        ) { Text(CookPlanWeek.servingsLabel(servings)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            CookPlanWeek.SERVING_OPTIONS.forEach { count ->
                DropdownMenuItem(text = { Text(CookPlanWeek.servingsLabel(count)) }, onClick = { open = false; onServings(count) })
            }
        }
    }
}
