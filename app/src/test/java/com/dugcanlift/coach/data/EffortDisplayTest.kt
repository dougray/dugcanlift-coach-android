package com.dugcanlift.coach.data

import androidx.test.core.app.ApplicationProvider
import com.dugcanlift.coach.NoAppConnection
import com.dugcanlift.coach.ui.formatSetLine
import com.dugcanlift.kit.EffortScale
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

/**
 * Connect's "Show effort as RIR" (spec item 27; LIFT superproject
 * `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`). Every place Coach
 * prints RPE goes through the kit's `Effort`: "@ RPE 8" becomes "@ RIR 2" on a client's logged set,
 * "@8" becomes "RIR 2" on a prescription and on the Booked card. Nothing stored or sent changes:
 * RIR is a way of reading RPE.
 *
 * `effort-cases.json` is the kit's, pinned by its `.sha256`; the kit checks `Effort` against it,
 * and this checks that Coach's own set lines say what the kit says.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EffortDisplayTest {

    private fun fixture(n: String) = javaClass.getResourceAsStream("/fixtures/$n")!!.readBytes()

    private fun loggedSet(rpe: Double?) = ExerciseSet("Back Squat", "barbell", 225.0, 5, rpe, null, null, false)

    @Test fun `effort-cases json is the kit's bytes`() {
        val sha = MessageDigest.getInstance("SHA-256").digest(fixture("effort-cases.json")).joinToString("") { "%02x".format(it) }
        assertEquals(String(fixture("effort-cases.sha256")).trim(), sha)
    }

    /* ---------------- a client's logged sets ---------------- */

    @Test fun `a logged set reads RPE by default, as it always has`() {
        assertEquals("225 × 5 @ RPE 8", formatSetLine(loggedSet(8.0), "lb"))
        assertEquals("225 × 5", formatSetLine(loggedSet(null), "lb", EffortScale.RIR))
    }

    @Test fun `under RIR a logged set reads @ RIR 2`() {
        assertEquals("225 × 5 @ RIR 2", formatSetLine(loggedSet(8.0), "lb", EffortScale.RIR))
        assertEquals("225 × 5 @ RIR 1.5", formatSetLine(loggedSet(8.5), "lb", EffortScale.RIR))
        assertEquals("225 × 5 @ RIR 2 L", formatSetLine(loggedSet(8.0).copy(side = SetSide.LEFT), "lb", EffortScale.RIR))
    }

    @Test fun `every kit case reads on a set line as the kit labels it`() {
        val cases = JSONObject(String(fixture("effort-cases.json"))).getJSONArray("display")
        for (i in 0 until cases.length()) {
            val c = cases.getJSONObject(i)
            val scale = EffortScale.fromId(c.getString("scale"))!!
            assertEquals(c.toString(), "225 × 5 @ ${c.getString("labeled")}", formatSetLine(loggedSet(c.getDouble("rpe")), "lb", scale))
        }
    }

    @Test fun `an RPE outside 0 to 10 keeps its RPE text under RIR`() {
        assertEquals("225 × 5 @ RPE 10.5", formatSetLine(loggedSet(10.5), "lb", EffortScale.RIR))
    }

    /* ---------------- the Booked card ---------------- */

    @Test fun `a booked or logged row reads RIR 2 under RIR and @8 otherwise`() {
        val set = PlanLog.PlanSet(weightLb = 225.0, reps = 5, rpe = 8.0)
        assertEquals("225 × 5 · @8", PlanLog.setText(set, "lb"))
        assertEquals("225 × 5 · RIR 2", PlanLog.setText(set, "lb", EffortScale.RIR))
        assertEquals("225 by 5, RIR 2", PlanLog.spokenSetText(set, "lb", EffortScale.RIR))
        assertEquals("225 × 5 · RIR 2", PlanLog.setGroups(listOf(set), "lb", EffortScale.RIR).single().text)
    }

    /* ---------------- a coach's prescription ---------------- */

    private val squat = RoutineExercise(
        name = "Back Squat", equipment = "barbell",
        sets = List(3) { PrescribedSet(targetWeightKg = 100.0, targetReps = 5, targetRpe = 8.0) }
    )

    @Test fun `a prescription reads RIR 2 under RIR and @8 otherwise`() {
        assertEquals("100 × 5 · @8", PrescriptionSides.setText(squat.sets[0]))
        assertEquals("100 × 5 · RIR 2", PrescriptionSides.setText(squat.sets[0], EffortScale.RIR))
        assertEquals("3 × 100 × 5 · @8", PrescriptionSides.summary(squat))
        assertEquals("3 × 100 × 5 · RIR 2", PrescriptionSides.summary(squat, EffortScale.RIR))
        val eachSide = squat.copy(eachSide = true, sets = squat.sets + PrescribedSet(targetWeightKg = 90.0, targetReps = 5, targetRpe = 7.0, side = SetSide.LEFT))
        assertEquals("3 × 100 × 5 · RIR 2 each side + 90 × 5 · RIR 3 L", PrescriptionSides.summary(eachSide, EffortScale.RIR))
    }

    @Test fun `the printout reads the prescription the way the cards do`() {
        val days = PlanPrintout.days(
            PlanWeek("2026-10-26"), "c1",
            listOf(ScheduledSession(clientId = "c1", dayKey = "2026-10-26", routineId = "r")),
            listOf(Routine(id = "r", name = "Legs", exercises = listOf(squat))),
            EffortScale.RIR
        )
        assertEquals("3 × 100 × 5 · RIR 2", days.single().workouts.single().exercises.single().prescription)
    }

    /* ---------------- the setting ---------------- */

    @Test fun `the setting is off by default and remembered`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        // A fresh store over this test's own preferences, not the app-wide one another test made.
        val store = EffortStore(context)
        assertEquals(EffortScale.RPE, store.scale.value)
        store.set(EffortScale.RIR)
        assertEquals(EffortScale.RIR, store.scale.value)
        assertEquals("rir", context.getSharedPreferences("coach_settings", 0).getString("effort", null))
        assertEquals("read back on the next launch", EffortScale.RIR, EffortStore(context).scale.value)
        store.set(EffortScale.RPE)
        assertEquals(EffortScale.RPE, EffortStore(context).scale.value)
    }

    @Test fun `Connect says what RIR is, in Coach web's words`() {
        val connect = File(NoAppConnection.mainSources(), "java/com/dugcanlift/coach/ui/ConnectScreen.kt").readText()
        assertTrue(connect.contains("R.string.connect_show_effort_as_rir"))
        assertTrue(File(NoAppConnection.mainSources(), "res/values/strings.xml").readText()
            .contains(">Show effort as RIR<"))
        assertTrue(connect.contains("EffortStore.FOOTER"))
        assertEquals(
            "RIR is reps in reserve: how many more they could have done. Coach shows it as 10 − RPE " +
                "and still saves and sends RPE, so you and your clients read the same log.",
            EffortStore.FOOTER
        )
    }

    /* ---------------- nothing stored or sent changes ---------------- */

    @Test fun `no encoder, backup or import reads the setting`() {
        val data = File(NoAppConnection.mainSources(), "java/com/dugcanlift/coach/data")
        listOf("TrainPlanEncoder.kt", "CookPlanEncoder.kt", "BackupCodec.kt", "Models.kt", "Train.kt",
            "ShareLinkImporter.kt", "SentPlan.kt", "TrainPlanSend.kt").forEach { name ->
            val text = File(data, name).readText()
            assertFalse("$name reads effort", Regex("Effort").containsMatchIn(text))
        }
    }
}
