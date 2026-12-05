package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.data.model.SnapFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

object ImageCodec {
    private const val MAX_DIMENSION_PX = 720
    private const val MAX_BASE64_LENGTH = 360_000
    private const val AVATAR_MAX_DIMENSION_PX = 256
    private const val AVATAR_MAX_BASE64_LENGTH = 90_000

    suspend fun encodeUriToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to read selected image")
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: error("Unable to decode selected image")
            val rotated = rotateIfNeeded(context, uri, decoded)
            compressToBase64(rotated, MAX_DIMENSION_PX, MAX_BASE64_LENGTH)
        }
    }

    suspend fun encodeAvatarUriToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Unable to read selected photo")
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: error("Unable to decode selected photo")
            val rotated = rotateIfNeeded(context, uri, decoded)
            compressToBase64(rotated, AVATAR_MAX_DIMENSION_PX, AVATAR_MAX_BASE64_LENGTH)
        }
    }

    suspend fun encodeFileToBase64(file: File): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = BitmapFactory.decodeFile(file.absolutePath)
                ?: error("Unable to decode captured photo")
            val rotated = rotateFileIfNeeded(file, decoded)
            compressToBase64(rotated, MAX_DIMENSION_PX, MAX_BASE64_LENGTH)
        }
    }

    fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    fun colorFilterFor(filter: SnapFilter): ColorFilter? {
        return when (filter) {
            SnapFilter.NORMAL -> null
            SnapFilter.SUNSET -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        1.15f, 0.05f, 0f, 0f, 18f,
                        0f, 0.98f, 0f, 0f, 6f,
                        0f, 0f, 0.82f, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            SnapFilter.CYAN -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.85f, 0f, 0f, 0f, -8f,
                        0f, 1.08f, 0.05f, 0f, 10f,
                        0f, 0.05f, 1.2f, 0f, 20f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
            SnapFilter.NOIR -> ColorFilter.colorMatrix(
                ColorMatrix().apply { setToSaturation(0f) }
            )
        }
    }

    private fun compressToBase64(
        source: Bitmap,
        maxDimensionPx: Int,
        maxBase64Length: Int,
    ): String {
        val maxSide = max(source.width, source.height)
        val scaled = if (maxSide > maxDimensionPx) {
            val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
            val targetW = (source.width * ratio).roundToInt().coerceAtLeast(1)
            val targetH = (source.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        } else {
            source
        }

        var quality = 72
        var encoded = ""
        while (quality >= 25) {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxBase64Length) {
                break
            }
            quality -= 12
        }
        return encoded
    }

    private fun rotateIfNeeded(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        return applyExifRotation(bitmap, orientation)
    }

    private fun rotateFileIfNeeded(file: File, bitmap: Bitmap): Bitmap {
        val orientation = try {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        return applyExifRotation(bitmap, orientation)
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
