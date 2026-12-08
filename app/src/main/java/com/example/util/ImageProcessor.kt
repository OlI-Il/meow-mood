package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val MAX_IMAGE_DIMENSION_PX = 1280

object ImageProcessor {

    suspend fun imageProxyToBitmap(
        imageProxy: ImageProxy,
        mirrorHorizontally: Boolean = false
    ): Bitmap = withContext(Dispatchers.Default) {
        val rawBitmap = imageProxy.toBitmap()
        val rotationDegrees = imageProxy.imageInfo.rotationDegrees.toFloat()
        transformAndScaleBitmap(
            source = rawBitmap,
            rotationDegrees = rotationDegrees,
            mirrorHorizontally = mirrorHorizontally
        )
    }

    suspend fun uriToScaledBitmap(
        context: Context,
        uri: Uri
    ): Bitmap = withContext(Dispatchers.IO) {
        val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val maxSide = max(width, height)
                if (maxSide > MAX_IMAGE_DIMENSION_PX) {
                    val ratio = MAX_IMAGE_DIMENSION_PX.toFloat() / maxSide.toFloat()
                    decoder.setTargetSize(
                        (width * ratio).toInt().coerceAtLeast(1),
                        (height * ratio).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalArgumentException("无法读取所选照片")

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)

            var sampleSize = 1
            while (max(boundsOptions.outWidth / sampleSize, boundsOptions.outHeight / sampleSize) > MAX_IMAGE_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
                ?: throw IllegalArgumentException("无法解码所选照片")

            val exifRotation = bytes.inputStream().use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }
            transformAndScaleBitmap(decoded, rotationDegrees = exifRotation, mirrorHorizontally = false)
        }

        // Ensure JPEG-compressible ARGB_8888 bitmap within MAX_IMAGE_DIMENSION_PX
        val normalized = transformAndScaleBitmap(rawBitmap, rotationDegrees = 0f, mirrorHorizontally = false)
        ensureUnderPayloadLimit(normalized)
    }

    suspend fun drawableToScaledBitmap(
        context: Context,
        resId: Int
    ): Bitmap = withContext(Dispatchers.IO) {
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeResource(context.resources, resId, options)
            ?: throw IllegalArgumentException("无法读取测试照片资源")
        val scaled = transformAndScaleBitmap(decoded, rotationDegrees = 0f, mirrorHorizontally = false)
        ensureUnderPayloadLimit(scaled)
    }

    private fun transformAndScaleBitmap(
        source: Bitmap,
        rotationDegrees: Float,
        mirrorHorizontally: Boolean
    ): Bitmap {
        val matrix = Matrix()
        if (rotationDegrees != 0f) {
            matrix.postRotate(rotationDegrees)
        }
        if (mirrorHorizontally) {
            matrix.postScale(-1f, 1f)
        }

        val rotatedWidth = if (rotationDegrees == 90f || rotationDegrees == 270f) source.height else source.width
        val rotatedHeight = if (rotationDegrees == 90f || rotationDegrees == 270f) source.width else source.height
        val maxSide = max(rotatedWidth, rotatedHeight)
        if (maxSide > MAX_IMAGE_DIMENSION_PX) {
            val scale = MAX_IMAGE_DIMENSION_PX.toFloat() / maxSide.toFloat()
            matrix.postScale(scale, scale)
        }

        val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (transformed !== source && !source.isRecycled) {
            source.recycle()
        }
        return transformed
    }

    private fun ensureUnderPayloadLimit(bitmap: Bitmap): Bitmap {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, stream)
        // Re-decode at 88% JPEG quality if bitmap is unexpectedly huge, keeping ARGB_8888
        if (stream.size() > 3 * 1024 * 1024) {
            val bytes = stream.toByteArray()
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: bitmap
        }
        return bitmap
    }
}
