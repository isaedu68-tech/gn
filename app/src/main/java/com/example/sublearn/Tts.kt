package com.example.sublearn

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Đọc văn bản bằng giọng máy (Text-to-Speech). */
class Tts(ctx: Context) {
    private var ready = false
    private var pendingText: String? = null
    private var pendingLang: String? = null
    private val tts = TextToSpeech(ctx.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
        if (ready) pendingText?.let { speak(it, pendingLang ?: "en") }
        pendingText = null
    }

    fun speak(text: String, lang: String) {
        if (text.isBlank()) return
        if (!ready) { pendingText = text; pendingLang = lang; return }
        try { tts.language = Locale.forLanguageTag(lang) } catch (_: Exception) {}
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u")
    }

    fun shutdown() { try { tts.shutdown() } catch (_: Exception) {} }
}
