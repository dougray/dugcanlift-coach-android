package com.dugcanlift.coach

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.ServiceLoader

/**
 * Where a sentence built outside composition gets its words.
 *
 * Coach's words live in `res/values/strings.xml` (English) and `res/values-es/strings.xml`
 * (Spanish). A composable reads them with `stringResource`; a plain Kotlin object -- [PlanLog],
 * `ClientRemoval`, `imbalanceLines`, the Roster label -- has no [Context], and the rules those
 * objects hold are exactly the ones their JVM tests pin in English. So they read through this seam:
 * [str] and [plural] look the words up in whatever [Words] is installed.
 *
 * - **On a device** [CoachApp] installs [ResourceWords] over the application context, so the
 *   words follow the app's language (the phone's, or Coach's own per-app language).
 * - **In a JVM test** with no application, the test sources provide one through
 *   [ServiceLoader] (`META-INF/services/com.dugcanlift.coach.Words`), which reads the same
 *   `values/strings.xml`. The English the tests pin is therefore the English on screen, from one
 *   file, and never a second copy written into code.
 */
interface Words {
    fun text(@StringRes id: Int, vararg args: Any): String
    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String

    companion object {
        @Volatile private var installed: Words? = null

        fun install(words: Words) {
            installed = words
        }

        val current: Words
            get() = installed ?: fallback

        private val fallback: Words by lazy {
            ServiceLoader.load(Words::class.java).firstOrNull()
                ?: error("No Words installed: CoachApp.onCreate installs them")
        }
    }
}

/** The app's own string table, read live so a language change is picked up on the next read. */
class ResourceWords(private val context: Context) : Words {
    override fun text(id: Int, vararg args: Any): String =
        if (args.isEmpty()) context.resources.getString(id) else context.resources.getString(id, *args)

    override fun plural(id: Int, count: Int, vararg args: Any): String =
        context.resources.getQuantityString(id, count, *args)
}

/** A string from the table, outside composition. */
fun str(@StringRes id: Int, vararg args: Any): String = Words.current.text(id, *args)

/**
 * A counted string from the table, outside composition. With no [args] the count itself is the
 * one argument, which is what nearly every `<plurals>` entry here takes.
 */
fun plural(@PluralsRes id: Int, count: Int, vararg args: Any): String =
    if (args.isEmpty()) Words.current.plural(id, count, count) else Words.current.plural(id, count, *args)
