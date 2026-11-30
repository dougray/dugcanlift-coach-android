package com.dugcanlift.coach.data

import com.dugcanlift.kit.DoughFermentation
import com.dugcanlift.kit.DoughFormula
import com.dugcanlift.kit.DoughInput
import com.dugcanlift.kit.DoughPercents
import com.dugcanlift.kit.DoughStyles
import com.dugcanlift.kit.DoughUnit
import com.dugcanlift.kit.DoughYeastType
import com.dugcanlift.kit.IngredientParser
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.util.Locale

/**
 * Cook -> Dough's Save as recipe, and the form's input rules. The maths and the strings are the
 * kit's and the kit's own tests pin them; what this pins is what Coach Android does with them --
 * the recipe it writes into the coach's library, read back the way every other recipe is read --
 * against `fixtures/dough-cases.json`, a byte-for-byte copy of dugcanlift-kit's `data/` file.
 * Never regenerate the fixture from this code.
 */
class DoughSaveTest {

    @get:Rule val folder = TemporaryFolder()

    private val fixture: JSONObject by lazy {
        JSONObject(javaClass.classLoader!!.getResource("fixtures/dough-cases.json")!!.readText())
    }

    private fun cases(): List<JSONObject> = fixture.getJSONArray("cases").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }

    private fun case(id: String) = cases().first { it.getString("id") == id }

    private fun inputOf(case: JSONObject): DoughInput {
        val percents = case.optJSONObject("percents")?.let {
            DoughPercents(it.getDouble("hydration"), it.getDouble("salt"), it.getDouble("oil"), it.getDouble("sugar"), it.getDouble("yeast"))
        }
        return DoughInput(
            style = DoughStyles.style(case.getString("style"))!!,
            pieces = case.getInt("pieces"),
            pieceGrams = case.getDouble("pieceGrams"),
            yeastType = DoughYeastType.fromId(case.getString("yeastType"))!!,
            fermentation = DoughFermentation.fromId(case.getString("fermentation"))!!,
            percents = percents
        )
    }

    private fun unitOf(case: JSONObject) = DoughUnit.fromSymbol(case.getString("unit"))!!

    private fun strings(a: JSONArray) = (0 until a.length()).map { a.getString(it) }

    @Test fun `the spec example saves the fixture recipe into the library`() {
        val case = case("spec-example")
        val cook = CookRepository(folder.newFolder("cook"))
        val saved = DoughSave.save(inputOf(case), unitOf(case), cook)

        val stored = cook.load().recipes.single()
        val expect = case.getJSONObject("expect").getJSONObject("recipe")
        assertEquals(saved, stored)
        assertEquals("Neapolitan dough, 6 × 425 g", stored.name)
        assertEquals(expect.getString("title"), stored.name)
        assertEquals(expect.getDouble("servings"), stored.servings, 0.0)
        assertEquals(expect.getDouble("totalWeightGrams"), stored.totalWeightGrams!!, 0.0)
        assertEquals(listOf("1545 g bread flour", "958 g water", "43 g salt", "4.6 g instant dry yeast"), stored.rawIngredients)
        assertEquals(strings(expect.getJSONArray("lines")), stored.rawIngredients)
        assertEquals(strings(expect.getJSONArray("steps")), stored.steps)
        // Macros come only from the coach, as for any recipe they write.
        assertNull(stored.nutritionPerServing)
    }

    @Test fun `every fixture case saves its recipe`() {
        for (case in cases()) {
            val id = case.getString("id")
            val recipe = DoughSave.recipe(inputOf(case), unitOf(case))
            val expect = case.getJSONObject("expect").getJSONObject("recipe")
            assertEquals(id, expect.getString("title"), recipe.name)
            assertEquals(id, expect.getDouble("servings"), recipe.servings, 0.0)
            assertEquals(id, expect.getDouble("totalWeightGrams"), recipe.totalWeightGrams!!, 1e-9)
            assertEquals(id, strings(expect.getJSONArray("lines")), recipe.rawIngredients)
            assertEquals(id, strings(expect.getJSONArray("steps")), recipe.steps)
        }
    }

    /**
     * Spec test 4: the saved lines, read back through IngredientParser, give the table's grams --
     * and the same grams whatever the device's locale, because the lines are written with no
     * grouping and a "." decimal, never by a locale-aware formatter.
     */
    @Test fun `saved lines parse back to the table's grams in en-US and de-DE`() {
        val before = Locale.getDefault()
        try {
            for (locale in listOf(Locale.US, Locale.GERMANY)) {
                Locale.setDefault(locale)
                for (case in cases()) {
                    val input = inputOf(case)
                    val cook = CookRepository(folder.newFolder())
                    DoughSave.save(input, unitOf(case), cook)
                    val parsed = cook.load().recipes.single().parsedIngredients
                    val shown = DoughFormula.rows(input)
                        .map { it to BigDecimal.valueOf(it.grams).setScale(if (it.isYeast) 1 else 0, RoundingMode.HALF_UP).toDouble() }
                        .filter { it.second != 0.0 }
                    assertEquals("${case.getString("id")} in $locale", shown.size, parsed.size)
                    shown.zip(parsed).forEach { (row, ingredient) ->
                        val label = "${case.getString("id")} ${row.first.name} in $locale"
                        assertEquals(label, row.second, ingredient.qty!!, 0.0)
                        assertEquals(label, "g", ingredient.unit)
                        assertEquals(label, row.first.ingredient, ingredient.item)
                    }
                }
            }
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test fun `a saved dough is an ordinary recipe beside the ones already there`() {
        val cook = CookRepository(folder.newFolder("cook"))
        val mine = Recipe(name = "Chili", rawIngredients = listOf("500 g beef mince"))
        cook.upsertRecipe(mine)
        DoughSave.save(inputOf(case("spec-example")), DoughUnit.GRAMS, cook)
        assertEquals(listOf("Chili", "Neapolitan dough, 6 × 425 g"), cook.load().recipes.map { it.name })
    }

    @Test fun `the title follows the coach's unit and the lines stay in grams`() {
        val input = inputOf(case("spec-example"))
        val recipe = DoughSave.recipe(input, DoughUnit.OUNCES)
        assertEquals(DoughFormula.recipeTitle(input, DoughUnit.OUNCES), recipe.name)
        assertTrue(recipe.name.endsWith(" oz"))
        assertEquals("1545 g bread flour", recipe.rawIngredients.first())
    }

    /* ---------------- the form ---------------- */

    @Test fun `the form starts at Neapolitan's defaults`() {
        val form = DoughForm.start(DoughUnit.GRAMS)
        assertEquals("neapolitan", form.style.id)
        assertEquals(4, form.pieces)
        assertEquals(249.0, form.pieceGrams, 0.0)
        assertEquals(12, form.diameter)
        assertEquals(DoughYeastType.INSTANT, form.yeastType)
        assertEquals(DoughFermentation.SAME_DAY, form.fermentation)
        assertNull(form.percents)
        assertEquals("249", form.weightText)
        assertEquals(listOf("62", "2.8", "0", "0", "0.3"), form.percentTexts)
    }

    @Test fun blankPercentReadsAsZero() {
        val form = DoughForm.start(DoughUnit.GRAMS).copy(pieces = 6, pieceGrams = 425.0)
        val blanked = form.typingPercent(1, "").typingPercent(4, "   ")
        val percents = blanked.percents!!
        assertEquals(0.0, percents.salt, 0.0)
        assertEquals(0.0, percents.yeast, 0.0)
        assertEquals(62.0, percents.hydration, 0.0)
        // Water, salt and yeast keep their rows at 0%; the table still totals T.
        val rows = DoughFormula.rows(blanked.input)
        assertEquals(listOf("Flour", "Water", "Salt", "Instant dry yeast"), rows.map { it.name })
        assertEquals(2550.0, rows.sumOf { it.grams }, 1e-9)
        rows.forEach {
            assertTrue(it.grams.isFinite() && it.grams >= 0)
            assertFalse(DoughFormula.percentText(it.percent, it.isYeast).contains("NaN", ignoreCase = true))
        }
        assertEquals("0%", DoughFormula.percentText(rows[2].percent, false))
        // Junk and negatives read as 0 too, and a "," is a decimal point.
        assertEquals(0.0, DoughForm.percentFromField("abc"), 0.0)
        assertEquals(0.0, DoughForm.percentFromField("-3"), 0.0)
        assertEquals(0.0, DoughForm.percentFromField("Infinity"), 0.0)
        assertEquals(2.5, DoughForm.percentFromField("2,5"), 0.0)
    }

    @Test fun `a hydration of 0 or 100 gives no NaN and no negative`() {
        for (hydration in listOf("0", "100")) {
            val form = DoughForm.start(DoughUnit.GRAMS).typingPercent(0, hydration)
            DoughFormula.rows(form.input).forEach { assertTrue(it.grams.isFinite() && it.grams >= 0) }
            assertEquals(form.input.totalGrams, DoughFormula.rows(form.input).sumOf { it.grams }, 1e-9)
        }
    }

    @Test fun `changing style resets the numbers and keeps the yeast and fermentation`() {
        val form = DoughForm.start(DoughUnit.GRAMS)
            .withYeastType(DoughYeastType.FRESH)
            .withFermentation(DoughFermentation.OVERNIGHT)
            .withPieces(9)
            .typingPercent(0, "70")
        val loaf = form.withStyle(DoughStyles.style("loaf")!!, DoughUnit.GRAMS)
        assertEquals(1, loaf.pieces)
        assertEquals(900.0, loaf.pieceGrams, 0.0)
        assertNull(loaf.diameter)
        assertNull(loaf.percents)
        assertEquals(DoughYeastType.FRESH, loaf.yeastType)
        assertEquals(DoughFermentation.OVERNIGHT, loaf.fermentation)
        assertEquals("65", loaf.percentTexts[0])
        // 1% x 3 (fresh) x 0.5 (overnight).
        assertEquals("1.5", loaf.percentTexts[4])
    }

    @Test fun `a new yeast keeps edited water, salt, oil and sugar and converts the style's yeast again`() {
        val edited = DoughForm.start(DoughUnit.GRAMS)
            .typingPercent(0, "65")
            .typingPercent(1, "3")
            .typingPercent(4, "0.9")
        val fresh = edited.withYeastType(DoughYeastType.FRESH)
        val percents = fresh.percents!!
        assertEquals(65.0, percents.hydration, 0.0)
        assertEquals(3.0, percents.salt, 0.0)
        // The edited 0.9 does not carry across: Neapolitan's 0.3 x 3.
        assertEquals(DoughForm.convertedYeast(fresh.style, DoughYeastType.FRESH, DoughFermentation.SAME_DAY), percents.yeast, 0.0)
        assertEquals("0.9", fresh.percentTexts[4])
        val cold = fresh.withFermentation(DoughFermentation.COLD_MULTI)
        assertEquals(65.0, cold.percents!!.hydration, 0.0)
        assertEquals("0.225", cold.percentTexts[4])
    }

    @Test fun `T stays fixed when the yeast changes`() {
        val form = DoughForm.start(DoughUnit.GRAMS).withPieces(6).typingWeight("425", DoughUnit.GRAMS)
        for (type in DoughYeastType.entries) for (ferment in DoughFermentation.entries) {
            val moved = form.withYeastType(type).withFermentation(ferment)
            assertEquals(2550.0, DoughFormula.rows(moved.input).sumOf { it.grams }, 1e-9)
        }
    }

    @Test fun `the style's percentages clear every edit`() {
        val form = DoughForm.start(DoughUnit.GRAMS).typingPercent(0, "70").withStylePercents()
        assertNull(form.percents)
        assertEquals("62", form.percentTexts[0])
    }

    @Test fun `a size sets the suggestion and typing a weight unpicks it`() {
        val form = DoughForm.start(DoughUnit.GRAMS).withDiameter(16, DoughUnit.GRAMS)
        assertEquals(16, form.diameter)
        assertEquals(DoughStyles.suggestedPieceGrams(form.style, 16)!!, form.pieceGrams, 0.0)
        val typed = form.typingWeight("300", DoughUnit.GRAMS)
        assertNull(typed.diameter)
        assertEquals(300.0, typed.pieceGrams, 0.0)
        // Half-typed or junk changes nothing but the text.
        val half = typed.typingWeight("", DoughUnit.GRAMS)
        assertEquals(300.0, half.pieceGrams, 0.0)
        assertEquals("", half.weightText)
        // A loaf has no sizes to offer.
        val loaf = form.withStyle(DoughStyles.style("loaf")!!, DoughUnit.GRAMS)
        assertEquals(loaf, loaf.withDiameter(12, DoughUnit.GRAMS))
    }

    @Test fun `pieces stay between 1 and 24`() {
        val form = DoughForm.start(DoughUnit.GRAMS)
        assertEquals(1, form.withPieces(0).pieces)
        assertEquals(24, form.withPieces(25).pieces)
    }

    @Test fun `switching the unit converts through grams and never relabels`() {
        val form = DoughForm.start(DoughUnit.GRAMS).typingWeight("425", DoughUnit.GRAMS)
        val ounces = form.shownIn(DoughUnit.OUNCES)
        assertEquals(425.0, ounces.pieceGrams, 0.0)
        assertEquals("14.99", ounces.weightText)
        val back = ounces.shownIn(DoughUnit.GRAMS)
        assertEquals(425.0, back.pieceGrams, 0.0)
        assertEquals("425", back.weightText)
        // Typed in ounces, held in grams by the kit's factor.
        val typed = form.typingWeight("15", DoughUnit.OUNCES)
        assertEquals(DoughFormula.gramsFromOunces(15.0), typed.pieceGrams, 0.0)
    }

    @Test fun `the form survives a recreation`() {
        val form = DoughForm.start(DoughUnit.GRAMS)
            .withStyle(DoughStyles.style("newYork")!!, DoughUnit.GRAMS)
            .withYeastType(DoughYeastType.ACTIVE_DRY)
            .typingPercent(2, "")
            .typingWeight("4", DoughUnit.GRAMS)
        assertEquals(form, DoughForm.restore(DoughForm.save(form)))
        val untouched = DoughForm.start(DoughUnit.OUNCES)
        assertEquals(untouched, DoughForm.restore(DoughForm.save(untouched)))
        assertNull(DoughForm.restore("not json"))
    }

    /* ---------------- the fixture ---------------- */

    /**
     * The copy is dugcanlift-kit's bytes. Copy `data/dough-cases.json` and `data/dough-cases.sha256`
     * over together; never edit either here, and never write the hash by hand.
     */
    @Test fun `the fixture is the kit's bytes`() {
        val pinned = File("src/test/resources/fixtures/dough-cases.sha256").readText().trim()
        assertTrue("dough-cases.sha256 should be one bare sha256", Regex("^[0-9a-f]{64}$").matches(pinned))
        val bytes = File("src/test/resources/fixtures/dough-cases.json").readBytes()
        val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        assertEquals(
            "dough-cases.json does not match dough-cases.sha256. " +
                "Copy dugcanlift-kit/data/dough-cases.json and dough-cases.sha256 over together.",
            pinned, actual
        )
    }

    /** The kit this app is built against reads the fixture this app carries. */
    @Test fun `the pinned kit gives every fixture case's table and text`() {
        for (case in cases()) {
            val id = case.getString("id")
            val input = inputOf(case)
            val unit = unitOf(case)
            val expect = case.getJSONObject("expect")
            assertEquals(id, expect.getString("summary"), DoughFormula.summary(input, unit))
            assertEquals(id, expect.getString("text"), DoughFormula.text(input, unit))
            val rows = expect.getJSONArray("rows")
            val actual = DoughFormula.rows(input)
            assertEquals(id, rows.length(), actual.size)
            actual.forEachIndexed { i, row ->
                val want = rows.getJSONObject(i)
                assertEquals(id, want.getString("name"), row.name)
                assertEquals(id, want.getString("amount"), DoughFormula.amountText(row.grams, unit, row.isYeast))
                assertEquals(id, want.getString("percent"), DoughFormula.percentText(row.percent, row.isYeast))
            }
            assertNotNull(id, DoughSave.recipe(input, unit).totalWeightGrams)
        }
    }
}
