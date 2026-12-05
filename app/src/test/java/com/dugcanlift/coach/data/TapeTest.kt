package com.dugcanlift.coach.data

import com.dugcanlift.coach.NoAppConnection
import com.dugcanlift.kit.CompactEncoding
import com.dugcanlift.kit.TapeSite
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Tape measurements (SHARE-FORMAT "Tape measurements", BACKUP-FORMAT "The Coach backup's tape";
 * spec: LIFT superproject `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`
 * item 25).
 *
 * `tape-share-link.txt` and `tape-share-expected.json` were written by **LIFT web's encoder** and
 * copied unchanged from Coach web's `coach/fixtures/` -- never regenerate them from this code or the
 * kit, or they prove agreement with ourselves instead of interop. `tape-sites.json` is the kit's,
 * pinned by its `.sha256`.
 */
class TapeTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun fixture(n: String) = javaClass.getResourceAsStream("/fixtures/$n")!!.readBytes()
    private fun fixtureText(n: String) = String(fixture(n)).trim()
    private val expected by lazy { JSONObject(fixtureText("tape-share-expected.json")) }

    /** "Nov 28", whatever the machine's locale: the app passes the reader's. */
    private val date: (String) -> String = { key ->
        DateTimeFormatter.ofPattern("MMM d", Locale.US).format(LocalDate.parse(key))
    }

    private fun importFixture(repo: ClientRepository): Client {
        val r = ShareLinkImporter.import(fragmentFrom(fixtureText("tape-share-link.txt")), repo)
        assertTrue("the fixture did not import: $r", r is ImportResult.Imported)
        return repo.get((r as ImportResult.Imported).clientId)!!
    }

    private fun tapeOf(json: JSONObject): Map<TapeSite, Double> =
        json.keys().asSequence().associate { TapeSite.fromBackupName(it)!! to json.getDouble(it) }

    /** A link whose one day is exactly [day] (plus `k`), uncompressed, so the bytes under test are the wire's. */
    private fun rawLink(day: JSONObject): String {
        val json = JSONObject()
            .put("v", 1)
            .put("c", JSONObject().put("i", "tape1").put("n", "Tape").put("u", "lb"))
            .put("r", "2026-12-01").put("t", "2026-12-01").put("z", 1)
            .put("x", JSONArray())
            .put("d", JSONArray().put(day.put("k", 0)))
        return "1u" + CompactEncoding.base64Url(json.toString().toByteArray())
    }

    private fun importRaw(day: JSONObject): TrainingDay {
        val repo = ClientRepository(tmp.newFolder())
        val r = ShareLinkImporter.import(rawLink(day), repo)
        assertTrue("did not import: $r", r is ImportResult.Imported)
        return repo.get("tape1")!!.days.single()
    }

    private fun day(key: String, tape: Map<TapeSite, Double> = emptyMap(), bodyweightLb: Double? = null) =
        TrainingDay(key, null, null, bodyweightLb, null, null, null, null, null, null, emptyList(), emptyList(), tape = tape)

    /* ---------------- the kit's bytes ---------------- */

    @Test fun `tape-sites json is the kit's bytes`() {
        val sha = MessageDigest.getInstance("SHA-256").digest(fixture("tape-sites.json")).joinToString("") { "%02x".format(it) }
        assertEquals(fixtureText("tape-sites.sha256"), sha)
    }

    /* ---------------- LIFT web's link ---------------- */

    @Test fun `LIFT web's link stores every day's tape under the backup names, in inches`() {
        val client = importFixture(ClientRepository(tmp.root))
        val days = client.days.associateBy { it.dayKey }
        val wanted = expected.getJSONArray("days")
        for (i in 0 until wanted.length()) {
            val w = wanted.getJSONObject(i)
            val stored = days[w.getString("date")]
            assertNotNull("${w.getString("date")} was not stored", stored)
            assertEquals(w.getString("date"), tapeOf(w.getJSONObject("tape")), stored!!.tape)
            // And the wire codes name the same sites as the backup names.
            val tm = w.getJSONObject("tm")
            assertEquals(tm.keys().asSequence().associate { TapeSite.fromWireCode(it)!! to tm.getDouble(it) }, stored.tape)
            assertEquals(w.optDouble("bw").takeUnless { it.isNaN() }, stored.bodyweightLb)
        }
    }

    @Test fun `a day holding only tm is still a day`() {
        val client = importFixture(ClientRepository(tmp.root))
        val dec1 = client.days.single { it.dayKey == "2026-12-01" }
        assertEquals(mapOf(TapeSite.RIGHT_THIGH to 23.75), dec1.tape)
        assertNull(dec1.bodyweightLb)
        assertTrue(dec1.sets.isEmpty())
    }

    @Test fun `all thirteen sites arrive on the day that has them, in site order`() {
        val client = importFixture(ClientRepository(tmp.root))
        val tape = client.days.single { it.dayKey == "2026-11-28" }.tape
        assertEquals(TapeSite.entries.toList(), tape.keys.toList())
        assertEquals(14.76, tape.getValue(TapeSite.LEFT_ARM), 0.0)
    }

    /* ---------------- a lenient reader ---------------- */

    @Test fun `a malformed tm drops only itself and keeps the rest of the day`() {
        listOf<Any>(JSONArray().put(1).put(2), "wa", 3, true, JSONObject()).forEach { tm ->
            val d = importRaw(JSONObject().put("bw", 180).put("tm", tm))
            assertEquals("tm=$tm", 180.0, d.bodyweightLb!!, 0.0)
            assertTrue("tm=$tm", d.tape.isEmpty())
        }
    }

    @Test fun `a bad entry drops only itself`() {
        val tm = JSONObject().put("wa", 32.5).put("zz", 10).put("la", 0).put("ra", -1).put("n", "15").put("ch", JSONObject.NULL).put("hi", 39)
        assertEquals(mapOf(TapeSite.WAIST to 32.5, TapeSite.HIPS to 39.0), importRaw(JSONObject().put("tm", tm)).tape)
    }

    @Test fun `a resend without tm clears the day's tape, because days are replaced whole`() {
        val repo = ClientRepository(tmp.root)
        ShareLinkImporter.import(rawLink(JSONObject().put("bw", 180).put("tm", JSONObject().put("wa", 32.5))), repo)
        ShareLinkImporter.import(rawLink(JSONObject().put("bw", 181)), repo)
        val d = repo.get("tape1")!!.days.single()
        assertEquals(181.0, d.bodyweightLb!!, 0.0)
        assertTrue(d.tape.isEmpty())
    }

    /* ---------------- the backup ---------------- */

    @Test fun `a day writes its tape under the backup names, inches, and omits it when none`() {
        val json = day("2026-12-01", mapOf(TapeSite.WAIST to 32.5, TapeSite.LEFT_ARM to 14.75)).toJson()
        val tape = json.getJSONObject("tape")
        assertEquals(setOf("waist", "leftArm"), tape.keys().asSequence().toSet())
        assertEquals(32.5, tape.getDouble("waist"), 0.0)
        assertEquals(14.75, tape.getDouble("leftArm"), 0.0)
        assertFalse("no tape is no key, never {}", day("2026-12-01").toJson().has("tape"))
    }

    @Test fun `a backup round-trips every day's tape`() {
        val client = importFixture(ClientRepository(tmp.root))
        val out = BackupCodec.export(listOf(client), null, emptyList(), emptyList(), emptyList(), emptyList(), emptyMap(), emptyList(), emptyList(), emptyList())
        val back = BackupCodec.restore(out).clients.single()
        assertEquals(client.days.map { it.dayKey to it.tape }, back.days.map { it.dayKey to it.tape })
        // The file says inches under the backup names, never the wire's codes.
        val days = JSONObject(out).getJSONArray("clients").getJSONObject(0).getJSONArray("days")
        val nov3 = (0 until days.length()).map { days.getJSONObject(it) }.single { it.getString("dayKey") == "2026-11-03" }
        assertEquals(33.5, nov3.getJSONObject("tape").getDouble("waist"), 0.0)
        assertFalse(nov3.getJSONObject("tape").has("wa"))
    }

    @Test fun `a backup day's tape is read as leniently as the wire`() {
        val raw = JSONObject().put("dayKey", "2026-12-01").put("tape",
            JSONObject().put("waist", 32.5).put("wa", 30).put("elbow", 9).put("hips", 0).put("neck", "15").put("chest", 40))
        assertEquals(mapOf(TapeSite.CHEST to 40.0, TapeSite.WAIST to 32.5), TrainingDay.fromJson(raw).tape)
        listOf<Any>(JSONObject.NULL, "waist", JSONArray().put(32.5), JSONObject()).forEach { t ->
            assertTrue("tape=$t", TrainingDay.fromJson(JSONObject().put("dayKey", "2026-12-01").put("tape", t)).tape.isEmpty())
        }
    }

    @Test fun `a file written before tape restores unchanged`() {
        val d = TrainingDay.fromJson(JSONObject().put("dayKey", "2026-12-01").put("bodyweightLb", 180))
        assertTrue(d.tape.isEmpty())
        assertFalse(d.toJson().has("tape"))
    }

    /* ---------------- the card ---------------- */

    @Test fun `inches read as sent, trimmed`() {
        assertEquals("32.5 in", Tape.valueText(32.5, "lb"))
        assertEquals("15 in", Tape.valueText(15.0, "lb"))
        assertEquals("14.75 in", Tape.valueText(14.75, "lb"))
    }

    @Test fun `a kilogram reader sees centimeters, one decimal, trimmed`() {
        assertEquals("81.3 cm", Tape.valueText(32.01, "kg"))
        assertEquals("63.5 cm", Tape.valueText(25.0, "kg"))
        assertEquals("78 cm", Tape.valueText(30.71, "kg"))
    }

    @Test fun `every kit conversion reads back as what was measured`() {
        val conversions = JSONObject(fixtureText("tape-sites.json")).getJSONArray("conversions")
        for (i in 0 until conversions.length()) {
            val c = conversions.getJSONObject(i)
            val cm = BigDecimal.valueOf(c.getDouble("centimeters")).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
            assertEquals("${c.getDouble("centimeters")} cm", "$cm cm", Tape.valueText(c.getDouble("inches"), "kg"))
        }
    }

    @Test fun `one line per site measured, in site order, the latest and the earliest beside it`() {
        val days = listOf(
            day("2026-10-03", mapOf(TapeSite.WAIST to 33.5, TapeSite.LEFT_ARM to 14.5)),
            day("2026-11-10", mapOf(TapeSite.WAIST to 33.0)),
            day("2026-11-28", mapOf(TapeSite.WAIST to 32.5, TapeSite.NECK to 15.0)),
            day("2026-11-29", bodyweightLb = 180.0)
        )
        assertEquals(listOf(
            "Neck 15 in · Nov 28",
            "Waist 32.5 in · Nov 28 (33.5 in · Oct 3)",
            "Left arm 14.5 in · Oct 3"
        ), Tape.lines(days, "lb", date))
    }

    @Test fun `LIFT web's link reads as these lines`() {
        val client = importFixture(ClientRepository(tmp.root))
        val lines = Tape.lines(client.days, "lb", date)
        assertEquals(13, lines.size)
        assertEquals("Neck 15 in · Nov 28 (15.25 in · Nov 17)", lines[0])
        assertEquals("Waist 32.5 in · Nov 28 (33.5 in · Nov 3)", lines[3])
        assertEquals("Right thigh 23.75 in · Dec 1 (23.5 in · Nov 28)", lines[10])
        assertEquals("Waist 82.6 cm · Nov 28 (85.1 cm · Nov 3)", Tape.lines(client.days, "kg", date)[3])
    }

    @Test fun `no tape is no card`() {
        assertEquals(emptyList<String>(), Tape.lines(listOf(day("2026-11-01", bodyweightLb = 180.0)), "lb", date))
        assertEquals(emptyList<String>(), Tape.lines(emptyList(), "lb", date))
    }

    @Test fun `nothing on the card grades a measurement`() {
        val client = importFixture(ClientRepository(tmp.root))
        val said = (Tape.lines(client.days, "lb", date) + Tape.lines(client.days, "kg", date)).joinToString("\n")
        assertFalse(said, Regex("""lost|gained|down|\bup\b|better|worse|[+−↑↓▲▼]|-\d""", RegexOption.IGNORE_CASE).containsMatchIn(said))
    }

    @Test fun `a tape-only day is not a session`() {
        // The Session Log lists days with sets or an outdoor activity; tape alone is neither.
        val source = File(NoAppConnection.mainSources(), "java/com/dugcanlift/coach/ui/ClientScreen.kt").readText()
        assertTrue(source.contains("client.days.filter { it.sets.isNotEmpty() || it.outdoor.isNotEmpty() }"))
    }

    @Test fun `a tape-only day is the client reporting in, as a bodyweight-only day is`() {
        // Coach Android and Coach iPhone count any stored day for the roster's "days since" (Doug,
        // 2026-09-13); Coach web's lastLogged counts neither tape nor body weight alone.
        val client = Client("c", "C", "lb", null, 0, null, listOf(day("2026-12-01", mapOf(TapeSite.WAIST to 32.5))))
        assertEquals(1, client.daysSinceLastLoggedDay("2026-12-02"))
    }

    @Test fun `the card draws no color and the roster has no tape column`() {
        val ui = File(NoAppConnection.mainSources(), "java/com/dugcanlift/coach/ui")
        val client = File(ui, "ClientScreen.kt").readText()
        val start = client.indexOf("private fun TapeCard(")
        assertTrue("TapeCard is not in ClientScreen.kt", start > 0)
        val body = client.substring(start, client.indexOf("\n}\n", start))
        assertTrue(body.contains("R.string.client_tape"))
        assertFalse(body, Regex("""color|Color|Dcl|delta|warn|arrow""").containsMatchIn(body))
        assertFalse(Regex("tape", RegexOption.IGNORE_CASE).containsMatchIn(File(ui, "RosterScreen.kt").readText()))
        assertFalse(Regex("tape", RegexOption.IGNORE_CASE).containsMatchIn(File(NoAppConnection.mainSources(), "java/com/dugcanlift/coach/data/Roster.kt").readText()))
    }
}
