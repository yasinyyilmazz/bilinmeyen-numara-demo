package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.model.Node
import com.bilinmeyennumara.engine.model.Timeout
import com.bilinmeyennumara.engine.model.WaitDuration

/** Akış ve zaman komutları: @git, @eger, @bolum_sonu, @son, @bekle, @duraklat, @gecikme (§7). */
internal class FlowCommands(private val ctx: ParseContext) {
    val handlers: Map<String, CommandHandler> =
        mapOf(
            "git" to { c -> ctx.idArg(c)?.let { ctx.add(Node.Goto(c.line, it)) } },
            "eger" to ::onIf,
            "bolum_sonu" to { c -> ctx.noArg(c) { ctx.add(Node.EndEpisode(c.line)) } },
            "son" to { c -> ctx.idArg(c)?.let { ctx.add(Node.EndSeason(c.line, it)) } },
            "bekle" to ::onWait,
            "duraklat" to ::onPause,
            "gecikme" to ::onTimeout,
        )

    private fun onIf(c: Command) {
        val m = ARROW.matchEntire(c.arg)
        if (m == null) {
            ctx.sink.error(c.line, "@eger sözdizimi: '@eger <koşul> -> <etiket>'")
            return
        }
        val (conditionText, target) = m.destructured
        ctx.condition(c.line, conditionText)?.let { ctx.add(Node.Branch(c.line, it, target)) }
    }

    private fun onWait(c: Command) {
        val m = WAIT.matchEntire(c.arg)
        if (m == null) {
            ctx.sink.error(c.line, "@bekle sözdizimi: '@bekle <süre|SS:DD> \"<bildirim>\"'")
            return
        }
        val (whenText, notification) = m.destructured
        if (notification.isBlank()) ctx.sink.error(c.line, "@bekle bildirim metni boş")
        if (notification.length > MAX_NOTIFICATION) ctx.sink.error(c.line, "bildirim metni $MAX_NOTIFICATION karakteri aşıyor")
        ctx.checkVisibleText(c.line, notification)
        val duration = waitDuration(c.line, whenText)
        if (duration != null) ctx.add(Node.Wait(c.line, duration, notification))
    }

    private fun waitDuration(line: Int, text: String): WaitDuration? {
        val clock = Syntax.clock(text)
        val seconds = Syntax.durationSeconds(text)
        return when {
            clock != null -> WaitDuration.ClockTime(clock.first, clock.second)
            seconds == null -> null.also { ctx.sink.error(line, "geçersiz süre ya da saat: '$text'") }
            seconds !in MIN_WAIT..MAX_WAIT -> null.also { ctx.sink.error(line, "@bekle süresi 30sn ile 4sa arasında olmalı") }
            else -> WaitDuration.Relative(seconds)
        }
    }

    private fun onPause(c: Command) {
        val seconds = Syntax.durationSeconds(c.arg)
        when {
            seconds == null -> ctx.sink.error(c.line, "geçersiz süre: '${c.arg}'")
            seconds !in 1..MAX_PAUSE -> ctx.sink.error(c.line, "@duraklat en fazla ${MAX_PAUSE}sn olabilir")
            else -> ctx.add(Node.Pause(c.line, seconds))
        }
    }

    private fun onTimeout(c: Command) {
        val m = ARROW.matchEntire(c.arg)
        val seconds = m?.destructured?.component1()?.trim()?.let(Syntax::durationSeconds)
        if (m == null || seconds == null || seconds <= 0) {
            ctx.sink.error(c.line, "@gecikme sözdizimi: '@gecikme <süre> -> <etiket>'")
            return
        }
        ctx.pendingTimeout = c.line to Timeout(seconds, m.destructured.component2())
    }

    private companion object {
        const val MAX_NOTIFICATION = 80
        const val MIN_WAIT = 30
        const val MAX_WAIT = 14_400
        const val MAX_PAUSE = 10
        val ARROW = Regex("(.+?)\\s*->\\s*([a-z0-9_]+)")
        val WAIT = Regex("(\\S+)\\s+\"(.*)\"")
    }
}
