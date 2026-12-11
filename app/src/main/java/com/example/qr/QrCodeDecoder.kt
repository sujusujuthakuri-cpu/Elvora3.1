package com.example.qr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

object QrCodeDecoder {
  private val decodeHints: Map<DecodeHintType, Any> = mapOf(
    DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
    DecodeHintType.TRY_HARDER to true
  )

  fun decodeFromRgbPixels(pixels: IntArray, width: Int, height: Int): String? {
    if (width <= 0 || height <= 0 || pixels.size < width * height) return null
    val source = RGBLuminanceSource(width, height, pixels)
    return decodeLuminanceSource(source)
  }

  fun decodeFromBitmap(bitmap: Bitmap): String? {
    val maxDim = maxOf(bitmap.width, bitmap.height)
    val working = if (maxDim > 1400) {
      val scale = 1400f / maxDim.toFloat()
      val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
      val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
      Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    } else {
      bitmap
    }
    val softwareBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && working.config == Bitmap.Config.HARDWARE) {
      working.copy(Bitmap.Config.ARGB_8888, false)
    } else {
      working
    }
    val w = softwareBitmap.width
    val h = softwareBitmap.height
    val pixels = IntArray(w * h)
    softwareBitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    if (softwareBitmap !== working && softwareBitmap !== bitmap) softwareBitmap.recycle()
    if (working !== bitmap) working.recycle()
    return decodeFromRgbPixels(pixels, w, h)
  }

  fun decodeFromUri(context: Context, uri: Uri): String? {
    return try {
      val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
          decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
      } else {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream)
        }
      } ?: return null
      val decoded = decodeFromBitmap(bitmap)
      bitmap.recycle()
      decoded
    } catch (_: Exception) {
      null
    }
  }

  fun decodeFromYuvImageProxy(imageProxy: ImageProxy): String? {
    val plane = imageProxy.planes.firstOrNull() ?: return null
    val width = imageProxy.width
    val height = imageProxy.height
    if (width <= 0 || height <= 0) return null

    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    val buffer = plane.buffer
    buffer.rewind()

    val yData = ByteArray(width * height)
    if (pixelStride == 1 && rowStride == width) {
      val needed = minOf(buffer.remaining(), yData.size)
      buffer.get(yData, 0, needed)
    } else {
      val rowBytes = ByteArray(rowStride)
      for (row in 0 until height) {
        val remaining = buffer.remaining()
        if (remaining <= 0) break
        val toRead = minOf(rowStride, remaining)
        buffer.get(rowBytes, 0, toRead)
        if (pixelStride == 1) {
          val copyLen = minOf(width, toRead)
          System.arraycopy(rowBytes, 0, yData, row * width, copyLen)
        } else {
          for (col in 0 until width) {
            val idx = col * pixelStride
            if (idx < toRead) {
              yData[row * width + col] = rowBytes[idx]
            }
          }
        }
      }
    }

    val source = PlanarYUVLuminanceSource(
      yData,
      width,
      height,
      0,
      0,
      width,
      height,
      false
    )
    return decodeLuminanceSource(source)
  }

  private fun decodeLuminanceSource(source: LuminanceSource): String? {
    val reader = QRCodeReader()
    try {
      val result = reader.decode(BinaryBitmap(HybridBinarizer(source)), decodeHints)
      if (!result.text.isNullOrBlank()) return result.text
    } catch (_: Exception) {
      // Try fallback binarizer below
    } finally {
      reader.reset()
    }

    return try {
      val fallback = reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source)), decodeHints)
      fallback.text?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
      null
    } finally {
      reader.reset()
    }
  }
}
