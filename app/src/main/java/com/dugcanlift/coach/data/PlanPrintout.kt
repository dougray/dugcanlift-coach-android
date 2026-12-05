package com.dugcanlift.coach.data

import com.dugcanlift.coach.R
import com.dugcanlift.coach.str
import com.dugcanlift.coach.plural

import com.dugcanlift.kit.DayKey
import com.dugcanlift.kit.EffortScale
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A client's week on paper: the days that have something booked, each
 * workout's exercises and what they ask for, read the way this app's own
 * workout cards read them ([PrescriptionSides.summary]). For the client who
 * wants it printed or kept as a PDF rather than imported into LIFT.
 *
 * A port of Coach iOS's `PlanPrintout`, line for line, and the same lines
 * Coach web prints: the client's name, "Week of …" with "· from <coach>" when
 * the coach has given a name, then each booked day, its workouts, and one line
 * per exercise with its note under it.
 *
 * **Printing is not a send.** Nothing is recorded ([SentPlan] stays as it
 * was), because a printout is not a plan the client's app received.
 *
 * The lines are a value with no Android in them, so `PlanPrintoutTest` pins
 * what is on the page; [com.dugcanlift.coach.ui.PlanPrintoutDocument] only
 * lays them out, through [paginate], which is pure for the same reason.
 */
object PlanPrintout {

    data class Exercise(val name: String, val prescription: String, val note: String?)

    data class Workout(val name: String, val exercises: List<Exercise>)

    data class Day(val dayKey: String, val workouts: List<Workout>)

    /** How a line is set, the iPhone page's sizes: 20 bold, 10 gray, 14 and 12 semibold, 11, 10 gray, 11. */
    enum class Style { TITLE, SUBTITLE, DAY, WORKOUT, EXERCISE, NOTE, BODY }

    /** One block on the page, with the space above it in points. */
    data class Line(val text: String, val style: Style, val before: Float = 0f)

    /** Coach iOS's name for a booking whose template is gone, as the week grid says it. */
    val REMOVED_WORKOUT: String get() = str(R.string.removed_workout)

    /**
     * Days in order, only those with a booking, for one client. A booking whose
     * template has been deleted reads [REMOVED_WORKOUT] and lists nothing.
     *
     * @param sessions every session this device holds; filtered to [clientId] here.
     */
    fun days(
        week: PlanWeek,
        clientId: String,
        sessions: List<ScheduledSession>,
        routines: List<Routine>,
        effort: EffortScale = EffortScale.RPE
    ): List<Day> {
        val byId = routines.associateBy { it.id }
        val mine = sessions.filter { it.clientId == clientId }
        return week.days.mapNotNull { day ->
            val booked = mine.filter { it.dayKey == day }
            if (booked.isEmpty()) return@mapNotNull null
            Day(day, booked.map { session ->
                val routine = byId[session.routineId] ?: return@map Workout(REMOVED_WORKOUT, emptyList())
                Workout(
                    // The week grid's own name for a routine saved without one.
                    routine.name.ifBlank { str(R.string.untitled) },
                    routine.exercises.map { exercise ->
                        Exercise(
                            name = exerciseName(exercise),
                            prescription = PrescriptionSides.summary(exercise, effort),
                            note = exercise.note?.takeIf { it.isNotBlank() }
                        )
                    }
                )
            })
        }
    }

    /**
     * "Back Squat (Barbell)": the name, and the equipment with each word's first
     * letter upper-cased -- Coach iOS's `RoutineExercise.displayName`.
     */
    fun exerciseName(exercise: RoutineExercise): String {
        val equipment = exercise.equipment.trim()
        if (equipment.isEmpty()) return exercise.name
        val titled = equipment.split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { it.titlecase(Locale.ROOT) }
        }
        return "${exercise.name} ($titled)"
    }

    /**
     * Everything the page says, in order. [dayTitle] is passed in so the words
     * can be pinned under one locale while the app formats in the reader's.
     */
    fun lines(
        clientName: String,
        weekStart: String,
        coachName: String?,
        days: List<Day>,
        dayTitle: (String) -> String
    ): List<Line> {
        val out = mutableListOf<Line>()
        out += Line(clientName.ifBlank { str(R.string.printout_plan) }, Style.TITLE)
        val coach = coachName?.trim()?.takeIf { it.isNotEmpty() }
        out += Line(str(R.string.printout_week_of, dayTitle(weekStart)) +
            (coach?.let { " · " + str(R.string.printout_from, it) } ?: ""), Style.SUBTITLE)
        if (days.isEmpty()) out += Line(str(R.string.printout_nothing_booked), Style.BODY, before = 12f)
        for (day in days) {
            out += Line(dayTitle(day.dayKey), Style.DAY, before = 16f)
            for (workout in day.workouts) {
                out += Line(workout.name, Style.WORKOUT, before = 6f)
                for (exercise in workout.exercises) {
                    out += Line("${exercise.name}: ${exercise.prescription}", Style.EXERCISE, before = 2f)
                    exercise.note?.let { out += Line(it, Style.NOTE) }
                }
            }
        }
        return out
    }

    /**
     * "Mon, Oct 26" in the reader's locale: abbreviated weekday, day, abbreviated
     * month, from the locale's own best pattern for that skeleton. Coach iOS
     * formats `.weekday(.abbreviated).day().month(.abbreviated)` the same way.
     *
     * @param pattern the locale's pattern for "EEEdMMM" -- on a device,
     *   `android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEdMMM")`.
     */
    fun dayTitle(dayKey: String, locale: Locale, pattern: String): String =
        DayKey.parse(dayKey)?.let { DateTimeFormatter.ofPattern(pattern, locale).format(it) } ?: dayKey

    /** "Jordan Reyes – week of 2026-10-26.pdf", with what a file name cannot hold taken out. */
    fun fileName(clientName: String, weekStart: String): String {
        val safe = clientName.filterNot { it in "/\\:?*\"<>|" }
        return str(R.string.printout_file_name, safe.ifEmpty { str(R.string.printout_plan) }, weekStart)
    }

    // MARK: - The page

    /** US Letter, in points: [TextPrint]'s page, which every printout shares. */
    const val PAGE_WIDTH = TextPrint.PAGE_WIDTH
    const val PAGE_HEIGHT = TextPrint.PAGE_HEIGHT
    const val MARGIN = TextPrint.MARGIN

    /**
     * Which blocks go on which page -- [TextPrint.paginate], the one rule every printout follows,
     * kept here under its old name because the week is where it was first written down.
     */
    fun paginate(
        heights: List<Float>,
        before: List<Float>,
        pageHeight: Float = PAGE_HEIGHT.toFloat(),
        margin: Float = MARGIN
    ): List<List<Int>> = TextPrint.paginate(heights, before, pageHeight, margin)

    /** How each line is set, the iPhone page's sizes: 20 bold, 10 gray, 14 and 12 semibold, 11, 10 gray, 11. */
    fun look(style: Style): TextPrint.Look = when (style) {
        Style.TITLE -> TextPrint.Look(20f, TextPrint.Weight.BOLD)
        Style.SUBTITLE -> TextPrint.Look(10f, gray = true)
        Style.DAY -> TextPrint.Look(14f, TextPrint.Weight.SEMIBOLD)
        Style.WORKOUT -> TextPrint.Look(12f, TextPrint.Weight.SEMIBOLD)
        Style.EXERCISE -> TextPrint.Look(11f, indent = 12f)
        Style.BODY -> TextPrint.Look(11f)
        Style.NOTE -> TextPrint.Look(10f, gray = true, indent = 24f)
    }

    /** The week's lines as [TextPrint] blocks, each with its look and its space above. */
    fun blocks(lines: List<Line>): List<TextPrint.Block> = lines.map { TextPrint.Block(it.text, look(it.style), it.before) }
}
