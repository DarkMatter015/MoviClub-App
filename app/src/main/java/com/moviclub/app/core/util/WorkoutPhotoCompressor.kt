package com.moviclub.app.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pipeline de captura, compactação e decodificação em cache de fotos de treino.
 *
 * As imagens de posts do feed são armazenadas diretamente como Base64 no documento do Firestore;
 * por isso a compressão limita dimensões e tamanho final (~110 KB) para caber com folga no
 * limite de 1 MB por documento e economizar banda.
 */
object WorkoutPhotoCompressor {
    private const val CAMERA_CACHE_DIR = "camera_photos"
    private const val MAX_DIMENSION_PX = 720
    private const val INITIAL_JPEG_QUALITY = 72
    private const val FALLBACK_JPEG_QUALITY = 55
    private const val MAX_BYTES_TARGET = 110_000

    // Cache LRU em memória para evitar re-decodificar Base64 durante o scroll do feed.
    private val decodedBitmapCache = LruCache<String, ImageBitmap>(24)

    /** Cria um arquivo temporário no cache interno e expõe sua `content://` URI via FileProvider para a câmera. */
    fun createTempCameraPhotoUri(context: Context): Uri {
        val photosDir = File(context.cacheDir, CAMERA_CACHE_DIR).apply { mkdirs() }
        val photoFile = File(photosDir, "workout_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
    }

    /**
     * Compacta uma foto de URI em string Base64 JPEG:
     * 1) Lê apenas os bounds para calcular `inSampleSize` sem estourar memória.
     * 2) Corrige orientação via tag EXIF e redimensiona para no máximo [MAX_DIMENSION_PX].
     * 3) Aplica fallback de qualidade JPEG caso o buffer ultrapasse [MAX_BYTES_TARGET].
     */
    fun compressUriToBase64(context: Context, uri: Uri): String? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(
            width = boundsOptions.outWidth,
            height = boundsOptions.outHeight,
            maxDimension = MAX_DIMENSION_PX
        )
        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val rotationDegrees = readExifRotationDegrees(context, uri)
        val upright = if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val scaled = scaleDownIfNeeded(upright, MAX_DIMENSION_PX)
        if (scaled !== upright) upright.recycle()

        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, INITIAL_JPEG_QUALITY, output)
        if (output.size() > MAX_BYTES_TARGET) {
            output.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, FALLBACK_JPEG_QUALITY, output)
        }
        val bytes = output.toByteArray()
        scaled.recycle()

        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    /** Decodifica uma string Base64 em [ImageBitmap] reutilizando o [decodedBitmapCache] quando possível. */
    fun decodeBase64ToImageBitmap(cacheKey: String, base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        decodedBitmapCache.get(cacheKey)?.let { return it }

        val decoded = runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull() ?: return null

        decodedBitmapCache.put(cacheKey, decoded)
        return decoded
    }

    private fun readExifRotationDegrees(context: Context, uri: Uri): Float {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                when (
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                ) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        val longest = max(width, height)
        while ((longest / inSampleSize) > maxDimension * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }
}
