package com.example.sublearn

import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions

/** Dịch trên máy bằng ML Kit. Lần đầu tải gói ngôn ngữ (cần mạng), sau đó offline. */
object Translator {
    private val cache = HashMap<String, Translator>()

    private fun get(src: String, tgt: String): Translator? {
        val s = TranslateLanguage.fromLanguageTag(src) ?: return null
        val t = TranslateLanguage.fromLanguageTag(tgt) ?: return null
        val key = "$s>$t"
        cache[key]?.let { return it }
        val tr = Translation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(s).setTargetLanguage(t).build()
        )
        cache[key] = tr
        return tr
    }

    /** cb(bản dịch hoặc null nếu lỗi). */
    fun translate(text: String, src: String, tgt: String, cb: (String?) -> Unit) {
        if (text.isBlank()) { cb(null); return }
        val tr = get(src, tgt) ?: run { cb(null); return }
        tr.downloadModelIfNeeded()
            .addOnSuccessListener {
                tr.translate(text)
                    .addOnSuccessListener { cb(it) }
                    .addOnFailureListener { cb(null) }
            }
            .addOnFailureListener { cb(null) }
    }
}
