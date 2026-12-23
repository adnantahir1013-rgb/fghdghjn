package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ProofImageHelper {
    private const val MAX_BASE64_LEN = 380_000
    private const val MAX_DIMENSION = 900

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                // First pass: decode bounds only
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Could not open selected image."))

                val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
                var sampleSize = 1
                while (maxSide / (sampleSize * 2) >= MAX_DIMENSION) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext Result.failure(IllegalArgumentException("Could not decode selected image."))

                // Scale down precisely if still above MAX_DIMENSION
                val curMax = max(raw.width, raw.height)
                val scaled = if (curMax > MAX_DIMENSION) {
                    val ratio = MAX_DIMENSION.toFloat() / curMax.toFloat()
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * ratio).toInt().coerceAtLeast(1),
                        (raw.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else raw

                var quality = 72
                var encoded = ""
                val baos = ByteArrayOutputStream()
                while (quality >= 25) {
                    baos.reset()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    if (encoded.length <= MAX_BASE64_LEN) break
                    quality -= 12
                }
                if (scaled !== raw) scaled.recycle()
                raw.recycle()

                if (encoded.length > 440_000) {
                    Result.failure(IllegalArgumentException("Image is too large. Please pick a clearer screenshot."))
                } else {
                    Result.success(encoded)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
