package com.example.qr

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.MenuItemEntity
import com.example.data.QrDesignEntity
import com.example.data.RestaurantQrCodeEntity
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.roundToInt

object QrCodeGenerator {

  private val qrBitmapCache = object : LruCache<String, ImageBitmap>(48) {}

  fun getCachedQrImageBitmap(content: String, qrColorHex: String): ImageBitmap? {
    return qrBitmapCache.get("$content|$qrColorHex")
  }

  fun renderQrMatrixImageBitmap(content: String, qrColorHex: String): ImageBitmap {
    val key = "$content|$qrColorHex"
    qrBitmapCache.get(key)?.let { return it }

    val matrix = encodeMatrix(content, 0)
    val count = matrix.width
    val qrInt = parseHexColor(qrColorHex, android.graphics.Color.parseColor("#252525"))
    val pixels = IntArray(count * count)
    for (y in 0 until count) {
      val rowOffset = y * count
      for (x in 0 until count) {
        pixels[rowOffset + x] = if (matrix.get(x, y)) qrInt else android.graphics.Color.WHITE
      }
    }
    val bitmap = Bitmap.createBitmap(pixels, count, count, Bitmap.Config.ARGB_8888)
    val imageBitmap = bitmap.asImageBitmap()
    qrBitmapCache.put(key, imageBitmap)
    return imageBitmap
  }

  fun parseHexColor(hex: String, fallback: Int = android.graphics.Color.BLACK): Int {
    return try {
      android.graphics.Color.parseColor(hex)
    } catch (_: Exception) {
      fallback
    }
  }

  fun parseComposeColor(hex: String, fallback: Color = Color.Black): Color {
    return try {
      Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
      fallback
    }
  }

  fun encodeMatrix(content: String, size: Int = 33): BitMatrix {
    val hints = mapOf(
      EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
      EncodeHintType.MARGIN to 1
    )
    return QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
  }

  fun renderQrPosterBitmap(
    context: Context,
    qr: RestaurantQrCodeEntity,
    design: QrDesignEntity,
    widthPx: Int = 840,
    heightPx: Int = 1120,
    urlResolver: (RestaurantQrCodeEntity) -> String = { it.qrUrl }
  ): Bitmap {
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val bgInt = parseHexColor(design.backgroundColorHex, android.graphics.Color.WHITE)
    val qrInt = parseHexColor(design.qrColorHex, android.graphics.Color.parseColor("#252525"))
    val borderInt = parseHexColor(design.borderColorHex, android.graphics.Color.parseColor("#C8102E"))
    val isDarkBg = (android.graphics.Color.red(bgInt) * 0.299 + android.graphics.Color.green(bgInt) * 0.587 + android.graphics.Color.blue(bgInt) * 0.114) < 128
    val primaryTextInt = if (isDarkBg) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#1F2937")
    val mutedTextInt = if (isDarkBg) android.graphics.Color.LTGRAY else android.graphics.Color.parseColor("#6B7280")

    // Outer card background
    canvas.drawColor(bgInt)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val margin = 34f
    val cardRect = RectF(margin, margin, widthPx - margin, heightPx - margin)

    if (design.showBorder) {
      paint.style = Paint.Style.STROKE
      paint.color = borderInt
      paint.strokeWidth = when (design.frameStyle) {
        "Tabletop Tent" -> 16f
        "Badge Frame" -> 10f
        else -> 6f
      }
      canvas.drawRoundRect(cardRect, 40f, 40f, paint)
    }

    // Header band for Badge Frame / Tabletop Tent
    var yCursor = 95f
    if (design.frameStyle == "Badge Frame" || design.frameStyle == "Tabletop Tent") {
      paint.style = Paint.Style.FILL
      paint.color = borderInt
      val headerRect = RectF(margin + 24f, 64f, widthPx - margin - 24f, 134f)
      canvas.drawRoundRect(headerRect, 24f, 24f, paint)
      paint.color = android.graphics.Color.WHITE
      paint.textSize = 34f
      paint.textAlign = Paint.Align.CENTER
      paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      canvas.drawText(design.headerText.uppercase(), widthPx / 2f, 111f, paint)
      yCursor = 186f
    } else {
      paint.style = Paint.Style.FILL
      paint.color = borderInt
      paint.textSize = 32f
      paint.textAlign = Paint.Align.CENTER
      paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      canvas.drawText(design.headerText.uppercase(), widthPx / 2f, 108f, paint)
      yCursor = 160f
    }

    // Logo + Restaurant Name
    if (design.showLogo) {
      try {
        val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.ic_elvora_logo)
        if (logoBitmap != null) {
          val logoSize = 86
          val scaled = Bitmap.createScaledBitmap(logoBitmap, logoSize, logoSize, true)
          canvas.drawBitmap(scaled, (widthPx - logoSize) / 2f, yCursor - 10f, null)
          yCursor += logoSize + 28f
        }
      } catch (_: Exception) {
        yCursor += 20f
      }
    }

    paint.style = Paint.Style.FILL
    paint.color = primaryTextInt
    paint.textSize = 38f
    paint.textAlign = Paint.Align.CENTER
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText(design.restaurantDisplayName.take(28), widthPx / 2f, yCursor, paint)
    yCursor += 44f

    // QR Code white quiet-zone container for guaranteed scan reliability
    val qrBoxSize = 460f
    val qrLeft = (widthPx - qrBoxSize) / 2f
    val qrTop = yCursor + 12f
    paint.color = android.graphics.Color.WHITE
    paint.style = Paint.Style.FILL
    canvas.drawRoundRect(
      RectF(qrLeft - 22f, qrTop - 22f, qrLeft + qrBoxSize + 22f, qrTop + qrBoxSize + 22f),
      28f,
      28f,
      paint
    )
    if (!isDarkBg) {
      paint.style = Paint.Style.STROKE
      paint.color = android.graphics.Color.parseColor("#E5E7EB")
      paint.strokeWidth = 3f
      canvas.drawRoundRect(
        RectF(qrLeft - 22f, qrTop - 22f, qrLeft + qrBoxSize + 22f, qrTop + qrBoxSize + 22f),
        28f,
        28f,
        paint
      )
    }

    val resolvedUrl = urlResolver(qr)
    val matrix = encodeMatrix(resolvedUrl, 0)
    val mWidth = matrix.width
    val cellSize = qrBoxSize / mWidth.toFloat()
    paint.style = Paint.Style.FILL
    paint.color = qrInt
    for (y in 0 until mWidth) {
      for (x in 0 until mWidth) {
        if (matrix.get(x, y)) {
          canvas.drawRect(
            qrLeft + x * cellSize,
            qrTop + y * cellSize,
            qrLeft + (x + 1) * cellSize + 0.5f,
            qrTop + (y + 1) * cellSize + 0.5f,
            paint
          )
        }
      }
    }

    yCursor = qrTop + qrBoxSize + 72f

    // Table Number Badge
    if (design.showTableNumber) {
      val badgeLabel = if (qr.qrType == "TABLE") "${qr.tableNumber} • ${qr.tableLabel}" else qr.tableLabel
      paint.style = Paint.Style.FILL
      paint.color = borderInt
      val pillWidth = (badgeLabel.length * 22f + 80f).coerceIn(260f, widthPx - 120f)
      val pillRect = RectF((widthPx - pillWidth) / 2f, yCursor - 42f, (widthPx + pillWidth) / 2f, yCursor + 18f)
      canvas.drawRoundRect(pillRect, 30f, 30f, paint)
      paint.color = android.graphics.Color.WHITE
      paint.textSize = 30f
      paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      canvas.drawText(badgeLabel, widthPx / 2f, yCursor - 2f, paint)
      yCursor += 58f
    }

    // Scan message & Footer
    paint.color = primaryTextInt
    paint.textSize = 24f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    canvas.drawText(design.scanMessage.take(46), widthPx / 2f, yCursor, paint)
    yCursor += 44f

    paint.color = mutedTextInt
    paint.textSize = 21f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    canvas.drawText(design.footerText, widthPx / 2f, heightPx - 76f, paint)

    paint.textSize = 16f
    paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    canvas.drawText(resolvedUrl.removePrefix("https://").removePrefix("http://"), widthPx / 2f, heightPx - 48f, paint)

    return bitmap
  }

  fun generateQrSvgString(
    qr: RestaurantQrCodeEntity,
    design: QrDesignEntity,
    urlResolver: (RestaurantQrCodeEntity) -> String = { it.qrUrl }
  ): String {
    val matrix = encodeMatrix(urlResolver(qr), 0)
    val size = matrix.width
    val qrAreaSize = 320
    val cell = qrAreaSize.toDouble() / size.toDouble()
    val qrOffsetX = 90.0
    val qrOffsetY = 175.0
    val tableText = if (qr.qrType == "TABLE") "${qr.tableNumber} - ${qr.tableLabel}" else qr.tableLabel
    val safeName = escapeXml(design.restaurantDisplayName)
    val safeHeader = escapeXml(design.headerText)
    val safeMsg = escapeXml(design.scanMessage)
    val safeFooter = escapeXml(design.footerText)
    val safeTable = escapeXml(tableText)

    return buildString {
      appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
      appendLine("""<svg xmlns="http://www.w3.org/2000/svg" width="500" height="680" viewBox="0 0 500 680">""")
      appendLine("""  <rect x="0" y="0" width="500" height="680" rx="24" fill="${design.backgroundColorHex}" />""")
      if (design.showBorder) {
        appendLine("""  <rect x="16" y="16" width="468" height="648" rx="20" fill="none" stroke="${design.borderColorHex}" stroke-width="5" />""")
      }
      appendLine("""  <text x="250" y="70" text-anchor="middle" font-family="sans-serif" font-size="22" font-weight="bold" fill="${design.borderColorHex}">$safeHeader</text>""")
      appendLine("""  <text x="250" y="114" text-anchor="middle" font-family="sans-serif" font-size="24" font-weight="bold" fill="#252525">$safeName</text>""")
      appendLine("""  <rect x="74" y="159" width="352" height="352" rx="16" fill="#FFFFFF" stroke="#E5E7EB" stroke-width="2" />""")
      for (y in 0 until size) {
        for (x in 0 until size) {
          if (matrix.get(x, y)) {
            val px = String.format("%.2f", qrOffsetX + x * cell)
            val py = String.format("%.2f", qrOffsetY + y * cell)
            val ps = String.format("%.2f", cell + 0.15)
            appendLine("""  <rect x="$px" y="$py" width="$ps" height="$ps" fill="${design.qrColorHex}" />""")
          }
        }
      }
      if (design.showTableNumber) {
        appendLine("""  <rect x="115" y="534" width="270" height="42" rx="21" fill="${design.borderColorHex}" />""")
        appendLine("""  <text x="250" y="561" text-anchor="middle" font-family="sans-serif" font-size="18" font-weight="bold" fill="#FFFFFF">$safeTable</text>""")
      }
      appendLine("""  <text x="250" y="608" text-anchor="middle" font-family="sans-serif" font-size="14" fill="#374151">$safeMsg</text>""")
      appendLine("""  <text x="250" y="638" text-anchor="middle" font-family="sans-serif" font-size="13" font-weight="bold" fill="#6B7280">$safeFooter</text>""")
      appendLine("""</svg>""")
    }
  }

  private fun escapeXml(input: String): String = input
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")

  private fun exportDir(context: Context): File =
    File(context.filesDir, "qr_exports").apply { if (!exists()) mkdirs() }

  fun exportSingleQrPng(
    context: Context,
    qr: RestaurantQrCodeEntity,
    design: QrDesignEntity,
    urlResolver: (RestaurantQrCodeEntity) -> String = { it.qrUrl }
  ): File {
    val file = File(exportDir(context), "ELVORA_${qr.tableNumber}_${System.currentTimeMillis()}.png")
    val bitmap = renderQrPosterBitmap(context, qr, design, urlResolver = urlResolver)
    FileOutputStream(file).use { out ->
      bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    bitmap.recycle()
    return file
  }

  fun exportSingleQrSvg(
    context: Context,
    qr: RestaurantQrCodeEntity,
    design: QrDesignEntity,
    urlResolver: (RestaurantQrCodeEntity) -> String = { it.qrUrl }
  ): File {
    val file = File(exportDir(context), "ELVORA_${qr.tableNumber}_${System.currentTimeMillis()}.svg")
    file.writeText(generateQrSvgString(qr, design, urlResolver))
    return file
  }

  fun exportSingleQrPdf(
    context: Context,
    qr: RestaurantQrCodeEntity,
    design: QrDesignEntity,
    urlResolver: (RestaurantQrCodeEntity) -> String = { it.qrUrl }
  ): File {
    val file = File(exportDir(context), "ELVORA_${qr.tableNumber}_${System.currentTimeMillis()}.pdf")
    val document = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 portrait
    val page = document.startPage(pageInfo)
    val poster = renderQrPosterBitmap(context, qr, design, 700, 960, urlResolver)
    val dest = Rect(62, 60, 533, 780)
    page.canvas.drawBitmap(poster, null, dest, null)
    document.finishPage(page)
    poster.recycle()
    FileOutputStream(file).use { out -> document.writeTo(out) }
    document.close()
    return file
  }

  fun exportAllTablesA4Pdf(
    context: Context,
    qrCodes: List<RestaurantQrCodeEntity>,
    design: QrDesignEntity,
    urlResolver: (RestaurantQrCodeEntity) -> String = { it.qrUrl }
  ): File {
    val file = File(exportDir(context), "ELVORA_All_Table_QRs_A4_${System.currentTimeMillis()}.pdf")
    val document = PdfDocument()
    val pageW = 595
    val pageH = 842
    val cols = 2
    val rows = 3
    val perPage = cols * rows
    val chunks = qrCodes.ifEmpty { emptyList() }.chunked(perPage)

    val marginX = 28
    val marginY = 34
    val gapX = 16
    val gapY = 16
    val cardW = (pageW - marginX * 2 - gapX) / cols
    val cardH = (pageH - marginY * 2 - gapY * (rows - 1)) / rows

    chunks.forEachIndexed { pageIndex, pageItems ->
      val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex + 1).create()
      val page = document.startPage(pageInfo)
      pageItems.forEachIndexed { idx, qr ->
        val col = idx % cols
        val row = idx / cols
        val left = marginX + col * (cardW + gapX)
        val top = marginY + row * (cardH + gapY)
        val poster = renderQrPosterBitmap(context, qr, design, 540, 720, urlResolver)
        page.canvas.drawBitmap(poster, null, Rect(left, top, left + cardW, top + cardH), null)
        poster.recycle()
      }
      document.finishPage(page)
    }

    FileOutputStream(file).use { out -> document.writeTo(out) }
    document.close()
    return file
  }

  fun shareExportedFile(context: Context, file: File, mimeType: String, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, title)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
  }

  fun printPdfFile(context: Context, jobName: String, pdfFile: File) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val adapter = object : PrintDocumentAdapter() {
      override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: android.os.Bundle?
      ) {
        if (cancellationSignal?.isCanceled == true) {
          callback?.onLayoutCancelled()
          return
        }
        val info = PrintDocumentInfo.Builder(pdfFile.name)
          .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
          .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
          .build()
        callback?.onLayoutFinished(info, true)
      }

      override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?
      ) {
        try {
          FileInputStream(pdfFile).use { input ->
            FileOutputStream(destination?.fileDescriptor).use { output ->
              input.copyTo(output)
            }
          }
          callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
          callback?.onWriteFailed(e.message)
        }
      }
    }
    printManager.print(jobName, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
  }
}

@Composable
fun ScannableQrCodeCanvas(
  content: String,
  qrColorHex: String,
  modifier: Modifier = Modifier
) {
  val cached = remember(content, qrColorHex) {
    QrCodeGenerator.getCachedQrImageBitmap(content, qrColorHex)
  }
  val qrImageBitmap by produceState<ImageBitmap?>(initialValue = cached, key1 = content, key2 = qrColorHex) {
    if (value == null) {
      value = withContext(Dispatchers.Default) {
        QrCodeGenerator.renderQrMatrixImageBitmap(content, qrColorHex)
      }
    }
  }

  Canvas(modifier = modifier) {
    drawRect(color = Color.White, size = size)
    val img = qrImageBitmap
    if (img != null) {
      drawImage(
        image = img,
        dstSize = IntSize(
          width = size.width.roundToInt().coerceAtLeast(1),
          height = size.height.roundToInt().coerceAtLeast(1)
        ),
        filterQuality = FilterQuality.None
      )
    }
  }
}
