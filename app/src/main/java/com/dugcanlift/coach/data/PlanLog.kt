package com.dugcanlift.coach.data

import com.dugcanlift.coach.R
import com.dugcanlift.coach.plural
import com.dugcanlift.coach.str
import com.dugcanlift.kit.DayKey
import com.dugcanlift.kit.Effort
import com.dugcanlift.kit.EffortScale
import com.dugcanlift.kit.trimZeros
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

/**
 * What you booked, and what they logged.
 *
 * Coach holds both halves -- it wrote the plan and it decoded the log -- and until now joined them
 * nowhere, so a coach could not see that Friday never happened. This is the join; [SentPlans] is
 * the record that makes it possible.
 *
 * **Counting is allowed; grading is not.** This says how many days were booked and how many were
 * logged, side by side, and stops. There is no score, no percentage, no colour on an absence, no
 * roster column, nothing carried across weeks and nothing comparing one client to another. The
 * words are `not logged`, never "missed" or "skipped": a client may have trained and not sent,
 * been ill, or been told to rest, and Coach cannot tell those apart. `outside the log they sent`
 * is a fourth state and exists so the third is never claimed wrongly. The word "adherence" never
 * reaches a screen. [lines] exists so both of those are testable as strings.
 *
 * **Training is compared; meals are not matched.** A booked meal is a recipe in a slot on a day.
 * What comes back is a day's food entries -- free-typed foods, barcode scans, a recipe logged as a
 * meal -- with no id joining them to anything, names drawn from the client's own food dictionary,
 * and itemisation a choice the client makes per send. Coach therefore says what it booked and what
 * the log holds at that meal, and never that the two are the same dish. Matching a booked recipe to
 * a logged entry by name would be right most of the time, and the times it was wrong it would tell
 * a coach their client ate something they did not -- the one error this card exists to avoid.
 * [MEAL_NOTE] says so on screen, once, permanently.
 *
 * **Nothing new travels.** SHARE-FORMAT and PLAN-FORMAT are unchanged; this works from what Coach
 * sent and the log the client already chose to send, so it reads every LIFT build in the field,
 * including ones that will never update, and one a client never opened. The cost, stated: a
 * session lifted the day after it was booked is a booked day with nothing logged plus a session of
 * its own. They sit next to each other on screen where a coach can read what happened, and Coach
 * claims no connection between them -- that join is the trainer's to make.
 *
 * **A port of Coach web's `coach/plan-log.js`, function for function**, the way [SideBalance] is a
 * port of `sides.js` and [PrescriptionSides] of `prescriptions.js`. It reuses
 * [PrescriptionSides.targets] for what a prescription asks for per side rather than repeating it.
 * A rule changes there first and is ported again; `coach/fixtures/plan-log-expected.json` is the
 * same file all three Coach builds check their port against.
 *
 * Pure and free of Compose so it can be tested directly, for the reason [ClientRemoval] is: this
 * decides whether a coach is told something true.
 */
object PlanLog {

    /* ---------------- dates ---------------- */

    private fun parseKey(key: String): LocalDate? = DayKey.parse(key)

    private fun shiftKey(key: String, days: Int): String =
        runCatching { DayKey.adding(days, key) }.getOrDefault(key)

    /**
     * "Oct", in the reader's own language. Written day-then-month by hand rather than through a
     * localised date format, because "12–18 Oct" has to read as a range and a US pattern would put
     * the month in the middle of it -- web's own note, and its own behaviour.
     */
    private fun monthName(key: String): String =
        parseKey(key)?.month?.getDisplayName(TextStyle.SHORT, Locale.getDefault()).orEmpty()

    private fun weekdayName(key: String): String =
        parseKey(key)?.dayOfWeek?.getDisplayName(TextStyle.SHORT, Locale.getDefault()).orEmpty()

    private fun dayOf(key: String): Int = parseKey(key)?.dayOfMonth ?: 0

    /**
     * "Mon 13 Oct". The month is on the head line above it too, and it is here as well on purpose
     * (Doug, 2026-09-23): a day row is read on its own, and a bare "Mon 13" in a card that can
     * hold several sends is a date a coach has to look up. Every day row carries it, in all four
     * states.
     */
    fun dayLabel(key: String): String = "${weekdayName(key)} ${dayMonth(key)}"

    /** "13 Oct" -- for the by-lift view, where rows cross weeks. */
    fun dayMonth(key: String): String = "${dayOf(key)} ${monthName(key)}"

    /** "12–18 Oct", "28 Sep–4 Oct", "12 Oct" for a single day. */
    fun rangeText(from: String, to: String): String {
        if (from == to) return dayMonth(from)
        val a = parseKey(from)
        val b = parseKey(to)
        if (a != null && b != null && a.year == b.year && a.month == b.month) {
            return "${dayOf(from)}–${dayMonth(to)}"
        }
        return "${dayMonth(from)}–${dayMonth(to)}"
    }

    /* ---------------- how a line reads aloud ----------------
     *
     * Every line on this card is written with " · " between its clauses, which is a comma that
     * takes no vertical space. Aloud it is not a comma: TalkBack either names the character or
     * passes over it, and either way "Mon 21 Sep · Lower A · logged" arrives as three unrelated
     * fragments. Worse on Android than anywhere: `BookedSetRow` is a `Row` of two `Text`s, so
     * "Asked" and its numbers are two separate accessibility nodes and a reader meets the word
     * two swipes before the numbers it named.
     *
     * So every line that reaches a screen also carries a spoken form, composed here from the same
     * parts the written one is composed from -- never by a regex over the finished string, which
     * would have to guess whether the `x` in a name the client typed is a multiplication sign.
     * " · " becomes a comma, `×` becomes "by", `L`/`R` become "left"/"right", `3/3` becomes
     * "3 of 3", and "Mon 21 Sep" becomes "Monday 21 September". **Nothing else**: no word is added
     * that the card does not draw, and `not logged` is as flat aloud as it is on screen.
     *
     * Here rather than in `ClientScreen`, for the reason everything else on this card is here: a
     * sentence a coach reads is a rule, and a rule in a composable cannot be tested.
     */

    /** " · " is the only thing this may touch -- for the lines this object no longer has the
     *  parts of by the time a screen asks. */
    fun plainly(text: String?): String = text.orEmpty().replace(" · ", ", ")

    private fun said(parts: List<String?>): String =
        parts.filter { !it.isNullOrBlank() }.joinToString(", ")

    private fun longMonth(key: String): String =
        parseKey(key)?.month?.getDisplayName(TextStyle.FULL, Locale.getDefault()).orEmpty()

    private fun longWeekday(key: String): String =
        parseKey(key)?.dayOfWeek?.getDisplayName(TextStyle.FULL, Locale.getDefault()).orEmpty()

    /** "Monday 21 September" -- [dayLabel] in the words a person says. The locale is the
     *  reader's, as everywhere else here. */
    fun spokenDayLabel(key: String): String =
        str(R.string.plan_log_spoken_day, longWeekday(key), dayOf(key), longMonth(key))

    /** "21 to 23 September" -- the en dash in [rangeText] is a range sighted and a dash aloud. */
    fun spokenRange(from: String, to: String): String {
        if (from == to) return spokenDayMonth(from)
        val a = parseKey(from)
        val b = parseKey(to)
        if (a != null && b != null && a.year == b.year && a.month == b.month) {
            return str(R.string.plan_log_spoken_range_same_month, dayOf(from), dayOf(to), longMonth(to))
        }
        return str(R.string.plan_log_spoken_range, dayOf(from), longMonth(from), dayOf(to), longMonth(to))
    }

    /** "21 September", said. */
    private fun spokenDayMonth(key: String): String =
        str(R.string.plan_log_spoken_day_month, dayOf(key), longMonth(key))

    /** "L" and "R" are a column heading, not a word. */
    private fun sideWord(label: String): String = when (label) {
        SetSide.LEFT.short -> str(R.string.side_word_left)
        SetSide.RIGHT.short -> str(R.string.side_word_right)
        else -> label.lowercase()
    }

    /**
     * A count that is not whole. A meal's `q` is a servings figure, and half a serving is a thing a
     * coach books: "1.5 servings", and "1 serving" for exactly one, as `JSON.stringify` and Coach
     * web's own `plural` both print it.
     */
    private fun servingsText(n: Double): String =
        plural(R.plurals.servings_count, if (n == 1.0) 1 else 2, n.trimZeros())

    /* ---------------- what a plan and a log are, in one shape ---------------- */

    /**
     * One set, asked or logged. PLAN-FORMAT's set tuple and SHARE-FORMAT's are deliberately the
     * same six fields "so nothing has to be transposed to compare what was asked for against what
     * was done", and this is the shape that was for.
     *
     * Weights are **pounds** on both sides: the stored payload's and the wire's. Never a routine's
     * kilograms -- see [setText].
     */
    data class PlanSet(
        val weightLb: Double? = null,
        val reps: Int? = null,
        val rpe: Double? = null,
        val durationSec: Double? = null,
        val distanceM: Double? = null,
        val side: SetSide? = null
    )

    /** One lift, asked or logged, with its sets pooled. */
    data class PlanExercise(
        val key: String,
        val name: String,
        val equipment: String,
        val eachSide: Boolean,
        val sets: List<PlanSet>
    )

    /**
     * One day a payload books. [name] is the workout's, or the names joined when it books two.
     *
     * [workout] is whether this day booked training at all, which is not the same as having
     * exercises: `r`/`m` and `w`/`k` are independent (PLAN-FORMAT), so a day may book meals with no
     * training, training with no meals, or both. A day that booked no training gets no training
     * verdict -- "not logged" against a day nobody was asked to train would be Coach inventing a
     * booking to hold against them.
     */
    data class Booking(
        val date: String,
        val name: String,
        val workout: Boolean,
        val exercises: List<PlanExercise>,
        val meals: List<MealBooking>
    )

    /**
     * PLAN-FORMAT's `m.s`: 0 breakfast, 1 lunch, 2 dinner, 3 snack. The same four slots, in the
     * same order, that SHARE-FORMAT's `f` meal position indexes -- which is the only reason a
     * booked slot and a logged entry can be put on the same line at all. Coach web compares the
     * word its importer expanded the index into; here both sides are still the index.
     */
    val MEAL_SLOTS: List<String>
        get() = listOf(
            str(R.string.meal_breakfast), str(R.string.meal_lunch),
            str(R.string.meal_dinner), str(R.string.meal_snack)
        )

    /**
     * One booked meal, as Coach's own record of it: the slot it was booked into, the dish, and how
     * much of it. All three are what the coach wrote, so all three can be said without reservation.
     *
     * Macros are deliberately not here -- see [MEAL_NOTE]. The recipe's own figures are in the
     * payload, and a planned calorie beside a logged one is a coach's target measured against,
     * which is the line this card does not cross. Nothing in this half carries a weight either, so
     * the pounds-on-the-wire care [setText] takes has no second place to go wrong: servings are a
     * count in no unit at all.
     *
     * [logged] is what the log holds at that slot, or null when nothing can be said per slot.
     */
    data class MealBooking(
        /** The wire's slot index, or -1 for one this build cannot name. */
        val slot: Int,
        val slotLabel: String?,
        val name: String,
        val servings: Double,
        val logged: String?
    ) {
        val title: String
            get() = listOfNotNull(slotLabel, name, servingsText(servings))
                .joinToString(" · ")
        /** The booked row and the logged row stay two announcements, as they are two statements:
         *  joining them would claim the join this card exists to refuse. */
        val spokenTitle: String get() = said(listOf(slotLabel, name, servingsText(servings)))
        val spokenLogged: String? get() = logged?.let { plainly(it) }
    }

    fun exerciseKey(name: String?, equipment: String?): String =
        (name.orEmpty().trim() + "|" + equipment.orEmpty().trim()).lowercase(Locale.US)

    private fun nameKey(name: String?): String = name.orEmpty().trim().lowercase(Locale.US)

    /**
     * Bits 1-2 of SHARE-FORMAT's flags byte, **masked, never compared**: `3` is never written and
     * reads as both, and bit 0 (warmup) is not ours. `flags == 2` would be a correct left test
     * only until a left-side warmup arrives as `3`.
     */
    private fun sideFromFlags(raw: Any?): SetSide? {
        val flags = (raw as? Number)?.toInt() ?: return null
        return when ((flags shr 1) and 3) {
            1 -> SetSide.LEFT
            2 -> SetSide.RIGHT
            else -> null
        }
    }

    private fun tupleValue(t: JSONArray, i: Int): Double? =
        (t.opt(i) as? Number)?.toDouble()?.takeIf { it.isFinite() }

    /** A plan's set tuple back into [PlanSet] -- web's `decodeSet`. */
    private fun decodeSet(tuple: Any?): PlanSet {
        val t = tuple as? JSONArray ?: JSONArray()
        return PlanSet(
            weightLb = tupleValue(t, 0),
            reps = tupleValue(t, 1)?.toInt(),
            rpe = tupleValue(t, 2),
            durationSec = tupleValue(t, 3),
            distanceM = tupleValue(t, 4),
            side = sideFromFlags(t.opt(5))
        )
    }

    /** `b: 1` is each side. Anything else -- absent, 0, junk -- is a two-sided lift. */
    private fun decodeExercise(wire: JSONObject): PlanExercise {
        val name = wire.optStringOrNull("n") ?: str(R.string.plan_log_exercise_fallback)
        val equipment = wire.optStringOrNull("q").orEmpty()
        val sets = wire.optJSONArray("s")?.let { a -> (0 until a.length()).map { decodeSet(a.opt(it)) } }.orEmpty()
        return PlanExercise(
            key = exerciseKey(name, equipment),
            name = name,
            equipment = equipment,
            eachSide = (wire.opt("b") as? Number)?.toInt() == 1,
            sets = sets
        )
    }

    /**
     * Every day a payload books.
     *
     * Training pools where a payload books two sessions on one date -- SHARE-FORMAT gives a day one
     * `w` array, so the log has already merged two sessions into one before Coach sees it, and the
     * asked side has to be read the same way. Meals do not pool: two dishes at one dinner are two
     * dishes, and a coach who booked both wants to see both.
     *
     * A library send -- `r` or `w` with nothing scheduled -- books no day at all, and neither does
     * a picks-only send.
     */
    fun bookingsIn(payload: JSONObject): List<Booking> {
        val workouts = payload.optJSONArray("w") ?: JSONArray()
        val booked = payload.optJSONArray("k") ?: JSONArray()
        val recipes = payload.optJSONArray("r") ?: JSONArray()
        val meals = payload.optJSONArray("m") ?: JSONArray()
        val names = LinkedHashMap<String, MutableList<String>>()
        val exercises = LinkedHashMap<String, MutableList<PlanExercise>>()
        val dayMeals = LinkedHashMap<String, MutableList<MealBooking>>()
        val dates = LinkedHashSet<String>()
        val trained = mutableSetOf<String>()

        (0 until booked.length()).forEach { i ->
            val entry = booked.opt(i) as? JSONObject ?: return@forEach
            val date = entry.optStringOrNull("d") ?: return@forEach
            val index = (entry.opt("x") as? Number)?.toInt() ?: return@forEach
            val wire = workouts.opt(index) as? JSONObject ?: return@forEach
            val name = wire.optStringOrNull("n") ?: str(R.string.plan_log_session_fallback)
            dates += date
            trained += date
            names.getOrPut(date) { mutableListOf() }.add(name)
            val list = exercises.getOrPut(date) { mutableListOf() }
            wire.optJSONArray("e")?.let { a ->
                (0 until a.length()).forEach { j -> (a.opt(j) as? JSONObject)?.let { list.add(decodeExercise(it)) } }
            }
        }

        (0 until meals.length()).forEach { i ->
            val entry = meals.opt(i) as? JSONObject ?: return@forEach
            val date = entry.optStringOrNull("d") ?: return@forEach
            // A booking whose recipe is not inlined indexes nothing, exactly as a session whose `x`
            // misses `w` does. Skipped, not guessed at -- a stale index is the wrong dinner.
            val index = (entry.opt("x") as? Number)?.toInt() ?: return@forEach
            val recipe = recipes.opt(index) as? JSONObject ?: return@forEach
            val slot = (entry.opt("s") as? Number)?.toInt() ?: -1
            val label = MEAL_SLOTS.getOrNull(slot)
            val recipeFallback = str(R.string.plan_log_recipe_fallback)
            val servings = (entry.opt("q") as? Number)?.toDouble()?.takeIf { it > 0 && it.isFinite() } ?: 1.0
            dates += date
            dayMeals.getOrPut(date) { mutableListOf() }.add(
                MealBooking(
                    slot = if (label == null) -1 else slot,
                    slotLabel = label,
                    name = recipe.optStringOrNull("n") ?: recipeFallback,
                    servings = servings,
                    logged = null
                )
            )
        }

        return dates.sorted().map { date ->
            Booking(
                date = date,
                name = names[date].orEmpty().joinToString(" · "),
                workout = date in trained,
                exercises = pool(exercises[date].orEmpty()),
                // Breakfast, lunch, dinner, snack -- the order a day is eaten in, not the order the
                // coach happened to book them. A slot Coach cannot read sorts last rather than
                // being dropped.
                meals = dayMeals[date].orEmpty().sortedBy { if (it.slot < 0) 9 else it.slot }
            )
        }
    }

    /**
     * Exercises pooled by `name|equipment`, keeping first-seen order. The same key prescribed
     * twice in a day is one prescription of more sets. Each side is a property of the lift, not of
     * one booking of it: if either says each side, the sets pooled under it are each side.
     */
    private fun pool(list: List<PlanExercise>): List<PlanExercise> {
        val order = LinkedHashMap<String, PlanExercise>()
        list.forEach { ex ->
            val current = order[ex.key]
            order[ex.key] = if (current == null) ex
            else current.copy(eachSide = current.eachSide || ex.eachSide, sets = current.sets + ex.sets)
        }
        return order.values.toList()
    }

    /**
     * A logged day's lifts, pooled the same way, warmups dropped.
     *
     * Warmups are excluded on both sides -- and on this side they are already masked out of the
     * flags byte by the importer, because a left-side warmup arrives as `3` and `flags == 1` would
     * read it as a working set. A lift whose sets were all warmups is still a lift that was
     * touched, so it still pairs; it is [alsoLogged] that drops it for having no working set.
     */
    fun loggedIn(day: TrainingDay?): List<PlanExercise> {
        val sets = day?.sets.orEmpty()
        val order = LinkedHashMap<String, PlanExercise>()
        sets.forEach { s ->
            val key = exerciseKey(s.exerciseName, s.equipment)
            val current = order[key] ?: PlanExercise(key, s.exerciseName, s.equipment.orEmpty(), false, emptyList())
            order[key] = if (s.isWarmup) current else current.copy(
                sets = current.sets + PlanSet(s.weightLb, s.reps, s.rpe, s.durationSec, s.distanceMeters, s.side)
            )
        }
        return order.values.toList()
    }

    /* ---------------- how a set reads ---------------- */

    private const val LB_PER_KG_DISPLAY = 2.2046226218

    private fun fromLb(lb: Double, unit: String): Double = if (unit == "kg") lb / LB_PER_KG_DISPLAY else lb

    private fun num(value: Double): String = NumberFormat.getIntegerInstance().format(Math.round(value))

    private fun pad2(n: Long): String = n.toString().padStart(2, '0')

    /**
     * One set, asked or logged, in the same shape.
     *
     * **Both rows come from pounds**: the stored payload's and the wire's, converted once here.
     * Never from a routine, which stores kilograms ([PrescribedSet.targetWeightKg]) -- an asked
     * row in kilograms above a logged row in pounds would be two units in one card, silently and
     * 2.2x wrong, and a coach reads these two rows against each other.
     *
     * Blank stays blank. `[null, 5]` is "5 reps", never "0 × 5".
     */
    fun setText(set: PlanSet, unit: String, effort: EffortScale = EffortScale.RPE): String {
        val bits = mutableListOf<String>()
        val weight = set.weightLb
        val reps = set.reps
        when {
            weight != null && reps != null -> bits += "${num(fromLb(weight, unit))} × $reps"
            reps != null -> bits += str(R.string.reps_short, reps)
            weight != null -> bits += "${num(fromLb(weight, unit))} $unit"
        }
        set.distanceM?.let { bits += "${num(it)} m" }
        set.durationSec?.let { seconds ->
            val total = seconds.roundToLong()
            val minutes = total / 60
            bits += if (minutes > 0) "$minutes:${pad2(total % 60)}" else "${total}s"
        }
        set.rpe?.let { bits += Effort.inline(it, effort) }
        return bits.joinToString(" · ").ifEmpty { str(R.string.plan_log_as_written) }
    }

    /** The same set, said. `×` is the only difference that matters: read out it is the name of a
     *  character, and "225 by 5" is what a trainer says aloud anyway. */
    fun spokenSetText(set: PlanSet, unit: String, effort: EffortScale = EffortScale.RPE): String {
        val bits = mutableListOf<String>()
        val weight = set.weightLb
        val reps = set.reps
        when {
            weight != null && reps != null -> bits += str(R.string.plan_log_spoken_weight_by_reps, num(fromLb(weight, unit)), reps)
            reps != null -> bits += str(R.string.reps_short, reps)
            weight != null -> bits += "${num(fromLb(weight, unit))} $unit"
        }
        set.distanceM?.let { bits += "${num(it)} m" }
        set.durationSec?.let { seconds ->
            val total = seconds.roundToLong()
            val minutes = total / 60
            bits += if (minutes > 0) "$minutes:${pad2(total % 60)}" else "${total}s"
        }
        set.rpe?.let { bits += Effort.inline(it, effort) }
        return bits.joinToString(", ").ifEmpty { str(R.string.plan_log_as_written) }
    }

    /** One group of sets on screen: "L" and its sets, or an unlabelled group when nothing is sided. */
    data class SetGroup(val label: String, val text: String, val spoken: String = text)

    /**
     * A row of sets: the groups, and the clause that applies to all of them.
     *
     * [suffix] is a field rather than glued onto the last group, because "each side" is a clause on
     * the ask and not a set of its own -- a view that draws the groups and forgets the clause
     * prints a plan that asks for half of what it asks for.
     */
    data class SetRow(val label: String, val groups: List<SetGroup>, val suffix: String) {
        val text: String get() = groupsText(groups) + suffix
        /** The label **and** the groups, in one string: on Android they are two `Text`s in a
         *  `Row` and so two accessibility nodes, and "Asked" two swipes before its numbers is not
         *  a comparison. */
        val spoken: String get() = "$label " + groupsSpoken(groups) + suffix
    }

    private val SERIES = listOf(SetSide.LEFT, SetSide.RIGHT, null)

    /**
     * Sets as one group per side -- "L 40 × 8 · 40 × 8 · 40 × 5" beside "R 40 × 8 · 40 × 8" -- or a
     * single unlabelled group when nothing is sided. Sets are listed, never paired one to one with
     * the asked row: if they did three of four sets, Coach cannot say which one they dropped, so
     * it does not.
     */
    fun setGroups(sets: List<PlanSet>, unit: String, effort: EffortScale = EffortScale.RPE): List<SetGroup> {
        if (sets.none { it.side != null }) {
            if (sets.isEmpty()) return emptyList()
            return listOf(SetGroup("", sets.joinToString(" · ") { setText(it, unit, effort) },
                sets.joinToString(", ") { spokenSetText(it, unit, effort) }))
        }
        return SERIES.mapNotNull { side ->
            val mine = sets.filter { it.side == side }
            if (mine.isEmpty()) null
            else SetGroup(side?.short ?: str(R.string.side_both), mine.joinToString(" · ") { setText(it, unit, effort) },
                mine.joinToString(", ") { spokenSetText(it, unit, effort) })
        }
    }

    private fun groupsText(groups: List<SetGroup>): String =
        groups.joinToString("   ") { (if (it.label.isEmpty()) "" else it.label + " ") + it.text }

    /** The groups said, one limb after the other. A semicolon between them, because the sets
     *  inside a group are already separated by commas and "right" has to land as a new column. */
    private fun groupsSpoken(groups: List<SetGroup>): String =
        groups.joinToString("; ") { (if (it.label.isEmpty()) "" else sideWord(it.label) + " ") + it.spoken }

    /* ---------------- one exercise, asked against logged ---------------- */

    private fun title(ex: PlanExercise): String =
        if (ex.equipment.isBlank()) ex.name else "${ex.name} (${ex.equipment})"

    private fun equipmentWord(equipment: String): String = equipment.ifBlank { str(R.string.plan_log_no_equipment) }

    /** What one lift says, asked above logged. [state] is `logged`, `notLogged` or `alsoLogged`. */
    data class ExerciseLines(
        val key: String,
        /** The lift on its own, for a heading that is about the lift and not about one day of it. */
        val lift: String,
        val title: String,
        val state: String,
        val substitution: String?,
        val sideLine: String?,
        /** [sideLine] said: "L 3/3 · R 2/3" is a letter, a slash and the name of a character read
         *  out, on the one line of the card that says what one side of a person's body did. */
        val spokenSideLine: String?,
        val countLine: String?,
        val asked: SetRow?,
        val logged: SetRow?
    ) {
        /**
         * The whole block as one announcement.
         *
         * **The two rows are a comparison, and read apart they are two lists of numbers with
         * nothing between them.** One node carrying the lift and both rows is what makes the
         * relationship audible: a reader hears what was asked and what came back in one breath,
         * under the name of the lift they are about.
         */
        val spoken: String get() = listOfNotNull(
            plainly(title), spokenSideLine, plainly(countLine).ifBlank { null },
            asked?.spoken, logged?.spoken, plainly(substitution).ifBlank { null }
        ).joinToString(". ")
    }

    /** A lift the log has and the plan does not: its name and how many working sets it carried. */
    data class AlsoLogged(val key: String, val title: String, val text: String) {
        val spoken: String get() = plainly(text)
    }

    /**
     * The side counts LIFT already shows in its own header: "L 3/3 · R 2/3", the logged count over
     * what the prescription asks for. Over is shown as over -- "L 4/3", never capped. An each-side
     * exercise's ask is twice its tuples, which [PrescriptionSides.targets] already works out. An
     * exercise with no side on either half gets no line at all.
     *
     * Printed, not judged. Coach does no arithmetic on the difference between the two numbers;
     * "three reps short on the left every time" is what a coach reads off the two rows, not a
     * number this computes.
     */
    fun sideLine(asked: PlanExercise, logged: PlanExercise?): String? {
        val t = PrescriptionSides.targets(asked.eachSide, asked.sets.map { it.side })
        val sets = logged?.sets.orEmpty()
        val left = sets.count { it.side == SetSide.LEFT }
        val right = sets.count { it.side == SetSide.RIGHT }
        val both = sets.count { it.side == null }
        if (t.left == 0 && t.right == 0 && left == 0 && right == 0) return null
        var text = "${SetSide.LEFT.short} $left/${t.left} · ${SetSide.RIGHT.short} $right/${t.right}"
        // Sets logged with no side are still real work. Saying so beats leaving them out.
        if (both > 0) text += " · " + str(R.string.plan_log_both_count, both)
        return text
    }

    /** [sideLine], said, from the same two counts -- never by picking the drawn line apart. */
    fun spokenSideLine(asked: PlanExercise, logged: PlanExercise?): String? {
        val t = PrescriptionSides.targets(asked.eachSide, asked.sets.map { it.side })
        val sets = logged?.sets.orEmpty()
        val left = sets.count { it.side == SetSide.LEFT }
        val right = sets.count { it.side == SetSide.RIGHT }
        val both = sets.count { it.side == null }
        if (t.left == 0 && t.right == 0 && left == 0 && right == 0) return null
        var text = str(R.string.plan_log_spoken_side_counts, left, t.left, right, t.right)
        if (both > 0) text += ", " + str(R.string.plan_log_both_count, both)
        return text
    }

    /**
     * @param absentWord what a lift with nothing logged against it says: "not logged" on a day the
     *   client sent, "outside the log they sent" on a day they did not. The second exists so the
     *   first is never claimed wrongly.
     */
    fun pairLines(
        asked: PlanExercise,
        logged: PlanExercise?,
        unit: String,
        substituted: Boolean,
        absentWord: String,
        effort: EffortScale = EffortScale.RPE
    ): ExerciseLines {
        val side = sideLine(asked, logged)
        val askedSets = asked.sets
        val loggedSets = logged?.sets.orEmpty()
        val lift = title(asked) + if (asked.eachSide) " · " + str(R.string.each_side) else ""
        return ExerciseLines(
            key = asked.key,
            lift = lift,
            title = if (logged != null) lift else "$lift · $absentWord",
            state = if (logged != null) "logged" else "notLogged",
            substitution = if (substituted && logged != null)
                str(R.string.plan_log_substitution, equipmentWord(asked.equipment), equipmentWord(logged.equipment)) else null,
            sideLine = side,
            spokenSideLine = spokenSideLine(asked, logged),
            // How many were asked for and how many came back, when they differ and there is no
            // side line already saying it per side.
            countLine = if (logged != null && side == null && askedSets.size != loggedSets.size)
                plural(R.plurals.plan_log_count_line, askedSets.size, askedSets.size, loggedSets.size) else null,
            // A lift with nothing logged against it is one line and no rows: the day row above
            // already says the session was not logged, and repeating the prescription under every
            // lift of a missed day turns a fact into a recital of what someone did not do.
            asked = if (logged != null && askedSets.isNotEmpty())
                SetRow(str(R.string.plan_log_asked), setGroups(askedSets, unit, effort),
                    if (asked.eachSide) " " + str(R.string.each_side) else "") else null,
            logged = if (logged != null) SetRow(str(R.string.plan_log_logged_row), setGroups(loggedSets, unit, effort), "") else null
        )
    }

    private fun alsoLogged(ex: PlanExercise): AlsoLogged = AlsoLogged(
        key = ex.key,
        title = title(ex),
        text = "${title(ex)} · ${plural(R.plurals.sets_count, ex.sets.size)}"
    )

    private data class Joined(val exercises: List<ExerciseLines>, val alsoLogged: List<AlsoLogged>)

    /**
     * The prescribed and the logged lifts of one day, joined.
     *
     * Two passes, in this order, so an exact match always wins:
     *   1. name and equipment -- a cable pulldown and a machine pulldown are not the same lift and
     *      a coach prescribing one of them meant it.
     *   2. name alone, over what is left on each side: the equipment substitution, paired and
     *      labelled.
     * Never by position: a client who skips the second exercise would shift every pairing after it.
     */
    private fun joinExercises(asked: List<PlanExercise>, logged: List<PlanExercise>, unit: String, effort: EffortScale): Joined {
        val remaining = logged.toMutableList()
        fun take(predicate: (PlanExercise) -> Boolean): PlanExercise? {
            val i = remaining.indexOfFirst(predicate)
            return if (i < 0) null else remaining.removeAt(i)
        }

        val matched = asked.map { ex -> take { it.key == ex.key } }.toMutableList()
        asked.forEachIndexed { i, ex ->
            if (matched[i] != null) return@forEachIndexed
            matched[i] = take { nameKey(it.name) == nameKey(ex.name) }
        }

        return Joined(
            // A pair whose keys differ was found on the second pass: same name, other equipment.
            exercises = asked.mapIndexed { i, ex ->
                val match = matched[i]
                pairLines(ex, match, unit, match != null && match.key != ex.key, str(R.string.plan_log_not_logged), effort)
            },
            // Working sets are the claim everywhere else here, so a lift nobody asked for that came
            // back as warmups alone is not "0 sets" on screen.
            alsoLogged = remaining.filter { it.sets.isNotEmpty() }.map(::alsoLogged)
        )
    }

    /* ---------------- the card ---------------- */

    val FOOTER: String get() = str(R.string.plan_log_footer)

    /**
     * The one line that keeps the meal rows honest, shown once under a card that has any,
     * permanently.
     *
     * A booked meal is a dish in a slot. A logged day is a list of foods, named out of the client's
     * own food dictionary, with no id joining the two. Coach therefore prints what it booked and
     * what the log holds at that slot, side by side, and stops -- the same move the day rows make
     * with `not logged` above `not booked`. The join is the trainer's, and this says so.
     */
    val MEAL_NOTE: String get() = str(R.string.plan_log_meal_note)

    /**
     * How many days a send booked, what became of them, and how many meals it booked. Days and
     * meals, and nothing else: there is no figure here for meals eaten, because there is not one.
     *
     * [training] is how many of [booked] booked training at all, and it is what names what [logged]
     * counts: "logged 2" under "Booked 5 days" would read as two days of five when three of them
     * booked no training.
     */
    data class Counts(
        val booked: Int,
        val training: Int,
        val logged: Int,
        val notLogged: Int,
        val outside: Int,
        val other: Int,
        val meals: Int
    )

    /**
     * What a day's log can say about food at all, which is three different things and not two.
     *
     * - [ITEMS] the client itemised: Coach can see each entry and the meal it was stamped with, so
     *   it can say what the log holds at a slot.
     * - [TOTALS] the client sent the day's totals and not what was in them. Itemisation is a choice
     *   made per send (SHARE-FORMAT's `f` is optional), so this is a client's privacy choice and
     *   not an absence -- calling a booked dinner `not logged` here would contradict it.
     * - [NONE] nothing at all, including a day opened and left empty, which SHARE-FORMAT writes as
     *   `ft: [0,0,0,0,0]`.
     */
    private enum class FoodState { ITEMS, TOTALS, NONE }

    private data class DayFood(val state: FoodState, val items: List<ClientFoodEntry>)

    private fun foodIn(day: TrainingDay?): DayFood {
        val items = day?.foodEntries.orEmpty()
        if (items.isNotEmpty()) return DayFood(FoodState.ITEMS, items)
        val totals = listOf(
            day?.foodCalories, day?.foodProteinG, day?.foodFatG, day?.foodCarbsG, day?.foodFiberG
        )
        val any = totals.any { (it ?: 0.0) > 0.0 }
        return DayFood(if (any) FoodState.TOTALS else FoodState.NONE, emptyList())
    }

    /**
     * What Coach can see of a day's food, said once above that day's meal rows.
     *
     * It is here so `Nothing logged at lunch` cannot be read as `they ate nothing`: a day with
     * seven foods on it, none of them stamped lunch, says both facts one above the other.
     * `not tied to a meal` is the same guard for an entry the client's app recorded with no slot.
     */
    private fun foodContext(food: DayFood): String = when (food.state) {
        FoodState.TOTALS -> str(R.string.plan_log_food_totals_only)
        FoodState.NONE -> str(R.string.plan_log_no_food)
        FoodState.ITEMS -> {
            val loose = food.items.count { it.meal !in MEAL_SLOTS.indices }
            plural(R.plurals.plan_log_foods_logged, food.items.size) +
                if (loose > 0) " · " + str(R.string.plan_log_not_tied_to_meal, loose) else ""
        }
    }

    /**
     * What the log holds at one slot -- the entries the client stamped with it, named as they wrote
     * them and in the order they logged them.
     *
     * Names are printed, never compared. A coach reading `Beef Chilli` under a booked `Beef Chilli`
     * has made the join themselves, from the same two facts Coach has, and can see when it is not
     * there; Coach asserting the match would be right most nights and, the nights it was wrong,
     * would tell a coach their client ate something they did not.
     *
     * Null when nothing can be said per slot: a day Coach cannot see inside, or a booking whose
     * slot the payload did not give.
     */
    private fun slotLine(meal: MealBooking, food: DayFood): String? {
        if (food.state != FoodState.ITEMS || meal.slotLabel == null) return null
        val where = meal.slotLabel.lowercase(Locale.US)
        val mine = food.items.filter { it.meal == meal.slot }
        if (mine.isEmpty()) return str(R.string.plan_log_nothing_logged_at, where)
        return str(R.string.plan_log_logged_at, where) + " · " + mine.joinToString(" · ") { it.foodName }
    }

    /**
     * One day of a send. [state] is `logged`, `notLogged`, `outside`, `notBooked` or `meals` --
     * the last being a day that booked food and no training, which gets no training verdict at all.
     */
    data class DayRow(
        val key: String,
        val state: String,
        val name: String,
        val text: String,
        /** [text] said: four clauses separated by " · " are four fragments to a screen reader,
         *  and a day row is one thing a coach reads. */
        val spoken: String,
        val exercises: List<ExerciseLines>,
        val alsoLogged: List<AlsoLogged>,
        /** The meals this day booked, each with what the log holds at that slot. */
        val meals: List<MealBooking>,
        /**
         * What the day's log can say about food at all, said once above the meal rows so
         * "Nothing logged at lunch" is read beside what the day's log does hold. Null when there
         * are no meal rows for it to be about.
         */
        val foodContext: String?,
        /**
         * What this day booked, whatever became of it. The day view does not draw these on a day
         * nobody logged -- the row above already says so. The by-lift view does need them: a lift
         * shown only on the weeks it was logged reads steadier than it was.
         */
        val booked: List<ExerciseLines>
    ) {
        /** [foodContext] said. */
        val spokenFoodContext: String? get() = foodContext?.let { plainly(it) }
    }

    /**
     * One send, as its own head line reads it.
     *
     * **Two sends are two records.** Coach Android sends a client two links -- Train's `w`/`k` and
     * Cook's `r`/`m` -- so a week a coach booked to train and to eat files two [SentPlan] rows,
     * each a real thing that left the phone on its own date carrying its own days. A head line
     * describes the send it belongs to and no other: its own range, the days it booked, the meals
     * it booked, and what became of the days *it* booked. Nothing here is ever a sum across sends.
     */
    data class Send(
        val id: String,
        val sentAt: Long,
        val from: String,
        val to: String,
        val range: String,
        val counts: Counts,
        val head: String,
        /** [head] with the range said as a range: "21–23 Sep" is a dash and an abbreviation
         *  aloud. */
        val spokenHead: String
    )

    /**
     * The sends a coach reads together, and one row per date across all of them.
     *
     * **A day is the unit a coach reads.** Coach web sends one link carrying training and meals
     * together, so a booked Tuesday has always been one row there. On Android that same Tuesday
     * arrives as two sends, and the card grouped per send: "Tue 22 Sep · Upper B · logged" under
     * one head line and "Tue 22 Sep · 2 meals booked" under another, each reading quieter than the
     * day really was. Sends whose booked spans overlap are therefore drawn together, one row per
     * date, carrying what every one of them booked for it.
     *
     * **The sends themselves are not merged.** [sends] keeps each one's own head line, its own
     * range and its own counts, newest first. Folding one send's dates into another send's group
     * instead would leave a head line saying "Booked 4 days" above rows it does not account for,
     * which is the kind of quiet lie this card exists to avoid. The invariant that replaces it:
     * **every row under a group is counted by at least one head line above it, and every head line
     * counts only days its own send booked.**
     */
    data class Group(
        /** Newest send first, the order the card reads in. */
        val sends: List<Send>,
        /** The first and last day any of these sends booked. */
        val from: String,
        val to: String,
        val days: List<DayRow>
    ) {
        /**
         * Stable for a list: the sends that made this group, in the order they read. A group of
         * one is that send's id, as it always was.
         */
        val id: String get() = sends.joinToString("+") { it.id }
    }

    /** One lift across the sent weeks, its asked and logged rows stacked by date. */
    data class LiftEntry(
        val key: String,
        val whenText: String,
        val spokenWhen: String,
        val exercise: ExerciseLines
    )

    data class LiftRows(val key: String, val title: String, val entries: List<LiftEntry>)

    data class Result(
        val groups: List<Group>,
        val byLift: List<LiftRows>,
        /** [MEAL_NOTE], but only when there is a meal row for it to be about. */
        val mealFooter: String?,
        val footer: String
    )

    private fun hasTraining(day: TrainingDay?): Boolean = !day?.sets.isNullOrEmpty()

    /**
     * Whether a date falls inside the window the client actually sent. A day with no log is not the
     * same as a day the client did not send, and one of those is "not logged" while the other is
     * "we do not know".
     */
    private fun covered(key: String, coverage: Pair<String, String>?): Boolean {
        if (coverage == null || coverage.first.isEmpty() || coverage.second.isEmpty()) return false
        return key >= coverage.first && key <= coverage.second
    }

    /**
     * The head of one send.
     *
     * A send with no meals reads exactly as it always has -- "Booked 4 days, 12–17 Oct · logged 2"
     * -- so a training week's line, and the fixture that pins it, are unchanged.
     *
     * A send with meals says how many it booked, and then names what the `logged` figure counts.
     * The meal count carries no logged figure beside it, because there is not one -- see
     * [MEAL_NOTE].
     */
    private fun headLine(range: String, counts: Counts): String {
        var head = plural(R.plurals.plan_log_booked_days, counts.booked, counts.booked, range)
        if (counts.meals > 0) head += " · " + plural(R.plurals.plan_log_meals_booked, counts.meals)
        if (counts.outside == counts.booked) return "$head · " + str(R.string.plan_log_no_log_covering)
        if (counts.meals == 0) head += " · " + str(R.string.plan_log_logged_count, counts.logged)
        else if (counts.training > 0) {
            head += " · " + plural(R.plurals.plan_log_training_days, counts.training, counts.training, counts.logged)
        }
        if (counts.outside > 0) head += " · " + str(R.string.plan_log_outside_count, counts.outside)
        if (counts.other > 0) head += " · " + plural(R.plurals.plan_log_other_days, counts.other)
        return head
    }

    /**
     * The sent plans against the log.
     *
     * Days join on client and date, and nothing else -- no window. A client who does Friday's work
     * on Saturday is the case everyone asks about, and the honest answer is that Coach cannot know
     * they did: the card puts the two facts on the same seven days and says nothing about cause.
     *
     * A send's range is the first and last day *it* booked -- not a calendar week, because a coach
     * sends the days they book -- and a group is every send whose range overlaps another's, drawn
     * as one list of days. See [Group]: a date booked by Train's send and by Cook's send is one
     * row, and each send keeps its own head line above it.
     *
     * @param sentPlans every row this device holds; this client's are picked out here.
     * @param days the client's stored days, keyed by day key.
     * @param coverage the window the client has sent, as [Client.coveredFrom] to [Client.coveredTo].
     * @param unit the client's display unit; both rows convert from pounds through it.
     * @param weeks how far back to look -- eight, the Weeks table's own window, so the card and the
     *   table look at the same stretch.
     * @param effort how effort reads on both rows, "@8" or "RIR 2" (Connect's setting). The stored
     *   payload and the wire stay RPE either way.
     */
    fun compare(
        clientId: String,
        sentPlans: List<SentPlan>,
        days: Map<String, TrainingDay>,
        coverage: Pair<String, String>?,
        unit: String,
        today: String = DayKey.today(),
        weeks: Int = 8,
        effort: EffortScale = EffortScale.RPE
    ): Result {
        val display = if (unit == "kg") "kg" else "lb"
        val from = shiftKey(today, -(7 * weeks - 1))

        // This client's rows, newest first -- the order the card reads in. A send that booked no
        // day inside the window -- a library send, or one older than it -- is no group.
        val sent = SentPlans.forClient(sentPlans, clientId).mapNotNull { row ->
            val booked = bookingsIn(row.payload()).filter { it.date in from..today }
            if (booked.isEmpty()) null
            else Sent(row, booked, booked.first().date, booked.last().date)
        }

        val groups = mutableListOf<Group>()
        clusters(sent.map { it.first to it.last }).forEach { cluster ->
            // `sent` is already newest first, so ascending indices keep that.
            val members = cluster.sorted().map { sent[it] }
            val spanFrom = members.minOf { it.first }
            val spanTo = members.maxOf { it.last }

            // What the group booked for each date. A coach who booked Tuesday's session in one
            // link and Tuesday's dinners in another booked one Tuesday.
            val byDate = LinkedHashMap<String, MutableList<Booking>>()
            val trainedDates = mutableSetOf<String>()
            members.forEach { member ->
                member.booked.forEach { booking ->
                    byDate.getOrPut(booking.date) { mutableListOf() }.add(booking)
                    if (booking.workout) trainedDates += booking.date
                }
            }

            // A day inside a send's span that was trained and that **no send in the group booked a
            // session for**. Shown beside the bookings, saying nothing about cause: a session
            // lifted the day after the one it was booked for looks exactly like this, and so does
            // a session the client added themselves.
            //
            // Counted per send, over that send's own span and only when that send booked training
            // at all -- a food plan booked no session for a logged one to be a displaced version
            // of, and holding up a client's own training under it as `not booked` would be Coach
            // holding up work nobody set out to book. Two sends whose spans both hold the day each
            // count it, because each is saying something true about its own week; the day itself
            // is one row.
            //
            // The test is training, not booking. Cook's send books meals on every day of the week,
            // so a stray session would otherwise land on a date already booked for dinner and
            // vanish -- the row would read "1 meal booked" and say nothing about the session.
            val other = IntArray(members.size)
            val unbookedTraining = mutableSetOf<String>()
            members.forEachIndexed { index, member ->
                if (member.booked.none { it.workout }) return@forEachIndexed
                days.keys.sorted().forEach { key ->
                    if (key < member.first || key > member.last || key in trainedDates) return@forEach
                    if (!hasTraining(days[key])) return@forEach
                    other[index] += 1
                    unbookedTraining += key
                }
            }

            // The verdict is the day's, read once from what the group booked for it and what the
            // log holds. Each send's counts then read it back for the days that send booked.
            val states = mutableMapOf<String, String>()
            val rows = (byDate.keys + unbookedTraining).sorted().map { date ->
                merge(byDate[date] ?: listOf(emptyBooking(date)))
            }.map { booking ->
                val day = days[booking.date]
                val isCovered = covered(booking.date, coverage)
                val state = when {
                    // A date no send booked at all, swept in above.
                    !booking.workout && booking.meals.isEmpty() -> "notBooked"
                    !isCovered -> "outside"
                    booking.workout -> if (hasTraining(day)) "logged" else "notLogged"
                    // Booked to eat and trained anyway. The meals are still this day's, and so is
                    // the session -- one row says both, rather than the session being swallowed by
                    // the dinner booked over it.
                    booking.date in unbookedTraining -> "notBooked"
                    // A day that booked no training gets no training verdict. `not logged` against
                    // a day nobody was asked to train would be Coach inventing a booking to hold
                    // against them.
                    else -> "meals"
                }
                states[booking.date] = state

                // A session nobody booked is named by the log, because there is no booking to
                // name it.
                val name = if (state == "notBooked") day?.sessionName.orEmpty() else booking.name
                val word = when (state) {
                    "logged" -> str(R.string.plan_log_logged)
                    "notLogged" -> str(R.string.plan_log_not_logged)
                    "outside" -> str(R.string.plan_log_outside)
                    "notBooked" -> str(R.string.plan_log_not_booked)
                    else -> ""
                }
                val joined = when (state) {
                    "logged" -> joinExercises(booking.exercises, loggedIn(day), display, effort)
                    "notBooked" -> Joined(
                        emptyList(),
                        loggedIn(day).filter { it.sets.isNotEmpty() }.map(::alsoLogged)
                    )
                    else -> Joined(emptyList(), emptyList())
                }
                val food = if (isCovered) foodIn(day) else null
                val meals = booking.meals.map { meal ->
                    meal.copy(logged = food?.let { slotLine(meal, it) })
                }
                val mealsClause = if (meals.isEmpty()) ""
                else plural(R.plurals.plan_log_meals_booked, meals.size)
                // The training word hugs the session it judges; the meal clause follows it. A day
                // that booked only meals has no session for it to hug, so what is left --
                // `outside the log they sent`, or nothing -- goes last instead.
                val head = if (name.isNotEmpty())
                    listOf(dayLabel(booking.date), name, word, mealsClause)
                else listOf(dayLabel(booking.date), mealsClause, word)
                DayRow(
                    key = booking.date,
                    state = state,
                    name = name,
                    text = head.filter { it.isNotEmpty() }.joinToString(" · "),
                    // The same clauses, in the same order, with the date said in words -- one
                    // sentence rather than four fragments. Built here beside `text` rather than
                    // from it, so a clause can never be in one and not the other.
                    spoken = said(listOf(spokenDayLabel(booking.date)) + head.drop(1)),
                    exercises = joined.exercises,
                    alsoLogged = joined.alsoLogged,
                    meals = meals,
                    foodContext = if (meals.isNotEmpty() && food != null) foodContext(food) else null,
                    booked = if (state == "logged") emptyList()
                    else booking.exercises.map { pairLines(it, null, display, false, word, effort) }
                )
            }.sortedBy { it.key }

            val sends = members.mapIndexed { index, member ->
                var training = 0
                var logged = 0
                var notLogged = 0
                var outside = 0
                var mealCount = 0
                member.booked.forEach { booking ->
                    if (booking.workout) training += 1
                    mealCount += booking.meals.size
                    when (states[booking.date]) {
                        "outside" -> outside += 1
                        // What became of a day this send booked a session on. A session another
                        // send booked is that send's to count.
                        "logged" -> if (booking.workout) logged += 1
                        "notLogged" -> if (booking.workout) notLogged += 1
                    }
                }
                val counts = Counts(
                    member.booked.size, training, logged, notLogged, outside, other[index], mealCount
                )
                val range = rangeText(member.first, member.last)
                Send(member.row.id, member.row.sentAt, member.first, member.last, range, counts,
                    headLine(range, counts),
                    plainly(headLine(spokenRange(member.first, member.last), counts)))
            }

            groups += Group(sends, spanFrom, spanTo, rows)
        }

        // Only when there is a meal row for it to be about. A training-only card is byte for byte
        // what it was.
        val anyMeal = groups.any { group -> group.sends.any { it.counts.meals > 0 } }
        return Result(groups, byLift(groups), if (anyMeal) MEAL_NOTE else null, FOOTER)
    }

    /** One send's bookings inside the window. */
    private data class Sent(
        val row: SentPlan,
        val booked: List<Booking>,
        val first: String,
        val last: String
    )

    /**
     * The sends whose booked spans overlap, as indices into [spans].
     *
     * Two sends that book the same stretch of days are one week to a coach, even though they left
     * the phone as two links, so their days are drawn as one list. Two that book different weeks
     * are two weeks and stay apart -- the card has always read a week at a time and still does.
     *
     * Touching is not overlapping: Train booking Mon-Fri and Cook booking the Saturday after are
     * two stretches, and a group is only ever the days a coach reads together.
     */
    fun clusters(spans: List<Pair<String, String>>): List<List<Int>> {
        val order = spans.indices.sortedWith(
            compareBy({ spans[it].first }, { spans[it].second })
        )
        val out = mutableListOf<MutableList<Int>>()
        var reach = ""
        order.forEach { index ->
            if (out.isNotEmpty() && spans[index].first <= reach) {
                out.last().add(index)
                if (spans[index].second > reach) reach = spans[index].second
            } else {
                out.add(mutableListOf(index))
                reach = spans[index].second
            }
        }
        // A group reads newest send first, so the groups do too: the cluster holding the newest
        // send is the one at the top of the card.
        return out.sortedBy { it.minOrNull() ?: 0 }
    }

    /**
     * A date the group booked nothing for, carried through the same path as a booked one so a day
     * is built in one place and not two.
     */
    private fun emptyBooking(date: String): Booking =
        Booking(date, "", false, emptyList(), emptyList())

    /**
     * Two sends booking the same date are one day.
     *
     * **Training pools**, exactly as two sessions booked on one date inside a single payload
     * already pool -- SHARE-FORMAT gives a day one `w` array, so the log has already merged two
     * sessions into one before Coach sees it, and the asked side has to be read the same way. A
     * plan edited and re-sent for the same day is therefore one row whose Asked rows carry both
     * prescriptions: Coach knows both links went out and cannot know which one the client opened,
     * so it shows what was asked across them and picks no winner. An identical re-send never
     * reaches here -- [SentPlans.record] replaces a send whose payload hashes the same.
     *
     * **Meals do not pool**: two dishes at one dinner are two dishes, and a coach who booked both
     * wants to see both.
     *
     * A session name repeated across sends is said once. Inside one payload, two sessions of a
     * name are two sessions a coach booked twice and both are named; across sends it is one
     * session re-sent, and "Upper B · Upper B" would read as a mistake rather than as a fact.
     *
     * One booking merges to itself, unchanged, so a client sent one link a week reads byte for
     * byte as they always have.
     */
    fun merge(list: List<Booking>): Booking {
        val first = list.firstOrNull() ?: emptyBooking("")
        if (list.size < 2) return first
        val names = LinkedHashSet<String>()
        list.forEach { if (it.name.isNotEmpty()) names += it.name }
        return Booking(
            date = first.date,
            name = names.joinToString(" · "),
            workout = list.any { it.workout },
            exercises = pool(list.flatMap { it.exercises }),
            // Breakfast, lunch, dinner, snack, whichever link carried which -- the order a day is
            // eaten in, as one payload's own meals are already sorted. A slot Coach cannot read
            // sorts last rather than being dropped.
            meals = list.flatMap { it.meals }.sortedBy { if (it.slot < 0) 9 else it.slot }
        )
    }

    /**
     * The same lines grouped the other way: each prescribed lift across the sent weeks, its asked
     * and logged rows stacked by date. Same rules, same strings -- this is a regrouping of what
     * [compare] already decided, not a second opinion about it, and it still carries nothing across
     * weeks beyond putting the days under one heading.
     */
    private fun byLift(groups: List<Group>): List<LiftRows> {
        val byKey = LinkedHashMap<String, MutableList<LiftEntry>>()
        groups.forEach { group ->
            group.days.forEach { day ->
                (day.exercises + day.booked).forEach { ex ->
                    byKey.getOrPut(ex.key) { mutableListOf() }
                        .add(LiftEntry(day.key, dayMonth(day.key), spokenDayMonth(day.key), ex))
                }
            }
        }
        return byKey.map { (key, entries) ->
            val sorted = entries.sortedBy { it.key }
            // The heading is the lift, without the per-day clause: whether one day of it was logged
            // belongs to that day and not to the lift.
            LiftRows(key, sorted.first().exercise.lift, sorted)
        }
    }

    /**
     * Every sentence this card can produce, flattened, in the order a coach reads them. The
     * line-discipline tests run over this rather than over a screen, so a string that judges a
     * client fails a test the day it is written rather than the day someone notices it on screen.
     */
    fun lines(result: Result): List<String> {
        val out = mutableListOf<String>()
        result.groups.forEach { group ->
            // One head line per send, each describing its own send, above the days they were read
            // together on -- see [Group].
            group.sends.forEach { out += it.head }
            group.days.forEach { day ->
                out += day.text
                day.exercises.forEach { ex ->
                    out += ex.title
                    ex.sideLine?.let { out += it }
                    ex.countLine?.let { out += it }
                    ex.asked?.let { out += "${it.label} ${it.text}" }
                    ex.logged?.let { out += "${it.label} ${it.text}" }
                    // Under the pair, as it sits on screen: the substitution line says what the two
                    // rows above it are, and reads as nonsense above them.
                    ex.substitution?.let { out += it }
                }
                if (day.alsoLogged.isNotEmpty()) {
                    out += str(R.string.plan_log_also_logged)
                    day.alsoLogged.forEach { out += it.text }
                }
                // Meals last, under the training they sit beside, in the order a day is eaten.
                // Every sentence they can produce runs through here, so the line-discipline tests
                // cover them exactly as they cover a lift.
                if (day.meals.isNotEmpty()) {
                    out += str(R.string.plan_log_meals)
                    day.foodContext?.let { out += it }
                    day.meals.forEach { meal ->
                        out += meal.title
                        meal.logged?.let { out += it }
                    }
                }
            }
        }
        // The other way round. The same lines under a lift's heading rather than a day's, so the
        // second view is pinned by the same tests as the first rather than being the one place a
        // sentence could slip through.
        if (result.byLift.isNotEmpty()) {
            out += str(R.string.plan_log_by_lift)
            result.byLift.forEach { lift ->
                out += lift.title
                lift.entries.forEach { entry ->
                    out += entry.whenText
                    val ex = entry.exercise
                    if (ex.state != "logged") out += ex.title
                    ex.sideLine?.let { out += it }
                    ex.countLine?.let { out += it }
                    ex.asked?.let { out += "${it.label} ${it.text}" }
                    ex.logged?.let { out += "${it.label} ${it.text}" }
                    ex.substitution?.let { out += it }
                }
            }
        }
        if (out.isNotEmpty()) result.mealFooter?.let { out += it }
        if (out.isNotEmpty()) out += result.footer
        return out
    }

    /**
     * Every sentence a screen reader can be handed, in the order it is read -- [lines], said.
     *
     * Its own list rather than a widening of [lines], which is checked against
     * `plan-log-expected.json`, the fixture all three Coach builds share. This exists so the
     * line-discipline tests -- nothing here tells a coach what to do, nothing here aggregates a
     * client into a score -- run over what is announced as well as over what is drawn. An
     * accessibility label is a sentence a coach reads, and it is held to the same rule.
     */
    fun spokenLines(result: Result): List<String> {
        val out = mutableListOf<String>()
        result.groups.forEach { group ->
            group.sends.forEach { out += it.spokenHead }
            group.days.forEach { day ->
                out += day.spoken
                day.exercises.forEach { out += it.spoken }
                if (day.alsoLogged.isNotEmpty()) {
                    out += str(R.string.plan_log_also_logged)
                    day.alsoLogged.forEach { out += it.spoken }
                }
                if (day.meals.isNotEmpty()) {
                    out += str(R.string.plan_log_meals)
                    day.spokenFoodContext?.let { out += it }
                    day.meals.forEach { meal ->
                        out += meal.spokenTitle
                        meal.spokenLogged?.let { out += it }
                    }
                }
            }
        }
        if (result.byLift.isNotEmpty()) {
            out += str(R.string.plan_log_by_lift)
            result.byLift.forEach { lift ->
                out += lift.title
                lift.entries.forEach { entry ->
                    out += entry.spokenWhen
                    out += entry.exercise.spoken
                }
            }
        }
        if (out.isNotEmpty()) result.mealFooter?.let { out += it }
        if (out.isNotEmpty()) out += result.footer
        return out
    }
}
