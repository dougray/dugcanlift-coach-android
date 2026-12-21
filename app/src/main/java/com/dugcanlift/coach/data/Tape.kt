package com.dugcanlift.coach.data

import com.dugcanlift.coach.KitWords
import com.dugcanlift.kit.TapeSite
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A client's tape measurements: a day's `tape` in the store and the backup (BACKUP-FORMAT "The
 * Coach backup's tape"), and the lines of the client page's card. The wire's `tm` is read by the
 * kit (`ShareDay.tape`); the thirteen sites, their order, words and names are the kit's
 * [TapeSite]. Spec: LIFT superproject
 * `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`, item 25. A port of
 * Coach web's `coach/tape.js`.
 *
 * **Inches always**, as sent: the store and the backup hold what the wire said, and a kilogram
 * reader sees centimeters at the point of display and nowhere else -- the rule weights follow.
 *
 * **Shown, never graded**: no color, no arrow, no "lost", no roster column.
 */
object Tape {

    /**
     * A backup day's `tape`, read as leniently as the kit reads the wire: not an object is none; a
     * name this build does not know, or a value that is not a finite number above 0, drops only
     * itself. In site order.
     */
    fun fromJson(raw: Any?): Map<TapeSite, Double> {
        val json = raw as? JSONObject ?: return emptyMap()
        val out = LinkedHashMap<TapeSite, Double>()
        TapeSite.entries.forEach { site ->
            val v = json.opt(site.backupName)
            if (v is Number) {
                val inches = v.toDouble()
                if (isReading(inches)) out[site] = inches
            }
        }
        return out
    }

    /** The backup names to inches, in site order; null when there is nothing, never `{}`. */
    fun toJson(tape: Map<TapeSite, Double>): JSONObject? {
        val json = JSONObject()
        TapeSite.entries.forEach { site -> tape[site]?.takeIf(::isReading)?.let { json.put(site.backupName, it) } }
        return json.takeIf { it.length() > 0 }
    }

    /** What the kit's reader keeps from `tm`, stored as sent. */
    fun fromWire(tape: Map<TapeSite, Double>?): Map<TapeSite, Double> =
        TapeSite.entries.mapNotNull { site -> tape?.get(site)?.takeIf(::isReading)?.let { site to it } }.toMap()

    /** "32.5 in" for a pound reader; "82.6 cm", one decimal, trimmed, for a kilogram one. */
    fun valueText(inches: Double, unit: String): String =
        if (unit == "kg") "${rounded(TapeSite.centimeters(inches), 1)} cm" else "${rounded(inches, 2)} in"

    /**
     * The card: one line per site measured, in site order. "Waist 32.5 in · Nov 28", and when an
     * earlier reading is in the log, the earliest beside it: "Waist 32.5 in · Nov 28 (33.5 in ·
     * Oct 3)". Nothing says which way it went. Empty when no day has tape, and then there is no card.
     *
     * @param unit the client's display unit: "lb" reads inches, "kg" centimeters
     * @param dateText a day key as the reader writes a short date
     */
    fun lines(days: List<TrainingDay>, unit: String, dateText: (String) -> String): List<String> {
        val sorted = days.filter { it.tape.isNotEmpty() }.sortedBy { it.dayKey }
        return TapeSite.entries.mapNotNull { site ->
            val readings = sorted.filter { it.tape[site] != null }
            val latest = readings.lastOrNull() ?: return@mapNotNull null
            val line = "${KitWords.tapeSite(site)} ${valueText(latest.tape.getValue(site), unit)} · ${dateText(latest.dayKey)}"
            if (readings.size < 2) line
            else readings.first().let { first -> "$line (${valueText(first.tape.getValue(site), unit)} · ${dateText(first.dayKey)})" }
        }
    }

    private fun isReading(v: Double) = v.isFinite() && v > 0

    /** At most [places] decimals, half away from zero on the shortest decimal string, trailing zeros dropped. */
    private fun rounded(value: Double, places: Int): String =
        BigDecimal.valueOf(value).setScale(places, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}
