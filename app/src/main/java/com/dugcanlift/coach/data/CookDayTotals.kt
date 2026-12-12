package com.dugcanlift.coach.data

import com.dugcanlift.coach.KitWords
import com.dugcanlift.kit.PlanDayTotals

/*
 * Day totals in Cook -> Plan: under each planned day, its calories, protein, carbs and fat, read
 * against the selected client's own goal when they sent one. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-11-30-plan-day-totals-design.md`. The words, the sums and the
 * rounding are the kit's `PlanDayTotals` (1.13.0); this file only decides what goes in, with no
 * Compose in it, for the reason `RosterLoader` is a plain class: this repo has no Compose harness.
 */
object CookDayTotals {

    /**
     * One meal's figures: its recipe's **current** per-serving nutrition times the meal's servings
     * -- the `u` tuple and `q` [CookPlanEncoder] sends, so the day reads what the client's LIFT
     * will show. Not the booking's snapshot. A meal whose recipe is gone has no nutrition (the
     * encoder drops it from the link too); so does a recipe with none, and the kit leaves the
     * all-zero "macros not set" shape out of the sums rather than counting it as zero.
     */
    fun mealFigures(meal: PlannedMeal, recipes: Map<String, Recipe>): PlanDayTotals.Figures? =
        recipes[meal.recipeId]?.nutritionPerServing?.let { PlanDayTotals.Figures(it, meal.servings) }

    /**
     * The figures for every meal of [meals] booked on [day], in the screen's slot order, one entry
     * per meal (null for one without nutrition) so the kit can say "from N of M meals".
     */
    fun dayMeals(meals: List<PlannedMeal>, day: String, recipes: Map<String, Recipe>): List<PlanDayTotals.Figures?> =
        CookPlanWeek.SLOTS.flatMap { slot -> CookPlanWeek.at(meals, day, slot) }.map { mealFigures(it, recipes) }

    /**
     * The goal the day reads against: the selected plan client's own, as they sent it in their
     * link. None when no client is selected or they sent none; one whose calories are 0 the kit
     * reads as none.
     */
    fun goal(clients: List<Client>, clientId: String?): PlanDayTotals.Figures? =
        clients.firstOrNull { it.id == clientId }?.goal?.let {
            PlanDayTotals.Figures(it.calories.toDouble(), it.proteinG.toDouble(), it.carbsG.toDouble(), it.fatG.toDouble())
        }

    /** The day's two lines, or none. [meals] is the client's week, as the plan shows it. */
    fun lines(
        meals: List<PlannedMeal>,
        day: String,
        recipes: Map<String, Recipe>,
        goal: PlanDayTotals.Figures?
    ): List<String> = PlanDayTotals.lines(dayMeals(meals, day, recipes), goal, KitWords.planDayTotals)
}
