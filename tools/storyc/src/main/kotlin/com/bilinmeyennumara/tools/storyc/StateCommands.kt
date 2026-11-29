package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Node

/** Oyun durumu ve hikâyeye özel komutlar: @bayrak, @guven, @sarj, @delil, @galeri (§7). */
internal class StateCommands(private val ctx: ParseContext) {
    val handlers: Map<String, CommandHandler> =
        mapOf(
            "bayrak" to ::onFlag,
            "guven" to { c -> ctx.signedArg(c)?.let { ctx.add(Node.TrustChange(c.line, it)) } },
            "sarj" to ::onBattery,
            "delil" to ::onEvidence,
            "galeri" to ::onGallery,
        )

    private fun onFlag(c: Command) {
        val m = FLAG.matchEntire(c.arg)
        if (m == null) {
            ctx.sink.error(c.line, "@bayrak sözdizimi: '@bayrak ad' ya da '@bayrak -ad'")
            return
        }
        val (minus, name) = m.destructured
        ctx.add(Node.SetFlag(c.line, name, value = minus.isEmpty()))
    }

    private fun onBattery(c: Command) {
        if (ctx.header.battery == null) {
            ctx.sink.error(c.line, "@sarj kullanılıyor ama başlıkta '@ozellik sarj' yok")
            return
        }
        ctx.signedArg(c)?.let { ctx.add(Node.BatteryChange(c.line, it)) }
    }

    private fun onEvidence(c: Command) {
        val m = EVIDENCE.matchEntire(c.arg)
        if (m == null) {
            ctx.sink.error(c.line, "@delil sözdizimi: '@delil <foto> ipucu=<bölge> -> <etiket>'")
            return
        }
        val (photo, region, target) = m.destructured
        ctx.add(Node.Evidence(c.line, photo, region, target))
    }

    private fun onGallery(c: Command) {
        val parts = c.arg.split(WHITESPACE)
        if (parts.size != 2 || parts.any { !Syntax.isId(it) }) {
            ctx.sink.error(c.line, "@galeri sözdizimi: '@galeri <öğe> <durum>'")
            return
        }
        val (item, state) = parts
        ctx.add(Node.GalleryChange(c.line, item, state))
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        val FLAG = Regex("(-?)([a-z0-9_]+)")
        val EVIDENCE = Regex("([a-z0-9_]+)\\s+ipucu=([a-z0-9_]+)\\s*->\\s*([a-z0-9_]+)")
    }
}
