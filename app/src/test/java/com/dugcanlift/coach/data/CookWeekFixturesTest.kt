package com.dugcanlift.coach.data

import com.dugcanlift.kit.CopyName
import com.dugcanlift.kit.FillWeek
import com.dugcanlift.kit.PlanDayTotals
import java.io.File
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The kit's `fill-week-cases.json` and `copy-name-cases.json`, copied byte for byte from
 * `dugcanlift-kit/data/` with their `.sha256` and never regenerated or edited here: every case
 * through the kit as this app links it, and the copy names through this app's own Duplicate.
 */
class CookWeekFixturesTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun fixture(name: String) = File("src/test/resources/fixtures/$name")

    private fun assertKitBytes(stem: String) {
        val sum = fixture("$stem.sha256").readText().trim()
        val actual = MessageDigest.getInstance("SHA-256").digest(fixture("$stem.json").readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals(
            "$stem.json does not match $stem.sha256. Copy dugcanlift-kit/data/$stem.json AND $stem.sha256 over together; never edit either here.",
            sum, actual
        )
    }

    @Test fun theFillWeekCasesAreTheKitsBytes() = assertKitBytes("fill-week-cases")

    @Test fun theCopyNameCasesAreTheKitsBytes() = assertKitBytes("copy-name-cases")

    private fun cases(name: String): JSONArray = JSONObject(fixture(name).readText()).getJSONArray("cases")

    private fun number(o: Any?): Double = when (o) {
        is Number -> o.toDouble()
        "NaN" -> Double.NaN
        "Infinity" -> Double.POSITIVE_INFINITY
        "-Infinity" -> Double.NEGATIVE_INFINITY
        else -> error("not a figure: $o")
    }

    private fun figures(o: Any?): PlanDayTotals.Figures? =
        if (o == null || o == JSONObject.NULL) null else (o as JSONObject).let {
            PlanDayTotals.Figures(number(it.get("calories")), number(it.get("proteinG")), number(it.get("carbsG")), number(it.get("fatG")))
        }

    private fun strings(a: JSONArray?): List<String> = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }

    @Test fun testFillCasesFromTheKitFixture() {
        val all = cases("fill-week-cases.json")
        assertTrue(all.length() >= 24)
        val failures = ArrayList<String>()
        for (i in 0 until all.length()) {
            val c = all.getJSONObject(i)
            val request = FillWeek.Request(
                today = c.getString("today"),
                days = strings(c.getJSONArray("days")),
                slots = strings(c.getJSONArray("slots")),
                goal = figures(c.opt("goal")),
                chip = if (c.isNull("chip")) null else c.getString("chip"),
                recipes = c.getJSONArray("recipes").let { a ->
                    (0 until a.length()).map { j ->
                        val r = a.getJSONObject(j)
                        FillWeek.Recipe(r.getString("id"), r.getString("name"), figures(r.opt("perServing")), strings(r.optJSONArray("tags")))
                    }
                },
                planned = c.getJSONArray("planned").let { a ->
                    (0 until a.length()).map { j ->
                        val p = a.getJSONObject(j)
                        FillWeek.Planned(p.getString("day"), p.getString("slot"), p.getString("recipeId"), figures(p.opt("figures")))
                    }
                }
            )
            val expect = c.getJSONObject("expect")
            val result = FillWeek.suggest(request)
            val picks = expect.getJSONArray("picks").let { a ->
                (0 until a.length()).map { j ->
                    val p = a.getJSONObject(j)
                    FillWeek.Pick(p.getString("day"), p.getString("slot"), p.getString("recipeId"), p.getDouble("servings"))
                }
            }
            if (result.picks != picks) failures += "${c.getString("id")}: picks ${result.picks}"
            // What the review opens with: the kit's summary of that result.
            val summary = strings(expect.getJSONArray("summary"))
            if (FillWeek.summary(result) != summary) failures += "${c.getString("id")}: summary ${FillWeek.summary(result)}"
            // And what Add would book from it is exactly the picks, as ordinary meals.
            val byId = request.recipes.associate { it.id to Recipe(id = it.id, name = it.name) }
            val booked = FillWeekReview.book(FillWeekReview.suggestions(result), byId, "client")
            if (booked.map { listOf(it.dayKey, it.meal, it.recipeId, it.servings) } != picks.map { listOf(it.day, it.slot, it.recipeId, it.servings) }) {
                failures += "${c.getString("id")}: booked $booked"
            }
        }
        assertEquals(emptyList<String>(), failures)
    }

    @Test fun everyCopyNameCaseGivesItsName() {
        val all = cases("copy-name-cases.json")
        assertTrue(all.length() >= 16)
        val failures = ArrayList<String>()
        for (i in 0 until all.length()) {
            val c = all.getJSONObject(i)
            val actual = CopyName.next(c.getString("name"), strings(c.getJSONArray("existing")))
            if (actual != c.getString("expect")) failures += "${c.getString("id")}: \"$actual\""
        }
        assertEquals(emptyList<String>(), failures)
    }

    /**
     * Through this app's Duplicate: for each case whose `existing` holds its own name (so the
     * library can hold exactly those recipes), duplicating that recipe gives the case's name.
     */
    @Test fun duplicateNamesTheCopyAsTheKitCases() {
        val all = cases("copy-name-cases.json")
        var checked = 0
        for (i in 0 until all.length()) {
            val c = all.getJSONObject(i)
            val name = c.getString("name")
            val existing = strings(c.getJSONArray("existing"))
            val source = existing.indexOf(name).takeIf { it >= 0 } ?: continue
            val dir = tmp.newFolder("case$i")
            val repo = CookRepository(dir)
            existing.forEachIndexed { j, n -> repo.upsertRecipe(Recipe(id = "r$j", name = n)) }
            assertEquals(c.getString("id"), c.getString("expect"), repo.duplicate("r$source")!!.name)
            val train = TrainRepository(dir)
            existing.forEachIndexed { j, n -> train.upsertRoutine(Routine(id = "w$j", name = n)) }
            assertEquals(c.getString("id"), c.getString("expect"), train.duplicate("w$source")!!.name)
            checked++
        }
        assertTrue("$checked cases", checked >= 5)
    }
}
