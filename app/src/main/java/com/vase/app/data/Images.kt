package com.vase.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import java.io.File
import java.util.UUID

object Images {

    /** Decoded thumbnails, so scrolling a list doesn't decode the same screenshot again. */
    private val thumbs = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }

    fun cachedThumb(path: String): Bitmap? = thumbs.get(path)

    fun thumb(path: String, maxDim: Int): Bitmap? =
        thumbs.get(path) ?: decodeFile(path, maxDim)?.also { thumbs.put(path, it) }

    fun decodeFile(path: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        }
        return BitmapFactory.decodeFile(path, opts)
    }

    fun decodeUri(context: Context, uri: Uri, maxDim: Int): Bitmap? = try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            null
        } else {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }
    } catch (e: Exception) {
        null
    }

    /** Copies a shared image into private storage and returns its path, or null on failure. */
    fun copyToStore(context: Context, uri: Uri, mimeType: String?): String? = try {
        val ext = when (mimeType) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val target = File(Store.imagesDir, "${UUID.randomUUID()}.$ext")
        val input = context.contentResolver.openInputStream(uri)
        if (input == null) {
            null
        } else {
            input.use { inp -> target.outputStream().use { out -> inp.copyTo(out) } }
            target.absolutePath
        }
    } catch (e: Exception) {
        null
    }

    private fun sampleSize(width: Int, height: Int, maxDim: Int): Int {
        var s = 1
        while (width / s > maxDim || height / s > maxDim) s *= 2
        return s
    }
}
