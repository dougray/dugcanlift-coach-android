package com.dugcanlift.coach.data

import android.content.Context
import com.dugcanlift.kit.EffortScale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Connect's "Show effort as RIR" (spec item 27; LIFT superproject
 * `docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`), off by default.
 *
 * It changes **only what a screen says**: a client's logged sets read "@ RIR 2" where they read
 * "@ RPE 8", and a prescription or a Booked row "RIR 2" where it read "@8", through the kit's
 * [com.dugcanlift.kit.Effort]. What is stored, backed up and sent stays RPE -- no encoder, backup
 * or import reads this (`EffortDisplayTest` checks that), so a coach's setting and a client's never
 * change a number. A device preference, like [AppearanceStore], and not in the backup.
 *
 * A StateFlow so every screen showing effort recomposes the moment the setting changes.
 */
class EffortStore internal constructor(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("coach_settings", Context.MODE_PRIVATE)

    private val _scale = MutableStateFlow(EffortScale.fromId(prefs.getString(KEY, null)) ?: EffortScale.RPE)
    val scale: StateFlow<EffortScale> = _scale.asStateFlow()

    fun set(value: EffortScale) {
        prefs.edit().putString(KEY, value.id).apply()
        _scale.value = value
    }

    companion object {
        private const val KEY = "effort"

        /** Connect's footer under the toggle: Coach web's words. */
        const val FOOTER = "RIR is reps in reserve: how many more they could have done. Coach shows it as " +
            "10 − RPE and still saves and sends RPE, so you and your clients read the same log."

        @Volatile
        private var instance: EffortStore? = null

        fun get(context: Context): EffortStore =
            instance ?: synchronized(this) {
                instance ?: EffortStore(context).also { instance = it }
            }
    }
}
