package com.example.payment

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.R
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

data class FraudAnalysisResult(
  val riskScore: Int,
  val flags: List<String>,
  val hasCriticalAnomaly: Boolean
) {
  val summary: String
    get() = if (flags.isEmpty()) "No tampering or mismatch flags detected." else flags.joinToString(" | ")
}

data class StoredPaymentProofResult(
  val success: Boolean,
  val localFilePath: String = "",
  val fileName: String = "",
  val mimeType: String = "",
  val fileSizeBytes: Long = 0L,
  val sha256Hash: String = "",
  val fraudAnalysis: FraudAnalysisResult = FraudAnalysisResult(0, emptyList(), false),
  val errorMessage: String = ""
)

object PaymentFraudAnalyzer {
  private val editorSignatures = listOf(
    "photoshop",
    "adobe",
    "canva",
    "gimp",
    "picsart",
    "snapseed",
    "pixlr",
    "lightroom",
    "illustrator",
    "coreldraw",
    "paint.net",
    "fotor",
    "remove.bg"
  )

  private val forbiddenDummyTxTokens = setOf(
    "TEST", "TEST123", "FAKE", "FAKE123", "000000", "111111", "123456",
    "12345678", "SAMPLE", "DEMO", "ADMIN", "NA", "NONE", "NULL"
  )

  fun isValidTransactionReferenceSyntax(txRef: String): Boolean {
    val clean = txRef.trim()
    if (clean.length < 6 || clean.length > 64) return false
    if (!clean.matches(Regex("^[A-Za-z0-9._\\-/]+$"))) return false
    if (clean.uppercase(Locale.US) in forbiddenDummyTxTokens) return false
    val uniqueChars = clean.lowercase(Locale.US).toSet().size
    return uniqueChars >= 3
  }

  fun computeSha256(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun detectFileKindFromMagicBytes(bytes: ByteArray): String? {
    if (bytes.size < 4) return null
    val b0 = bytes[0].toInt() and 0xFF
    val b1 = bytes[1].toInt() and 0xFF
    val b2 = bytes[2].toInt() and 0xFF
    val b3 = bytes[3].toInt() and 0xFF
    return when {
      b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF -> "image/jpeg"
      b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47 -> "image/png"
      b0 == 0x25 && b1 == 0x50 && b2 == 0x44 && b3 == 0x46 -> "application/pdf"
      else -> null
    }
  }

  /**
   * Supporting anti-fraud and tampering analysis for submitted evidence & fields.
   * Note: Supporting checks ONLY — never proves a genuine bank transfer by itself.
   */
  fun analyzeEvidence(
    fileBytes: ByteArray?,
    declaredMimeType: String,
    transactionRef: String,
    submittedAmountNpr: Double,
    expectedPlanAmountNpr: Double,
    paymentDateTimeMillis: Long,
    nowMillis: Long = System.currentTimeMillis(),
    extractedTextHint: String = ""
  ): FraudAnalysisResult {
    val flags = mutableListOf<String>()
    var score = 0
    var critical = false

    // 1. Transaction ID syntax validation
    if (!isValidTransactionReferenceSyntax(transactionRef)) {
      flags.add("Invalid or suspicious Transaction ID format")
      score += 40
      critical = true
    }

    // 2. Amount mismatch check
    if (expectedPlanAmountNpr <= 0.0 || abs(submittedAmountNpr - expectedPlanAmountNpr) >= 0.01) {
      flags.add(
        "Submitted amount NPR %.2f does not match plan amount NPR %.2f".format(
          submittedAmountNpr,
          expectedPlanAmountNpr
        )
      )
      score += 45
      critical = true
    }

    // 3. Payment timestamp sanity check
    val maxFutureDriftMs = 10L * 60L * 1000L
    val maxPastWindowMs = 60L * 24L * 60L * 60L * 1000L
    if (paymentDateTimeMillis > nowMillis + maxFutureDriftMs) {
      flags.add("Payment timestamp is set in the future")
      score += 25
    } else if (paymentDateTimeMillis < nowMillis - maxPastWindowMs) {
      flags.add("Payment timestamp is older than 60 days")
      score += 20
    }

    // 4. Uploaded evidence file checks
    if (fileBytes == null || fileBytes.isEmpty()) {
      flags.add("Missing payment screenshot or PDF receipt")
      score += 35
      critical = true
    } else {
      if (fileBytes.size < 512) {
        flags.add("Uploaded evidence file is too small or corrupt (${fileBytes.size} bytes)")
        score += 35
        critical = true
      }

      val detectedMime = detectFileKindFromMagicBytes(fileBytes)
      if (detectedMime == null) {
        flags.add("Unsupported or spoofed file header (must be genuine JPG, PNG, or PDF)")
        score += 45
        critical = true
      } else if (
        declaredMimeType.isNotBlank() &&
        !declaredMimeType.equals(detectedMime, ignoreCase = true) &&
        !(declaredMimeType.equals("image/jpg", ignoreCase = true) && detectedMime == "image/jpeg")
      ) {
        flags.add("File extension/MIME ($declaredMimeType) mismatches actual file bytes ($detectedMime)")
        score += 30
      }

      // Inspect raw metadata / header text for image editing tools (Photoshop, Canva, GIMP, etc.)
      val headerSnippet = fileBytes
        .take(32768)
        .toByteArray()
        .toString(Charsets.ISO_8859_1)
        .lowercase(Locale.US)
      val detectedEditors = editorSignatures.filter { headerSnippet.contains(it) }
      if (detectedEditors.isNotEmpty()) {
        flags.add("Suspicious editing software metadata found (${detectedEditors.joinToString()})")
        score += 40
      }

      // Check image dimensions if it is an image
      if (detectedMime == "image/jpeg" || detectedMime == "image/png") {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
          BitmapFactory.decodeByteArray(fileBytes, 0, fileBytes.size, opts)
          if (opts.outWidth in 1..159 || opts.outHeight in 1..159) {
            flags.add("Screenshot resolution is abnormally low (${opts.outWidth}x${opts.outHeight})")
            score += 25
          }
        } catch (_: Throwable) {
        }
      }
    }

    // 5. Supporting OCR/text mismatch heuristic if OCR text was supplied (never treated as payment proof)
    if (extractedTextHint.isNotBlank()) {
      val normalizedText = extractedTextHint.lowercase(Locale.US)
      val cleanTx = transactionRef.trim().lowercase(Locale.US)
      if (cleanTx.length >= 6 && !normalizedText.contains(cleanTx)) {
        flags.add("OCR text hint does not contain entered Transaction ID '$transactionRef'")
        score += 20
      }
      val expectedIntStr = expectedPlanAmountNpr.toInt().toString()
      if (expectedPlanAmountNpr > 0.0 && !normalizedText.contains(expectedIntStr)) {
        flags.add("OCR text hint does not clearly show expected amount $expectedIntStr")
        score += 20
      }
    }

    return FraudAnalysisResult(
      riskScore = score.coerceIn(0, 100),
      flags = flags.distinct(),
      hasCriticalAnomaly = critical
    )
  }
}

object PaymentEvidenceManager {
  private const val MAX_UPLOAD_BYTES = 10L * 1024L * 1024L // 10 MB

  fun storeAndValidateProofFromUri(
    context: Context,
    uri: Uri,
    transactionRef: String,
    submittedAmountNpr: Double,
    expectedPlanAmountNpr: Double,
    paymentDateTimeMillis: Long
  ): StoredPaymentProofResult {
    return try {
      val resolver = context.contentResolver
      val rawMime = resolver.getType(uri).orEmpty()
      val originalName = queryDisplayName(context, uri) ?: "payment_proof"
      val extFromName = originalName.substringAfterLast('.', "").lowercase(Locale.US)

      val inputBytes = resolver.openInputStream(uri)?.use { stream ->
        val buffer = stream.readBytes()
        if (buffer.size.toLong() > MAX_UPLOAD_BYTES) {
          return StoredPaymentProofResult(
            success = false,
            errorMessage = "Payment proof exceeds maximum 10 MB limit."
          )
        }
        buffer
      } ?: return StoredPaymentProofResult(
        success = false,
        errorMessage = "Could not read selected file."
      )

      val detectedMime = PaymentFraudAnalyzer.detectFileKindFromMagicBytes(inputBytes)
      val allowedExtensions = setOf("jpg", "jpeg", "png", "pdf")
      val allowedMimes = setOf("image/jpeg", "image/jpg", "image/png", "application/pdf")

      val mimeAllowed = rawMime.isBlank() || rawMime.lowercase(Locale.US) in allowedMimes
      val extAllowed = extFromName.isBlank() || extFromName in allowedExtensions
      if (detectedMime == null || (!mimeAllowed && !extAllowed)) {
        return StoredPaymentProofResult(
          success = false,
          errorMessage = "Only genuine JPG, JPEG, PNG, or PDF payment proofs are accepted."
        )
      }

      val finalExt = when (detectedMime) {
        "image/png" -> "png"
        "application/pdf" -> "pdf"
        else -> if (extFromName == "jpeg") "jpeg" else "jpg"
      }

      val proofsDir = File(context.filesDir, "payment_proofs").apply { mkdirs() }
      val targetFile = File(proofsDir, "proof_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$finalExt")
      FileOutputStream(targetFile).use { it.write(inputBytes) }

      val sha256 = PaymentFraudAnalyzer.computeSha256(inputBytes)
      val fraudResult = PaymentFraudAnalyzer.analyzeEvidence(
        fileBytes = inputBytes,
        declaredMimeType = rawMime.ifBlank { detectedMime },
        transactionRef = transactionRef,
        submittedAmountNpr = submittedAmountNpr,
        expectedPlanAmountNpr = expectedPlanAmountNpr,
        paymentDateTimeMillis = paymentDateTimeMillis
      )

      StoredPaymentProofResult(
        success = true,
        localFilePath = targetFile.absolutePath,
        fileName = originalName,
        mimeType = detectedMime,
        fileSizeBytes = inputBytes.size.toLong(),
        sha256Hash = sha256,
        fraudAnalysis = fraudResult
      )
    } catch (e: Throwable) {
      StoredPaymentProofResult(
        success = false,
        errorMessage = "Failed to save payment proof: ${e.message ?: "Unknown error"}"
      )
    }
  }

  private fun queryDisplayName(context: Context, uri: Uri): String? {
    return try {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    } catch (_: Throwable) {
      uri.lastPathSegment
    }
  }

  fun openProofWithExternalViewer(context: Context, localPath: String, mimeType: String): Boolean {
    return try {
      val file = File(localPath)
      if (!file.exists()) return false
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val resolvedMime = mimeType.ifBlank {
        val ext = file.extension.lowercase(Locale.US)
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
      }
      val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, resolvedMime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(Intent.createChooser(intent, "Open Payment Evidence").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      true
    } catch (_: Throwable) {
      false
    }
  }

  fun downloadMachhapuchchhreQr(context: Context): Pair<Boolean, String> {
    return try {
      val fileName = "Machhapuchchhre_Bank_ELVORA_QR_${System.currentTimeMillis() / 1000}.jpg"
      val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.qr_machhapuchchhre_bank)
        ?: return false to "QR image resource could not be loaded."

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
          put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
          put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ELVORA")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
          context.contentResolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
          }
          return true to "Machhapuchchhre Bank QR saved to Pictures/ELVORA ($fileName)"
        }
      }

      val downloadDir = File(context.filesDir, "qr_downloads").apply { mkdirs() }
      val outFile = File(downloadDir, fileName)
      FileOutputStream(outFile).use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
      }
      val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
      val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, shareUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(Intent.createChooser(shareIntent, "Save Machhapuchchhre Bank QR").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      true to "QR prepared for saving ($fileName)"
    } catch (e: Throwable) {
      false to "Could not save QR image: ${e.message ?: "Unknown error"}"
    }
  }

  fun decodeMachhapuchchhreQrPayload(context: Context): String? {
    return try {
      val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.qr_machhapuchchhre_bank) ?: return null
      val width = bitmap.width
      val height = bitmap.height
      val pixels = IntArray(width * height)
      bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
      val source = RGBLuminanceSource(width, height, pixels)
      val result = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)))
      result.text?.takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
      null
    }
  }
}
