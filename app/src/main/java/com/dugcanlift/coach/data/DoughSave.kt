package com.dugcanlift.coach.data

import com.dugcanlift.coach.KitWords
import com.dugcanlift.coach.R
import com.dugcanlift.coach.str
import com.dugcanlift.coach.plural

import com.dugcanlift.kit.DoughFermentation
import com.dugcanlift.kit.DoughFormula
import com.dugcanlift.kit.DoughInput
import com.dugcanlift.kit.DoughPercents
import com.dugcanlift.kit.DoughStyle
import com.dugcanlift.kit.DoughStyles
import com.dugcanlift.kit.DoughUnit
import com.dugcanlift.kit.DoughYeastType
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

/*
 * Cook -> Dough: the kit's baker's-percentage calculator (`DoughFormula`, `DoughStyles`) behind a
 * form, and Save as recipe. Spec: LIFT superproject,
 * `docs/superpowers/specs/2026-11-13-dough-and-shopping-list-design.md` section 2; the input rules
 * are the plan's Phase A, settled by the two web builds (Coach web's `coach/app.js` "COOK: Dough").
 *
 * Both are values with no Compose in them, for the reason `TrainPlanSend` is one: there is no
 * Compose harness here, and the rules that decide what a coach saves into their library are not a
 * thing to leave in a lambda. The maths and every string are the kit's; nothing is re-derived.
 */

/** The coach's recipe weight preference, as the kit's dough unit. The maths stays in grams. */
val RecipeWeightUnit.doughUnit: DoughUnit
    get() = if (this == RecipeWeightUnit.OUNCES) DoughUnit.OUNCES else DoughUnit.GRAMS

/**
 * Everything on the Dough form: the inputs the kit computes from, plus the text in the piece weight
 * and the five percentage fields as the coach typed it, so a half-typed "0." is never rewritten
 * under the cursor. In memory only; nothing here is stored until Save as recipe.
 *
 * [pieceGrams] is canonical grams whatever the unit shows. [percents] null means the style's own,
 * with its yeast converted for the yeast type and fermentation.
 */
data class DoughForm(
    val style: DoughStyle,
    val pieces: Int,
    val pieceGrams: Double,
    /** The pizza size picked, or null when none is (any non-pizza style, or a typed weight). */
    val diameter: Int?,
    val yeastType: DoughYeastType,
    val fermentation: DoughFermentation,
    val percents: DoughPercents?,
    val weightText: String,
    /** Water, salt, olive oil, sugar, yeast: [PERCENT_FIELDS]'s order. */
    val percentTexts: List<String>
) {
    val input: DoughInput
        get() = DoughInput(style, pieces, pieceGrams, yeastType, fermentation, percents)

    /**
     * A style seeds pieces, piece weight, diameter and every percentage; the yeast type and the
     * fermentation the coach chose stay.
     */
    fun withStyle(next: DoughStyle, unit: DoughUnit): DoughForm =
        initial(next, yeastType, fermentation, unit)

    /** Whole pieces from 1 to 24; anything outside is held at the nearest end. */
    fun withPieces(count: Int): DoughForm = copy(pieces = count.coerceIn(MIN_PIECES, MAX_PIECES))

    /** Picking a size sets the piece weight to its suggestion. Pizza styles only. */
    fun withDiameter(inches: Int, unit: DoughUnit): DoughForm {
        val grams = DoughStyles.suggestedPieceGrams(style, inches) ?: return this
        return copy(diameter = inches, pieceGrams = grams, weightText = weightText(grams, unit))
    }

    /**
     * The piece weight as typed, in [unit]. A positive number takes over and clears the picked size;
     * anything else is kept as text and changes nothing until it reads as a weight.
     */
    fun typingWeight(text: String, unit: DoughUnit): DoughForm {
        val value = readNumber(text)?.takeIf { it > 0 }
            ?: return copy(weightText = text)
        val grams = if (unit == DoughUnit.OUNCES) DoughFormula.gramsFromOunces(value) else value
        return copy(weightText = text, pieceGrams = grams, diameter = null)
    }

    /** The unit changed: the same grams, written in the new unit. Never a relabel. */
    fun shownIn(unit: DoughUnit): DoughForm = copy(weightText = weightText(pieceGrams, unit))

    /**
     * A different yeast type converts the style's yeast again. Edited water, salt, oil and sugar
     * stay as typed; an edited yeast figure does not carry across.
     */
    fun withYeastType(next: DoughYeastType): DoughForm = reconverted(next, fermentation)

    fun withFermentation(next: DoughFermentation): DoughForm = reconverted(yeastType, next)

    private fun reconverted(type: DoughYeastType, ferment: DoughFermentation): DoughForm {
        val moved = copy(yeastType = type, fermentation = ferment)
        val edited = percents ?: return moved.copy(percentTexts = percentTexts(moved.input.effectivePercents))
        val yeast = convertedYeast(style, type, ferment)
        val next = edited.copy(yeast = yeast)
        return moved.copy(
            percents = next,
            percentTexts = percentTexts.toMutableList().also { it[YEAST] = fieldText(yeast, PERCENT_PLACES) }
        )
    }

    /**
     * One percentage field typed in. Every field is then read as it stands, a blank, junk or
     * negative one as 0 -- so the table never shows NaN and never a negative row.
     */
    fun typingPercent(index: Int, text: String): DoughForm {
        val texts = percentTexts.toMutableList().also { it[index] = text }
        return copy(percentTexts = texts, percents = percentsFrom(texts))
    }

    /** "Use the style's percentages": every edit cleared. */
    fun withStylePercents(): DoughForm {
        val cleared = copy(percents = null)
        return cleared.copy(percentTexts = percentTexts(cleared.input.effectivePercents))
    }

    companion object {
        const val MIN_PIECES = 1
        const val MAX_PIECES = 24

        /** The five fields' labels, in [percentTexts]' order. Coach web's words. */
        val PERCENT_FIELDS: List<String>
            get() = listOf(
                str(R.string.dough_water_percent), str(R.string.dough_salt_percent),
                str(R.string.dough_oil_percent), str(R.string.dough_sugar_percent),
                str(R.string.dough_yeast_percent)
            )
        private const val YEAST = 4
        private const val PERCENT_PLACES = 4
        private const val WEIGHT_PLACES = 2

        /** Neapolitan's defaults, instant yeast, same day: where the tool starts every time. */
        fun start(unit: DoughUnit): DoughForm =
            initial(DoughStyles.all.first(), DoughYeastType.INSTANT, DoughFermentation.SAME_DAY, unit)

        fun initial(
            style: DoughStyle,
            yeastType: DoughYeastType,
            fermentation: DoughFermentation,
            unit: DoughUnit
        ): DoughForm {
            val input = DoughInput(style, style.defaultPieces, style.defaultPieceGrams, yeastType, fermentation)
            return DoughForm(
                style = style,
                pieces = style.defaultPieces,
                pieceGrams = style.defaultPieceGrams,
                diameter = style.defaultDiameter,
                yeastType = yeastType,
                fermentation = fermentation,
                percents = null,
                weightText = weightText(style.defaultPieceGrams, unit),
                percentTexts = percentTexts(input.effectivePercents)
            )
        }

        /** The style's yeast, converted: `(style x type) x fermentation`, the kit's order. */
        fun convertedYeast(style: DoughStyle, type: DoughYeastType, ferment: DoughFermentation): Double =
            (style.yeast * type.factor) * ferment.factor

        /** A blank, junk, infinite or negative field reads as 0. A "," is read as a decimal point. */
        fun percentFromField(text: String): Double =
            readNumber(text)?.takeIf { it > 0 } ?: 0.0

        fun percentsFrom(texts: List<String>): DoughPercents = DoughPercents(
            hydration = percentFromField(texts.getOrElse(0) { "" }),
            salt = percentFromField(texts.getOrElse(1) { "" }),
            oil = percentFromField(texts.getOrElse(2) { "" }),
            sugar = percentFromField(texts.getOrElse(3) { "" }),
            yeast = percentFromField(texts.getOrElse(YEAST) { "" })
        )

        private fun percentTexts(p: DoughPercents): List<String> =
            listOf(p.hydration, p.salt, p.oil, p.sugar, p.yeast).map { fieldText(it, PERCENT_PLACES) }

        private fun weightText(grams: Double, unit: DoughUnit): String =
            fieldText(if (unit == DoughUnit.OUNCES) DoughFormula.ouncesFromGrams(grams) else grams, WEIGHT_PLACES)

        /** A finite number, or null. Locale-free; a "," typed on a European keyboard is a point. */
        private fun readNumber(text: String): Double? =
            text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

        /**
         * What a field shows for a value: half-up on the shortest decimal string, trailing zeros
         * dropped -- Coach web's `roundText`. A field is typed back in, so it is never grouped.
         */
        fun fieldText(value: Double, places: Int): String {
            if (!value.isFinite()) return ""
            val scaled = BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP)
            if (scaled.signum() == 0) return "0"
            return scaled.stripTrailingZeros().toPlainString()
        }

        /** For `rememberSaveable`: the form as one JSON string of primitives. */
        fun save(form: DoughForm): String = JSONObject()
            .put("style", form.style.id)
            .put("pieces", form.pieces)
            .put("pieceGrams", form.pieceGrams)
            .put("diameter", form.diameter ?: JSONObject.NULL)
            .put("yeastType", form.yeastType.id)
            .put("fermentation", form.fermentation.id)
            .put("edited", form.percents != null)
            .put("weightText", form.weightText)
            .put("percentTexts", JSONArray(form.percentTexts))
            .toString()

        /** The inverse of [save]; null when the string is not one it wrote. */
        fun restore(saved: String): DoughForm? = runCatching {
            val o = JSONObject(saved)
            val texts = o.getJSONArray("percentTexts").let { a -> (0 until a.length()).map { a.getString(it) } }
            DoughForm(
                style = DoughStyles.style(o.getString("style")) ?: return null,
                pieces = o.getInt("pieces").coerceIn(MIN_PIECES, MAX_PIECES),
                pieceGrams = o.getDouble("pieceGrams"),
                diameter = if (o.isNull("diameter")) null else o.getInt("diameter"),
                yeastType = DoughYeastType.fromId(o.getString("yeastType")) ?: return null,
                fermentation = DoughFermentation.fromId(o.getString("fermentation")) ?: return null,
                percents = if (o.getBoolean("edited")) percentsFrom(texts) else null,
                weightText = o.getString("weightText"),
                percentTexts = texts
            )
        }.getOrNull()
    }
}

/**
 * Save as recipe: an ordinary recipe in every way, written by the same path the recipe editor's
 * Save takes, so Add to a week, the shopping list, Send, Share and Print all work on it.
 *
 * - the title is the kit's `recipeTitle`, in the coach's unit ("Neapolitan dough, 6 × 425 g");
 * - servings are the pieces;
 * - one ingredient line per row, always grams and never grouped ("1545 g bread flour"), stored as
 *   raw lines through [editorLines], exactly as the editor stores what is typed in its box --
 *   [IngredientParser][com.dugcanlift.kit.IngredientParser] reads them when anything needs a
 *   quantity, as it reads every other recipe's;
 * - the kit's steps;
 * - `totalWeightGrams` is `T`, the pieces times the piece weight;
 * - no nutrition: macros come only from the coach, as for any recipe they write.
 */
object DoughSave {

    fun recipe(input: DoughInput, unit: DoughUnit, id: String = UUID.randomUUID().toString()): Recipe =
        Recipe(
            id = id,
            name = DoughFormula.recipeTitle(input, unit, KitWords.dough),
            servings = input.pieces.toDouble(),
            rawIngredients = editorLines(DoughFormula.recipeLines(input).joinToString("\n")),
            // Title and steps in the app's language; the ingredient lines above stay English for the parser.
            steps = editorLines(DoughFormula.steps(input, KitWords.dough).joinToString("\n")),
            nutritionPerServing = null,
            totalWeightGrams = input.totalGrams.takeIf { it.isFinite() && it > 0 }
        )

    /** Writes the recipe into the coach's library and returns it, for the editor to open. */
    fun save(input: DoughInput, unit: DoughUnit, cook: CookRepository): Recipe =
        recipe(input, unit).also { cook.upsertRecipe(it) }
}
