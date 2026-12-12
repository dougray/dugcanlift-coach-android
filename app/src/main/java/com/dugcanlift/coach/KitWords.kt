package com.dugcanlift.coach

import com.dugcanlift.kit.CookModeWords
import com.dugcanlift.kit.DoughFermentation
import com.dugcanlift.kit.DoughWords
import com.dugcanlift.kit.DoughYeastType
import com.dugcanlift.kit.FillWeekWords
import com.dugcanlift.kit.PlanDayTotalsWords
import com.dugcanlift.kit.RecipeTextWords
import com.dugcanlift.kit.ShoppingAisle
import com.dugcanlift.kit.ShoppingTextWords
import com.dugcanlift.kit.TapeSite

/**
 * The kit's words from this app's string table. `liftcore` is pure JVM and writes English unless
 * told otherwise, so everything it puts on screen is handed its words from here; the enum names it
 * only holds ([ShoppingAisle], [TapeSite]) are mapped here too. Each is read when used, so a change
 * of the app's language is picked up. The English entries are the kit's own, character for
 * character (`KitWordsTest`).
 *
 * A saved dough's ingredient lines stay English: the kit's parser reads them back.
 */
object KitWords {

    val cookMode: CookModeWords
        get() = CookModeWords(step = { number, count -> str(R.string.kit_cook_step, number, count) })

    val recipeText: RecipeTextWords
        get() = RecipeTextWords(
            oneServing = str(R.string.kit_recipe_one_serving),
            servings = { str(R.string.kit_recipe_servings, it) },
            ingredients = str(R.string.kit_recipe_ingredients),
            steps = str(R.string.kit_recipe_steps),
            perServing = { calories, protein, carbs, fat ->
                str(R.string.kit_recipe_per_serving, calories, protein, carbs, fat)
            }
        )

    val shoppingText: ShoppingTextWords
        get() = ShoppingTextWords(
            title = str(R.string.kit_shopping_title),
            note = { str(R.string.kit_shopping_note, it) }
        )

    val planDayTotals: PlanDayTotalsWords
        get() = PlanDayTotalsWords(
            of = { total, goal -> str(R.string.kit_day_of, total, goal) },
            fromMeals = { covered, meals -> str(R.string.kit_day_from_meals, covered, meals) },
            macros = { protein, carbs, fat -> str(R.string.kit_day_macros, protein, carbs, fat) }
        )

    val fillWeek: FillWeekWords
        get() = FillWeekWords(
            suggested = { meals, days ->
                str(
                    R.string.kit_fill_suggested,
                    plural(R.plurals.kit_fill_meals, meals, meals),
                    plural(R.plurals.kit_fill_days, days, days)
                )
            },
            allPlanned = str(R.string.kit_fill_all_planned),
            nothing = str(R.string.kit_fill_nothing),
            leftNoRecipe = { plural(R.plurals.kit_fill_no_recipe, it, it) },
            leftGoalReached = { plural(R.plurals.kit_fill_goal_reached, it, it) },
            withoutMacros = { plural(R.plurals.kit_fill_no_macros, it, it) },
            daysSkipped = { plural(R.plurals.kit_fill_days_skipped, it, it) }
        )

    val dough: DoughWords
        get() = DoughWords(
            styleName = { style ->
                when (style.id) {
                    "neapolitan" -> str(R.string.kit_dough_style_neapolitan)
                    "newYork" -> str(R.string.kit_dough_style_new_york)
                    "thinCrispy" -> str(R.string.kit_dough_style_thin_crispy)
                    "pan" -> str(R.string.kit_dough_style_pan)
                    "loaf" -> str(R.string.kit_dough_style_loaf)
                    else -> style.name
                }
            },
            yeastName = {
                str(
                    when (it) {
                        DoughYeastType.INSTANT -> R.string.kit_dough_yeast_instant
                        DoughYeastType.ACTIVE_DRY -> R.string.kit_dough_yeast_active
                        DoughYeastType.FRESH -> R.string.kit_dough_yeast_fresh
                    }
                )
            },
            fermentationName = {
                str(
                    when (it) {
                        DoughFermentation.SAME_DAY -> R.string.kit_dough_ferment_same
                        DoughFermentation.OVERNIGHT -> R.string.kit_dough_ferment_overnight
                        DoughFermentation.COLD_MULTI -> R.string.kit_dough_ferment_cold
                    }
                )
            },
            fermentationLine = {
                str(
                    when (it) {
                        DoughFermentation.SAME_DAY -> R.string.kit_dough_line_same
                        DoughFermentation.OVERNIGHT -> R.string.kit_dough_line_overnight
                        DoughFermentation.COLD_MULTI -> R.string.kit_dough_line_cold
                    }
                )
            },
            fermentationStep = {
                str(
                    when (it) {
                        DoughFermentation.SAME_DAY -> R.string.kit_dough_step_same
                        DoughFermentation.OVERNIGHT -> R.string.kit_dough_step_overnight
                        DoughFermentation.COLD_MULTI -> R.string.kit_dough_step_cold
                    }
                )
            },
            flour = str(R.string.kit_dough_flour),
            water = str(R.string.kit_dough_water),
            salt = str(R.string.kit_dough_salt),
            oliveOil = str(R.string.kit_dough_olive_oil),
            sugar = str(R.string.kit_dough_sugar),
            pieces = { plural(R.plurals.kit_dough_pieces, it, it) },
            summary = { pieces, each, total -> str(R.string.kit_dough_summary, pieces, each, total) },
            recipeTitle = { style, pieces, piece -> str(R.string.kit_dough_title, style, pieces, piece) },
            mix = str(R.string.kit_dough_mix),
            knead = str(R.string.kit_dough_knead),
            divide = { str(R.string.kit_dough_divide, it) },
            shapeOne = str(R.string.kit_dough_shape_one),
            bake = str(R.string.kit_dough_bake)
        )

    fun aisle(aisle: ShoppingAisle): String = str(
        when (aisle) {
            ShoppingAisle.PRODUCE -> R.string.kit_aisle_produce
            ShoppingAisle.MEAT -> R.string.kit_aisle_meat
            ShoppingAisle.DAIRY -> R.string.kit_aisle_dairy
            ShoppingAisle.BAKERY -> R.string.kit_aisle_bakery
            ShoppingAisle.FROZEN -> R.string.kit_aisle_frozen
            ShoppingAisle.CANNED -> R.string.kit_aisle_canned
            ShoppingAisle.PANTRY -> R.string.kit_aisle_pantry
            ShoppingAisle.SPICES -> R.string.kit_aisle_spices
            ShoppingAisle.DRINKS -> R.string.kit_aisle_drinks
            ShoppingAisle.OTHER -> R.string.kit_aisle_other
        }
    )

    fun tapeSite(site: TapeSite): String = str(
        when (site) {
            TapeSite.NECK -> R.string.kit_tape_neck
            TapeSite.SHOULDERS -> R.string.kit_tape_shoulders
            TapeSite.CHEST -> R.string.kit_tape_chest
            TapeSite.WAIST -> R.string.kit_tape_waist
            TapeSite.HIPS -> R.string.kit_tape_hips
            TapeSite.LEFT_ARM -> R.string.kit_tape_left_arm
            TapeSite.RIGHT_ARM -> R.string.kit_tape_right_arm
            TapeSite.LEFT_FOREARM -> R.string.kit_tape_left_forearm
            TapeSite.RIGHT_FOREARM -> R.string.kit_tape_right_forearm
            TapeSite.LEFT_THIGH -> R.string.kit_tape_left_thigh
            TapeSite.RIGHT_THIGH -> R.string.kit_tape_right_thigh
            TapeSite.LEFT_CALF -> R.string.kit_tape_left_calf
            TapeSite.RIGHT_CALF -> R.string.kit_tape_right_calf
        }
    )
}
