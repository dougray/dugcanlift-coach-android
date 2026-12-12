package com.dugcanlift.coach.data

import com.dugcanlift.coach.KitWords
import com.dugcanlift.coach.R
import com.dugcanlift.coach.str
import com.dugcanlift.coach.plural

import com.dugcanlift.kit.FillWeek
import com.dugcanlift.kit.PlanDayTotals

/*
 * Fill this week (Cook week tools, item 19): a plain search over the coach's own recipes toward the
 * selected client's own goal, reviewed and edited before anything is booked. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-cook-fill-week-drag-collections-duplicate-design.md`, "19". The
 * search and the summary lines are the kit's `FillWeek` (Kotlin kit 1.15.0), checked against
 * `fixtures/fill-week-cases.json`; this file only decides what goes in and what the review shows,
 * with no Compose in it, for the reason `RosterLoader` is a plain class.
 *
 * It ranks recipes, never the client: the goal is the one the client sent, the one day totals
 * already read against, and nothing here scores, colours or says how close a day came.
 */
object FillWeekInput {

    /** The device preference: the slots last chosen, comma-joined, in the `cook` preferences. Not per client, not in a backup. */
    const val SLOTS_KEY = "fillWeekSlots"

    /** Breakfast, lunch and dinner on, snack off, until the coach chooses. */
    val DEFAULT_SLOTS: List<String> = listOf("breakfast", "lunch", "dinner")

    val BUTTON: String get() = str(R.string.fill_fill_this_week)
    val NO_MACROS_LINE: String get() = str(R.string.fill_none_of_your_recipes_has)
    val MEALS_TO_FILL: String get() = str(R.string.fill_meals_to_fill)
    val RECIPES: String get() = str(R.string.fill_recipes)
    val SUGGEST: String get() = str(R.string.fill_suggest)
    val RULES: List<String>
        get() = listOf(str(R.string.fill_rule_empty_meals), str(R.string.fill_rule_tagged))

    /** The disabled button's line when the plan client sent no goal, or one with no calories. */
    fun noGoalLine(clientName: String): String = str(R.string.fill_no_goal, clientName)

    /** The sheet's two opening lines, Coach's wording: the client's goal, not the coach's. */
    fun intro(clientName: String): List<String> = listOf(
        str(R.string.fill_intro_picks, clientName),
        str(R.string.fill_intro_nothing_planned)
    )

    /** The slots a stored preference names, in the day's order; nothing stored is [DEFAULT_SLOTS]. */
    fun slotsFrom(stored: String?): List<String> {
        if (stored == null) return DEFAULT_SLOTS
        val words = stored.split(',').map { it.trim().lowercase() }.toSet()
        return FillWeek.MEAL_WORDS.filter { it in words }
    }

    /** [slots] as stored: the meal words in the day's order, comma-joined. */
    fun slotsToStore(slots: Collection<String>): String = FillWeek.MEAL_WORDS.filter { it in slots }.joinToString(",")

    /** The selected plan client's own goal, or null when they sent none or one with no calories. */
    fun goal(clients: List<Client>, clientId: String?): PlanDayTotals.Figures? =
        CookDayTotals.goal(clients, clientId)?.takeIf { it.calories > 0 }

    /** A recipe's per-serving figures as the search reads them, or null when it has none. */
    fun perServing(recipe: Recipe): PlanDayTotals.Figures? =
        recipe.nutritionPerServing?.let { PlanDayTotals.Figures(it) }

    /**
     * The line under a disabled Fill this week, or null when it can run. No goal is said first,
     * with the client's name; then no recipe with macros. With no client picked the button is not
     * shown at all (the plan's own "Pick a client" state), so this has nothing to say.
     */
    fun disabledLine(clients: List<Client>, clientId: String?, recipes: List<Recipe>): String? {
        val client = clients.firstOrNull { it.id == clientId } ?: return null
        if (goal(clients, clientId) == null) return noGoalLine(client.name)
        if (recipes.none { PlanDayTotals.hasNutrition(perServing(it)) }) return NO_MACROS_LINE
        return null
    }

    /**
     * The search's input: [week]'s days, only [clientId]'s meals in that week, each read as day
     * totals read it -- its recipe's current per-serving figures times its servings
     * ([CookDayTotals.mealFigures]), never the booking's snapshot -- and the library with each
     * recipe's own per-serving figures. A recipe without macros goes in as none; the kit counts it
     * and never picks it.
     */
    fun request(
        today: String,
        week: PlanWeek,
        slots: List<String>,
        chip: String?,
        clients: List<Client>,
        clientId: String,
        recipes: List<Recipe>,
        meals: List<PlannedMeal>
    ): FillWeek.Request {
        val recipesById = recipes.associateBy { it.id }
        val planned = CookPlanWeek.inWeek(meals.forClient(clientId), week).map { meal ->
            FillWeek.Planned(meal.dayKey, CookPlanWeek.slotOf(meal), meal.recipeId, CookDayTotals.mealFigures(meal, recipesById))
        }
        return FillWeek.Request(
            today = today,
            days = week.days,
            slots = FillWeek.MEAL_WORDS.filter { it in slots },
            goal = goal(clients, clientId),
            chip = chip,
            recipes = recipes.map { FillWeek.Recipe(it.id, it.name, perServing(it), it.tags) },
            planned = planned
        )
    }
}

/** One suggestion in the review, as the coach has left it. [key] tells two apart; nothing stores it. */
data class FillSuggestion(
    val key: Int,
    val day: String,
    val slot: String,
    val recipeId: String,
    val servings: Double
)

/**
 * The review: what the search picked, as the coach edits it, and what Add books. Every rule a value,
 * so "nothing is booked until Add" and "the day reads planned plus suggested" are tested rather than
 * left in a composable.
 */
object FillWeekReview {

    val ALREADY_PLANNED: String get() = str(R.string.fill_already_planned)
    val BACK: String get() = str(R.string.fill_back)
    val CANCEL: String get() = str(R.string.fill_cancel)

    fun suggestions(result: FillWeek.Result): List<FillSuggestion> =
        result.picks.mapIndexed { i, p -> FillSuggestion(i, p.day, p.slot, p.recipeId, p.servings) }

    /** The days the review lists: every day the search picked for, in order, kept while the coach removes. */
    fun days(result: FillWeek.Result): List<String> = result.picks.map { it.day }.distinct()

    /** "Add 1 meal to the plan" / "Add 18 meals to the plan", or null when nothing is left (the button is hidden). */
    fun addLabel(count: Int): String? = when {
        count <= 0 -> null
        else -> plural(R.plurals.fill_add_meals, count)
    }

    /** A suggestion's figures: its recipe's current per-serving figures times its servings, as a booked meal's. */
    fun figures(suggestion: FillSuggestion, recipesById: Map<String, Recipe>): PlanDayTotals.Figures? =
        recipesById[suggestion.recipeId]?.nutritionPerServing?.let { PlanDayTotals.Figures(it, suggestion.servings) }

    /**
     * The figures behind a day's lines: the client's planned meals and the suggestions as they stand,
     * slot by slot, a planned meal before a suggestion -- the meals the day would hold after Add.
     */
    fun dayFigures(
        day: String,
        planned: List<PlannedMeal>,
        suggestions: List<FillSuggestion>,
        recipesById: Map<String, Recipe>
    ): List<PlanDayTotals.Figures?> = CookPlanWeek.SLOTS.flatMap { slot ->
        CookPlanWeek.at(planned, day, slot).map { CookDayTotals.mealFigures(it, recipesById) } +
            suggestions.filter { it.day == day && it.slot == slot }.map { figures(it, recipesById) }
    }

    /** The kit's day lines for the day as it would read after Add, against the client's goal. */
    fun dayLines(
        day: String,
        planned: List<PlannedMeal>,
        suggestions: List<FillSuggestion>,
        recipesById: Map<String, Recipe>,
        goal: PlanDayTotals.Figures?
    ): List<String> = PlanDayTotals.lines(dayFigures(day, planned, suggestions, recipesById), goal, KitWords.planDayTotals)

    fun withServings(suggestions: List<FillSuggestion>, key: Int, servings: Double): List<FillSuggestion> =
        suggestions.map { if (it.key == key) it.copy(servings = servings) else it }

    /** Change: what the plan's own recipe picker returned is what is booked. */
    fun withRecipe(suggestions: List<FillSuggestion>, key: Int, recipeId: String): List<FillSuggestion> =
        suggestions.map { if (it.key == key) it.copy(recipeId = recipeId) else it }

    fun without(suggestions: List<FillSuggestion>, key: Int): List<FillSuggestion> = suggestions.filterNot { it.key == key }

    /**
     * What Add books, for [clientId]: one ordinary planned meal per suggestion still standing,
     * through the plan's own [CookPlanWeek.book] (name and nutrition snapshotted, as any booking).
     * A suggestion whose recipe has gone meanwhile books nothing.
     */
    fun book(suggestions: List<FillSuggestion>, recipesById: Map<String, Recipe>, clientId: String): List<PlannedMeal> =
        suggestions.mapNotNull { s ->
            recipesById[s.recipeId]?.let { CookPlanWeek.book(it, clientId, s.day, s.slot, s.servings) }
        }

    /** TalkBack names, the spec's. [dayLabel] is the plan's own day label. */
    fun servingsName(recipeName: String): String = str(R.string.fill_servings_of, recipeName)
    fun changeName(dayLabel: String, slot: String): String =
        str(R.string.fill_change_slot, dayLabel, CookPlanWeek.slotLabel(slot).lowercase())
    fun removeName(recipeName: String): String = str(R.string.fill_remove_suggestion, recipeName)
}
