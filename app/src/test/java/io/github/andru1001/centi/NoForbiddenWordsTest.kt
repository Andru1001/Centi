package io.github.andru1001.centi

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** La app no usa las palabras "mazo", "carta(s)" ni "pata(s)" en textos visibles. */
class NoForbiddenWordsTest {
    private val bad = Regex("(?i)\\b(mazo|cartas?|patas?)\\b")

    private fun base(): File = File("src/main").takeIf { it.exists() } ?: File("app/src/main")

    @Test fun stringsXml() {
        val xml = File(base(), "res/values/strings.xml").readText()
        val found = Regex("<string[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL).findAll(xml)
            .map { it.groupValues[1] }.filter { bad.containsMatchIn(it) }.toList()
        assertTrue("strings.xml: $found", found.isEmpty())
    }

    @Test fun kotlinLiterals() {
        val lit = Regex("\"(?:[^\"\\\\]|\\\\.)*\"")
        val found = ArrayList<String>()
        base().resolve("java").walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { f ->
            f.readLines().forEachIndexed { i, line ->
                val t = line.trimStart()
                if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") || t.startsWith("import")) return@forEachIndexed
                lit.findAll(line).forEach { m ->
                    if (bad.containsMatchIn(m.value)) found.add("${f.name}:${i + 1}: ${m.value}")
                }
            }
        }
        assertTrue("Palabras prohibidas:\n" + found.joinToString("\n"), found.isEmpty())
    }
}
