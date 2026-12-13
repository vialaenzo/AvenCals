package app.chompass.models

import app.chompass.R

/**
 * How « Lire une étiquette » reads a nutrition table. Stored as a plain
 * DataStore string ([storageKey]/[fromStorage], like [ServingUnitInferenceMode]).
 */
enum class LabelReaderMode(val storageKey: String, val displayNameRes: Int, val subtitleRes: Int) {
    /** Tesseract on the phone: no AI, no network, works with AI switched off. */
    LOCAL("local", R.string.label_reader_local, R.string.label_reader_local_subtitle),

    /**
     * The configured AI provider reads the photo. Falls back to [LOCAL] when AI
     * is switched off, and when the AI call fails.
     */
    AI("ai", R.string.label_reader_ai, R.string.label_reader_ai_subtitle);

    companion object {
        val Default = LOCAL

        fun fromStorage(raw: String?): LabelReaderMode =
            entries.firstOrNull { it.storageKey == raw } ?: Default
    }
}
