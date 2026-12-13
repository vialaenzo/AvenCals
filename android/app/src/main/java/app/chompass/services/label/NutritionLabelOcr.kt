package app.chompass.services.label

import android.content.Context
import app.chompass.services.ProgressPhotoStore
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reads a nutrition table photo on the phone, without AI and without network:
 * Tesseract (fast French + English models shipped in assets/tessdata) turns
 * the photo into text, then [NutritionLabelParser] reads it as key/value pairs.
 *
 * Tables come out differently depending on how Tesseract cuts the page, so a
 * few page segmentation modes are tried and the reading with the most
 * nutrients wins (stopping early once one is clearly complete).
 */
object NutritionLabelOcr {
    private const val LANGUAGES = "fra+eng"
    private val MODELS = listOf("fra.traineddata", "eng.traineddata")

    /** Bump when the shipped models change, so the copy in filesDir is refreshed. */
    private const val MODELS_VERSION = "tessdata_fast-main-2026-12-13"

    private const val MAX_DIMENSION = 2000

    /** Energy plus the three macros and a couple more: no need for another pass. */
    private const val GOOD_ENOUGH_SCORE = 9

    private val PASSES = listOf(
        TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK,
        TessBaseAPI.PageSegMode.PSM_SINGLE_COLUMN,
        TessBaseAPI.PageSegMode.PSM_AUTO,
    )

    // One engine at a time: Tesseract is memory-hungry and not re-entrant.
    private val lock = Mutex()

    /** The best reading of [imageBytes], or null when no nutrition table was read. */
    suspend fun read(context: Context, imageBytes: ByteArray): NutritionLabelReading? =
        withContext(Dispatchers.Default) {
            val bitmap = ProgressPhotoStore.decodeUpright(imageBytes, MAX_DIMENSION) ?: return@withContext null
            val dataPath = withContext(Dispatchers.IO) { ensureModels(context) }
            lock.withLock {
                val api = TessBaseAPI()
                try {
                    if (!api.init(dataPath, LANGUAGES, TessBaseAPI.OEM_LSTM_ONLY)) return@withLock null
                    // Keep column gaps so « 30 g 9 g 13 % » stays one row.
                    api.setVariable("preserve_interword_spaces", "1")
                    var best: NutritionLabelReading? = null
                    for (mode in PASSES) {
                        api.pageSegMode = mode
                        api.setImage(bitmap)
                        val text = api.utF8Text.orEmpty()
                        val reading = NutritionLabelParser.parse(text)
                        if (reading != null && (best == null || reading.score > best.score)) best = reading
                        if ((best?.score ?: 0) >= GOOD_ENOUGH_SCORE) break
                    }
                    best
                } finally {
                    api.recycle()
                }
            }
        }

    /**
     * Tesseract needs real files: copies the shipped models to
     * filesDir/tesseract/tessdata once (again when [MODELS_VERSION] changes)
     * and returns filesDir/tesseract.
     */
    private fun ensureModels(context: Context): String {
        val root = File(context.filesDir, "tesseract")
        val dir = File(root, "tessdata").apply { mkdirs() }
        val marker = File(dir, "version.txt")
        val upToDate = marker.exists() && marker.readText() == MODELS_VERSION &&
            MODELS.all { File(dir, it).length() > 0 }
        if (!upToDate) {
            for (name in MODELS) {
                val tmp = File(dir, "$name.part")
                context.assets.open("tessdata/$name").use { input ->
                    tmp.outputStream().use { input.copyTo(it) }
                }
                tmp.renameTo(File(dir, name))
            }
            marker.writeText(MODELS_VERSION)
        }
        return root.absolutePath
    }
}
