package com.tallberg.tinypuzzles

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** A puzzle picture: either a bundled default (resource) or a photo the parent added. */
data class PuzzleImage(val id: String, val resId: Int = 0, val file: File? = null) {
    val isUserImage: Boolean get() = file != null
}

object ImageStore {

    private val defaults = listOf(
        R.drawable.puzzle_house,
        R.drawable.puzzle_fish,
        R.drawable.puzzle_rainbow,
        R.drawable.puzzle_car,
        R.drawable.puzzle_flowers,
        R.drawable.puzzle_cat,
        R.drawable.puzzle_rocket,
        R.drawable.puzzle_duck,
    )

    private const val MAX_STORED_DIM = 1600

    private fun photoDir(context: Context) = File(context.filesDir, "photos").apply { mkdirs() }

    fun all(context: Context): List<PuzzleImage> {
        val users = photoDir(context).listFiles { f -> f.extension == "jpg" }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .map { PuzzleImage("file:${it.name}", file = it) }
        val builtIns = defaults.map { PuzzleImage("res:${context.resources.getResourceEntryName(it)}", resId = it) }
        return users + builtIns
    }

    fun find(context: Context, id: String): PuzzleImage? = all(context).firstOrNull { it.id == id }

    fun delete(image: PuzzleImage) {
        image.file?.delete()
    }

    fun load(context: Context, image: PuzzleImage, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(context, image, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        }
        return decode(context, image, opts)
    }

    private fun decode(context: Context, image: PuzzleImage, opts: BitmapFactory.Options): Bitmap? =
        if (image.file != null) BitmapFactory.decodeFile(image.file.absolutePath, opts)
        else BitmapFactory.decodeResource(context.resources, image.resId, opts)

    /** Copies a picked photo into app storage, upright and downscaled, so it survives the source being deleted. */
    fun import(context: Context, uri: Uri): PuzzleImage? = runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_STORED_DIM)
        }
        var bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null

        val exif = resolver.openInputStream(uri)?.use { ExifInterface(it) }
        val rotation = exif?.rotationDegrees ?: 0
        val flipped = exif?.isFlipped ?: false
        if (rotation != 0 || flipped) {
            val m = Matrix().apply {
                postRotate(rotation.toFloat())
                if (flipped) postScale(-1f, 1f)
            }
            bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true)
        }
        val scale = MAX_STORED_DIM.toFloat() / max(bitmap.width, bitmap.height)
        if (scale < 1f) {
            bitmap = Bitmap.createScaledBitmap(
                bitmap, (bitmap.width * scale).roundToInt(), (bitmap.height * scale).roundToInt(), true
            )
        }

        val file = File(photoDir(context), "photo_${System.currentTimeMillis()}.jpg")
        val written = runCatching {
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }.getOrDefault(false)
        if (!written) {
            file.delete()
            return null
        }
        PuzzleImage("file:${file.name}", file = file)
    }.getOrNull()

    private fun sampleSize(w: Int, h: Int, maxDim: Int): Int {
        var sample = 1
        while (max(w, h) / (sample * 2) >= maxDim) sample *= 2
        return sample
    }
}
