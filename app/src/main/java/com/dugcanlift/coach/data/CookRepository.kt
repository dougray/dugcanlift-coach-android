package com.dugcanlift.coach.data

import com.dugcanlift.kit.CopyName
import java.io.File
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * What one read of the cook library found.
 *
 * [unreadable] is deliberately NOT collapsed into an empty library, for the
 * same reason [PreservedLibraryStore.LibraryCache.Unreadable] is not collapsed
 * into `Absent`: "this coach has written no recipes" and "this coach's recipes
 * are on disk but unreadable" have opposite correct responses. The first may
 * be exported as an empty library; the second must refuse to export at all,
 * because writing that backup is what makes the loss permanent.
 */
data class StoredCookLibrary(
    val recipes: List<Recipe>,
    val meals: List<PlannedMeal>,
    val unreadable: Throwable? = null,
    /** The shopping list's added items, notes and ticks, every client's. See [ShoppingState]. */
    val shopping: ShoppingState = ShoppingState()
) {
    val isUnreadable: Boolean get() = unreadable != null
}

/**
 * The coach's own recipes and the weeks they have planned for clients.
 *
 * One file, not one per recipe as [ClientRepository] does per client: a recipe
 * is small, the whole library is read on every Cook screen, and unlike a
 * client there is no import path that writes a single one in isolation. The
 * atomic write ([writeTextAtomically]) matters for the same reason it does
 * there -- a truncated write here is a coach's whole recipe book.
 *
 * This library is the coach's, and separate from whatever recipes they keep in
 * LIFT for themselves. The browser build already draws that line by storing
 * them under `coach.recipes` rather than `lift.recipes` on a shared origin,
 * and on iOS they are different apps entirely.
 *
 * **The shopping list's own data lives here too** -- `shoppingItems`, `shoppingNotes` and
 * `shoppingTicks`, each a flat array whose rows name their client ([ShoppingState]). A file written
 * before them has none of the three keys and loads with an empty list, unchanged. Every write of
 * the recipes or meals carries the shopping data across, so a meal booked never drops a note.
 */
class CookRepository(root: File) {

    private val file = File(root.apply { mkdirs() }, FILE_NAME)

    fun load(): StoredCookLibrary {
        if (!file.exists()) return StoredCookLibrary(emptyList(), emptyList())
        return try {
            val root = JSONObject(file.readText())
            StoredCookLibrary(
                recipes = root.optJSONArray("recipes").mapObjects(::recipeFromJson),
                meals = root.optJSONArray("meals").mapObjects(::plannedMealFromJson),
                shopping = ShoppingState(
                    items = ShoppingJson.decodeItems(root.optJSONArray("shoppingItems"), System.currentTimeMillis()),
                    notes = ShoppingJson.decodeNotes(root.optJSONArray("shoppingNotes")),
                    ticks = ShoppingJson.decodeTicks(root.optJSONArray("shoppingTicks"))
                )
            )
        } catch (t: Throwable) {
            // Not an empty library. See StoredCookLibrary.unreadable.
            StoredCookLibrary(emptyList(), emptyList(), unreadable = t)
        }
    }

    /**
     * Writes the library. [shopping] null keeps the shopping data already on disk, so the many
     * writes that only touch recipes or meals cannot drop a coach's list; an unreadable file has
     * none to keep (and every caller but a restore refuses to write over one).
     */
    fun save(recipes: List<Recipe>, meals: List<PlannedMeal>, shopping: ShoppingState? = null) {
        val list = shopping ?: load().shopping
        val root = JSONObject()
            .put("recipes", JSONArray(recipes.map { it.toJson() }))
            .put("meals", JSONArray(meals.map { it.toJson() }))
        // Each left out when empty, so a coach who never writes on a list keeps the file they had.
        ShoppingJson.encodeItems(list.items)?.let { root.put("shoppingItems", it) }
        ShoppingJson.encodeNotes(list.notes)?.let { root.put("shoppingNotes", it) }
        ShoppingJson.encodeTicks(list.ticks)?.let { root.put("shoppingTicks", it) }
        writeTextAtomically(file, root.toString())
    }

    /**
     * One edit to the shopping list, read-modify-write, refusing an unreadable file as every other
     * write here does. Returns the state written.
     */
    fun updateShopping(edit: (ShoppingState) -> ShoppingState): ShoppingState {
        val current = load()
        if (current.isUnreadable) throw current.unreadable!!
        val next = edit(current.shopping)
        if (next != current.shopping) save(current.recipes, current.meals, next)
        return next
    }

    /** Adds or replaces one recipe, leaving the rest of the library alone. */
    fun upsertRecipe(recipe: Recipe) {
        val current = load()
        if (current.isUnreadable) throw current.unreadable!!
        val recipes = current.recipes.filterNot { it.id == recipe.id } + recipe
        save(recipes, current.meals)
    }

    /**
     * Removes a recipe and every meal planned from it.
     *
     * Meals go too because a planned meal whose recipe is gone contributes
     * nothing to a shopping list and cannot be sent -- [CoachShoppingList.build]
     * already skips it. Leaving it would put a row in a client's week that
     * renders as a blank line forever.
     */
    fun deleteRecipe(id: String) {
        val current = load()
        if (current.isUnreadable) throw current.unreadable!!
        save(
            current.recipes.filterNot { it.id == id },
            current.meals.filterNot { it.recipeId == id }
        )
    }

    /**
     * Duplicate (spec 31): a copy of recipe [id] under a new id and the kit's copy name
     * ("Turkey chili copy"), saved at once and returned so its editor can open on it. Null when
     * there is no such recipe. Nothing that books the original -- a planned meal, a shopping line,
     * a sent plan -- is copied.
     */
    fun duplicate(id: String, newId: String = UUID.randomUUID().toString()): Recipe? {
        val current = load()
        if (current.isUnreadable) throw current.unreadable!!
        val original = current.recipes.firstOrNull { it.id == id } ?: return null
        val copy = original.duplicated(newId, CopyName.next(original.name, current.recipes.map { it.name }))
        save(current.recipes + copy, current.meals)
        return copy
    }

    /**
     * Several bookings in one write: Fill this week's Add. All of them or none of them -- a
     * read-modify-write like every other here, refusing an unreadable file.
     */
    fun addMeals(meals: List<PlannedMeal>) {
        if (meals.isEmpty()) return
        val current = load()
        if (current.isUnreadable) throw current.unreadable!!
        val ids = meals.map { it.id }.toSet()
        save(current.recipes, current.meals.filterNot { it.id in ids } + meals)
    }

    /**
     * Moves planned meal [id] to [day] at [slot] ([CookPlanWeek.move]). Returns the moved meal, or
     * null when nothing changed -- no such meal, or its own slot -- and then nothing is written.
     */
    fun moveMeal(id: String, day: String, slot: String): PlannedMeal? {
        val current = load()
        if (current.isUnreadable) throw current.unreadable!!
        val moved = CookPlanWeek.move(current.meals, id, day, slot)
        if (moved === current.meals) return null
        save(current.recipes, moved)
        return moved.firstOrNull { it.id == id }
    }

    fun upsertMeal(meal: PlannedMeal) {
        val current = load()
        if (current.isUnreadable) throw current.unreadable!!
        save(current.recipes, current.meals.filterNot { it.id == meal.id } + meal)
    }

    fun deleteMeal(id: String) {
        val current = load()
        if (current.isUnreadable) throw current.unreadable!!
        save(current.recipes, current.meals.filterNot { it.id == id })
    }

    /**
     * Replaces the recipes and meals, as a restore does. The shopping list is not replaced: a
     * restore merges it afterwards ([ShoppingState.mergeBackup]) and sweeps it to the new roster.
     */
    fun replaceAll(recipes: List<Recipe>, meals: List<PlannedMeal>) = save(recipes, meals)

    companion object {
        private const val FILE_NAME = "cook-library.json"
    }
}

/** Meals for one client, oldest day first. A meal owned by nobody belongs to no client's week. */
fun List<PlannedMeal>.forClient(clientId: String): List<PlannedMeal> =
    filter { it.clientId == clientId }.sortedBy { it.dayKey }

private fun <T> JSONArray?.mapObjects(decode: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { i -> (opt(i) as? JSONObject)?.let(decode) }
}
