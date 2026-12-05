package com.dugcanlift.coach

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Spanish table has every entry the English one has, and no other. Lint's MissingTranslation
 * is an error too (app/build.gradle.kts), but lint runs apart from the tests; this fails in
 * `testDebugUnitTest` as well, and also catches a Spanish entry left behind after its English one
 * was removed, and a counted entry whose Spanish lacks a form Spanish needs.
 */
class StringTablesTest {
    private val english = XmlWords.Table.read(XmlWords.file("values"))
    private val spanish = XmlWords.Table.read(XmlWords.file("values-es"))

    @Test fun everyEnglishStringHasSpanish() {
        assertEquals(english.strings.keys.sorted(), spanish.strings.keys.sorted())
    }

    @Test fun everyEnglishCountedStringHasSpanish() {
        assertEquals(english.plurals.keys.sorted(), spanish.plurals.keys.sorted())
    }

    @Test fun spanishCountedStringsHaveOneManyAndOther() {
        spanish.plurals.forEach { (name, forms) ->
            assertTrue("$name: ${forms.keys}", forms.keys.containsAll(listOf("one", "many", "other")))
        }
    }

    /** A placeholder Spanish drops or adds would throw, or print the wrong thing, on a Spanish screen. */
    @Test fun spanishKeepsEveryPlaceholder() {
        val placeholder = Regex("%(\\d+\\$)?[sdf]")
        fun of(text: String) = placeholder.findAll(text).map { it.value }.toSortedSet()
        english.strings.forEach { (name, text) ->
            assertEquals(name, of(text), of(spanish.strings.getValue(name)))
        }
        english.plurals.forEach { (name, forms) ->
            val wanted = of(forms.getValue("other"))
            spanish.plurals.getValue(name).forEach { (quantity, text) ->
                assertEquals("$name/$quantity", wanted, of(text))
            }
        }
    }
}
