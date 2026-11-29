package com.bilinmeyennumara.tools.storyc

/** Derleyicinin bildirdiği bir hata ya da uyarı. Biçim: `dosya:satır: hata: mesaj` (docs/senaryo-formati.md §8). */
data class Diagnostic(val file: String, val line: Int, val severity: Severity, val message: String) {
    enum class Severity(val label: String) {
        ERROR("hata"),
        WARNING("uyarı"),
    }

    override fun toString(): String = "$file:$line: ${severity.label}: $message"
}

/** Bir dosyanın derlemesi boyunca hata ve uyarıları toplar. */
class DiagnosticSink(private val file: String) {
    private val items = mutableListOf<Diagnostic>()

    val all: List<Diagnostic> get() = items
    val hasErrors: Boolean get() = items.any { it.severity == Diagnostic.Severity.ERROR }

    fun error(line: Int, message: String) {
        items += Diagnostic(file, line, Diagnostic.Severity.ERROR, message)
    }

    fun warning(line: Int, message: String) {
        items += Diagnostic(file, line, Diagnostic.Severity.WARNING, message)
    }
}
