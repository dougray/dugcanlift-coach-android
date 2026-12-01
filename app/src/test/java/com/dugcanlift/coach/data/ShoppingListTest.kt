package com.dugcanlift.coach.data

import com.dugcanlift.kit.ShoppingListText
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The shopping list you can write on (plan Phase B): added items, notes, ticks, Clear ticks, Add
 * ingredients, Share/Print text, the backup and a client removal. The test names are the plan's, so
 * the six builds' suites can be read side by side.
 */
class ShoppingListTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun recipe(id: String, servings: Double, vararg lines: String) =
        Recipe(id = id, name = id, servings = servings, rawIngredients = lines.toList())

    private val chili = recipe("chili", 4.0, "600 g chicken thigh", "1 tbsp olive oil", "olive oil", "5 eggs", "a handful of parsley")
    private val oats = recipe("oats", 1.0, "100 g oats")
    private val recipes = listOf(chili, oats).associateBy { it.id }

    private fun meal(recipeId: String, client: String = "jordan", day: String = "2026-11-30", servings: Double = 1.0) =
        PlannedMeal(recipeId = recipeId, clientId = client, dayKey = day, servings = servings)

    /** Ids handed out in order, so a test can name the item it added. */
    private fun ids(vararg names: String): () -> String { val queue = ArrayDeque(names.toList()); return { queue.removeFirst() } }

    private fun shown(meals: List<PlannedMeal>, state: ShoppingState, client: String = "jordan") =
        CoachShopping.lines(CoachShoppingList.build(meals.filter { it.clientId == client }, recipes), state, client)

    @Test fun addedItemSurvivesPlanChange() {
        val state = ShoppingState().add("jordan", listOf("Birthday candles"), 1_000, ids("a1"))
        val before = shown(listOf(meal("oats")), state)
        assertEquals(listOf("Birthday candles", "oats, 100 g"), before.map { it.text })

        // The plan changes completely; the added line is not part of it and stays.
        val after = shown(listOf(meal("chili")), state)
        assertTrue(after.any { it.addedItemId == "a1" && it.text == "Birthday candles" })
        assertTrue(after.none { it.name == "oats" })
        assertEquals(listOf("Birthday candles"), shown(emptyList(), state).map { it.text })
    }

    @Test fun noteOnDerivedLineHiddenNotDeletedWhenPlanDropsIt() {
        val state = ShoppingState().setNote("jordan", "oats", null, "  rolled, not quick  ")
        assertEquals("rolled, not quick", shown(listOf(meal("oats")), state).single().note)

        // The plan keeps the line on another day: the note follows it.
        assertEquals("rolled, not quick", shown(listOf(meal("oats", day = "2026-12-01")), state).single().note)

        // The plan drops it: not shown, not deleted.
        assertTrue(shown(listOf(meal("chili")), state).none { it.note == "rolled, not quick" })
        assertEquals(listOf(ShoppingNote("jordan", "oats", "rolled, not quick")), state.notes)
        assertEquals("rolled, not quick", shown(listOf(meal("oats")), state).single().note)

        // An empty note removes it.
        assertTrue(state.setNote("jordan", "oats", null, "  ").notes.isEmpty())
    }

    @Test fun noteOnAddedLineIsPartOfIt() {
        val state = ShoppingState().add("jordan", listOf("Lemons"), 1, ids("l1")).setNote("jordan", "added:l1", "l1", "unwaxed")
        assertEquals("unwaxed", state.items.single().note)
        assertTrue(state.notes.isEmpty())
        assertNull(state.setNote("jordan", "added:l1", "l1", "").items.single().note)
        assertTrue("the item goes, and its note with it", state.remove("l1").items.isEmpty())
    }

    @Test fun clearTicksDeletesOnlyTickedAddedItems() {
        var state = ShoppingState().add("jordan", listOf("Candles", "Foil"), 1, ids("c1", "f1"))
        state = state.toggle("jordan", "added:c1").toggle("jordan", "oats")
        val cleared = state.clearTicks("jordan")

        assertEquals("the ticked added item is done and goes", listOf("f1"), cleared.items.map { it.id })
        assertTrue("every line is unticked", cleared.ticksFor("jordan").isEmpty())
        // The derived line is only unticked: the plan makes it.
        assertEquals(listOf("oats, 100 g"), shown(listOf(meal("oats")), cleared).filter { it.addedItemId == null }.map { it.text })
        assertFalse(shown(listOf(meal("oats")), cleared).any { it.checked })
    }

    @Test fun clearTicksIsPerClient() {
        var state = ShoppingState()
            .add("jordan", listOf("Candles"), 1, ids("j1"))
            .add("sam", listOf("Candles"), 1, ids("s1"))
        state = state.toggle("jordan", "added:j1").toggle("sam", "added:s1").toggle("sam", "oats")
        val cleared = state.clearTicks("jordan")

        assertEquals(listOf("s1"), cleared.items.map { it.id })
        assertEquals(
            listOf(ShoppingTick("sam", "added:s1"), ShoppingTick("sam", "oats")),
            cleared.ticks
        )
        // And a tick on one client's list never shows on another's.
        assertFalse(shown(listOf(meal("oats", client = "jordan")), state, "jordan").single { it.name == "oats" }.checked)
        assertTrue(shown(listOf(meal("oats", client = "sam")), state, "sam").single { it.name == "oats" }.checked)
    }

    @Test fun tickingAddedItemDoesNotTickDerivedLineOfSameName() {
        val state = ShoppingState().add("jordan", listOf("oats"), 1, ids("o1")).toggle("jordan", "added:o1")
        val lines = shown(listOf(meal("oats")), state)
        assertEquals(2, lines.size)
        val (derived, added) = lines
        assertNull("the derived line comes first on an equal name", derived.addedItemId)
        assertFalse(derived.checked)
        assertTrue(added.checked)
        assertEquals("added:o1", added.key)

        // And the other way round.
        val other = ShoppingState().add("jordan", listOf("oats"), 1, ids("o1")).toggle("jordan", "oats")
        val (d, a) = shown(listOf(meal("oats")), other)
        assertTrue(d.checked)
        assertFalse(a.checked)
    }

    @Test fun linesSortByNameThenDerivedThenAddedAt() {
        val state = ShoppingState()
            .add("jordan", listOf("Oats"), 300, ids("late"))
            .add("jordan", listOf("oats"), 100, ids("early"))
            .add("jordan", listOf("Apples"), 200, ids("apples"))
        assertEquals(
            listOf("apples", null, "early", "late"),
            shown(listOf(meal("oats")), state).map { it.addedItemId }
        )
    }

    @Test fun emptyFieldAddsNothing() {
        assertEquals(ShoppingState(), ShoppingState().add("jordan", listOf("", "   "), 1))
        assertEquals(listOf("Foil"), ShoppingState().add("jordan", listOf("  Foil "), 1).items.map { it.text })
    }

    @Test fun addIngredientsMatchesPlanListAtSameServings() {
        for (servings in listOf(0.5, 1.0, 2.0, 2.5, 4.0, 7.5)) {
            val added = CoachShoppingList.build(chili, servings)
            val planned = CoachShoppingList.build(listOf(meal("chili", servings = servings)), recipes)
            assertEquals("at $servings servings", planned, added)
        }
        val text = CoachShoppingList.build(chili, 4.0).associate { it.key to CoachShoppingList.addedItemText(it) }
        assertEquals("chicken thigh, 600 g", text["chicken thigh"])
        assertEquals("nothing parsed: the raw text, bare", "a handful of parsley", text["a handful of parsley"])
        assertEquals("a count prints bare", "eggs, 5", text["eggs"])
        // Kit 1.12.1: unparsed text that only repeats the name is not said twice.
        assertEquals("olive oil, 1 tbsp", text["olive oil"])
        // The kit's rounding, at a third of a three-serving recipe.
        val third = CoachShoppingList.build(recipe("e", 3.0, "5 eggs"), 1.0)
        assertEquals(listOf("eggs, 1.67"), third.map(CoachShoppingList::addedItemText))
        // The first spelling names the line.
        assertEquals("Chicken thigh, 300 g",
            CoachShoppingList.build(recipe("c", 2.0, "600 g Chicken thigh"), 1.0).single().let(CoachShoppingList::addedItemText))
    }

    @Test fun addIngredientsStepperStartsAtTheRecipeAndStopsAtAHalf() {
        assertEquals(4.0, CoachShopping.startingServings(chili), 0.0)
        assertEquals(0.5, CoachShopping.stepServings(1.0, up = false), 0.0)
        assertEquals(0.5, CoachShopping.stepServings(0.5, up = false), 0.0)
        assertEquals(1.5, CoachShopping.stepServings(1.0, up = true), 0.0)
        assertEquals("Added 1 item to the list", CoachShopping.addedMessage(1))
        assertEquals("Added 5 items to the list", CoachShopping.addedMessage(5))
    }

    @Test fun screenTextUsesTheKitsAmounts() {
        val lines = shown(listOf(meal("chili", servings = 1.0)), ShoppingState())
        assertEquals(
            listOf("a handful of parsley", "chicken thigh, 150 g", "eggs, 1.25", "olive oil, 0.25 tbsp"),
            lines.map { it.text }
        )
    }

    /** Kit 1.12.1's rule, on the list and on an added item alike: trimmed, any case, only the name. */
    @Test fun anUnparsedLineReadsOnce() {
        val oil = CoachShoppingList.build(recipe("oil", 1.0, "1 tbsp olive oil", "Olive Oil"), 1.0).single()
        assertEquals(listOf("Olive Oil"), oil.unparsed)
        assertEquals("olive oil, 1 tbsp", CoachShoppingList.addedItemText(oil))
        // Trimmed and any case; text that says more than the name is kept.
        val line = oil.copy(unparsed = listOf("  OLIVE oil ", "a glug of olive oil"))
        assertEquals("olive oil, 1 tbsp + a glug of olive oil", CoachShoppingList.addedItemText(line))
        val shownLine = CoachShopping.lines(listOf(line), ShoppingState(), "jordan").single()
        assertEquals(CoachShoppingList.addedItemText(line), shownLine.text)
        assertEquals("Shopping list\n[ ] " + shownLine.text, CoachShopping.text(listOf(shownLine)))
        // A line with no amounts is still its name alone.
        val salt = CoachShoppingList.build(recipe("s", 1.0, "salt to taste"), 1.0).single()
        assertEquals("salt to taste", CoachShoppingList.addedItemText(salt))
        assertEquals("Shopping list\n[ ] salt to taste",
            CoachShopping.text(CoachShopping.lines(listOf(salt), ShoppingState(), "jordan")))
    }

    /* ---------------- Share and Print ---------------- */

    @Test fun shoppingTextMatchesFixture() {
        val fixture = JSONObject(File("src/test/resources/fixtures/shopping-text-cases.json").readText())
        val cases = fixture.getJSONArray("cases")
        for (i in 0 until cases.length()) {
            val case = cases.getJSONObject(i)
            val sections = case.getJSONArray("sections").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.map { s ->
                ShoppingListText.Section(
                    if (s.isNull("aisle")) null else s.getString("aisle"),
                    s.getJSONArray("lines").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.map { l ->
                        val amounts = l.getJSONObject("amounts")
                        ShownShoppingLine(
                            key = l.getString("name").lowercase(),
                            name = l.getString("name"),
                            amounts = amounts.keys().asSequence().associateWith { amounts.getDouble(it) },
                            unparsed = l.getJSONArray("unparsed").let { u -> (0 until u.length()).map { u.getString(it) } },
                            checked = l.getBoolean("checked"),
                            note = if (l.isNull("note")) null else l.getString("note")
                        ).toTextLine()
                    }
                )
            }
            assertEquals(case.getString("id"), case.getString("text"), ShoppingListText.text(sections, case.getBoolean("grouped")))
        }
    }

    @Test fun shoppingFixtureIsTheKitsBytes() {
        val pinned = File("src/test/resources/fixtures/shopping-text-cases.sha256").readText().trim()
        assertTrue(Regex("^[0-9a-f]{64}$").matches(pinned))
        val bytes = File("src/test/resources/fixtures/shopping-text-cases.json").readBytes()
        val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        assertEquals(
            "Copy dugcanlift-kit/data/shopping-text-cases.json and shopping-text-cases.sha256 over together.",
            pinned, actual
        )
    }

    @Test fun listTextIsTheScreenInOrderUngrouped() {
        val state = ShoppingState()
            .add("jordan", listOf("Birthday candles"), 1, ids("b1"))
            .toggle("jordan", "oats")
            .setNote("jordan", "added:b1", "b1", "the tall ones")
        val text = CoachShopping.text(shown(listOf(meal("oats")), state))
        assertEquals("Shopping list\n[ ] Birthday candles\n    note: the tall ones\n[x] oats, 100 g", text)
    }

    /* ---------------- the plan link ---------------- */

    @Test fun planLinkByteIdenticalWithNotesAndItems() {
        val cook = CookRepository(tmp.root)
        val meals = listOf(meal("chili"), meal("oats", day = "2026-12-01"))
        cook.save(listOf(chili, oats), meals)
        fun link(): String {
            val lib = cook.load()
            return CookPlanEncoder.encode(lib.meals.forClient("jordan"), lib.recipes.associateBy { it.id }, "jordan", "Doug", listOf("r1"))
        }
        val before = link()
        cook.updateShopping {
            it.add("jordan", listOf("Birthday candles"), 1, ids("b1"))
                .setNote("jordan", "oats", null, "rolled")
                .setNote("jordan", "added:b1", "b1", "tall")
                .toggle("jordan", "oats")
        }
        assertEquals(before, link())
        val lib = cook.load()
        val payload = CookPlanEncoder.payload(lib.meals.forClient("jordan"), lib.recipes.associateBy { it.id }, "jordan", "Doug", listOf("r1")).toString()
        assertFalse(payload.contains("candles", ignoreCase = true) || payload.contains("rolled"))
    }

    /* ---------------- storage ---------------- */

    @Test fun aLibraryFileWrittenBeforeLoadsUnchanged() {
        val cook = CookRepository(tmp.root)
        File(tmp.root, "cook-library.json").writeText(
            """{"recipes":[{"id":"r1","name":"Oats","servings":1,"ingredients":["100 g oats"],"steps":[]}],"meals":[]}"""
        )
        val lib = cook.load()
        assertFalse(lib.isUnreadable)
        assertEquals(ShoppingState(), lib.shopping)
        assertEquals(listOf("r1"), lib.recipes.map { it.id })
        // A write that touches no list writes no shopping key.
        cook.upsertRecipe(lib.recipes.single().copy(name = "Oats!"))
        val raw = JSONObject(File(tmp.root, "cook-library.json").readText())
        assertFalse(raw.has("shoppingItems") || raw.has("shoppingNotes") || raw.has("shoppingTicks"))
    }

    @Test fun aRecipeOrMealWriteKeepsTheList() {
        val cook = CookRepository(tmp.root)
        cook.save(listOf(oats), emptyList())
        cook.updateShopping { it.add("jordan", listOf("Foil"), 5, ids("f1")).toggle("jordan", "added:f1").setNote("jordan", "oats", null, "x") }
        cook.upsertMeal(meal("oats"))
        cook.upsertRecipe(chili)
        cook.deleteMeal(cook.load().meals.single().id)
        val shopping = cook.load().shopping
        assertEquals(listOf(AddedShoppingItem("f1", "jordan", "Foil", null, 5)), shopping.items)
        assertEquals(listOf(ShoppingTick("jordan", "added:f1")), shopping.ticks)
        assertEquals(listOf(ShoppingNote("jordan", "oats", "x")), shopping.notes)
    }

    /* ---------------- backups ---------------- */

    private fun exportWith(items: List<AddedShoppingItem>, notes: List<ShoppingNote>, clients: List<Client> = emptyList()) =
        BackupCodec.export(clients, null, emptyList(), emptyList(), emptyList(), emptyList(), emptyMap(), emptyList(), items, notes)

    @Test fun backupRoundTripsItemsAndNotes() {
        val items = listOf(
            AddedShoppingItem("b1", "jordan", "Birthday candles", "the tall ones", 1_700_000_000_000),
            AddedShoppingItem("f1", "sam", "Foil", null, 1_700_000_000_001)
        )
        val notes = listOf(ShoppingNote("jordan", "oats", "rolled"))
        val json = exportWith(items, notes)
        val root = JSONObject(json)
        val first = root.getJSONArray("shoppingItems").getJSONObject(0)
        assertEquals(setOf("id", "text", "note", "addedAt", "clientId"), first.keys().asSequence().toSet())
        assertFalse("no note, no key", root.getJSONArray("shoppingItems").getJSONObject(1).has("note"))
        assertEquals(setOf("key", "text", "clientId"), root.getJSONArray("shoppingNotes").getJSONObject(0).keys().asSequence().toSet())

        val restored = BackupCodec.restore(json)
        assertEquals(items, restored.shoppingItems)
        assertEquals(notes, restored.shoppingNotes)
        assertNull("modelled keys are not carried as cargo too", restored.preservedLibrary)
        // Written again, the same file.
        assertEquals(json, exportWith(restored.shoppingItems, restored.shoppingNotes))

        // Empty lists write no key at all.
        val empty = JSONObject(exportWith(emptyList(), emptyList()))
        assertFalse(empty.has("shoppingItems") || empty.has("shoppingNotes"))
    }

    @Test fun backupReadsLenientlyAndSkipsJunk() {
        val file = JSONObject()
            .put("v", 2).put("clients", JSONArray())
            .put("shoppingItems", JSONArray()
                .put(JSONObject().put("id", "ABC-1").put("text", "Foil").put("clientId", "jordan"))
                .put(JSONObject().put("text", "no id").put("clientId", "jordan"))
                .put(JSONObject().put("id", "x2").put("text", "  ").put("clientId", "jordan"))
                .put(JSONObject().put("id", "x3").put("text", "nobody's"))
                .put("not an object"))
            .put("shoppingNotes", JSONArray()
                .put(JSONObject().put("key", "oats").put("text", "rolled").put("clientId", "jordan"))
                .put(JSONObject().put("key", " ").put("text", "x").put("clientId", "jordan"))
                .put(JSONObject().put("key", "oats").put("text", "").put("clientId", "jordan")))
        val before = System.currentTimeMillis()
        val restored = BackupCodec.restore(file.toString())
        val item = restored.shoppingItems.single()
        assertEquals("ids are read case-insensitively and kept lowercase", "abc-1", item.id)
        assertTrue("a missing addedAt is the time of the restore", item.addedAtEpochMs >= before)
        assertEquals(listOf(ShoppingNote("jordan", "oats", "rolled")), restored.shoppingNotes)
    }

    @Test fun aBackupWrittenBeforeRestoresUnchanged() {
        val old = """{"v":2,"clients":[],"recipes":[{"id":"r1","name":"Oats","servings":1,"ingredients":[],"steps":[]}]}"""
        val restored = BackupCodec.restore(old)
        assertTrue(restored.shoppingItems.isEmpty() && restored.shoppingNotes.isEmpty())
        val out = JSONObject(BackupCodec.export(restored.clients, restored.preservedLibrary, restored.recipes,
            restored.meals, restored.routines, restored.sessions, emptyMap(), emptyList(),
            restored.shoppingItems, restored.shoppingNotes))
        assertFalse(out.has("shoppingItems") || out.has("shoppingNotes"))
    }

    @Test fun mergeKeepsLocalCopyAndAddsTheFilesRest() {
        val local = ShoppingState(
            items = listOf(AddedShoppingItem("a", "jordan", "Foil (mine)", null, 1)),
            notes = listOf(ShoppingNote("jordan", "oats", "mine"))
        )
        val merged = local.mergeBackup(
            listOf(AddedShoppingItem("a", "jordan", "Foil (file)", "x", 9), AddedShoppingItem("b", "jordan", "Candles", null, 2)),
            listOf(ShoppingNote("jordan", "oats", "file"), ShoppingNote("sam", "oats", "sam's"))
        )
        assertEquals(listOf("Foil (mine)", "Candles"), merged.items.map { it.text })
        assertEquals(listOf("mine", "sam's"), merged.notes.map { it.text })
    }

    private fun client(id: String) = Client(id, id.replaceFirstChar { it.uppercase() }, "lb", "and", 0, null, emptyList())

    private fun service(root: File) = BackupService(
        ClientRepository(root), File(root, "preserved-library.json"), CookRepository(root),
        TrainRepository(root), RoadPickRepository(root), SentPlanRepository(root)
    )

    @Test fun olderBackupNeverDeletesAnItem() = runBlocking {
        val root = tmp.newFolder()
        ClientRepository(root).save(client("jordan"))
        val cook = CookRepository(root)
        cook.updateShopping { it.add("jordan", listOf("Candles"), 1, ids("c1")) }

        // A backup taken now holds only the candles.
        val out = ByteArrayOutputStream()
        assertFalse(service(root).export { out }.isError)
        assertTrue(out.toString().contains("shoppingItems"))

        // Later, more is added; then the older file is restored.
        cook.updateShopping { it.add("jordan", listOf("Foil"), 2, ids("f1")).setNote("jordan", "oats", null, "rolled") }
        assertFalse(service(root).restore { ByteArrayInputStream(out.toByteArray()) }.isError)
        assertEquals(listOf("c1", "f1"), cook.load().shopping.items.map { it.id })
        assertEquals(listOf(ShoppingNote("jordan", "oats", "rolled")), cook.load().shopping.notes)

        // A file from before the shopping list, restored, takes nothing either.
        val v1 = """{"v":2,"clients":[{"id":"jordan","name":"Jordan","displayUnit":"lb","days":[]}]}"""
        assertFalse(service(root).restore { ByteArrayInputStream(v1.toByteArray()) }.isError)
        assertEquals(listOf("c1", "f1"), cook.load().shopping.items.map { it.id })
    }

    @Test fun aRestoreSweepsWhatNamesAClientNoLongerHere() = runBlocking {
        val root = tmp.newFolder()
        ClientRepository(root).save(client("jordan"))
        ClientRepository(root).save(client("gone"))
        val cook = CookRepository(root)
        cook.updateShopping {
            it.add("gone", listOf("Foil"), 1, ids("g1")).toggle("gone", "added:g1").toggle("gone", "oats")
                .setNote("gone", "oats", null, "x")
                .add("jordan", listOf("Candles"), 1, ids("j1")).toggle("jordan", "added:j1")
        }
        // The file's roster is Jordan alone, and it carries an item for a stranger.
        val file = exportWith(
            listOf(AddedShoppingItem("s1", "stranger", "Gum", null, 1), AddedShoppingItem("j2", "jordan", "Lemons", null, 2)),
            listOf(ShoppingNote("stranger", "oats", "y")),
            clients = listOf(client("jordan"))
        )
        assertFalse(service(root).restore { ByteArrayInputStream(file.toByteArray()) }.isError)
        val shopping = cook.load().shopping
        assertEquals(listOf("j1", "j2"), shopping.items.map { it.id })
        assertTrue(shopping.notes.isEmpty())
        assertEquals(listOf(ShoppingTick("jordan", "added:j1")), shopping.ticks)
    }

    /* ---------------- removing a client ---------------- */

    @Test fun removingClientRemovesOnlyTheirItemsAndNotes() {
        val root = tmp.newFolder()
        val repo = ClientRepository(root)
        repo.save(client("jordan"))
        repo.save(client("sam"))
        val cook = CookRepository(root)
        cook.save(listOf(oats), listOf(meal("oats", client = "sam")))
        cook.updateShopping {
            it.add("jordan", listOf("Candles"), 1, ids("j1")).toggle("jordan", "added:j1").toggle("jordan", "oats")
                .setNote("jordan", "oats", null, "jordan's")
                .add("sam", listOf("Foil"), 1, ids("s1")).toggle("sam", "added:s1")
                .setNote("sam", "oats", null, "sam's")
        }
        val removal = ClientRemoval(repo, root)
        val impact = removal.impact("jordan")!!
        assertTrue(removal.remove("jordan").removed)

        val shopping = cook.load().shopping
        assertEquals(listOf("s1"), shopping.items.map { it.id })
        assertEquals(listOf(ShoppingNote("sam", "oats", "sam's")), shopping.notes)
        assertEquals(listOf(ShoppingTick("sam", "added:s1")), shopping.ticks)
        assertEquals("Sam's meal stays", 1, cook.load().meals.size)
        // The confirmation sentence is unchanged: no clause for the list.
        assertEquals(
            "Their 0 logged days will be removed from this device. Your recipes and routines stay. " +
                "A backup file you saved earlier still has them. This can't be undone.",
            ClientRemoval.confirmationText(impact)
        )
    }
}
