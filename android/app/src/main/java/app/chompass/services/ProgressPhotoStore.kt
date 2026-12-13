package app.chompass.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.max

/** One progress photo on disk; [takenAt] comes from its filename. */
data class ProgressPhoto(val file: File, val thumbnail: File, val takenAt: LocalDateTime)

/**
 * Body progress photos (weekly Monday photo). Local only: JPEGs under
 * filesDir/progress-photos/, named by the time they were taken, with a 360 px
 * thumbnail beside each. They are never synced, exported or sent to the cloud
 * backup (see the backup rules in res/xml). Saved upright: the EXIF orientation is applied
 * to the pixels, since re-encoding drops the tag.
 */
object ProgressPhotoStore {
    private const val DIR_NAME = "progress-photos"
    private const val THUMB_DIR_NAME = "progress-photos-thumbs"
    private const val MAX_DIMENSION = 1600
    private const val THUMB_DIMENSION = 360
    private const val JPEG_QUALITY = 85

    private val NAME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss")

    private fun dir(context: Context) = File(context.filesDir, DIR_NAME)
    private fun thumbDir(context: Context) = File(context.filesDir, THUMB_DIR_NAME)

    /** Every photo, newest first. */
    fun list(context: Context): List<ProgressPhoto> =
        dir(context).listFiles().orEmpty()
            .mapNotNull { file ->
                val takenAt = parseTakenAt(file.name) ?: return@mapNotNull null
                ProgressPhoto(file, File(thumbDir(context), file.name), takenAt)
            }
            .sortedByDescending { it.takenAt }

    /**
     * Saves [bytes] (camera JPEG or a picked image) taken at [now]. Returns the
     * photo, or null when the bytes do not decode: undecodable data is never kept.
     */
    fun save(context: Context, bytes: ByteArray, now: LocalDateTime = LocalDateTime.now()): ProgressPhoto? =
        runCatching {
            val upright = decodeUpright(bytes, MAX_DIMENSION) ?: return null
            val dir = dir(context).apply { mkdirs() }
            val thumbDir = thumbDir(context).apply { mkdirs() }
            var name = fileName(now)
            var n = 1
            while (File(dir, name).exists()) name = fileName(now.plusSeconds((n++).toLong()))
            val file = File(dir, name)
            FileOutputStream(file).use { upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            val thumb = File(thumbDir, name)
            FileOutputStream(thumb).use {
                upright.scaledTo(THUMB_DIMENSION).compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
            }
            ProgressPhoto(file, thumb, parseTakenAt(name) ?: now)
        }.getOrNull()

    fun delete(photo: ProgressPhoto) {
        photo.file.delete()
        photo.thumbnail.delete()
    }

    /** Delete-all-data wipe. */
    fun clearAll(context: Context) {
        dir(context).deleteRecursively()
        thumbDir(context).deleteRecursively()
    }

    fun hasPhotoOn(context: Context, day: java.time.LocalDate): Boolean =
        list(context).any { it.takenAt.toLocalDate() == day }

    internal fun fileName(at: LocalDateTime): String = at.format(NAME_FORMAT) + ".jpg"

    /** `2026-12-14_080512.jpg` → that local time; null for anything else. */
    internal fun parseTakenAt(name: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(name.removeSuffix(".jpg"), NAME_FORMAT) }
            .getOrNull()
            ?.takeIf { name.endsWith(".jpg") }

    /** Decodes a thumbnail or full photo for display (already upright on disk). */
    fun loadBitmap(file: File): Bitmap? = runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull()

    internal fun decodeUpright(bytes: ByteArray, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDimension) sample *= 2
        val bitmap = BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            else -> return bitmap.scaledTo(maxDimension)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).scaledTo(maxDimension)
    }

    private fun Bitmap.scaledTo(maxDimension: Int): Bitmap {
        val longest = max(width, height)
        if (longest <= maxDimension) return this
        val scale = maxDimension.toFloat() / longest
        return Bitmap.createScaledBitmap(this, (width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1), true)
    }
}
