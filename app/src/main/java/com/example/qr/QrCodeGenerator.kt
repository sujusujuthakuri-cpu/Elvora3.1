package com.example.qr

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.QrCodeEntity
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class QrDesignStyle(
  val displayName: String,
  val posterTopColor: Int,
  val posterBottomColor: Int,
  val cardSurfaceColor: Int,
  val accentColor: Int,
  val secondaryAccentColor: Int,
  val qrForegroundColor: Int,
  val qrBackgroundColor: Int,
  val finderOuterColor: Int,
  val finderInnerColor: Int,
  val bodyTextColor: Int,
  val mutedTextColor: Int,
  val dotRadiusFactor: Float
) {
  ROYAL_GOLD(
    displayName = "Royal Gold",
    posterTopColor = Color.rgb(22, 16, 14),
    posterBottomColor = Color.rgb(44, 30, 22),
    cardSurfaceColor = Color.rgb(252, 249, 242),
    accentColor = Color.rgb(197, 148, 43),
    secondaryAccentColor = Color.rgb(253, 230, 138),
    qrForegroundColor = Color.rgb(26, 18, 15),
    qrBackgroundColor = Color.WHITE,
    finderOuterColor = Color.rgb(168, 121, 24),
    finderInnerColor = Color.rgb(26, 18, 15),
    bodyTextColor = Color.rgb(26, 18, 15),
    mutedTextColor = Color.rgb(107, 92, 81),
    dotRadiusFactor = 0.36f
  ),
  TERRACOTTA_BISTRO(
    displayName = "Terracotta Bistro",
    posterTopColor = Color.rgb(154, 52, 18),
    posterBottomColor = Color.rgb(200, 90, 23),
    cardSurfaceColor = Color.rgb(255, 249, 245),
    accentColor = Color.rgb(200, 90, 23),
    secondaryAccentColor = Color.rgb(254, 243, 199),
    qrForegroundColor = Color.rgb(38, 23, 17),
    qrBackgroundColor = Color.WHITE,
    finderOuterColor = Color.rgb(180, 68, 18),
    finderInnerColor = Color.rgb(38, 23, 17),
    bodyTextColor = Color.rgb(38, 23, 17),
    mutedTextColor = Color.rgb(112, 89, 77),
    dotRadiusFactor = 0.34f
  ),
  EMERALD_MODERN(
    displayName = "Emerald Reserve",
    posterTopColor = Color.rgb(6, 78, 59),
    posterBottomColor = Color.rgb(4, 108, 78),
    cardSurfaceColor = Color.rgb(247, 252, 249),
    accentColor = Color.rgb(5, 122, 85),
    secondaryAccentColor = Color.rgb(209, 250, 229),
    qrForegroundColor = Color.rgb(15, 36, 29),
    qrBackgroundColor = Color.WHITE,
    finderOuterColor = Color.rgb(5, 122, 85),
    finderInnerColor = Color.rgb(15, 36, 29),
    bodyTextColor = Color.rgb(15, 36, 29),
    mutedTextColor = Color.rgb(75, 101, 91),
    dotRadiusFactor = 0.24f
  ),
  CLASSIC_ESPRESSO(
    displayName = "Classic Espresso",
    posterTopColor = Color.rgb(45, 25, 17),
    posterBottomColor = Color.rgb(72, 42, 30),
    cardSurfaceColor = Color.rgb(250, 246, 240),
    accentColor = Color.rgb(200, 90, 23),
    secondaryAccentColor = Color.rgb(253, 230, 138),
    qrForegroundColor = Color.rgb(31, 22, 18),
    qrBackgroundColor = Color.WHITE,
    finderOuterColor = Color.rgb(31, 22, 18),
    finderInnerColor = Color.rgb(31, 22, 18),
    bodyTextColor = Color.rgb(31, 22, 18),
    mutedTextColor = Color.rgb(110, 95, 86),
    dotRadiusFactor = 0.08f
  )
}

data class QrExportResult(
  val internalFile: File,
  val downloadsDisplayPath: String
)

object QrCodeGenerator {

  fun generateQrBitmap(url: String, sizePx: Int = 720): Bitmap {
    return generateStyledQrBitmap(
      url = url,
      sizePx = sizePx,
      style = QrDesignStyle.CLASSIC_ESPRESSO,
      includeCenterEmblem = false
    )
  }

  fun generateStyledQrBitmap(
    url: String,
    sizePx: Int = 720,
    style: QrDesignStyle = QrDesignStyle.ROYAL_GOLD,
    includeCenterEmblem: Boolean = true
  ): Bitmap {
    require(sizePx >= 120) { "QR size must be at least 120px" }
    val hints = mapOf(
      EncodeHintType.CHARACTER_SET to "UTF-8",
      EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H
    )
    val qrCode = Encoder.encode(url, ErrorCorrectionLevel.H, hints)
    val matrix = qrCode.matrix
      ?: return generatePlainFallbackQrBitmap(url, sizePx)

    val moduleCount = matrix.width
    val quietModules = 2
    val totalModules = moduleCount + quietModules * 2
    val cellSize = sizePx.toFloat() / totalModules.toFloat()

    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(style.qrBackgroundColor)

    val drawEmblem = includeCenterEmblem && moduleCount >= 29 && sizePx >= 200
    val centerModule = moduleCount / 2f
    val emblemHalfModules = if (drawEmblem) (moduleCount * 0.115f).coerceIn(2.6f, 3.8f) else 0f

    fun isInFinderZone(mx: Int, my: Int): Boolean {
      val inTopLeft = mx in 0..6 && my in 0..6
      val inTopRight = mx in (moduleCount - 7) until moduleCount && my in 0..6
      val inBottomLeft = mx in 0..6 && my in (moduleCount - 7) until moduleCount
      return inTopLeft || inTopRight || inBottomLeft
    }

    fun isInEmblemZone(mx: Int, my: Int): Boolean {
      if (!drawEmblem) return false
      val cx = mx + 0.5f
      val cy = my + 0.5f
      return kotlin.math.abs(cx - centerModule) <= emblemHalfModules &&
        kotlin.math.abs(cy - centerModule) <= emblemHalfModules
    }

    val modulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = style.qrForegroundColor
      this.style = Paint.Style.FILL
    }
    val moduleRadius = cellSize * style.dotRadiusFactor
    val inset = if (style.dotRadiusFactor > 0.25f) cellSize * 0.055f else 0f

    for (my in 0 until moduleCount) {
      for (mx in 0 until moduleCount) {
        if (matrix.get(mx, my).toInt() != 1) continue
        if (isInFinderZone(mx, my) || isInEmblemZone(mx, my)) continue
        val left = (mx + quietModules) * cellSize + inset
        val top = (my + quietModules) * cellSize + inset
        val right = (mx + quietModules + 1) * cellSize - inset
        val bottom = (my + quietModules + 1) * cellSize - inset
        if (moduleRadius > 0.5f) {
          canvas.drawRoundRect(RectF(left, top, right, bottom), moduleRadius, moduleRadius, modulePaint)
        } else {
          canvas.drawRect(left, top, right, bottom, modulePaint)
        }
      }
    }

    // Draw crisp ISO-compliant styled 7x7 finder patterns at the 3 corners
    val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = style.finderOuterColor
      this.style = Paint.Style.FILL
    }
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = style.qrBackgroundColor
      this.style = Paint.Style.FILL
    }
    val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = style.finderInnerColor
      this.style = Paint.Style.FILL
    }

    fun drawFinder(startMx: Int, startMy: Int) {
      val left = (startMx + quietModules) * cellSize
      val top = (startMy + quietModules) * cellSize
      val size = 7f * cellSize
      val outerCorner = cellSize * if (style == QrDesignStyle.CLASSIC_ESPRESSO) 0.4f else 1.4f
      val midCorner = cellSize * if (style == QrDesignStyle.CLASSIC_ESPRESSO) 0.25f else 0.95f
      val innerCorner = cellSize * if (style == QrDesignStyle.CLASSIC_ESPRESSO) 0.2f else 0.65f

      canvas.drawRoundRect(RectF(left, top, left + size, top + size), outerCorner, outerCorner, outerPaint)
      canvas.drawRoundRect(
        RectF(left + cellSize, top + cellSize, left + size - cellSize, top + size - cellSize),
        midCorner,
        midCorner,
        bgPaint
      )
      canvas.drawRoundRect(
        RectF(left + 2f * cellSize, top + 2f * cellSize, left + size - 2f * cellSize, top + size - 2f * cellSize),
        innerCorner,
        innerCorner,
        innerPaint
      )
    }

    drawFinder(0, 0)
    drawFinder(moduleCount - 7, 0)
    drawFinder(0, moduleCount - 7)

    if (drawEmblem) {
      val cxPx = (centerModule + quietModules) * cellSize
      val halfPx = emblemHalfModules * cellSize
      val badgeRect = RectF(cxPx - halfPx, cxPx - halfPx, cxPx + halfPx, cxPx + halfPx)
      val badgeCorner = halfPx * 0.42f

      val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.qrBackgroundColor
        this.style = Paint.Style.FILL
      }
      canvas.drawRoundRect(badgeRect, badgeCorner, badgeCorner, pillBgPaint)

      val innerInset = halfPx * 0.14f
      val innerRect = RectF(
        badgeRect.left + innerInset,
        badgeRect.top + innerInset,
        badgeRect.right - innerInset,
        badgeRect.bottom - innerInset
      )
      val emblemFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.posterTopColor
        this.style = Paint.Style.FILL
      }
      canvas.drawRoundRect(innerRect, badgeCorner * 0.78f, badgeCorner * 0.78f, emblemFill)

      val emblemStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.accentColor
        this.style = Paint.Style.STROKE
        strokeWidth = (halfPx * 0.10f).coerceAtLeast(1.5f)
      }
      canvas.drawRoundRect(innerRect, badgeCorner * 0.78f, badgeCorner * 0.78f, emblemStroke)

      val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = style.secondaryAccentColor
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textSize = (halfPx * 1.05f).coerceAtLeast(10f)
      }
      val baseline = cxPx - (letterPaint.descent() + letterPaint.ascent()) / 2f
      canvas.drawText("E", cxPx, baseline, letterPaint)
    }

    return bitmap
  }

  private fun generatePlainFallbackQrBitmap(url: String, sizePx: Int): Bitmap {
    val hints = mapOf(
      EncodeHintType.CHARACTER_SET to "UTF-8",
      EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
      EncodeHintType.MARGIN to 2
    )
    val bitMatrix = QRCodeWriter().encode(url, com.google.zxing.BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val width = bitMatrix.width
    val height = bitMatrix.height
    val pixels = IntArray(width * height)
    val darkColor = Color.rgb(31, 22, 18)
    for (y in 0 until height) {
      val offset = y * width
      for (x in 0 until width) {
        pixels[offset + x] = if (bitMatrix[x, y]) darkColor else Color.WHITE
      }
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
      setPixels(pixels, 0, width, 0, 0, width, height)
    }
  }

  /**
   * Decodes an in-memory QR Bitmap using ZXing QRCodeReader to confirm it is a 100% real scannable QR code.
   */
  fun verifyQrDecodable(bitmap: Bitmap): String? {
    return try {
      val w = bitmap.width
      val h = bitmap.height
      val pixels = IntArray(w * h)
      bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
      val source = RGBLuminanceSource(w, h, pixels)
      val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
      val hints = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8"
      )
      QRCodeReader().decode(binaryBitmap, hints)?.text
    } catch (_: Exception) {
      null
    }
  }

  fun createBrandedPosterBitmap(
    qr: QrCodeEntity,
    restaurantName: String,
    widthPx: Int = 1080,
    heightPx: Int = 1440,
    style: QrDesignStyle = QrDesignStyle.ROYAL_GOLD
  ): Bitmap {
    val poster = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(poster)
    drawPosterCard(
      canvas = canvas,
      left = 0f,
      top = 0f,
      cardWidth = widthPx.toFloat(),
      cardHeight = heightPx.toFloat(),
      qr = qr,
      restaurantName = restaurantName,
      drawOuterShadow = false,
      style = style
    )
    return poster
  }

  private fun drawPosterCard(
    canvas: Canvas,
    left: Float,
    top: Float,
    cardWidth: Float,
    cardHeight: Float,
    qr: QrCodeEntity,
    restaurantName: String,
    drawOuterShadow: Boolean = true,
    style: QrDesignStyle = QrDesignStyle.ROYAL_GOLD
  ) {
    val softBorder = Color.rgb(228, 219, 206)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.cardSurfaceColor }
    val cardRect = RectF(left, top, left + cardWidth, top + cardHeight)
    val cornerRadius = cardWidth * 0.045f
    canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, bgPaint)

    if (drawOuterShadow) {
      val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = softBorder
        this.style = Paint.Style.STROKE
        strokeWidth = (cardWidth * 0.005f).coerceAtLeast(1.5f)
      }
      canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, borderPaint)
    }

    // Luxury gradient header band
    val headerHeight = cardHeight * 0.20f
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = LinearGradient(
        left,
        top,
        left + cardWidth,
        top + headerHeight,
        style.posterTopColor,
        style.posterBottomColor,
        Shader.TileMode.CLAMP
      )
    }
    val headerRect = RectF(left, top, left + cardWidth, top + headerHeight)
    canvas.drawRoundRect(headerRect, cornerRadius, cornerRadius, headerPaint)
    canvas.drawRect(left, top + headerHeight * 0.5f, left + cardWidth, top + headerHeight, headerPaint)

    // Gold/accent bottom hairline under header
    val accentLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = style.accentColor
      strokeWidth = (cardHeight * 0.006f).coerceAtLeast(2f)
    }
    canvas.drawLine(left, top + headerHeight, left + cardWidth, top + headerHeight, accentLinePaint)

    val cx = left + cardWidth / 2f
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textAlign = Paint.Align.CENTER
      typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
      textSize = (cardWidth * 0.064f).coerceIn(14f, 68f)
    }
    canvas.drawText(
      restaurantName.trim().ifBlank { "ELVORA Cafe" }.take(28),
      cx,
      top + headerHeight * 0.47f,
      titlePaint
    )

    val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = style.secondaryAccentColor
      textAlign = Paint.Align.CENTER
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textSize = (cardWidth * 0.029f).coerceIn(7.5f, 32f)
      letterSpacing = 0.08f
    }
    canvas.drawText("SCAN TO VIEW DIGITAL MENU & ORDER", cx, top + headerHeight * 0.76f, subtitlePaint)

    // Table / Master Menu badge
    val badgeTop = top + headerHeight + cardHeight * 0.042f
    val badgeHeight = cardHeight * 0.068f
    val badgeWidth = cardWidth * 0.72f
    val badgeRect = RectF(cx - badgeWidth / 2f, badgeTop, cx + badgeWidth / 2f, badgeTop + badgeHeight)
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.accentColor }
    canvas.drawRoundRect(badgeRect, badgeHeight / 2f, badgeHeight / 2f, badgePaint)

    val badgeLabel = if (qr.qrType == "TABLE") {
      val tbl = qr.tableNumber.ifBlank { qr.tableName }
      "TABLE $tbl • LINKED TO DIGITAL MENU"
    } else {
      "MASTER RESTAURANT DIGITAL MENU"
    }
    val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textAlign = Paint.Align.CENTER
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textSize = (cardWidth * 0.032f).coerceIn(8f, 36f)
    }
    canvas.drawText(
      badgeLabel.take(36),
      cx,
      badgeTop + badgeHeight * 0.63f,
      badgeTextPaint
    )

    // Elevated White QR Frame with Accent Corners
    val qrSize = (cardWidth * 0.56f).toInt().coerceAtLeast(120)
    val qrLeft = cx - qrSize / 2f
    val qrTop = badgeTop + badgeHeight + cardHeight * 0.042f
    val pad = qrSize * 0.065f
    val qrFrame = RectF(qrLeft - pad, qrTop - pad, qrLeft + qrSize + pad, qrTop + qrSize + pad)
    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    canvas.drawRoundRect(qrFrame, cornerRadius * 0.75f, cornerRadius * 0.75f, whitePaint)
    val frameStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = style.accentColor
      alpha = 180
      this.style = Paint.Style.STROKE
      strokeWidth = (cardWidth * 0.0055f).coerceAtLeast(1.5f)
    }
    canvas.drawRoundRect(qrFrame, cornerRadius * 0.75f, cornerRadius * 0.75f, frameStroke)

    val qrBitmap = generateStyledQrBitmap(qr.targetUrl, qrSize, style = style, includeCenterEmblem = true)
    canvas.drawBitmap(qrBitmap, qrLeft, qrTop, null)
    qrBitmap.recycle()

    // Footer text
    val footY = qrTop + qrSize + pad + cardHeight * 0.052f
    val footPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = style.bodyTextColor
      textAlign = Paint.Align.CENTER
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textSize = (cardWidth * 0.031f).coerceIn(8f, 34f)
    }
    val tableFooter = if (qr.qrType == "TABLE" && qr.area.isNotBlank()) {
      "${qr.tableName.ifBlank { qr.tableNumber }} • ${qr.area} • No App Required"
    } else {
      "Opens directly in Chrome or Safari • No App Required"
    }
    canvas.drawText(tableFooter.take(54), cx, footY, footPaint)

    val urlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = style.mutedTextColor
      textAlign = Paint.Align.CENTER
      textSize = (cardWidth * 0.022f).coerceIn(6.5f, 24f)
    }
    val displayUrl = qr.targetUrl.take(66) + if (qr.targetUrl.length > 66) "..." else ""
    canvas.drawText(displayUrl, cx, footY + cardHeight * 0.036f, urlPaint)
  }

  suspend fun exportQrPng(
    context: Context,
    qr: QrCodeEntity,
    restaurantName: String,
    style: QrDesignStyle = QrDesignStyle.ROYAL_GOLD
  ): QrExportResult = withContext(Dispatchers.IO) {
    val exportDir = File(context.filesDir, "qr_exports").apply { if (!exists()) mkdirs() }
    val safeTag = qr.qrToken.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    val file = File(exportDir, "ELVORA_QR_${safeTag}.png")

    val poster = createBrandedPosterBitmap(qr, restaurantName, style = style)
    FileOutputStream(file).use { out ->
      poster.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    poster.recycle()

    val publicPath = saveCopyToDownloads(context, file, file.name, "image/png")
    QrExportResult(internalFile = file, downloadsDisplayPath = publicPath)
  }

  suspend fun exportQrPdf(
    context: Context,
    qrList: List<QrCodeEntity>,
    restaurantName: String,
    filePrefix: String = "ELVORA_QR_Menu",
    style: QrDesignStyle = QrDesignStyle.ROYAL_GOLD
  ): QrExportResult = withContext(Dispatchers.IO) {
    require(qrList.isNotEmpty()) { "At least one QR code is required for PDF export." }
    val exportDir = File(context.filesDir, "qr_exports").apply { if (!exists()) mkdirs() }
    val safePrefix = filePrefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    val file = File(exportDir, "${safePrefix}_${System.currentTimeMillis()}.pdf")

    val pdf = PdfDocument()
    val pageWidth = 595 // A4 width in PostScript points
    val pageHeight = 842
    var generatedViaFallback = false

    try {
      if (qrList.size == 1) {
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        drawPosterCard(
          canvas = page.canvas,
          left = 36f,
          top = 42f,
          cardWidth = pageWidth - 72f,
          cardHeight = pageHeight - 84f,
          qr = qrList.first(),
          restaurantName = restaurantName,
          drawOuterShadow = true,
          style = style
        )
        pdf.finishPage(page)
      } else {
        val chunks = qrList.chunked(4)
        chunks.forEachIndexed { pageIndex, chunk ->
          val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create())
          val marginX = 28f
          val marginY = 30f
          val gap = 16f
          val cellW = (pageWidth - marginX * 2 - gap) / 2f
          val cellH = (pageHeight - marginY * 2 - gap) / 2f

          chunk.forEachIndexed { idx, qr ->
            val col = idx % 2
            val row = idx / 2
            val x = marginX + col * (cellW + gap)
            val y = marginY + row * (cellH + gap)
            drawPosterCard(
              canvas = page.canvas,
              left = x,
              top = y,
              cardWidth = cellW,
              cardHeight = cellH,
              qr = qr,
              restaurantName = restaurantName,
              drawOuterShadow = true,
              style = style
            )
          }
          pdf.finishPage(page)
        }
      }

      FileOutputStream(file).use { out ->
        pdf.writeTo(out)
      }
    } catch (_: IllegalStateException) {
      generatedViaFallback = true
    } finally {
      runCatching { pdf.close() }
    }

    if (generatedViaFallback) {
      writeFallbackRasterPdf(file, qrList, restaurantName, pageWidth, pageHeight, style)
    }

    val publicPath = saveCopyToDownloads(context, file, file.name, "application/pdf")
    QrExportResult(internalFile = file, downloadsDisplayPath = publicPath)
  }

  private fun writeFallbackRasterPdf(
    file: File,
    qrList: List<QrCodeEntity>,
    restaurantName: String,
    pageWidth: Int,
    pageHeight: Int,
    style: QrDesignStyle = QrDesignStyle.ROYAL_GOLD
  ) {
    val chunks = if (qrList.size == 1) listOf(qrList) else qrList.chunked(4)
    val pageImages = chunks.map { chunk ->
      val scale = 2
      val bmp = Bitmap.createBitmap(pageWidth * scale, pageHeight * scale, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bmp)
      canvas.drawColor(Color.WHITE)
      if (chunk.size == 1 && qrList.size == 1) {
        drawPosterCard(
          canvas = canvas,
          left = 36f * scale,
          top = 42f * scale,
          cardWidth = (pageWidth - 72f) * scale,
          cardHeight = (pageHeight - 84f) * scale,
          qr = chunk.first(),
          restaurantName = restaurantName,
          drawOuterShadow = true,
          style = style
        )
      } else {
        val marginX = 28f * scale
        val marginY = 30f * scale
        val gap = 16f * scale
        val cellW = ((pageWidth * scale) - marginX * 2 - gap) / 2f
        val cellH = ((pageHeight * scale) - marginY * 2 - gap) / 2f
        chunk.forEachIndexed { idx, qr ->
          val col = idx % 2
          val row = idx / 2
          drawPosterCard(
            canvas = canvas,
            left = marginX + col * (cellW + gap),
            top = marginY + row * (cellH + gap),
            cardWidth = cellW,
            cardHeight = cellH,
            qr = qr,
            restaurantName = restaurantName,
            drawOuterShadow = true,
            style = style
          )
        }
      }
      val baos = java.io.ByteArrayOutputStream()
      bmp.compress(Bitmap.CompressFormat.JPEG, 92, baos)
      val w = bmp.width
      val h = bmp.height
      bmp.recycle()
      Triple(baos.toByteArray(), w, h)
    }

    // Build standards-compliant PDF 1.4 with DCTDecode image streams
    val pdfBytes = java.io.ByteArrayOutputStream()
    val offsets = mutableListOf<Int>()
    fun writeAscii(s: String) = pdfBytes.write(s.toByteArray(Charsets.US_ASCII))
    fun addObj(id: Int, writeBody: () -> Unit) {
      while (offsets.size < id) offsets.add(0)
      offsets[id - 1] = pdfBytes.size()
      writeAscii("$id 0 obj\n")
      writeBody()
      writeAscii("\nendobj\n")
    }

    writeAscii("%PDF-1.4\n")
    val pageObjIds = mutableListOf<Int>()
    var nextId = 3
    val pendingPages = pageImages.map { triple ->
      val pageId = nextId++
      val contentId = nextId++
      val imgId = nextId++
      pageObjIds.add(pageId)
      Triple(triple, Triple(pageId, contentId, imgId), Unit)
    }

    addObj(1) { writeAscii("<< /Type /Catalog /Pages 2 0 R >>") }
    addObj(2) {
      val kids = pageObjIds.joinToString(" ") { "$it 0 R" }
      writeAscii("<< /Type /Pages /Kids [$kids] /Count ${pageObjIds.size} >>")
    }

    pendingPages.forEach { (imgTriple, ids, _) ->
      val (jpegBytes, imgW, imgH) = imgTriple
      val (pageId, contentId, imgId) = ids
      val streamText = "q\n$pageWidth 0 0 $pageHeight 0 0 cm\n/Im1 Do\nQ\n"
      val streamBytes = streamText.toByteArray(Charsets.US_ASCII)

      addObj(pageId) {
        writeAscii(
          "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $pageWidth $pageHeight] " +
            "/Resources << /XObject << /Im1 $imgId 0 R >> >> /Contents $contentId 0 R >>"
        )
      }
      addObj(contentId) {
        writeAscii("<< /Length ${streamBytes.size} >>\nstream\n")
        pdfBytes.write(streamBytes)
        writeAscii("endstream")
      }
      addObj(imgId) {
        writeAscii(
          "<< /Type /XObject /Subtype /Image /Width $imgW /Height $imgH " +
            "/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode " +
            "/Length ${jpegBytes.size} >>\nstream\n"
        )
        pdfBytes.write(jpegBytes)
        writeAscii("\nendstream")
      }
    }

    val xrefOffset = pdfBytes.size()
    val totalObjects = offsets.size + 1
    writeAscii("xref\n0 $totalObjects\n0000000000 65535 f \n")
    offsets.forEach { off ->
      writeAscii("%010d 00000 n \n".format(off))
    }
    writeAscii("trailer\n<< /Size $totalObjects /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")

    FileOutputStream(file).use { out ->
      out.write(pdfBytes.toByteArray())
    }
  }

  private fun saveCopyToDownloads(
    context: Context,
    sourceFile: File,
    displayName: String,
    mimeType: String
  ): String {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
          put(MediaStore.Downloads.DISPLAY_NAME, displayName)
          put(MediaStore.Downloads.MIME_TYPE, mimeType)
          put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ELVORA_QR")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
          resolver.openOutputStream(uri)?.use { out ->
            sourceFile.inputStream().use { input -> input.copyTo(out) }
          }
          "Downloads/ELVORA_QR/$displayName"
        } else {
          sourceFile.absolutePath
        }
      } else {
        sourceFile.absolutePath
      }
    } catch (_: Exception) {
      sourceFile.absolutePath
    }
  }

  fun shareExportedFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
    val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, contentUri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
  }
}
