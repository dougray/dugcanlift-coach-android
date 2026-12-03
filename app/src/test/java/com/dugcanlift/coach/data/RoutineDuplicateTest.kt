package com.dugcanlift.coach.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Duplicate a routine (Cook week tools, spec 31): every exercise and set with each side, named
 * sides, supersets and drop sets kept; a new id and the kit's copy name; no session booked from
 * it copied. On this build sides and types are fields of the routine, so there is no side-car to
 * re-key -- the review focus's "delete the original" case is pinned here as the iPhone pins it.
 */
class RoutineDuplicateTest {
    @get:Rule val tmp = TemporaryFolder()

    private val push = Routine(
        id = "push",
        name = "Push A",
        exercises = listOf(
            RoutineExercise(
                name = "Bench Press", equipment = "Barbell", note = "Pause the first rep",
                sets = listOf(
                    PrescribedSet(targetWeightKg = 100.0, targetReps = 5),
                    PrescribedSet(targetWeightKg = 80.0, targetReps = 8, kind = SetKind.DROP)
                ),
                group = 1,
                unknownKeys = JSONObject().put("restSec", 120)
            ),
            RoutineExercise(
                name = "Bent Over Row", equipment = "Barbell",
                sets = listOf(PrescribedSet(targetWeightKg = 70.0, targetReps = 8, unknownKeys = JSONObject().put("tempo", "3010"))),
                group = 1
            ),
            RoutineExercise(
                name = "Bulgarian Split Squat", equipment = "Dumbbell", eachSide = true,
                sets = listOf(
                    PrescribedSet(targetWeightKg = 20.0, targetReps = 8),
                    PrescribedSet(targetWeightKg = 20.0, targetReps = 8, side = SetSide.LEFT, kind = SetKind.REST_PAUSE)
                )
            )
        ),
        unknownKeys = JSONObject().put("folder", "kept for another build")
    )

    private fun repo() = TrainRepository(tmp.root)

    /** The routine as the file holds it, which is what a backup carries. */
    private fun Routine.text() = toJson().toString()

    @Test fun testDuplicateRoutineCopiesSidesAndTypes() {
        val copy = push.duplicated("copy-id", "Push A copy")
        assertEquals("copy-id", copy.id)
        assertEquals("Push A copy", copy.name)
        // Everything but the id and the name, as the file writes it.
        assertEquals(push.copy(id = "copy-id", name = "Push A copy").text(), copy.text())
        assertEquals(listOf(1, 1, null), copy.exercises.map { it.group })
        assertEquals(listOf(false, false, true), copy.exercises.map { it.eachSide })
        assertEquals(listOf(null, SetKind.DROP), copy.exercises[0].sets.map { it.kind })
        assertEquals(listOf(null, SetSide.LEFT), copy.exercises[2].sets.map { it.side })
    }

    @Test fun testDuplicateKeepsSidesAndTypesAfterTheOriginalGoes() {
        repo().upsertRoutine(push)
        val copy = repo().duplicate("push")!!
        repo().deleteRoutine("push")
        val left = repo().load().routines.single()
        assertEquals(copy.id, left.id)
        assertEquals(push.copy(id = copy.id, name = copy.name).text(), left.text())
    }

    @Test fun aDuplicateSharesNoObjectWithItsOriginal() {
        val copy = push.duplicated("copy-id", "Push A copy")
        assertNotSame(push.unknownKeys, copy.unknownKeys)
        assertNotSame(push.exercises[0].unknownKeys, copy.exercises[0].unknownKeys)
        assertNotSame(push.exercises[1].sets[0].unknownKeys, copy.exercises[1].sets[0].unknownKeys)
        copy.exercises[1].sets[0].unknownKeys!!.put("tempo", "changed")
        assertEquals("3010", push.exercises[1].sets[0].unknownKeys!!.getString("tempo"))
    }

    @Test fun testScheduledSessionsAreNotCopied() {
        repo().upsertRoutine(push)
        repo().upsertSession(ScheduledSession(clientId = "jordan", dayKey = "2026-12-07", routineId = "push"))
        val copy = repo().duplicate("push")!!
        val sessions = repo().load().sessions
        assertEquals(listOf("push"), sessions.map { it.routineId })
        // Deleting the copy takes no session of the original's.
        repo().deleteRoutine(copy.id)
        assertEquals(1, repo().load().sessions.size)
    }

    @Test fun testDuplicateNamesFollowTheKit() {
        repo().upsertRoutine(push)
        val first = repo().duplicate("push")!!
        assertEquals("Push A copy", first.name)
        assertEquals("Push A copy 2", repo().duplicate("push")!!.name)
        assertEquals("Push A copy 3", repo().duplicate(first.id)!!.name)
        assertTrue(repo().load().routines.map { it.id }.toSet().size == 4)
    }
}
