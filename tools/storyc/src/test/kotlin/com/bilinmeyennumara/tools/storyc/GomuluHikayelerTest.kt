package com.bilinmeyennumara.tools.storyc

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** stories/ yayın bölümlerinin uygulamaya gömülü kopyası güncel mi (I2; `./gradlew :tools:storyc:gomuluHikayeler`). */
class GomuluHikayelerTest {
    private val output: File = Files.createTempDirectory("gomulu").toFile()

    @AfterTest
    fun cleanUp() {
        output.deleteRecursively()
    }

    @Test
    fun bundledStoriesAreUpToDate() {
        val summary = StoryCompiler(repoFile("stories"), output, registryFile = repoFile("docs/varliklar.md")).compileAll()
        assertEquals(emptyList(), summary.diagnostics.filter { it.severity == Diagnostic.Severity.ERROR })
        val produced = output.walkTopDown().filter { it.isFile }.toList()
        assertTrue(produced.isNotEmpty(), "stories/ altında yayın bölümü olmalı")
        produced.forEach { file ->
            val relative = file.relativeTo(output).invariantSeparatorsPath
            val bundled = repoFile("composeApp/src/commonMain/composeResources/files/hikayeler/$relative")
            assertTrue(bundled.isFile, "$relative uygulamada yok: ./gradlew :tools:storyc:gomuluHikayeler")
            assertEquals(
                file.readText(Charsets.UTF_8),
                bundled.readText(Charsets.UTF_8),
                "$relative uygulamadaki kopya eski: ./gradlew :tools:storyc:gomuluHikayeler",
            )
        }
    }
}
