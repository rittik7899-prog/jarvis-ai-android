package com.jarvisai.assistant.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class ExtractedPdfResult(
    val fileName: String,
    val pageCount: Int,
    val text: String
)

data class EncodedImageResult(
    val fileName: String,
    val base64: String,
    val mimeType: String
)

/**
 * Shared helpers for on-device PDF text extraction (pdfbox-android)
 * and memory-safe image downscaling to Base64 for vision-capable models.
 */
object MediaExtractors {

    suspend fun extractPdfText(
        context: Context,
        uri: Uri,
        maxChars: Int = 16_000
    ): Result<ExtractedPdfResult> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveDisplayName(context, uri) ?: "document.pdf"
            context.contentResolver.openInputStream(uri)?.use { stream ->
                PDDocument.load(stream).use { document ->
                    val pageCount = document.numberOfPages
                    val stripper = PDFTextStripper()
                    val raw = stripper.getText(document).orEmpty().trim()
                    val clipped = if (raw.length > maxChars) {
                        raw.take(maxChars) + "\n\n[Truncated after $maxChars characters]"
                    } else {
                        raw
                    }
                    ExtractedPdfResult(
                        fileName = fileName,
                        pageCount = pageCount,
                        text = clipped
                    )
                }
            } ?: error("Unable to open selected PDF file.")
        }
    }

    suspend fun encodeImageToBase64(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 1280
    ): Result<EncodedImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveDisplayName(context, uri) ?: "image.jpg"
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            val largest = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (largest / sampleSize > maxDimensionPx) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: error("Unable to decode selected image.")

            val scaled = if (max(decoded.width, decoded.height) > maxDimensionPx) {
                val ratio = maxDimensionPx.toFloat() / max(decoded.width, decoded.height).toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).toInt().coerceAtLeast(1),
                    (decoded.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            EncodedImageResult(fileName = fileName, base64 = b64, mimeType = "image/jpeg")
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
