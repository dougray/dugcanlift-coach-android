package com.dugcanlift.coach.data

/**
 * The search field over Cook's recipe list (spec section 3): a plain substring of the title or of
 * any ingredient line as the coach wrote it, ignoring case. No ranking, no fuzzy match -- the list
 * is a coach's own and their own words are what they search for. Coach web's `recipeMatches`.
 *
 * Nothing is stored: the field clears when the section changes.
 */
object RecipeSearch {

    /** A blank query matches everything. */
    fun matches(recipe: Recipe, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        if (recipe.name.contains(q, ignoreCase = true)) return true
        return recipe.rawIngredients.any { it.contains(q, ignoreCase = true) }
    }

    fun filter(recipes: List<Recipe>, query: String): List<Recipe> = recipes.filter { matches(it, query) }
}
