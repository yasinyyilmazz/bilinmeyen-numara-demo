package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.StoryJson
import java.io.File
import java.util.zip.ZipFile
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PackagerTest {
    private val temp = createTempDirectory("storyc-pack").toFile()
    private val assets = File(temp, "assets")

    @AfterTest
    fun cleanUp() {
        temp.deleteRecursively()
    }

    private fun asset(path: String, content: String = path) {
        File(assets, path).apply { parentFile.mkdirs() }.writeText(content)
    }

    private val body = "@sahne a muzik=tema\nSelin: [ses v] dinle\n@delil a ipucu=r -> z\n@git z\n== z\n@bolum_sonu"

    private fun compiled(draft: Boolean = false, storyBody: String = body): CompiledFile {
        val header = "@hikaye gece\n@sezon 1\n@bolum 1\n@baslik Başlık\n@karakter Selin sahip\n"
        val parsed = parseOk(storyBody, header)
        return CompiledFile(if (draft) "gece/s1/b01-taslak.numara" else "gece/s1/b01.numara", parsed.episode!!, draft)
    }

    private fun withAllAssets() {
        asset("gece/gorsel/a.webp")
        asset("gece/ses/v.ogg")
        asset("_ortak/muzik/tema.ogg")
    }

    private fun errors(result: PackResult) = result.diagnostics.filter { it.severity == Diagnostic.Severity.ERROR }

    @Test
    fun packageContainsEpisodeAndItsAssets() {
        withAllAssets()
        val out = File(temp, "out")
        val file = compiled()
        val result = Packager(assets).pack(listOf(file), out)
        assertEquals(emptyList(), errors(result))
        val entry = result.manifest!!.stories.single().episodes.single()
        assertEquals("gece/s1/b01.zip", entry.file)
        assertEquals(3, entry.assetCount)
        ZipFile(File(out, entry.file)).use { zip ->
            assertEquals(
                listOf("bolum.json", "varliklar/gorsel/a.webp", "varliklar/muzik/tema.ogg", "varliklar/ses/v.ogg"),
                zip.entries().toList().map { it.name },
            )
            val json = zip.getInputStream(zip.getEntry("bolum.json")).readBytes().toString(Charsets.UTF_8)
            assertEquals(file.episode, StoryJson.decode(json))
        }
    }

    @Test
    fun manifestRecordsSizeAndHashAndIsWritten() {
        withAllAssets()
        val out = File(temp, "out")
        val manifest = Packager(assets).pack(listOf(compiled()), out).manifest!!
        val entry = manifest.stories.single().episodes.single()
        val bytes = File(out, entry.file).readBytes()
        assertEquals(bytes.size.toLong(), entry.size)
        assertEquals(Packager.sha256(bytes), entry.sha256)
        assertEquals(manifest, StoryJson.decodeManifest(File(out, Packager.MANIFEST_NAME).readText()))
    }

    @Test
    fun verifyDetectsTampering() {
        withAllAssets()
        val out = File(temp, "out")
        val entry = Packager(assets).pack(listOf(compiled()), out).manifest!!.stories.single().episodes.single()
        val bytes = File(out, entry.file).readBytes()
        assertTrue(Packager.verify(bytes, entry))
        val tampered = bytes.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }
        assertFalse(Packager.verify(tampered, entry))
        assertFalse(Packager.verify(bytes.copyOf(bytes.size - 1), entry))
    }

    @Test
    fun sha256MatchesKnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Packager.sha256("abc".toByteArray()))
    }

    @Test
    fun packagesAreByteForByteReproducible() {
        withAllAssets()
        val first = Packager(assets).pack(listOf(compiled()), File(temp, "out1")).manifest!!
        Thread.sleep(1100) // farklı bir saniyede üretilse bile aynı olmalı
        val second = Packager(assets).pack(listOf(compiled()), File(temp, "out2")).manifest!!
        assertEquals(first, second)
    }

    @Test
    fun missingAssetIsAnErrorUnlessAllowed() {
        asset("gece/gorsel/a.webp")
        val strict = Packager(assets).pack(listOf(compiled()), File(temp, "strict"))
        assertNull(strict.manifest)
        assertTrue(errors(strict).any { it.message.contains("varlık dosyası bulunamadı: ses 'v'") })
        assertFalse(File(temp, "strict/manifest.json").exists())

        val lenient = Packager(assets, allowMissingAssets = true).pack(listOf(compiled()), File(temp, "lenient"))
        assertEquals(emptyList(), errors(lenient))
        assertEquals(1, lenient.manifest!!.stories.single().episodes.single().assetCount)
        assertTrue(lenient.diagnostics.any { it.message.contains("paket onsuz üretildi") })
    }

    @Test
    fun ambiguousAssetIsAnError() {
        withAllAssets()
        asset("gece/gorsel/a.png")
        val result = Packager(assets).pack(listOf(compiled()), File(temp, "out"))
        assertTrue(errors(result).any { it.message.contains("birden fazla dosya") })
    }

    @Test
    fun draftsAreNotPackaged() {
        withAllAssets()
        val manifest = Packager(assets).pack(listOf(compiled(draft = true)), File(temp, "out")).manifest!!
        assertEquals(emptyList(), manifest.stories)
    }

    @Test
    fun compilerPackagesPublishedEpisodes() {
        withAllAssets()
        val source = File(temp, "stories")
        File(source, "gece/s1").mkdirs()
        val header = "@hikaye gece\n@sezon 1\n@bolum 1\n@baslik Başlık\n@karakter Selin sahip\n"
        File(source, "gece/s1/b01.numara").writeText(header + body, Charsets.UTF_8)
        val summary =
            StoryCompiler(
                source,
                File(temp, "json"),
                registryFile = null,
                packaging = PackagingOptions(File(temp, "paketler"), assets),
            ).compileAll()
        assertNotNull(summary.manifest)
        assertTrue(File(temp, "paketler/gece/s1/b01.zip").isFile)
        assertTrue(File(temp, "paketler/manifest.json").isFile)
    }

    @Test
    fun cliPackagingFlags() {
        val options = CliOptions.parse(listOf("--paketle", "p", "--varliklar", "v", "--varliksiz", "s"))
        assertEquals(File("p"), options.packagesRoot)
        assertEquals(File("v"), options.assetsRoot)
        assertTrue(options.allowMissingAssets)
        assertEquals(File("s"), options.source)
        assertEquals(File("assets-src"), CliOptions.parse(emptyList()).assetsRoot)
    }
}
