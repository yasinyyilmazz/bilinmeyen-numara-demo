package com.bilinmeyennumara.tools.storyc

import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/** Testlerde kullanılan geçerli başlık (5 satır; gövde 6. satırdan başlar). */
const val HEADER = "@hikaye ornek\n@sezon 1\n@bolum 1\n@baslik Test\n@karakter Selin sahip\n"

fun parse(body: String, header: String = HEADER): ParseResult = NumaraParser("t.numara").parse(header + body.trimIndent())

/** Hatasız derlenmeli; aksi hâlde hataları gösterir. */
fun parseOk(body: String, header: String = HEADER): ParseResult {
    val result = parse(body, header)
    if (result.hasErrors) fail("Beklenmeyen hatalar:\n" + result.diagnostics.joinToString("\n"))
    return result
}

/** En az bir hata, verilen satırda ve mesajında [fragment] geçmeli. */
fun assertError(result: ParseResult, line: Int, fragment: String) {
    val errors = result.diagnostics.filter { it.severity == Diagnostic.Severity.ERROR }
    assertTrue(
        errors.any { it.line == line && it.message.contains(fragment) },
        "Satır $line'da '$fragment' hatası bekleniyordu. Bulunanlar:\n" + result.diagnostics.joinToString("\n"),
    )
    assertEquals(null, result.episode, "Hata varken bölüm üretilmemeli")
}

fun repoFile(path: String): File = File(System.getProperty("repoRoot") ?: "../..", path)
