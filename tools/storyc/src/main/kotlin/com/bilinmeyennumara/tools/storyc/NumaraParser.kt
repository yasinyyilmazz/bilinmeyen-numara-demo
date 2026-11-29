package com.bilinmeyennumara.tools.storyc

import com.bilinmeyennumara.engine.Engine
import com.bilinmeyennumara.engine.model.Attachment
import com.bilinmeyennumara.engine.model.ChoiceOption
import com.bilinmeyennumara.engine.model.CompiledEpisode
import com.bilinmeyennumara.engine.model.Effect
import com.bilinmeyennumara.engine.model.Features
import com.bilinmeyennumara.engine.model.Node

/**
 * Bir `.numara` dosyasının derleme sonucu. Hata varsa [episode] null'dır.
 * [labelLines]: etiketlerin kaynak satırları (JSON'a girmez; doğrulayıcının hata mesajları için).
 */
data class ParseResult(val episode: CompiledEpisode?, val diagnostics: List<Diagnostic>, val labelLines: Map<String, Int> = emptyMap()) {
    val hasErrors: Boolean get() = diagnostics.any { it.severity == Diagnostic.Severity.ERROR }
}

/**
 * `.numara` dosyasını [CompiledEpisode]'a çevirir (docs/senaryo-formati.md).
 *
 * Satır düzeyindeki kuralları uygular (başlık, sözdizimi, karakterler, ekler, süre sınırları,
 * maskesiz numara, ascii karakterler). Hikâyenin bütününe bakan kurallar (ulaşılamayan etiket,
 * kapanmayan bölüm, sezon sonları, bayraklar) doğrulayıcıdadır (C4).
 */
class NumaraParser(fileName: String) {
    private val sink = DiagnosticSink(fileName)
    private val header = HeaderParser(sink)
    private val ctx = ParseContext(sink, header)
    private val handlers: Map<String, CommandHandler> =
        FlowCommands(ctx).handlers + PresentationCommands(ctx).handlers + StateCommands(ctx).handlers
    private val labels = linkedMapOf(CompiledEpisode.ENTRY_LABEL to 0)
    private val labelLines = mutableMapOf<String, Int>()
    private var currentLabel = CompiledEpisode.ENTRY_LABEL
    private val choiceCounters = mutableMapOf<String, Int>()
    private val pendingOptions = mutableListOf<ChoiceOption>()
    private var pendingChoiceLine = 0
    private var inHeader = true

    fun parse(text: String): ParseResult {
        val lines = text.lines()
        lines.forEachIndexed { index, raw -> handleLine(index + 1, raw.trim()) }
        flushChoices()
        ctx.pendingTimeout?.let { (line, _) -> sink.error(line, "@gecikme'nin altında seçim grubu yok") }
        if (inHeader) endHeader(lines.size)
        return ParseResult(if (sink.hasErrors) null else buildEpisode(), sink.all, labelLines.toMap())
    }

    private fun handleLine(line: Int, text: String) {
        if (text.isEmpty() || text.startsWith("#")) return
        val isOption = text.startsWith("?")
        if (!isOption) flushChoices()
        val timeout = ctx.pendingTimeout
        if (timeout != null && !isOption) {
            sink.error(timeout.first, "@gecikme'nin hemen altında seçim grubu olmalı")
            ctx.pendingTimeout = null
        }
        if (text.startsWith("@")) {
            handleCommand(line, text)
            return
        }
        if (inHeader) endHeader(line)
        when {
            text.startsWith("==") -> handleLabel(line, text.removePrefix("==").trim())
            isOption -> handleOption(line, text)
            else -> handleMessage(line, text)
        }
    }

    private fun endHeader(line: Int) {
        inHeader = false
        header.finish(line)
    }

    private fun handleCommand(line: Int, text: String) {
        val name = text.drop(1).substringBefore(' ')
        val arg = text.drop(1).substringAfter(' ', "").trim()
        if (name in HeaderParser.COMMANDS) {
            if (inHeader) {
                header.handle(line, name, arg)
            } else {
                sink.error(line, "@$name başlık komutu; başlıktan (ilk mesaj, etiket ya da komuttan) önce yazılmalı")
            }
            return
        }
        if (inHeader) endHeader(line)
        val handler = handlers[name]
        if (handler == null) sink.error(line, "bilinmeyen komut: @$name") else handler(Command(line, name, arg))
    }

    private fun handleLabel(line: Int, name: String) {
        when {
            !Syntax.isId(name) -> sink.error(line, "geçersiz etiket adı: '$name' (küçük harf, rakam, alt çizgi)")

            name in labels -> sink.error(line, "etiket iki kez tanımlandı: $name")

            else -> {
                labels[name] = ctx.nodes.size
                labelLines[name] = line
                currentLabel = name
            }
        }
    }

    private fun handleMessage(line: Int, text: String) {
        val m = MESSAGE.matchEntire(text)
        if (m == null) {
            sink.error(line, "anlaşılamayan satır: '$text'")
            return
        }
        val (speaker, body) = m.destructured
        val character = header.characters.firstOrNull { it.name == speaker }
        if (character == null && speaker != HeaderParser.SPEAKER_PLAYER) {
            sink.error(line, "tanımsız karakter: $speaker (@karakter ile tanımlanmalı)")
            return
        }
        val attachmentMatch = ATTACHMENT.matchEntire(body)
        val content = attachmentMatch?.destructured?.component3() ?: body
        val attachment =
            attachmentMatch?.destructured?.let { (kind, id) ->
                if (kind == "foto") Attachment.Photo(id) else Attachment.Voice(id)
            }
        if (attachment is Attachment.Voice && content.isBlank()) sink.error(line, "sesli mesajın yazılı hâli yok")
        if (character?.asciiOnly == true && Syntax.hasTurkishLetter(content)) {
            sink.error(line, "$speaker 'ascii' olarak tanımlı; mesajında Türkçe karakter olamaz")
        }
        ctx.checkVisibleText(line, content)
        if (content.length > MAX_MESSAGE) sink.warning(line, "mesaj $MAX_MESSAGE karakteri aşıyor (${content.length})")
        ctx.add(Node.Message(line, speaker, content, attachment))
    }

    private fun handleOption(line: Int, text: String) {
        val m = OPTION.matchEntire(text)
        if (m == null) {
            sink.error(line, "seçenek sözdizimi hatalı; beklenen: '? metin -> hedef [etki] (eger koşul)'")
            return
        }
        val optionText = m.group("text")
        val target = m.group("target")
        val effectsText = m.group("effects")
        val conditionText = m.group("condition")
        if (optionText.length > MAX_OPTION) sink.error(line, "seçenek metni $MAX_OPTION karakteri aşıyor (${optionText.length})")
        ctx.checkVisibleText(line, optionText)
        val effects = EFFECT.findAll(effectsText).mapNotNull { parseEffect(line, it.groupValues[1].trim()) }.toList()
        val condition = conditionText.takeIf { it.isNotEmpty() }?.let { ctx.condition(line, it) }
        if (pendingOptions.isEmpty()) pendingChoiceLine = line
        pendingOptions += ChoiceOption(optionText, target, effects, condition)
    }

    private fun parseEffect(line: Int, text: String): Effect? {
        val trust = TRUST_EFFECT.matchEntire(text)
        val flag = FLAG_EFFECT.matchEntire(text)
        return when {
            trust != null -> Effect.TrustDelta(trust.destructured.component1().toInt())
            flag != null -> flag.destructured.let { (minus, name) -> Effect.SetFlag(name, value = minus.isEmpty()) }
            else -> null.also { sink.error(line, "bilinmeyen etki: '[$text]'") }
        }
    }

    private fun flushChoices() {
        if (pendingOptions.isEmpty()) return
        val count = (choiceCounters[currentLabel] ?: 0) + 1
        choiceCounters[currentLabel] = count
        val timeout = ctx.pendingTimeout?.second
        ctx.pendingTimeout = null
        ctx.add(Node.ChoiceGroup(pendingChoiceLine, "$currentLabel#$count", pendingOptions.toList(), timeout))
        pendingOptions.clear()
    }

    /** Sadece hata yokken çağrılır; o durumda HeaderParser.finish başlık alanlarının dolu olduğunu garanti etmiştir. */
    private fun buildEpisode(): CompiledEpisode = CompiledEpisode(
        formatVersion = Engine.STORY_FORMAT_VERSION,
        storyId = checkNotNull(header.storyId),
        season = checkNotNull(header.season),
        episode = checkNotNull(header.episode),
        title = checkNotNull(header.title),
        characters = header.characters.toList(),
        features = Features(battery = header.battery),
        nodes = ctx.nodes.toList(),
        labels = labels.toMap(),
    )

    private companion object {
        const val MAX_MESSAGE = 200
        const val MAX_OPTION = 40
        val MESSAGE = Regex("([^\\s:?@#=][^\\s:]*): (.*)")
        val ATTACHMENT = Regex("\\[(foto|ses) ([a-z0-9_]+)]\\s*(.*)")
        val OPTION =
            Regex(
                "\\?\\s+(?<text>.+?)\\s+->\\s+(?<target>[a-z0-9_]+)" +
                    "(?<effects>(?:\\s*\\[[^]]*])*)\\s*(?:\\(eger\\s+(?<condition>[^)]*)\\))?\\s*",
            )
        val EFFECT = Regex("\\[([^]]*)]")
        val TRUST_EFFECT = Regex("guven\\s+([+-]\\d+)")
        val FLAG_EFFECT = Regex("bayrak\\s+(-?)([a-z0-9_]+)")
    }
}

/** Adlandırılmış grubun değeri; grup eşleşmediyse boş metin. */
private fun MatchResult.group(name: String): String = groups[name]?.value.orEmpty()
