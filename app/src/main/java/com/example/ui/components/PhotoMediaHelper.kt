package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object PhotoMediaHelper {
  private const val MAX_PHOTO_DIMENSION_PX = 1080
  private const val JPEG_QUALITY = 85

  private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
    var inSampleSize = 1
    while ((width / inSampleSize) > maxDim * 2 || (height / inSampleSize) > maxDim * 2) {
      inSampleSize *= 2
    }
    return inSampleSize.coerceAtLeast(1)
  }

  private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
    val degrees = when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> 90f
      ExifInterface.ORIENTATION_ROTATE_180 -> 180f
      ExifInterface.ORIENTATION_ROTATE_270 -> 270f
      else -> 0f
    }
    if (degrees == 0f) return bitmap
    val matrix = Matrix().apply { postRotate(degrees) }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated !== bitmap) bitmap.recycle()
    return rotated
  }

  private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
    val longest = max(bitmap.width, bitmap.height)
    if (longest <= maxDim) return bitmap
    val ratio = maxDim.toFloat() / longest.toFloat()
    val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
    val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
    val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    if (scaled !== bitmap) bitmap.recycle()
    return scaled
  }

  suspend fun saveUriPhotoToInternalStorage(
    context: Context,
    uri: Uri,
    folder: String,
    prefix: String
  ): String? = withContext(Dispatchers.IO) {
    try {
      val dir = File(context.filesDir, folder).apply { if (!exists()) mkdirs() }
      val destFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")

      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, bounds)
      }

      val orientation = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
          ExifInterface(input).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
          )
        } ?: ExifInterface.ORIENTATION_NORMAL
      } catch (_: Exception) {
        ExifInterface.ORIENTATION_NORMAL
      }

      val sampleSize = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_PHOTO_DIMENSION_PX)
      } else 1

      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val decoded = context.contentResolver.openInputStream(uri)?.use { input ->
        BitmapFactory.decodeStream(input, null, decodeOpts)
      }

      if (decoded != null) {
        val oriented = rotateBitmapIfNeeded(decoded, orientation)
        val finalBitmap = scaleDownIfNeeded(oriented, MAX_PHOTO_DIMENSION_PX)
        FileOutputStream(destFile).use { output ->
          finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        }
        finalBitmap.recycle()
      } else {
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(destFile).use { output -> input.copyTo(output) }
        }
      }
      Uri.fromFile(destFile).toString()
    } catch (_: Exception) {
      uri.toString()
    }
  }

  suspend fun optimizeCapturedPhotoFile(file: File): String = withContext(Dispatchers.IO) {
    try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      val longest = max(bounds.outWidth, bounds.outHeight)
      if (longest > MAX_PHOTO_DIMENSION_PX || file.length() > 350_000L) {
        val orientation = try {
          ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
          )
        } catch (_: Exception) {
          ExifInterface.ORIENTATION_NORMAL
        }
        val sampleSize = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
          calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_PHOTO_DIMENSION_PX)
        } else 1
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
        if (decoded != null) {
          val oriented = rotateBitmapIfNeeded(decoded, orientation)
          val finalBitmap = scaleDownIfNeeded(oriented, MAX_PHOTO_DIMENSION_PX)
          val tempFile = File(file.parentFile, "${file.nameWithoutExtension}_opt.jpg")
          FileOutputStream(tempFile).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
          }
          finalBitmap.recycle()
          if (tempFile.exists() && tempFile.length() > 0L) {
            file.delete()
            tempFile.renameTo(file)
          }
        }
      }
    } catch (_: Exception) {
    }
    Uri.fromFile(file).toString()
  }

  fun createCameraCaptureTarget(
    context: Context,
    folder: String,
    prefix: String
  ): Pair<File, Uri> {
    val dir = File(context.filesDir, folder).apply { if (!exists()) mkdirs() }
    val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
    val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    return file to contentUri
  }
}

class PhotoPickerController(
  val launchCamera: () -> Unit,
  val launchGallery: () -> Unit
)

@Composable
fun rememberPhotoPickerController(
  folder: String,
  prefix: String,
  onPhotoSelected: (String) -> Unit,
  onCameraError: (String) -> Unit
): PhotoPickerController {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val latestOnPhotoSelected by rememberUpdatedState(onPhotoSelected)
  val latestOnCameraError by rememberUpdatedState(onCameraError)
  var pendingCameraFile by remember { mutableStateOf<File?>(null) }

  val galleryLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      coroutineScope.launch {
        val saved = PhotoMediaHelper.saveUriPhotoToInternalStorage(context, uri, folder, prefix)
        if (!saved.isNullOrBlank()) {
          latestOnPhotoSelected(saved)
        }
      }
    }
  }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture()
  ) { success ->
    val file = pendingCameraFile
    pendingCameraFile = null
    if (success && file != null && file.exists() && file.length() > 0L) {
      coroutineScope.launch {
        val savedUri = PhotoMediaHelper.optimizeCapturedPhotoFile(file)
        latestOnPhotoSelected(savedUri)
      }
    } else if (file != null && file.exists() && file.length() == 0L) {
      file.delete()
    }
  }

  fun startCameraCapture() {
    try {
      val (file, contentUri) = PhotoMediaHelper.createCameraCaptureTarget(context, folder, prefix)
      pendingCameraFile = file
      cameraLauncher.launch(contentUri)
    } catch (e: Exception) {
      pendingCameraFile = null
      latestOnCameraError("Could not open camera: ${e.message ?: "Unavailable"}")
    }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      startCameraCapture()
    } else {
      latestOnCameraError("Camera permission is needed to take a photo.")
    }
  }

  return remember(folder, prefix) {
    PhotoPickerController(
      launchCamera = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
          PackageManager.PERMISSION_GRANTED
        if (granted) {
          startCameraCapture()
        } else {
          permissionLauncher.launch(Manifest.permission.CAMERA)
        }
      },
      launchGallery = {
        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      }
    )
  }
}

@Composable
fun StaffAvatar(
  photoUrl: String,
  name: String,
  role: String,
  modifier: Modifier = Modifier,
  initialsFontSize: Int = 20
) {
  val context = LocalContext.current
  val roleTint = when (role.lowercase()) {
    "chef" -> ElvoraPrimary
    "cashier" -> ElvoraBlue
    "manager" -> ElvoraPurple
    else -> ElvoraGreen
  }
  val initials = remember(name) {
    name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2)
      .joinToString("") { it.first().uppercase() }
      .ifBlank { "ST" }
  }

  if (photoUrl.isNotBlank()) {
    val request = remember(photoUrl, context) {
      ImageRequest.Builder(context)
        .data(photoUrl)
        .crossfade(true)
        .build()
    }
    AsyncImage(
      model = request,
      contentDescription = "$name photo",
      contentScale = ContentScale.Crop,
      modifier = modifier.background(roleTint.copy(alpha = 0.12f))
    )
  } else {
    Box(
      modifier = modifier.background(roleTint.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center
    ) {
      Text(
        initials,
        color = roleTint,
        fontWeight = FontWeight.Bold,
        fontSize = initialsFontSize.sp
      )
    }
  }
}

@Composable
fun FullPhotoViewerDialog(
  title: String,
  subtitle: String,
  badgeText: String,
  imageUrl: String,
  isStaff: Boolean,
  staffRole: String = "",
  onEditClick: () -> Unit,
  onDismiss: () -> Unit
) {
  Dialog(onDismissRequest = onDismiss) {
    Card(
      shape = RoundedCornerShape(22.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isStaff) ElvoraBlue.copy(alpha = 0.14f) else ElvoraPrimary.copy(alpha = 0.14f)
          ) {
            Text(
              badgeText,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              color = if (isStaff) ElvoraBlue else ElvoraPrimary,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp
            )
          }
          IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Close Photo")
          }
        }

        if (isStaff) {
          StaffAvatar(
            photoUrl = imageUrl,
            name = title,
            role = staffRole,
            initialsFontSize = 48,
            modifier = Modifier
              .size(230.dp)
              .clip(RoundedCornerShape(18.dp))
              .border(1.dp, ElvoraBorderColor, RoundedCornerShape(18.dp))
          )
        } else {
          DishImage(
            imageUrl = imageUrl,
            contentDescription = title,
            fallbackIconSize = 64.dp,
            modifier = Modifier
              .size(230.dp)
              .clip(RoundedCornerShape(18.dp))
              .border(1.dp, ElvoraBorderColor, RoundedCornerShape(18.dp))
          )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center)
          if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, fontSize = 13.sp, color = ElvoraGrayText, textAlign = TextAlign.Center)
          }
        }

        Button(
          onClick = {
            onDismiss()
            onEditClick()
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
          Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Edit Details & Photo", color = Color.White, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
