package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.EffectKind
import com.bilinmeyennumara.engine.model.Node

/** Sahne, ses ve efekt komutları: @sahne, @telefon_ani, @muzik, @ses, @efekt (§7). */
internal class PresentationCommands(private val ctx: ParseContext) {
    val handlers: Map<String, CommandHandler> =
        mapOf(
            "sahne" to ::onScene,
            "telefon_ani" to { c -> ctx.idArg(c)?.let { ctx.add(Node.PhoneMoment(c.line, it)) } },
            "muzik" to ::onMusic,
            "ses" to { c -> ctx.idArg(c)?.let { ctx.add(Node.Sound(c.line, it)) } },
            "efekt" to ::onEffect,
        )

    private fun onScene(c: Command) {
        val parts = c.arg.split(WHITESPACE).filter { it.isNotEmpty() }
        val image = parts.firstOrNull()
        if (image == null || !Syntax.isId(image)) {
            ctx.sink.error(c.line, "@sahne için görsel kimliği gerekli")
            return
        }
        var music: String? = null
        var ambience: String? = null
        for (option in parts.drop(1)) {
            val key = option.substringBefore('=')
            val value = option.substringAfter('=', "")
            when {
                !Syntax.isId(value) -> ctx.sink.error(c.line, "geçersiz @sahne seçeneği: '$option'")
                key == "muzik" -> music = value
                key == "ortam" -> ambience = value
                else -> ctx.sink.error(c.line, "bilinmeyen @sahne seçeneği: '$key'")
            }
        }
        ctx.add(Node.Scene(c.line, image, music, ambience))
    }

    private fun onMusic(c: Command) {
        if (c.arg == "dur") {
            ctx.add(Node.Music(c.line, null))
        } else {
            ctx.idArg(c)?.let { ctx.add(Node.Music(c.line, it)) }
        }
    }

    private fun onEffect(c: Command) {
        val kind = EFFECTS[c.arg]
        if (kind == null) {
            ctx.sink.error(c.line, "bilinmeyen efekt: '${c.arg}' (geçerli: ${EFFECTS.keys.joinToString()})")
        } else {
            ctx.add(Node.VisualEffect(c.line, kind))
        }
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        val EFFECTS =
            mapOf(
                "titresim" to EffectKind.VIBRATION,
                "glitch" to EffectKind.GLITCH,
                "sallanti" to EffectKind.SHAKE,
                "isik_soner" to EffectKind.LIGHT_OFF,
                "isik_yanar" to EffectKind.LIGHT_ON,
            )
    }
}
