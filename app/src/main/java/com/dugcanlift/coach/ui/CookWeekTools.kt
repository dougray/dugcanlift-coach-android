package com.dugcanlift.coach.ui

import com.dugcanlift.coach.str

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R

import android.content.ClipData
import android.content.ClipDescription
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dugcanlift.coach.data.Client
import com.dugcanlift.coach.data.CoachShopping
import com.dugcanlift.coach.data.CookPlanWeek
import com.dugcanlift.coach.data.PlannedMeal
import com.dugcanlift.coach.data.Recipe
import com.dugcanlift.coach.ui.theme.DclAccent
import com.dugcanlift.coach.ui.theme.dclOutlinedButtonColors
import com.dugcanlift.coach.ui.theme.dclTextButtonColors

/*
 * Cook week tools (LIFT superproject spec 2026-12-02, sections 20 and 30): the Move dialog, a meal's
 * drag and each slot's drop, and "Add all to the list". The rules are values in `data/`
 * (`CookPlanWeek.move`, `CoachShoppingList.build(portions)`); this file only draws them.
 */

/** The drag's own type: no other app reads it, and the drag never leaves this app (no global flag). */
internal const val MEAL_DRAG_MIME = "application/x-dugcanlift-meal"

/**
 * A planned meal can be dragged from here by a long press: the drag carries only its id. Move does
 * the same without a drag, so this is never the only way.
 */
internal fun Modifier.mealDragSource(meal: PlannedMeal, label: String): Modifier = dragAndDropSource { _ ->
    DragAndDropTransferData(
        clipData = ClipData(ClipDescription(label, arrayOf(MEAL_DRAG_MIME)), ClipData.Item(meal.id)),
        localState = meal.id
    )
}

/** The meal id a drop carries, or null for anything that is not one of ours. */
private fun DragAndDropEvent.mealId(): String? {
    val event = toAndroidDragEvent()
    (event.localState as? String)?.let { return it }
    return event.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
}

/**
 * One meal slot as a drop target: a meal dropped here moves to [day] at [slot] (beside whatever is
 * there). The slot under the drag is outlined in the accent; no words.
 */
@Composable
internal fun MealSlotDropTarget(
    day: String,
    slot: String,
    onDropMeal: (mealId: String, day: String, slot: String) -> Unit,
    content: @Composable () -> Unit
) {
    var hovered by remember(day, slot) { mutableStateOf(false) }
    val target = remember(day, slot, onDropMeal) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                hovered = false
                val id = event.mealId() ?: return false
                onDropMeal(id, day, slot)
                return true
            }
            override fun onEntered(event: DragAndDropEvent) { hovered = true }
            override fun onExited(event: DragAndDropEvent) { hovered = false }
            override fun onEnded(event: DragAndDropEvent) { hovered = false }
        }
    }
    Column(
        Modifier
            .dragAndDropTarget(shouldStartDragAndDrop = { MEAL_DRAG_MIME in it.mimeTypes() }, target = target)
            .border(2.dp, if (hovered) DclAccent else Color.Transparent, RoundedCornerShape(6.dp))
    ) { content() }
}

/**
 * Move without dragging: the day (the plan's shown days, as the plan labels them) and the meal,
 * starting on the meal's own; Move is off until one changes.
 */
@Composable
internal fun MoveMealDialog(
    meal: PlannedMeal,
    name: String,
    days: List<String>,
    onDismiss: () -> Unit,
    onMove: (day: String, slot: String) -> Unit
) {
    var day by rememberSaveable(meal.id) { mutableStateOf(meal.dayKey) }
    var slot by rememberSaveable(meal.id) { mutableStateOf(CookPlanWeek.slotOf(meal)) }
    val changed = day != meal.dayKey || slot != CookPlanWeek.slotOf(meal)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(CookPlanWeek.moveTitle(name)) },
        text = {
            Column {
                PickerRow(stringResource(R.string.cookweek_day), formatShortDay(day), days, { formatShortDay(it) }) { day = it }
                Spacer(Modifier.height(8.dp))
                PickerRow(stringResource(R.string.cookweek_meal), CookPlanWeek.slotLabel(slot), CookPlanWeek.SLOTS, CookPlanWeek::slotLabel) { slot = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onMove(day, slot) }, enabled = changed, colors = dclTextButtonColors()) { Text(stringResource(R.string.cookweek_move)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, colors = dclTextButtonColors()) { Text(stringResource(R.string.cookweek_cancel)) } }
    )
}

@Composable
private fun PickerRow(label: String, value: String, options: List<String>, text: (String) -> String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(56.dp))
        Box {
            OutlinedButton(
                onClick = { open = true },
                modifier = Modifier.semantics { contentDescription = "$label, $value" },
                colors = dclOutlinedButtonColors()
            ) { Text(value) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(text(option)) }, onClick = { open = false; onPick(option) })
                }
            }
        }
    }
}

/**
 * "Add all to the list": the recipes shown under a tag chip (and any search text), each with the
 * Add ingredients stepper (by 0.5 from its own servings, never below 0.5), added as one aggregate
 * to the plan's client. With no client picked, the client chips show first, as in Add ingredients.
 */
@Composable
internal fun AddAllDialog(
    tag: String,
    recipes: List<Recipe>,
    clients: List<Client>,
    selectedClientId: String?,
    onPickClient: (String) -> Unit,
    onDismiss: () -> Unit,
    onAdd: (clientId: String, texts: List<String>) -> Unit
) {
    val servings = remember(recipes.map { it.id }) {
        mutableStateMapOf<String, Double>().apply { recipes.forEach { put(it.id, CoachShopping.startingServings(it)) } }
    }
    val client = clients.firstOrNull { it.id == selectedClientId }
    val texts = CoachShopping.addAllTexts(recipes.map { it to (servings[it.id] ?: CoachShopping.startingServings(it)) })
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(CoachShopping.ADD_ALL) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(CoachShopping.addAllHeading(tag, recipes.size), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                if (client == null) {
                    Text(stringResource(R.string.cookweek_whose_list), style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        clients.forEach { c -> FilterChip(selected = false, onClick = { onPickClient(c.id) }, label = { Text(c.name) }) }
                    }
                } else {
                    Text(stringResource(R.string.to_clients_list, client.name), style = MaterialTheme.typography.bodyMedium)
                }
                recipes.forEach { recipe ->
                    val name = recipe.name.ifBlank { stringResource(R.string.untitled) }
                    val count = servings[recipe.id] ?: CoachShopping.startingServings(recipe)
                    Spacer(Modifier.height(8.dp))
                    // "No ingredients" beside the name of a recipe that adds nothing, as the spec lays it out.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f, fill = false))
                        if (CoachShopping.addAllTexts(listOf(recipe to count)).isEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                CoachShopping.NO_INGREDIENTS,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = { servings[recipe.id] = CoachShopping.stepServings(count, up = false) },
                            enabled = count > CoachShopping.SERVINGS_STEP,
                            modifier = Modifier.semantics { contentDescription = str(R.string.fewer_servings_of, name) },
                            colors = dclOutlinedButtonColors()
                        ) { Text("−") }
                        Text(CookPlanWeek.servingsLabel(count), modifier = Modifier.padding(horizontal = 12.dp))
                        OutlinedButton(
                            onClick = { servings[recipe.id] = CoachShopping.stepServings(count, up = true) },
                            modifier = Modifier.semantics { contentDescription = str(R.string.more_servings_of, name) },
                            colors = dclOutlinedButtonColors()
                        ) { Text("+") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { client?.let { onAdd(it.id, texts) } },
                enabled = client != null && texts.isNotEmpty(),
                colors = dclTextButtonColors()
            ) { Text(stringResource(R.string.cookweek_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, colors = dclTextButtonColors()) { Text(stringResource(R.string.cookweek_cancel)) } }
    )
}
