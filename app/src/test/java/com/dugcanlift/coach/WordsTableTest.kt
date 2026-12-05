package com.dugcanlift.coach

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [XmlWords], the reader plain JVM tests use, agrees with Android's own compiled resources for
 * every English entry. The English the plain tests pin is therefore exactly what a screen shows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WordsTableTest {
    @Test fun theTestReaderReadsEveryEntryAsAndroidDoes() {
        val resources = ApplicationProvider.getApplicationContext<Context>().resources
        val xml = XmlWords.Table.read(XmlWords.file("values"))
        R.string::class.java.fields.forEach { field ->
            val text = xml.strings[field.name] ?: return@forEach // app_name and the kit's own
            assertEquals(field.name, resources.getString(field.getInt(null)), text)
        }
        R.plurals::class.java.fields.forEach { field ->
            val forms = xml.plurals[field.name] ?: return@forEach
            listOf(1 to "one", 2 to "other").forEach { (count, quantity) ->
                val expected = forms[quantity] ?: forms.getValue("other")
                assertEquals("${field.name}/$quantity", resources.getQuantityText(field.getInt(null), count).toString(), expected)
            }
        }
    }
}
