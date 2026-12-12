package com.dugcanlift.coach

import com.dugcanlift.kit.CookMode
import com.dugcanlift.kit.DoughFermentation
import com.dugcanlift.kit.DoughFormula
import com.dugcanlift.kit.DoughInput
import com.dugcanlift.kit.DoughStyles
import com.dugcanlift.kit.DoughUnit
import com.dugcanlift.kit.DoughYeastType
import com.dugcanlift.kit.FillWeek
import com.dugcanlift.kit.PlanDayTotals
import com.dugcanlift.kit.RecipeNutrition
import com.dugcanlift.kit.RecipeText
import com.dugcanlift.kit.ShoppingAisle
import com.dugcanlift.kit.ShoppingListText
import com.dugcanlift.kit.TapeSite
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [KitWords] in English writes exactly what the kit writes on its own, which its shared fixtures
 * pin, so filling the words from `strings.xml` changed no English screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KitWordsTest {

    private val meal = PlanDayTotals.Figures(1640.0, 120.0, 150.0, 55.0)
    private val goal = PlanDayTotals.Figures(1748.0, 160.0, 167.0, 49.0)
    private val macros = RecipeNutrition(calories = 520.0, proteinG = 39.0, carbsG = 44.0, fatG = 18.0)
    private val list = listOf(
        ShoppingListText.Section("Produce", listOf(ShoppingListText.Line("Lemons", checked = true, note = "unwaxed")))
    )

    // This test's application installed words read from its own resources; later plain JVM tests
    // read the English table from the file again.
    @After fun tearDown() = Words.install(XmlWords())

    @Test
    fun cookRecipeShoppingAndDayTotals() {
        val mode = CookMode(listOf("a", "b", "c"), 2.0)
        assertEquals(mode.stepLabel, mode.stepLabel(KitWords.cookMode))
        assertEquals(CookMode.NO_STEPS, str(R.string.kit_cook_no_steps))
        for (servings in listOf(1.0, 2.5)) {
            assertEquals(
                RecipeText.text("Rice", servings, listOf("600 g rice"), listOf("Cook."), macros),
                RecipeText.text("Rice", servings, listOf("600 g rice"), listOf("Cook."), macros, KitWords.recipeText)
            )
        }
        assertEquals(ShoppingListText.text(list, true), ShoppingListText.text(list, true, KitWords.shoppingText))
        for ((meals, against) in listOf(listOf(meal, null) to goal, listOf(meal) to null)) {
            assertEquals(PlanDayTotals.lines(meals, against), PlanDayTotals.lines(meals, against, KitWords.planDayTotals))
        }
    }

    @Test
    fun fillWeek() {
        val pick = FillWeek.Pick("2026-12-07", "dinner", "a", 1.0)
        val results = listOf(
            FillWeek.Result(picks = listOf(pick), slotsAsked = 1),
            FillWeek.Result(picks = listOf(pick, pick.copy(day = "2026-12-08")), slotsAsked = 4),
            FillWeek.Result(),
            FillWeek.Result(slotsAsked = 1, leftNoRecipe = 1, leftGoalReached = 1, recipesWithoutMacros = 1, daysSkipped = 1),
            FillWeek.Result(slotsAsked = 9, leftNoRecipe = 3, leftGoalReached = 3, recipesWithoutMacros = 3, daysSkipped = 3)
        )
        results.forEach { assertEquals(FillWeek.summary(it), FillWeek.summary(it, KitWords.fillWeek)) }
    }

    @Test
    fun dough() {
        for (style in DoughStyles.all) for (yeast in DoughYeastType.entries) for (ferment in DoughFermentation.entries) {
            for (pieces in listOf(1, 3)) {
                val input = DoughInput(style, pieces, 250.0, yeast, ferment)
                assertEquals(
                    DoughFormula.text(input, DoughUnit.GRAMS),
                    DoughFormula.text(input, DoughUnit.GRAMS, KitWords.dough)
                )
                assertEquals(DoughFormula.steps(input), DoughFormula.steps(input, KitWords.dough))
            }
            assertEquals(yeast.displayName, KitWords.dough.yeastName(yeast))
            assertEquals(ferment.displayName, KitWords.dough.fermentationName(ferment))
        }
    }

    @Test
    fun enumNames() {
        ShoppingAisle.entries.forEach { assertEquals(it.title, KitWords.aisle(it)) }
        TapeSite.entries.forEach { assertEquals(it.label, KitWords.tapeSite(it)) }
    }

    @Test
    @Config(qualifiers = "es")
    fun spanish() {
        assertEquals("Paso 1 de 2", CookMode(listOf("a", "b"), 1.0).stepLabel(KitWords.cookMode))
        assertEquals(
            "Arroz\n2 porciones\n\nPor porción: 520 kcal, 39 g de proteína, 44 g de carbohidratos, 18 g de grasa",
            RecipeText.text("Arroz", 2.0, emptyList(), emptyList(), macros, KitWords.recipeText)
        )
        assertEquals(
            listOf(
                "1640 de 1748 kcal · de 1 de 2 comidas",
                "Proteína 120 de 160 g · Carbohidratos 150 de 167 g · Grasa 55 de 49 g"
            ),
            PlanDayTotals.lines(listOf(meal, null), goal, KitWords.planDayTotals)
        )
        val input = DoughInput(DoughStyles.all.first(), 1, 250.0)
        assertEquals("Masa Napolitana, 1 × 250 g", DoughFormula.recipeTitle(input, DoughUnit.GRAMS, KitWords.dough))
        assertEquals("1 pieza · 250 g cada una · 250 g de masa", DoughFormula.summary(input, DoughUnit.GRAMS, KitWords.dough))
        // The saved ingredient lines stay English: the parser reads them back.
        assertEquals(true, DoughFormula.recipeLines(input).first().endsWith("g bread flour"))
        ShoppingAisle.entries.forEach { assertNotEquals(it.title, KitWords.aisle(it)) }
        TapeSite.entries.forEach { assertNotEquals(it.label, KitWords.tapeSite(it)) }
    }
}
