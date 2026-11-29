package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Timeout

/** Bir dosyanın ayrıştırılması boyunca komut işleyicilerinin paylaştığı durum. */
internal class ParseContext(val sink: DiagnosticSink, val header: HeaderParser) {
    val nodes = mutableListOf<Node>()

    /** `@gecikme` sonrası bekleyen zaman aşımı: (satır, zaman aşımı). Bir sonraki seçim grubuna bağlanır. */
    var pendingTimeout: Pair<Int, Timeout>? = null

    fun add(node: Node) {
        nodes += node
    }

    /** Argüman geçerli bir kimlikse döner; değilse hata bildirir. */
    fun idArg(c: Command): String? {
        val valid = Syntax.isId(c.arg)
        if (!valid) sink.error(c.line, "@${c.name} için geçerli bir kimlik bekleniyor: '${c.arg}'")
        return c.arg.takeIf { valid }
    }

    fun noArg(c: Command, add: () -> Unit) {
        if (c.arg.isEmpty()) add() else sink.error(c.line, "@${c.name} argüman almaz")
    }

    /** `+n` / `-n` */
    fun signedArg(c: Command): Int? {
        val value = SIGNED.matchEntire(c.arg)?.value?.toInt()
        if (value == null) sink.error(c.line, "@${c.name} için +n ya da -n bekleniyor: '${c.arg}'")
        return value
    }

    fun condition(line: Int, text: String): Condition? = try {
        Syntax.condition(text)
    } catch (e: IllegalArgumentException) {
        sink.error(line, e.message ?: "koşul hatalı")
        null
    }

    /** Oyuncunun göreceği her metin için ortak kontrol. */
    fun checkVisibleText(line: Int, text: String) {
        if (Syntax.hasUnmaskedPhoneNumber(text)) sink.error(line, "maskesiz telefon numarası olabilir (10+ ardışık rakam)")
    }

    private companion object {
        val SIGNED = Regex("[+-]\\d+")
    }
}

/** Bir komut satırı: `@<name> <arg>`. */
internal class Command(val line: Int, val name: String, val arg: String)

internal typealias CommandHandler = (Command) -> Unit
