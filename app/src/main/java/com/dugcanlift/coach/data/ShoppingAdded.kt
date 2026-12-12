package com.dugcanlift.coach.data

import com.dugcanlift.coach.KitWords
import com.dugcanlift.coach.R
import com.dugcanlift.coach.str
import com.dugcanlift.coach.plural

import com.dugcanlift.kit.ShoppingAisle
import com.dugcanlift.kit.ShoppingAmountFormat
import com.dugcanlift.kit.ShoppingListText
import org.json.JSONArray
import org.json.JSONObject

/*
 * The shopping list you can write on: lines a coach adds to one client's list, notes on lines, and
 * ticks. Spec: LIFT superproject `docs/superpowers/specs/2026-11-13-dough-and-shopping-list-design.md`
 * section 1 and "Storage"; plan `2026-11-29-dough-and-shopping-list.md` Phase B, whose "Shared
 * details, settled 2026-11-30" fix the words, the backup shape, the tick keys and the order for all
 * six builds.
 *
 * Everything here is a value with no Android and no Compose in it, for the reason `RosterLoader`
 * is: this repo has no Compose harness, and what a coach's list holds is not a thing to leave in a
 * lambda. It is stored in the cook library file beside the recipes and meals ([CookRepository]),
 * the way Coach Android stores the rest of Cook.
 */

/**
 * A line the coach put on one client's list, typed or from "Add ingredients to the list". Just text
 * and an optional note: nothing parses "2 lb chicken", and it is not week-scoped -- it stays until
 * it is removed or ticked and cleared. [id] is lowercase, and its tick is `added:<id>`.
 */
data class AddedShoppingItem(
    val id: String,
    val clientId: String,
    val text: String,
    val note: String? = null,
    /** Epoch milliseconds, BACKUP-FORMAT's convention. Breaks a tie between two equal names. */
    val addedAtEpochMs: Long
)

/**
 * A note on a derived line, keyed as its tick is: the line's [ShoppingLine.key], stored as derived
 * and never re-normalized. It follows the line while the plan still makes it, and is not shown --
 * never deleted -- while the plan does not. A note on an added line lives on the item instead.
 */
data class ShoppingNote(val clientId: String, val key: String, val text: String)

/** One ticked line on one client's list: a derived line's key, or `added:<id>` for an added one. */
data class ShoppingTick(val clientId: String, val key: String)

/**
 * The whole of the shopping list's own data, for every client. Every edit is a function returning a
 * new value, so the rules are tested here and the screen only stores what comes back.
 */
data class ShoppingState(
    val items: List<AddedShoppingItem> = emptyList(),
    val notes: List<ShoppingNote> = emptyList(),
    val ticks: List<ShoppingTick> = emptyList()
) {
    val isEmpty: Boolean get() = items.isEmpty() && notes.isEmpty() && ticks.isEmpty()

    fun isTicked(clientId: String, key: String): Boolean =
        ticks.any { it.clientId == clientId && it.key == key }

    fun ticksFor(clientId: String): List<ShoppingTick> = ticks.filter { it.clientId == clientId }

    /** Whether anything here belongs to [clientId], which a client removal has to rewrite. */
    fun hasClient(clientId: String): Boolean =
        items.any { it.clientId == clientId } || notes.any { it.clientId == clientId } ||
            ticks.any { it.clientId == clientId }

    /**
     * Adds one item per text, in order, to [clientId]'s list. A blank text adds nothing: an empty
     * field is not an item. Adding the same recipe twice adds its lines twice (spec 1.1); merging
     * them would need a unit rule only the derived lines have.
     */
    fun add(
        clientId: String,
        texts: List<String>,
        nowEpochMs: Long,
        newId: () -> String = { java.util.UUID.randomUUID().toString() }
    ): ShoppingState {
        val added = texts.map { it.trim() }.filter { it.isNotEmpty() }.map {
            AddedShoppingItem(newId().lowercase(), clientId, it, null, nowEpochMs)
        }
        return if (added.isEmpty()) this else copy(items = items + added)
    }

    /** Removes one added item, and its tick with it. */
    fun remove(itemId: String): ShoppingState {
        val id = itemId.lowercase()
        return copy(
            items = items.filterNot { it.id == id },
            ticks = ticks.filterNot { it.key == addedKey(id) }
        )
    }

    /** Ticks or unticks one line on one client's list. */
    fun toggle(clientId: String, key: String): ShoppingState =
        if (isTicked(clientId, key)) copy(ticks = ticks.filterNot { it.clientId == clientId && it.key == key })
        else copy(ticks = ticks + ShoppingTick(clientId, key))

    /**
     * A line's note. For an added line ([addedItemId] set) it is part of the item; for a derived
     * line it is keyed by the line's [key]. An empty note removes the note.
     */
    fun setNote(clientId: String, key: String, addedItemId: String?, text: String): ShoppingState {
        val note = text.trim().takeIf { it.isNotEmpty() }
        if (addedItemId != null) {
            val id = addedItemId.lowercase()
            return copy(items = items.map { if (it.id == id) it.copy(note = note) else it })
        }
        val others = notes.filterNot { it.clientId == clientId && it.key == key }
        return copy(notes = if (note == null) others else others + ShoppingNote(clientId, key, note))
    }

    /**
     * Clear ticks, for one client only: unticks every line on [clientId]'s list and deletes the
     * added items that were ticked -- they are done. Derived lines are only unticked, because the
     * plan makes them. Another client's ticks and items are not touched.
     */
    fun clearTicks(clientId: String): ShoppingState {
        val ticked = ticksFor(clientId).map { it.key }.toSet()
        return copy(
            items = items.filterNot { it.clientId == clientId && addedKey(it.id) in ticked },
            ticks = ticks.filterNot { it.clientId == clientId }
        )
    }

    /** Everything that names [clientId]: their items, notes and ticks. A client removal. */
    fun removeClient(clientId: String): ShoppingState = copy(
        items = items.filterNot { it.clientId == clientId },
        notes = notes.filterNot { it.clientId == clientId },
        ticks = ticks.filterNot { it.clientId == clientId }
    )

    /**
     * Keeps only what belongs to a client in [clientIds], and drops an `added:` tick whose item is
     * gone. A restore replaces the roster, so it ends here: an item for a client no longer on the
     * device could never be seen, removed or sent, and would still ride in every backup.
     */
    fun keepClients(clientIds: Set<String>): ShoppingState {
        val kept = items.filter { it.clientId in clientIds }
        val itemKeys = kept.map { addedKey(it.id) }.toSet()
        return copy(
            items = kept,
            notes = notes.filter { it.clientId in clientIds },
            ticks = ticks.filter {
                it.clientId in clientIds && (!it.key.startsWith(ADDED_PREFIX) || it.key in itemKeys)
            }
        )
    }

    /**
     * A backup's items and notes merged in: items by id, notes by `(key, clientId)`, and when both
     * sides have one the copy on this device wins. An older file never deletes anything, the library
     * half's rule rather than the roster's.
     */
    fun mergeBackup(fileItems: List<AddedShoppingItem>, fileNotes: List<ShoppingNote>): ShoppingState {
        val ids = items.map { it.id }.toMutableSet()
        val noteKeys = notes.map { it.clientId to it.key }.toMutableSet()
        return copy(
            items = items + fileItems.filter { ids.add(it.id) },
            notes = notes + fileNotes.filter { noteKeys.add(it.clientId to it.key) }
        )
    }

    companion object {
        const val ADDED_PREFIX = "added:"

        /** An added line's tick key: `added:<lowercase id>`, so it never ticks a derived line. */
        fun addedKey(itemId: String): String = ADDED_PREFIX + itemId.lowercase()
    }
}

/**
 * One line as the screen shows it, derived or added. [key] is what its tick is stored under.
 * [addedItemId] is set for an added line, which can be removed; a derived line cannot.
 */
data class ShownShoppingLine(
    val key: String,
    val name: String,
    val amounts: Map<String, Double> = emptyMap(),
    val unparsed: List<String> = emptyList(),
    val checked: Boolean = false,
    val note: String? = null,
    val addedItemId: String? = null,
    /** Where the line is filed when the list is grouped by aisle. See [CoachShopping.lines]. */
    val aisle: ShoppingAisle = ShoppingAisle.OTHER
) {
    /**
     * The line as the screen prints it -- the kit's `ShoppingListText` line without its box: the
     * name, then ", " and the amounts ([ShoppingAmountFormat]) with any unparsed text after them,
     * joined with " + ", leaving out unparsed text that only repeats the name, as the kit does
     * (1.12.1). One rule for the screen and the shared text.
     */
    val text: String
        get() {
            val parts = buildList {
                if (amounts.isNotEmpty()) add(ShoppingAmountFormat.label(amounts))
                addAll(CoachShoppingList.unparsedBesidesName(name, unparsed))
            }.joinToString(" + ")
            return if (parts.isEmpty()) name else "$name, $parts"
        }

    fun toTextLine(): ShoppingListText.Line = ShoppingListText.Line(name, amounts, unparsed, checked, note)
}

object CoachShopping {

    /**
     * [clientId]'s list: the week's [derived] lines and the client's added items in one list,
     * sorted by lowercased name. On an equal name the derived line comes first, then added lines by
     * when they were added. A note on a derived line the plan no longer makes is simply not here.
     */
    fun lines(derived: List<ShoppingLine>, state: ShoppingState, clientId: String): List<ShownShoppingLine> {
        val notes = state.notes.filter { it.clientId == clientId }.associate { it.key to it.text }
        val ticked = state.ticksFor(clientId).map { it.key }.toSet()
        data class Sorted(val sortName: String, val added: Boolean, val at: Long, val line: ShownShoppingLine)
        val rows = derived.map { line ->
            Sorted(
                line.name.lowercase(), false, 0L,
                ShownShoppingLine(line.key, line.name, line.amounts, line.unparsed, line.key in ticked, notes[line.key], aisle = line.aisle)
            )
        } + state.items.filter { it.clientId == clientId }.map { item ->
            val key = ShoppingState.addedKey(item.id)
            Sorted(
                item.text.lowercase(), true, item.addedAtEpochMs,
                ShownShoppingLine(
                    key, item.text, checked = key in ticked, note = item.note, addedItemId = item.id,
                    // The item the kit's parser finds in the text as typed: "Chicken thigh, 600 g"
                    // is Meat & seafood, "paper towels" (no item) is Other. Never stored.
                    aisle = ShoppingAisle.ofAddedText(item.text)
                )
            )
        }
        return rows.sortedWith(compareBy<Sorted>({ it.sortName }, { it.added }, { it.at })).map { it.line }
    }

    /**
     * The list in sections: one per non-empty aisle, in the kit's aisle order, when [grouped]; one
     * untitled section holding everything when not. Each section keeps the list's own order (name,
     * derived first, then `addedAt`), and a line carries its tick, amounts and note unchanged --
     * grouping moves lines, it never changes one.
     */
    fun sections(lines: List<ShownShoppingLine>, grouped: Boolean): List<Pair<ShoppingAisle?, List<ShownShoppingLine>>> {
        if (!grouped) return if (lines.isEmpty()) emptyList() else listOf(null to lines)
        val byAisle = lines.groupBy { it.aisle }
        return ShoppingAisle.entries.mapNotNull { aisle -> byAisle[aisle]?.let { aisle to it } }
    }

    /**
     * The list as plain text for Share and Print, the kit's [ShoppingListText] in the screen's order:
     * grouped, one section per non-empty aisle under its heading; not, the flat list as before.
     */
    fun text(lines: List<ShownShoppingLine>, grouped: Boolean = false): String =
        ShoppingListText.text(
            sections(lines, grouped).map { (aisle, shown) -> ShoppingListText.Section(aisle?.let(KitWords::aisle), shown.map { it.toTextLine() }) },
            grouped = grouped,
            words = KitWords.shoppingText
        )

    /** The switch's words, and its `SharedPreferences` key in the `cook` file (on by default, per device, never in a backup). */
    val GROUP_BY_AISLE: String get() = str(R.string.shopping_group_by_aisle)
    const val GROUP_BY_AISLE_KEY = "shoppingGroupByAisle"

    /** "Added 1 item to the list" / "Added 3 items to the list". The shared words. */
    fun addedMessage(count: Int): String =
        plural(R.plurals.shopping_added_items, count)

    /** Under Clear ticks, in every build. */
    val CLEAR_TICKS_FOOTNOTE: String get() = str(R.string.shopping_ticked_items_you_added_are)

    /** The Add ingredients action's line when there is nobody to add for. */
    val NO_CLIENTS_LINE: String get() = str(R.string.shopping_add_a_client_first)

    /** Under a selected tag chip (not All): every recipe shown, to one list. The spec's words. */
    val ADD_ALL: String get() = str(R.string.shopping_add_all_to_the_list)

    /** The line under a disabled Add all (and Add ingredients): nobody to add for. Null when there is someone. */
    fun noClientLine(clients: List<Client>): String? = if (clients.isEmpty()) NO_CLIENTS_LINE else null

    /** Beside a recipe in Add all that adds nothing. */
    val NO_INGREDIENTS: String get() = str(R.string.shopping_no_ingredients)

    /** Add all's second line: "Thanksgiving · 5 recipes" / "Thanksgiving · 1 recipe". */
    fun addAllHeading(tag: String, count: Int): String =
        "$tag \u00B7 " + plural(R.plurals.recipes_count, count)

    /**
     * What Add all adds: the recipes shown, each at its stepper's servings, as one aggregate
     * ([CoachShoppingList.build]), each line stored as [CoachShoppingList.addedItemText] exactly as
     * "Add ingredients" stores one. They never merge with what is already on the list.
     */
    fun addAllTexts(portions: List<Pair<Recipe, Double>>): List<String> =
        CoachShoppingList.build(portions).map(CoachShoppingList::addedItemText)

    /** The stepper's rule: by 0.5, never below 0.5. */
    const val SERVINGS_STEP = 0.5

    fun stepServings(current: Double, up: Boolean): Double =
        if (up) current + SERVINGS_STEP else maxOf(SERVINGS_STEP, current - SERVINGS_STEP)

    /** Where the stepper starts: the recipe's own servings, never below the minimum. */
    fun startingServings(recipe: Recipe): Double = maxOf(SERVINGS_STEP, recipe.safeServings)
}

/**
 * JSON for the library file and for a backup. Both use the backup's names -- `id`, `text`, `note`,
 * `addedAt`, `clientId`, and `key` for a note -- so the two cannot drift. Ids are written lowercase
 * and read case-insensitively; a junk entry is skipped, never a failed read.
 */
object ShoppingJson {

    fun encodeItems(items: List<AddedShoppingItem>): JSONArray? =
        if (items.isEmpty()) null else JSONArray(items.map { item ->
            JSONObject()
                .put("id", item.id.lowercase())
                .put("text", item.text)
                .apply { item.note?.let { put("note", it) } }
                .put("addedAt", item.addedAtEpochMs)
                .put("clientId", item.clientId)
        })

    fun encodeNotes(notes: List<ShoppingNote>): JSONArray? =
        if (notes.isEmpty()) null else JSONArray(notes.map {
            JSONObject().put("key", it.key).put("text", it.text).put("clientId", it.clientId)
        })

    fun encodeTicks(ticks: List<ShoppingTick>): JSONArray? =
        if (ticks.isEmpty()) null else JSONArray(ticks.map {
            JSONObject().put("key", it.key).put("clientId", it.clientId)
        })

    /**
     * A missing id, blank text or no client is skipped: on Coach an item belongs to someone, and one
     * addressed to nobody would be shown in no list. A missing `addedAt` reads as [nowEpochMs], the
     * time of the read. The first copy of a repeated id wins.
     */
    fun decodeItems(array: JSONArray?, nowEpochMs: Long): List<AddedShoppingItem> {
        val seen = HashSet<String>()
        return objects(array).mapNotNull { o ->
            val id = o.text("id")?.lowercase() ?: return@mapNotNull null
            val text = o.text("text") ?: return@mapNotNull null
            val clientId = o.text("clientId") ?: return@mapNotNull null
            if (!seen.add(id)) return@mapNotNull null
            val at = (o.opt("addedAt") as? Number)?.toDouble()?.takeIf { it.isFinite() }?.toLong() ?: nowEpochMs
            AddedShoppingItem(id, clientId, text, o.text("note"), at)
        }
    }

    /** A blank key, blank text or no client is skipped. */
    fun decodeNotes(array: JSONArray?): List<ShoppingNote> = objects(array).mapNotNull { o ->
        val key = o.text("key") ?: return@mapNotNull null
        val text = o.text("text") ?: return@mapNotNull null
        val clientId = o.text("clientId") ?: return@mapNotNull null
        ShoppingNote(clientId, key, text)
    }

    fun decodeTicks(array: JSONArray?): List<ShoppingTick> = objects(array).mapNotNull { o ->
        val key = o.text("key") ?: return@mapNotNull null
        val clientId = o.text("clientId") ?: return@mapNotNull null
        ShoppingTick(clientId, key)
    }.distinct()

    private fun objects(array: JSONArray?): List<JSONObject> =
        if (array == null) emptyList() else (0 until array.length()).mapNotNull { array.opt(it) as? JSONObject }

    /** A string that is not blank, or null. A number or a JSON null is not text. */
    private fun JSONObject.text(key: String): String? = (opt(key) as? String)?.takeIf { it.isNotBlank() }
}
