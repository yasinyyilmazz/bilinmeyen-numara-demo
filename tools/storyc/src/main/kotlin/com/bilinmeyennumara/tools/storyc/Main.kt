package com.bilinmeyennumara.tools.storyc

import java.io.File
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.PrintStream
import kotlin.system.exitProcess

/**
 * storyc — senaryo derleyicisi, doğrulayıcısı ve paketleyicisi.
 *
 * Kullanım: storyc [seçenekler] [kaynak=stories] [çıktı=build/stories]
 *   --harita <klasör>     dallanma haritalarını yaz (C5)
 *   --paketle <klasör>    yayın bölümlerini paketle, manifest.json yaz (C6)
 *   --varliklar <klasör>  paketlenecek görsel/ses dosyalarının kökü (varsayılan: assets-src)
 *   --varliksiz           eksik varlık dosyası hata değil uyarı olsun (sadece geliştirme)
 *   --oynat               yayın bölümlerini bütün yollarıyla otomatik oynat (D7): sonlar, gösterilmeyen satırlar, hatalar
 *
 * Gradle ile:
 *   ./gradlew :tools:storyc:run          derle ve doğrula
 *   ./gradlew :tools:storyc:haritalar    + dallanma haritaları → docs/haritalar/
 *   ./gradlew :tools:storyc:paketle      + paketler ve manifest → build/paketler/
 *   ./gradlew :tools:storyc:oynat        + otomatik oynatma (CI bunu çalıştırır)
 *
 * Hata varsa çıkış kodu 1'dir (CI'da derlemeyi durdurur).
 */
fun main(args: Array<String>) {
    // Windows konsolunda Türkçe karakterler bozulmasın.
    System.setOut(PrintStream(FileOutputStream(FileDescriptor.out), true, Charsets.UTF_8))
    System.setErr(PrintStream(FileOutputStream(FileDescriptor.err), true, Charsets.UTF_8))
    val options = CliOptions.parse(args.toList())
    if (!options.source.isDirectory) {
        System.err.println("storyc: kaynak klasör bulunamadı: ${options.source.path}")
        exitProcess(2)
    }
    val summary =
        StoryCompiler(
            options.source,
            options.output,
            mapsRoot = options.mapsRoot,
            packaging = options.packagesRoot?.let { PackagingOptions(it, options.assetsRoot, options.allowMissingAssets) },
        ).compileAll()
    summary.diagnostics.forEach { println(it) }
    val extras =
        listOfNotNull(
            options.mapsRoot?.let { "haritalar: ${it.path}" },
            summary.manifest?.let { m -> "paketler: ${m.stories.sumOf { it.episodes.size }} bölüm → ${options.packagesRoot?.path}" },
        )
    println(
        "storyc: ${summary.compiled} bölüm derlendi, ${summary.drafts} taslak denetlendi; " +
            "${summary.errorCount} hata, ${summary.warningCount} uyarı" + extras.joinToString("") { "; $it" },
    )
    val explorations = if (options.explore) StoryExplorer.exploreAll(summary.published) else emptyList()
    explorations.forEach { exploration ->
        exploration.diagnostics.forEach { println(it) }
        println(exploration.summary())
    }
    val playErrors = explorations.sumOf { e -> e.diagnostics.count { it.severity == Diagnostic.Severity.ERROR } }
    if (summary.errorCount + playErrors > 0) exitProcess(1)
}

/** Komut satırı seçenekleri. */
data class CliOptions(
    val source: File,
    val output: File,
    val mapsRoot: File? = null,
    val packagesRoot: File? = null,
    val assetsRoot: File = File("assets-src"),
    val allowMissingAssets: Boolean = false,
    val explore: Boolean = false,
) {
    companion object {
        private val WITH_VALUE = setOf("--harita", "--paketle", "--varliklar")
        private val FLAGS = setOf("--varliksiz", "--oynat")

        fun parse(args: List<String>): CliOptions {
            val values = mutableMapOf<String, String>()
            val positional = mutableListOf<String>()
            var i = 0
            while (i < args.size) {
                val arg = args[i]
                when (arg) {
                    in WITH_VALUE -> values[arg] = args.getOrElse(++i) { throw IllegalArgumentException("$arg için klasör gerekli") }
                    in FLAGS -> values[arg] = "evet"
                    else -> positional += arg
                }
                i++
            }
            return CliOptions(
                source = File(positional.getOrElse(0) { "stories" }),
                output = File(positional.getOrElse(1) { "build/stories" }),
                mapsRoot = values["--harita"]?.let(::File),
                packagesRoot = values["--paketle"]?.let(::File),
                assetsRoot = File(values["--varliklar"] ?: "assets-src"),
                allowMissingAssets = "--varliksiz" in values,
                explore = "--oynat" in values,
            )
        }
    }
}
