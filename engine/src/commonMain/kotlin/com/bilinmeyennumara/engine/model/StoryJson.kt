package com.bilinmeyennumara.engine.model

import com.bilinmeyennumara.engine.Engine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Derlenmiş bölümlerin JSON biçimi. Derleyici (storyc) ve motor aynı ayarları kullanır. */
object StoryJson {
    val json: Json =
        Json {
            classDiscriminator = "type"
            encodeDefaults = false
            // Bilinmeyen alan bir format uyuşmazlığıdır; sessizce yok sayılmaz.
            ignoreUnknownKeys = false
            prettyPrint = false
        }

    fun encode(episode: CompiledEpisode): String = json.encodeToString(CompiledEpisode.serializer(), episode)

    /**
     * Bölümü çözer. Format sürümü uygulamanınkiyle aynı değilse [UnsupportedStoryFormatException] fırlatır:
     * eski bir uygulama yeni formatta bir bölümü yanlış oynatmamalı (yeni sezon güncellemesi gerektirir).
     */
    fun decode(text: String): CompiledEpisode {
        val episode =
            try {
                json.decodeFromString(CompiledEpisode.serializer(), text)
            } catch (e: SerializationException) {
                throw InvalidStoryException("Bölüm JSON'u çözülemedi: ${e.message}", e)
            }
        if (episode.formatVersion != Engine.STORY_FORMAT_VERSION) {
            throw UnsupportedStoryFormatException(episode.formatVersion, Engine.STORY_FORMAT_VERSION)
        }
        return episode
    }

    fun encodeIndex(index: StoryIndex): String = json.encodeToString(StoryIndex.serializer(), index)

    /** Hikâye dizinini çözer; format sürümü uygulamanınkiyle aynı değilse [UnsupportedStoryFormatException] fırlatır. */
    fun decodeIndex(text: String): StoryIndex {
        val index =
            try {
                json.decodeFromString(StoryIndex.serializer(), text)
            } catch (e: SerializationException) {
                throw InvalidStoryException("Hikâye dizini JSON'u çözülemedi: ${e.message}", e)
            }
        if (index.formatVersion != Engine.STORY_FORMAT_VERSION) {
            throw UnsupportedStoryFormatException(index.formatVersion, Engine.STORY_FORMAT_VERSION)
        }
        return index
    }

    fun encodeManifest(manifest: ContentManifest): String = json.encodeToString(ContentManifest.serializer(), manifest)

    /** Manifesti çözer; manifest sürümü bilinmiyorsa [UnsupportedStoryFormatException] fırlatır. */
    fun decodeManifest(text: String): ContentManifest {
        val manifest =
            try {
                json.decodeFromString(ContentManifest.serializer(), text)
            } catch (e: SerializationException) {
                throw InvalidStoryException("Manifest JSON'u çözülemedi: ${e.message}", e)
            }
        if (manifest.manifestVersion != ContentManifest.CURRENT_VERSION) {
            throw UnsupportedStoryFormatException(manifest.manifestVersion, ContentManifest.CURRENT_VERSION)
        }
        return manifest
    }
}

class UnsupportedStoryFormatException(val found: Int, val supported: Int) :
    IllegalStateException("Bölüm format sürümü $found, uygulama $supported destekliyor")

class InvalidStoryException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)
