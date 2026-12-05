package com.dugcanlift.coach

import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * [Words] for a JVM test that has no Android application: the English table,
 * `src/main/res/values/strings.xml`, read the way Android's resource compiler reads it. Found through
 * [java.util.ServiceLoader] (`META-INF/services/com.dugcanlift.coach.Words` in the test resources),
 * so a plain unit test of a sentence-building object needs no setup and pins the same English the
 * screen shows. `WordsTableTest` checks this reader against Robolectric's real resources for every
 * entry, so the two cannot quietly disagree.
 */
class XmlWords : Words {
    private val table: Table by lazy { Table.read(file("values")) }

    override fun text(id: Int, vararg args: Any): String {
        val raw = table.strings[nameOf(id, stringIds)] ?: error("No string for id $id")
        return if (args.isEmpty()) raw else String.format(Locale.US, raw, *args)
    }

    override fun plural(id: Int, count: Int, vararg args: Any): String {
        val forms = table.plurals[nameOf(id, pluralIds)] ?: error("No plurals for id $id")
        val raw = (if (count == 1) forms["one"] else null) ?: forms.getValue("other")
        return String.format(Locale.US, raw, *args)
    }

    class Table(val strings: Map<String, String>, val plurals: Map<String, Map<String, String>>) {
        companion object {
            fun read(file: File): Table {
                val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
                    .newDocumentBuilder().parse(file)
                val strings = LinkedHashMap<String, String>()
                val plurals = LinkedHashMap<String, Map<String, String>>()
                val stringNodes = doc.getElementsByTagName("string")
                for (i in 0 until stringNodes.length) {
                    val e = stringNodes.item(i) as Element
                    strings[e.getAttribute("name")] = unescape(e.textContent)
                }
                val pluralNodes = doc.getElementsByTagName("plurals")
                for (i in 0 until pluralNodes.length) {
                    val e = pluralNodes.item(i) as Element
                    val items = e.getElementsByTagName("item")
                    val forms = LinkedHashMap<String, String>()
                    for (j in 0 until items.length) {
                        val item = items.item(j) as Element
                        forms[item.getAttribute("quantity")] = unescape(item.textContent)
                    }
                    plurals[e.getAttribute("name")] = forms
                }
                return Table(strings, plurals)
            }

            /**
             * aapt2's rules: outside double quotes, runs of whitespace are one space and the ends
             * are trimmed; inside them whitespace is kept and the quotes themselves dropped; a
             * backslash escapes the next character (`\n`, `\t`, `\'`, `\"`, `\@`, `\?`, `\\`,
             * `\uXXXX`).
             */
            fun unescape(source: String): String {
                val out = StringBuilder()
                var quoted = false
                var i = 0
                var pendingSpace = false
                while (i < source.length) {
                    val c = source[i]
                    when {
                        c == '\\' && i + 1 < source.length -> {
                            if (pendingSpace) { out.append(' '); pendingSpace = false }
                            val n = source[i + 1]
                            when (n) {
                                'n' -> out.append('\n')
                                't' -> out.append('\t')
                                'u' -> {
                                    out.append(source.substring(i + 2, i + 6).toInt(16).toChar())
                                    i += 4
                                }
                                else -> out.append(n)
                            }
                            i += 2
                            continue
                        }
                        c == '"' -> quoted = !quoted
                        !quoted && c.isWhitespace() -> pendingSpace = out.isNotEmpty()
                        else -> {
                            if (pendingSpace) { out.append(' '); pendingSpace = false }
                            out.append(c)
                        }
                    }
                    i++
                }
                return out.toString()
            }
        }
    }

    companion object {
        /** `src/main/res/<dir>/strings.xml`, from the module directory Gradle runs tests in. */
        fun file(dir: String): File =
            listOf(File("src/main/res/$dir/strings.xml"), File("app/src/main/res/$dir/strings.xml"))
                .firstOrNull { it.exists() } ?: error("Can't find res/$dir/strings.xml")

        private val stringIds: Map<Int, String> by lazy { ids(R.string::class.java) }
        private val pluralIds: Map<Int, String> by lazy { ids(R.plurals::class.java) }

        private fun ids(type: Class<*>): Map<Int, String> =
            type.fields.associate { it.getInt(null) to it.name }

        private fun nameOf(id: Int, ids: Map<Int, String>): String = ids[id] ?: error("Unknown id $id")
    }
}
