package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.BatteryFeature
import com.bilinmeyennumara.engine.model.CharacterDef

/** Dosya başlığı: @hikaye, @sezon, @bolum, @baslik, @karakter, @ozellik (docs/senaryo-formati.md §2). */
internal class HeaderParser(private val sink: DiagnosticSink) {
    var storyId: String? = null
        private set
    var season: Int? = null
        private set
    var episode: Int? = null
        private set
    var title: String? = null
        private set
    val characters = mutableListOf<CharacterDef>()
    var battery: BatteryFeature? = null
        private set

    fun handle(line: Int, cmd: String, arg: String) {
        when (cmd) {
            "hikaye" -> if (Syntax.isId(arg)) storyId = arg else sink.error(line, "geçersiz hikâye kimliği: '$arg'")
            "sezon" -> season = positiveInt(line, cmd, arg)
            "bolum" -> episode = positiveInt(line, cmd, arg)
            "baslik" -> if (arg.isNotBlank()) title = arg else sink.error(line, "@baslik boş")
            "karakter" -> character(line, arg)
            else -> feature(line, arg)
        }
    }

    /** Başlık bittiğinde (ilk mesaj, etiket ya da komutta) zorunlu alanları kontrol eder. */
    fun finish(line: Int) {
        if (storyId == null) sink.error(line, "@hikaye eksik")
        if (season == null) sink.error(line, "@sezon eksik")
        if (episode == null) sink.error(line, "@bolum eksik")
        if (title == null) sink.error(line, "@baslik eksik")
        if (characters.isEmpty()) sink.error(line, "en az bir @karakter gerekli")
        val owners = characters.count { it.owner }
        if (characters.isNotEmpty() && owners != 1) sink.error(line, "tam olarak bir karakter 'sahip' olmalı (şu an $owners)")
    }

    private fun positiveInt(line: Int, cmd: String, arg: String): Int? {
        val n = arg.toIntOrNull()?.takeIf { it >= 1 }
        if (n == null) sink.error(line, "@$cmd 1 ya da daha büyük bir sayı olmalı: '$arg'")
        return n
    }

    private fun character(line: Int, arg: String) {
        val parts = arg.split(WHITESPACE).filter { it.isNotEmpty() }
        val name = parts.firstOrNull()
        val flags = parts.drop(1)
        when {
            name == null || name.contains(':') -> sink.error(line, "@karakter adı geçersiz: '$arg'")
            name == SPEAKER_PLAYER -> sink.error(line, "'$SPEAKER_PLAYER' ayrılmış bir addır; @karakter ile tanımlanmaz")
            characters.any { it.name == name } -> sink.error(line, "karakter iki kez tanımlandı: $name")
            flags.any { it !in CHARACTER_FLAGS } -> sink.error(line, "bilinmeyen karakter özelliği: '$arg'")
            else -> characters += CharacterDef(name, owner = "sahip" in flags, asciiOnly = "ascii" in flags)
        }
    }

    private fun feature(line: Int, arg: String) {
        val m = BATTERY.matchEntire(arg)
        if (m == null) {
            sink.error(line, "bilinmeyen özellik: '$arg'")
            return
        }
        val (startText) = m.destructured
        val start = startText.takeIf { it.isNotEmpty() }?.toInt()
        if (start != null && start !in 0..MAX_BATTERY) sink.error(line, "şarj başlangıcı 0–100 olmalı: $start")
        battery = BatteryFeature(start)
    }

    companion object {
        const val SPEAKER_PLAYER = "Sen"
        val COMMANDS = setOf("hikaye", "sezon", "bolum", "baslik", "karakter", "ozellik")
        private const val MAX_BATTERY = 100
        private val CHARACTER_FLAGS = setOf("sahip", "ascii")
        private val BATTERY = Regex("sarj(?:\\s+baslangic=(\\d+))?")
        private val WHITESPACE = Regex("\\s+")
    }
}
