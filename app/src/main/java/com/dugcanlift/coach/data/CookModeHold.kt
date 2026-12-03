package com.dugcanlift.coach.data

import com.dugcanlift.kit.CookMode

/**
 * Cook mode holds the screen on while it is open and in the foreground, and lets go when it closes
 * or the app leaves the foreground (spec section 2). The rule is here, with no Android in it, for
 * the reason `RosterLoader` is: this repo has no Compose harness. The screen hands it the view's
 * `keepScreenOn` setter and forwards the lifecycle; Coach has no other screen hold, so this is the
 * only writer.
 */
class CookModeHold(private val setKeepScreenOn: (Boolean) -> Unit) {
    private var closed = false

    /** The window is in front: hold the screen, unless Cook mode has already closed. */
    fun resumed() { if (!closed) setKeepScreenOn(true) }

    /** The app is leaving the foreground: let the screen sleep. */
    fun paused() = setKeepScreenOn(false)

    /** Cook mode closed: let go, and never hold again. */
    fun closed() {
        closed = true
        setKeepScreenOn(false)
    }
}

/**
 * The recipe's ingredients as Cook mode's sheet shows them at [mode]'s servings: the kit's
 * [CookMode.ingredientLines] over the recipe's own parse, so a parsed line scales and a line that
 * never parsed reads as written.
 */
fun cookIngredientLines(recipe: Recipe, mode: CookMode): List<String> =
    mode.ingredientLines(recipe.parsedIngredients)

/** Cook mode for [recipe] at the start: step 1, the recipe's own servings (0 or missing reads as 1). */
fun cookModeFor(recipe: Recipe): CookMode = CookMode(recipe.steps, recipe.servings)
