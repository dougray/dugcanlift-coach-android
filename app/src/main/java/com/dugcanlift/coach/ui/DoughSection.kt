package com.dugcanlift.coach.ui

import com.dugcanlift.coach.KitWords
import com.dugcanlift.coach.str
import com.dugcanlift.coach.plural

import androidx.compose.ui.res.stringResource
import com.dugcanlift.coach.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dugcanlift.coach.data.DoughForm
import com.dugcanlift.coach.data.RecipeWeightUnit
import com.dugcanlift.coach.data.doughUnit
import com.dugcanlift.coach.ui.adaptive.AdaptiveLayout
import com.dugcanlift.coach.ui.theme.dclCardBorder
import com.dugcanlift.coach.ui.theme.dclOutlinedButtonColors
import com.dugcanlift.coach.ui.theme.dclTextButtonColors
import com.dugcanlift.coach.ui.theme.dclTextFieldColors
import com.dugcanlift.kit.DoughFermentation
import com.dugcanlift.kit.DoughFormula
import com.dugcanlift.kit.DoughStyles
import com.dugcanlift.kit.DoughUnit
import com.dugcanlift.kit.DoughYeastType

/**
 * Cook -> Dough: baker's percentages for pizza and bread, after Road in Cook's tabs, as Coach web
 * and Coach iPhone place it. A calculator that never touches the library until Save as recipe.
 *
 * The form's rules are [DoughForm]'s and every number and string on the result is the kit's
 * `DoughFormula`, so this file only lays them out. The piece weight shows in the coach's recipe
 * weight unit, the same preference the recipe editor's weight uses; switching it converts through
 * grams and never relabels.
 *
 * Starting values, never advice: nothing here says what a good dough is.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DoughSection(
    form: DoughForm,
    onForm: (DoughForm) -> Unit,
    weightUnit: RecipeWeightUnit,
    onWeightUnit: (RecipeWeightUnit) -> Unit,
    availableWidthDp: Float,
    onShare: (String) -> Unit,
    onPrint: (title: String, text: String) -> Unit,
    onSave: () -> Unit
) {
    val unit = weightUnit.doughUnit
    val input = form.input
    // Side by side where there is room for both at a readable width; stacked on a phone.
    val wide = availableWidthDp >= AdaptiveLayout.MIN_CARD_DP * 2 + AdaptiveLayout.GRID_GAP_DP

    val inputs: @Composable (Modifier) -> Unit = { modifier ->
        DoughInputs(form, onForm, weightUnit, onWeightUnit, unit, modifier)
    }
    val result: @Composable (Modifier) -> Unit = { modifier ->
        Card(modifier.fillMaxWidth(), border = dclCardBorder()) {
            Column(Modifier.padding(12.dp)) {
                Text(DoughFormula.summary(input, unit, KitWords.dough), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                DoughTable(input, unit)
                Spacer(Modifier.height(8.dp))
                Text(
                    KitWords.dough.fermentationLine(input.fermentation),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.dough_save_as_recipe)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onShare(DoughFormula.text(input, unit, KitWords.dough)) },
                        modifier = Modifier.semantics { contentDescription = str(R.string.dough_share_this) },
                        colors = dclOutlinedButtonColors()
                    ) { Text(stringResource(R.string.dough_share)) }
                    OutlinedButton(
                        onClick = {
                            val words = KitWords.dough
                            onPrint(DoughFormula.recipeTitle(input, unit, words), DoughFormula.text(input, unit, words))
                        },
                        modifier = Modifier.semantics { contentDescription = str(R.string.dough_print_this) },
                        colors = dclOutlinedButtonColors()
                    ) { Text(stringResource(R.string.dough_print)) }
                }
            }
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        if (wide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(AdaptiveLayout.GRID_GAP_DP.dp),
                modifier = Modifier.widthIn(max = AdaptiveLayout.MAX_CONTENT_DP.dp)
            ) {
                inputs(Modifier.weight(1f))
                result(Modifier.weight(1f))
            }
        } else {
            inputs(Modifier)
            Spacer(Modifier.height(12.dp))
            result(Modifier)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DoughInputs(
    form: DoughForm,
    onForm: (DoughForm) -> Unit,
    weightUnit: RecipeWeightUnit,
    onWeightUnit: (RecipeWeightUnit) -> Unit,
    unit: DoughUnit,
    modifier: Modifier
) {
    var editingPercents by rememberSaveable { mutableStateOf(false) }

    Column(modifier) {
        Label(stringResource(R.string.dough_style))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DoughStyles.all.forEach { style ->
                FilterChip(
                    selected = form.style.id == style.id,
                    onClick = { if (form.style.id != style.id) onForm(form.withStyle(style, unit)) },
                    label = { Text(KitWords.dough.styleName(style)) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Label(stringResource(R.string.dough_pieces))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { onForm(form.withPieces(form.pieces - 1)) },
                enabled = form.pieces > DoughForm.MIN_PIECES,
                modifier = Modifier.semantics { contentDescription = str(R.string.dough_one_piece_fewer) },
                colors = dclOutlinedButtonColors()
            ) { Text("−") }
            Text(
                form.pieces.toString(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .width(56.dp)
                    .semantics { contentDescription = plural(R.plurals.dough_pieces_count, form.pieces) }
            )
            OutlinedButton(
                onClick = { onForm(form.withPieces(form.pieces + 1)) },
                enabled = form.pieces < DoughForm.MAX_PIECES,
                modifier = Modifier.semantics { contentDescription = str(R.string.dough_one_piece_more) },
                colors = dclOutlinedButtonColors()
            ) { Text("+") }
        }

        // A size is an offer, for the three pizza styles only: picking one sets the piece
        // weight to its suggestion, and typing a weight unpicks it.
        if (form.style.isPizza) {
            Spacer(Modifier.height(8.dp))
            Label(stringResource(R.string.dough_diameter))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DoughStyles.diameters.forEach { inches ->
                    FilterChip(
                        selected = form.diameter == inches,
                        onClick = { onForm(form.withDiameter(inches, unit)) },
                        label = { Text(stringResource(R.string.dough_inches_short, inches)) },
                        modifier = Modifier.semantics { contentDescription = str(R.string.dough_inches, inches) }
                    )
                }
            }
            Text(
                stringResource(R.string.dough_size_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(stringResource(R.string.dough_piece_weight), Modifier.weight(1f))
            RecipeWeightUnit.entries.forEach { option ->
                TextButton(
                    onClick = {
                        if (option == weightUnit) return@TextButton
                        // The same grams, written in the other unit -- never a relabel.
                        onForm(form.shownIn(option.doughUnit))
                        onWeightUnit(option)
                    },
                    modifier = Modifier.semantics {
                        stateDescription = if (option == weightUnit) str(R.string.selected) else str(R.string.not_selected)
                    },
                    colors = dclTextButtonColors()
                ) { Text(if (option == weightUnit) "✓ ${option.label}" else option.label) }
            }
        }
        OutlinedTextField(
            value = form.weightText,
            onValueChange = { onForm(form.typingWeight(it, unit)) },
            label = { Text(stringResource(R.string.dough_piece_weight_unit, weightUnit.abbreviation)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            colors = dclTextFieldColors()
        )

        Spacer(Modifier.height(8.dp))
        Label(stringResource(R.string.dough_yeast))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DoughYeastType.entries.forEach { type ->
                FilterChip(
                    selected = form.yeastType == type,
                    onClick = { if (form.yeastType != type) onForm(form.withYeastType(type)) },
                    label = { Text(KitWords.dough.yeastName(type)) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Label(stringResource(R.string.dough_fermentation))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DoughFermentation.entries.forEach { ferment ->
                FilterChip(
                    selected = form.fermentation == ferment,
                    onClick = { if (form.fermentation != ferment) onForm(form.withFermentation(ferment)) },
                    label = { Text(KitWords.dough.fermentationName(ferment)) }
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = { editingPercents = !editingPercents },
            modifier = Modifier.semantics {
                stateDescription = if (editingPercents) str(R.string.expanded) else str(R.string.collapsed)
            },
            colors = dclTextButtonColors()
        ) { Text((if (editingPercents) "▾ " else "▸ ") + stringResource(R.string.dough_edit_percentages)) }
        if (editingPercents) {
            Text(
                stringResource(R.string.dough_percent_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            DoughForm.PERCENT_FIELDS.indices.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { index ->
                        OutlinedTextField(
                            value = form.percentTexts[index],
                            onValueChange = { onForm(form.typingPercent(index, it)) },
                            label = { Text(DoughForm.PERCENT_FIELDS[index]) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            colors = dclTextFieldColors()
                        )
                    }
                    // The fifth field keeps a half width rather than stretching across.
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(4.dp))
            }
            TextButton(onClick = { onForm(form.withStylePercents()) }, colors = dclTextButtonColors()) {
                Text(stringResource(R.string.dough_use_the_style_s_percentages))
            }
        }
    }
}

/** Ingredient, amount, baker's percentage: the kit's rows, rounded once, by the kit. */
@Composable
private fun DoughTable(input: com.dugcanlift.kit.DoughInput, unit: DoughUnit) {
    val head = MaterialTheme.typography.labelMedium
    Row(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.dough_ingredient), style = head, modifier = Modifier.weight(1f))
        Text(if (unit == DoughUnit.OUNCES) stringResource(R.string.weight_unit_ounces) else stringResource(R.string.weight_unit_grams), style = head,
             textAlign = TextAlign.End, modifier = Modifier.width(88.dp))
        Text(stringResource(R.string.dough_baker_s), style = head, textAlign = TextAlign.End, modifier = Modifier.width(80.dp))
    }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    DoughFormula.rows(input, KitWords.dough).forEach { row ->
        val amount = DoughFormula.amountText(row.grams, unit, row.isYeast)
        val percent = DoughFormula.percentText(row.percent, row.isYeast)
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .semantics(mergeDescendants = true) { contentDescription = "${row.name}, $amount, $percent" }
        ) {
            Text(row.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(amount, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                 textAlign = TextAlign.End, modifier = Modifier.width(88.dp))
            Text(percent, style = MaterialTheme.typography.bodyMedium,
                 textAlign = TextAlign.End, modifier = Modifier.width(80.dp))
        }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = modifier.semantics { heading() })
    Spacer(Modifier.height(4.dp))
}
