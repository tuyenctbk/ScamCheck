package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.max

private const val TAG = "LocalOcrScanner"
private const val MAX_DIMENSION_PX = 1280
const val MAX_SCREENSHOTS_PER_CHECK = 3

data class LocalExtractionResult(
    val bitmaps: List<Bitmap>,
    val extractedText: String,
    val qrValues: List<String>,
    val cachedFilePath: String?,
    val screenshotCount: Int
)

/**
 * On-device ML Kit OCR v2 + QR Barcode Scanner.
 * Supports 1 to 3 screenshots per check, safely downscaled (<1280px, <1MB JPEG)
 * so both offline analysis and optional cloud vision uploads stay fast.
 */
object LocalOcrScanner {

    /**
     * Pure-Kotlin combiner for extracted OCR text and QR payloads across 1..3 screenshots.
     */
    fun combineExtractedPages(
        pageTexts: List<String>,
        pageQrValues: List<List<String>>
    ): Pair<String, List<String>> {
        val cleanedTexts = pageTexts.map { it.trim() }
        val combinedText = when {
            cleanedTexts.isEmpty() -> ""
            cleanedTexts.size == 1 -> cleanedTexts.first()
            else -> cleanedTexts.mapIndexedNotNull { idx, pageText ->
                if (pageText.isBlank()) null else "[Screenshot ${idx + 1}]\n$pageText"
            }.joinToString("\n\n")
        }
        val mergedQrs = pageQrValues
            .flatten()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        return combinedText to mergedQrs
    }

    suspend fun extractFromUri(context: Context, uri: Uri): LocalExtractionResult =
        extractFromUris(context, listOf(uri))

    suspend fun extractFromUris(
        context: Context,
        uris: List<Uri>,
        maxImages: Int = MAX_SCREENSHOTS_PER_CHECK
    ): LocalExtractionResult = withContext(Dispatchers.IO) {
        val limited = uris.distinct().take(maxImages)
        if (limited.isEmpty()) {
            return@withContext LocalExtractionResult(emptyList(), "", emptyList(), null, 0)
        }

        val bitmaps = mutableListOf<Bitmap>()
        val pageTexts = mutableListOf<String>()
        val pageQrs = mutableListOf<List<String>>()
        var primaryCachedPath: String? = null

        limited.forEachIndexed { idx, uri ->
            val bitmap = decodeScaledBitmap(context, uri)
            if (bitmap != null) {
                bitmaps.add(bitmap)
                val cached = saveToCache(context, bitmap, index = idx)
                if (primaryCachedPath == null && cached != null) {
                    primaryCachedPath = cached.absolutePath
                }

                val inputImage = InputImage.fromBitmap(bitmap, 0)
                val text = runCatching { recognizeText(inputImage) }
                    .onFailure { Log.w(TAG, "ML Kit OCR failed on image $idx", it) }
                    .getOrDefault("")
                val qrValues = runCatching { scanBarcodes(inputImage) }
                    .onFailure { Log.w(TAG, "ML Kit barcode scan failed on image $idx", it) }
                    .getOrDefault(emptyList())

                pageTexts.add(text)
                pageQrs.add(qrValues)
            }
        }

        if (bitmaps.isEmpty()) {
            cleanupTemporaryCameraFiles(context)
            return@withContext LocalExtractionResult(emptyList(), "", emptyList(), null, 0)
        }

        cleanupTemporaryCameraFiles(context)
        val (combinedText, combinedQrs) = combineExtractedPages(pageTexts, pageQrs)
        LocalExtractionResult(
            bitmaps = bitmaps,
            extractedText = combinedText,
            qrValues = combinedQrs,
            cachedFilePath = primaryCachedPath,
            screenshotCount = bitmaps.size
        )
    }

    private fun cleanupTemporaryCameraFiles(context: Context) {
        val dir = File(context.cacheDir, "scans")
        if (!dir.exists()) return
        dir.listFiles { file -> file.name.startsWith("camera_") && file.name.endsWith(".jpg") }
            ?.forEach { file ->
                runCatching { file.delete() }
            }
    }

    suspend fun decodeCachedBitmap(path: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val file = File(path)
        if (!file.exists()) return@withContext null
        runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val largest = max(bounds.outWidth, bounds.outHeight)
            while (largest / sampleSize > MAX_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val rotated = applyExifRotation(context, uri, raw)
            scaleDownIfNeeded(rotated, MAX_DIMENSION_PX)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode screenshot URI", e)
            null
        }
    }

    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        val result = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (result !== bitmap) bitmap.recycle()
        return result
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun saveToCache(context: Context, bitmap: Bitmap, index: Int): File? {
        return try {
            val dir = File(context.cacheDir, "scans").apply { mkdirs() }
            dir.listFiles { file -> file.name.startsWith("scan_") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(12)
                ?.forEach { it.delete() }
            val out = File(dir, "scan_${System.currentTimeMillis()}_$index.jpg")
            FileOutputStream(out).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            out
        } catch (e: Exception) {
            Log.w(TAG, "Could not cache resized screenshot", e)
            null
        }
    }

    private suspend fun recognizeText(image: InputImage): String =
        suspendCancellableCoroutine { cont ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text.orEmpty())
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
                .addOnCompleteListener {
                    recognizer.close()
                }
        }

    private suspend fun scanBarcodes(image: InputImage): List<String> =
        suspendCancellableCoroutine { cont ->
            val scanner = BarcodeScanning.getClient()
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val values = barcodes.mapNotNull { it.rawValue?.trim() }.filter { it.isNotEmpty() }
                    if (cont.isActive) cont.resume(values)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(emptyList())
                }
                .addOnCompleteListener {
                    scanner.close()
                }
        }
}
