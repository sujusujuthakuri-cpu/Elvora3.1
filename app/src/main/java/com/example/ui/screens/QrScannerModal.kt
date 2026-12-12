package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.qr.QrCodeDecoder
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

@Composable
fun QrScannerDialog(
  onDismiss: () -> Unit,
  onScanUrl: (String, onError: (String) -> Unit) -> Unit
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()

  var hasCameraPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    )
  }
  var permissionRequested by remember { mutableStateOf(false) }
  var cameraUnavailableMessage by remember { mutableStateOf<String?>(null) }
  var boundCamera by remember { mutableStateOf<Camera?>(null) }
  var torchEnabled by remember { mutableStateOf(false) }

  var isHandlingScan by remember { mutableStateOf(false) }
  var lastScanAttemptTime by remember { mutableLongStateOf(0L) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var showManualEntry by remember { mutableStateOf(false) }
  var qrUrlInput by remember { mutableStateOf("") }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    hasCameraPermission = granted
    permissionRequested = true
  }

  LaunchedEffect(Unit) {
    if (!hasCameraPermission && !permissionRequested) {
      permissionRequested = true
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  fun processScannedPayload(rawValue: String) {
    val now = System.currentTimeMillis()
    if (isHandlingScan || (now - lastScanAttemptTime < 1500L)) return
    lastScanAttemptTime = now
    isHandlingScan = true
    errorMessage = null
    onScanUrl(rawValue) { err ->
      errorMessage = err
      isHandlingScan = false
    }
  }

  val galleryQrPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      errorMessage = null
      coroutineScope.launch {
        val decoded = withContext(Dispatchers.IO) { QrCodeDecoder.decodeFromUri(context, uri) }
        if (decoded.isNullOrBlank()) {
          errorMessage = "No valid QR code detected in this image. Please try another QR photo."
        } else {
          lastScanAttemptTime = 0L
          isHandlingScan = false
          processScannedPayload(decoded)
        }
      }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black)
    ) {
      if (hasCameraPermission && cameraUnavailableMessage == null) {
        val previewView = remember {
          PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
          }
        }
        val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

        DisposableEffect(lifecycleOwner, hasCameraPermission) {
          val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
          var cameraProvider: ProcessCameraProvider? = null

          cameraProviderFuture.addListener(
            {
              try {
                val provider = cameraProviderFuture.get()
                cameraProvider = provider

                val preview = Preview.Builder().build().also {
                  it.surfaceProvider = previewView.surfaceProvider
                }

                val resolutionSelector = ResolutionSelector.Builder()
                  .setResolutionStrategy(
                    ResolutionStrategy(
                      Size(1280, 720),
                      ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                    )
                  )
                  .build()

                val imageAnalysis = ImageAnalysis.Builder()
                  .setResolutionSelector(resolutionSelector)
                  .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                  .build()

                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                  try {
                    if (!isHandlingScan) {
                      val decoded = QrCodeDecoder.decodeFromYuvImageProxy(imageProxy)
                      if (!decoded.isNullOrBlank()) {
                        ContextCompat.getMainExecutor(context).execute {
                          processScannedPayload(decoded)
                        }
                      }
                    }
                  } finally {
                    imageProxy.close()
                  }
                }

                provider.unbindAll()
                val selector = when {
                  provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                  provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                  else -> null
                }

                if (selector == null) {
                  cameraUnavailableMessage = "No camera hardware available on this device."
                } else {
                  val cam = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
                  boundCamera = cam
                }
              } catch (e: Exception) {
                cameraUnavailableMessage = e.localizedMessage ?: "Unable to start camera preview."
              }
            },
            ContextCompat.getMainExecutor(context)
          )

          onDispose {
            try {
              cameraProvider?.unbindAll()
            } catch (_: Exception) {
            }
            analysisExecutor.shutdown()
            boundCamera = null
          }
        }

        AndroidView(
          factory = { previewView },
          modifier = Modifier.fillMaxSize()
        )

        // Scanner reticle overlay with animated scan beam
        QrViewfinderOverlay(modifier = Modifier.fillMaxSize())
      } else {
        // Permission denied / camera hardware unavailable state
        Column(
          modifier = Modifier
            .align(Alignment.Center)
            .padding(horizontal = 28.dp)
            .widthIn(max = 420.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Box(
            modifier = Modifier
              .size(76.dp)
              .background(ElvoraPrimary.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              Icons.Default.QrCodeScanner,
              contentDescription = null,
              tint = ElvoraPrimary,
              modifier = Modifier.size(40.dp)
            )
          }
          Text(
            text = if (!hasCameraPermission) "Camera Access Needed" else "Camera Unavailable",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            textAlign = TextAlign.Center
          )
          Text(
            text = cameraUnavailableMessage
              ?: "Allow camera permission to scan the restaurant table QR code and open your live digital menu.",
            color = Color.LightGray,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
          )
          if (!hasCameraPermission) {
            Button(
              onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("allow_camera_button")
            ) {
              Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Color.White)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Allow Camera to Scan", color = Color.White, fontWeight = FontWeight.Bold)
            }
          }

          // 1-Tap Direct Menu Open (Emulator / Direct Access)
          Button(
            onClick = { processScannedPayload("T-01") },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraGold),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_table_1_direct")
          ) {
            Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open Table 1 Menu Directly", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          }

          Text(
            text = "Or choose a table to browse menu:",
            color = Color.LightGray,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            listOf("T-01" to "Table 1", "T-02" to "Table 2", "T-03" to "Table 3", "TAK-01" to "Takeaway").forEach { (code, label) ->
              OutlinedButton(
                onClick = { processScannedPayload(code) },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).testTag("quick_table_$code")
              ) {
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }
          }
        }
      }

      // Top overlay bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .align(Alignment.TopCenter),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .size(48.dp)
            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
            .testTag("close_qr_scanner")
        ) {
          Icon(Icons.Default.Close, contentDescription = "Close Scanner", tint = Color.White)
        }

        Surface(
          shape = RoundedCornerShape(20.dp),
          color = Color.Black.copy(alpha = 0.55f)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(18.dp))
            Text("Scan Table QR", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          }
        }

        val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
        if (hasFlash && hasCameraPermission) {
          IconButton(
            onClick = {
              val next = !torchEnabled
              torchEnabled = next
              boundCamera?.cameraControl?.enableTorch(next)
            },
            modifier = Modifier
              .size(48.dp)
              .background(
                if (torchEnabled) ElvoraPrimary else Color.Black.copy(alpha = 0.55f),
                CircleShape
              )
          ) {
            Icon(
              if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
              contentDescription = "Toggle Flashlight",
              tint = Color.White
            )
          }
        } else {
          Spacer(modifier = Modifier.size(48.dp))
        }
      }

      // Bottom guidance, error feedback, gallery QR scan & manual fallback
      Column(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .fillMaxWidth()
          .widthIn(max = 560.dp)
          .navigationBarsPadding()
          .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        errorMessage?.let { err ->
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = ElvoraPrimary,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Text(err, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
          }
        }

        if (hasCameraPermission && cameraUnavailableMessage == null) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Black.copy(alpha = 0.6f)
          ) {
            Text(
              text = if (isHandlingScan) "Opening restaurant menu..." else "Point camera at the restaurant table QR code",
              color = Color.White,
              fontSize = 13.sp,
              fontWeight = FontWeight.Medium,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
          }
        }

        AnimatedVisibility(visible = showManualEntry) {
          Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
          ) {
            Column(
              modifier = Modifier.padding(14.dp).fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              OutlinedTextField(
                value = qrUrlInput,
                onValueChange = {
                  qrUrlInput = it
                  errorMessage = null
                },
                label = { Text("QR Link or Code") },
                placeholder = { Text("https://elvora.com/menu/...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("qr_url_input")
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Text("Quick inputs:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf("T-01", "T-02", "T-03", "Takeaway").forEach { sample ->
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ElvoraPrimary.copy(alpha = 0.12f),
                    modifier = Modifier.clickable {
                      qrUrlInput = sample
                      errorMessage = null
                    }
                  ) {
                    Text(
                      text = sample,
                      fontSize = 11.sp,
                      color = ElvoraPrimary,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                  }
                }
              }
              Button(
                onClick = {
                  if (qrUrlInput.isBlank()) {
                    errorMessage = "Please enter a valid QR link or table token."
                  } else {
                    lastScanAttemptTime = 0L
                    isHandlingScan = false
                    processScannedPayload(qrUrlInput)
                  }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_qr_url_button")
              ) {
                Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Real Menu", color = Color.White, fontWeight = FontWeight.Bold)
              }
            }
          }
        }

        // Quick Table Direct Access (Always available for emulator and fast testing)
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color.Black.copy(alpha = 0.65f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text("Tables:", color = ElvoraGold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp))
            listOf("T-01" to "Table 1", "T-02" to "Table 2", "T-03" to "Table 3", "TAK-01" to "Takeaway").forEach { (code, label) ->
              FilledTonalButton(
                onClick = { processScannedPayload(code) },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                  containerColor = Color.White.copy(alpha = 0.2f),
                  contentColor = Color.White
                ),
                modifier = Modifier.weight(1f).height(34.dp).testTag("bottom_quick_table_$code")
              ) {
                Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Button(
            onClick = {
              galleryQrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.16f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(50.dp).testTag("scan_qr_from_gallery")
          ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Scan QR Photo", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          }

          Button(
            onClick = { showManualEntry = !showManualEntry },
            colors = ButtonDefaults.buttonColors(
              containerColor = if (showManualEntry) ElvoraPrimary else Color.White.copy(alpha = 0.16f)
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(50.dp).testTag("toggle_manual_qr_entry")
          ) {
            Icon(Icons.Default.Link, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Enter QR Link", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          }
        }
      }
    }
  }
}

@Composable
private fun QrViewfinderOverlay(modifier: Modifier = Modifier) {
  val infiniteTransition = rememberInfiniteTransition(label = "qr_scan_line")
  val scanProgress by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2000, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "scan_progress"
  )

  Canvas(
    modifier = modifier.graphicsLayer {
      compositingStrategy = CompositingStrategy.Offscreen
    }
  ) {
    val boxSize = (minOf(size.width, size.height) * 0.66f).coerceIn(200f, 760f)
    val left = (size.width - boxSize) / 2f
    val top = (size.height - boxSize) / 2f - size.height * 0.04f
    val right = left + boxSize
    val bottom = top + boxSize

    // Dim surrounding background
    drawRect(color = Color.Black.copy(alpha = 0.56f))

    // Punch transparent viewfinder cutout
    drawRoundRect(
      color = Color.Transparent,
      topLeft = Offset(left, top),
      size = androidx.compose.ui.geometry.Size(boxSize, boxSize),
      cornerRadius = CornerRadius(28f, 28f),
      blendMode = BlendMode.Clear
    )

    // Corner brackets
    val cornerLen = 46f
    val stroke = 9f
    val bracketColor = ElvoraPrimary

    // Top-left
    drawLine(bracketColor, Offset(left, top + 14f), Offset(left, top + cornerLen), stroke, StrokeCap.Round)
    drawLine(bracketColor, Offset(left + 14f, top), Offset(left + cornerLen, top), stroke, StrokeCap.Round)
    // Top-right
    drawLine(bracketColor, Offset(right, top + 14f), Offset(right, top + cornerLen), stroke, StrokeCap.Round)
    drawLine(bracketColor, Offset(right - 14f, top), Offset(right - cornerLen, top), stroke, StrokeCap.Round)
    // Bottom-left
    drawLine(bracketColor, Offset(left, bottom - 14f), Offset(left, bottom - cornerLen), stroke, StrokeCap.Round)
    drawLine(bracketColor, Offset(left + 14f, bottom), Offset(left + cornerLen, bottom), stroke, StrokeCap.Round)
    // Bottom-right
    drawLine(bracketColor, Offset(right, bottom - 14f), Offset(right, bottom - cornerLen), stroke, StrokeCap.Round)
    drawLine(bracketColor, Offset(right - 14f, bottom), Offset(right - cornerLen, bottom), stroke, StrokeCap.Round)

    // Animated scan beam
    val beamY = top + 20f + (boxSize - 40f) * scanProgress
    drawLine(
      color = ElvoraPrimary.copy(alpha = 0.9f),
      start = Offset(left + 18f, beamY),
      end = Offset(right - 18f, beamY),
      strokeWidth = 4.5f,
      cap = StrokeCap.Round
    )
  }
}
