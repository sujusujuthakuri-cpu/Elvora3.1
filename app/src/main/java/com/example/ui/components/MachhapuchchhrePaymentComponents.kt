package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.SubscriptionPaymentEntity
import com.example.payment.PaymentEvidenceManager
import com.example.payment.PaymentStatuses
import com.example.payment.SubscriptionPlanCatalog
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun PaymentStatusBadge(
  status: String,
  modifier: Modifier = Modifier
) {
  val normalized = PaymentStatuses.normalize(status)
  val (bgColor, textColor) = when (normalized) {
    PaymentStatuses.PAYMENT_SUCCESSFUL -> ElvoraGreen.copy(alpha = 0.15f) to ElvoraGreen
    PaymentStatuses.VERIFYING -> ElvoraBlue.copy(alpha = 0.15f) to ElvoraBlue
    PaymentStatuses.PENDING_VERIFICATION -> ElvoraGold.copy(alpha = 0.18f) to Color(0xFF9A6700)
    PaymentStatuses.DUPLICATE_TRANSACTION -> ElvoraTerracotta.copy(alpha = 0.15f) to ElvoraTerracotta
    PaymentStatuses.PAYMENT_REJECTED,
    PaymentStatuses.PAYMENT_FAILED -> Color(0xFFEF4444).copy(alpha = 0.15f) to Color(0xFFDC2626)
    else -> ElvoraGold.copy(alpha = 0.15f) to ElvoraGold
  }
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = bgColor
  ) {
    Text(
      text = normalized,
      color = textColor,
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
  }
}

@Composable
fun MachhapuchchhreBankQrCard(
  selectedPlanName: String,
  amountNpr: Double,
  paymentReferenceCode: String,
  receivingAccount: String,
  onFeedback: (String) -> Unit
) {
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val decodedQrPayload = remember {
    PaymentEvidenceManager.decodeMachhapuchchhreQrPayload(context)
  }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, ElvoraForest.copy(alpha = 0.25f)),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier.fillMaxWidth().testTag("machhapuchchhre_qr_card")
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            stringResource(R.string.payment_qr_bank_title),
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = ElvoraForest
          )
          Text(
            "Plan: $selectedPlanName",
            fontSize = 11.sp,
            color = ElvoraGrayText
          )
        }
        Surface(shape = RoundedCornerShape(8.dp), color = ElvoraForest) {
          Text(
            "NPR %,.0f".format(amountNpr),
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 14.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ElvoraGold.copy(alpha = 0.5f)),
        shadowElevation = 2.dp
      ) {
        Image(
          painter = painterResource(id = R.drawable.qr_machhapuchchhre_bank),
          contentDescription = "Machhapuchchhre Bank Official QR Code",
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .size(220.dp)
            .padding(8.dp)
            .testTag("machhapuchchhre_qr_image")
        )
      }

      if (receivingAccount.isNotBlank() && !receivingAccount.contains("PLACEHOLDER", ignoreCase = true)) {
        Text(
          "Receiving Account: $receivingAccount",
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = ElvoraCharcoal
        )
      }
      if (!decodedQrPayload.isNullOrBlank()) {
        Text(
          "Verified Bank QR Payload Detected",
          fontSize = 10.sp,
          color = ElvoraGreen,
          fontWeight = FontWeight.SemiBold
        )
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = ElvoraCream,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Payment Reference", fontSize = 10.sp, color = ElvoraGrayText)
            Text(paymentReferenceCode, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ElvoraCharcoal)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
              onClick = {
                clipboard.setText(AnnotatedString(paymentReferenceCode))
                onFeedback("Payment reference '$paymentReferenceCode' copied.")
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.height(36.dp).testTag("copy_payment_ref_button")
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy Payment Reference", modifier = Modifier.size(14.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Copy Ref", fontSize = 11.sp)
            }
            Button(
              onClick = {
                val (_, msg) = PaymentEvidenceManager.downloadMachhapuchchhreQr(context)
                onFeedback(msg)
              },
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.height(36.dp).testTag("download_qr_button")
            ) {
              Icon(Icons.Default.Download, contentDescription = "Download QR", modifier = Modifier.size(14.dp), tint = Color.White)
              Spacer(modifier = Modifier.width(4.dp))
              Text("Save QR", fontSize = 11.sp, color = Color.White)
            }
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(10.dp),
        color = ElvoraForest.copy(alpha = 0.06f),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Payment Instructions", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElvoraForest)
          Text(
            stringResource(R.string.payment_qr_instructions),
            fontSize = 11.sp,
            color = ElvoraCharcoal,
            lineHeight = 16.sp
          )
        }
      }
    }
  }
}

@Composable
fun QrPaymentVerificationDialog(
  initialPlanName: String,
  viewModel: ElvoraViewModel?,
  onDismiss: () -> Unit,
  onSubmittedConfirmation: (String) -> Unit
) {
  val context = LocalContext.current
  val availablePaidPlans = listOf(
    SubscriptionPlanCatalog.PLAN_STANDARD_6M,
    SubscriptionPlanCatalog.PLAN_STANDARD_12M,
    SubscriptionPlanCatalog.PLAN_ADVANCED
  )

  var selectedPlan by remember(initialPlanName) {
    mutableStateOf(
      if (initialPlanName in availablePaidPlans) initialPlanName else SubscriptionPlanCatalog.PLAN_STANDARD_12M
    )
  }
  val expectedAmount = SubscriptionPlanCatalog.expectedPriceForPlan(selectedPlan)
    ?: SubscriptionPlanCatalog.PRICE_STANDARD_12M_NPR

  var customerName by remember { mutableStateOf(viewModel?.currentUserName ?: "") }
  var customerEmail by remember { mutableStateOf(viewModel?.currentUserEmail ?: "") }
  var amountInput by remember(selectedPlan) { mutableStateOf("%.0f".format(Locale.US, expectedAmount)) }
  var transactionId by remember { mutableStateOf("") }
  var paymentDateTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  var selectedProofUri by remember { mutableStateOf<Uri?>(null) }
  var selectedProofLabel by remember { mutableStateOf("") }
  var localMessage by remember { mutableStateOf<String?>(null) }

  val dateTimeFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
  val paymentReferenceHint = remember(selectedPlan, viewModel?.activeRestaurantId) {
    val restId = viewModel?.activeRestaurantId ?: 1L
    val planTag = when (selectedPlan) {
      SubscriptionPlanCatalog.PLAN_ADVANCED -> "ADV"
      SubscriptionPlanCatalog.PLAN_STANDARD_12M -> "STD12"
      else -> "STD6"
    }
    "ELVORA-R$restId-$planTag"
  }

  val documentPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      selectedProofUri = uri
      val displayName = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
          if (c.moveToFirst()) c.getString(0) else null
        }
      } catch (_: Throwable) {
        null
      }
      selectedProofLabel = displayName ?: uri.lastPathSegment ?: "Selected Proof"
      localMessage = null
    }
  }

  fun launchDateTimePicker() {
    val cal = Calendar.getInstance().apply { timeInMillis = paymentDateTimeMillis }
    DatePickerDialog(
      context,
      { _, year, month, day ->
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month)
        cal.set(Calendar.DAY_OF_MONTH, day)
        TimePickerDialog(
          context,
          { _, hour, minute ->
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            paymentDateTimeMillis = cal.timeInMillis
          },
          cal.get(Calendar.HOUR_OF_DAY),
          cal.get(Calendar.MINUTE),
          false
        ).show()
      },
      cal.get(Calendar.YEAR),
      cal.get(Calendar.MONTH),
      cal.get(Calendar.DAY_OF_MONTH)
    ).show()
  }

  val bankConfig = remember(viewModel) { viewModel?.getBankConfigStatus() }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Card(
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
      modifier = Modifier
        .fillMaxWidth(0.95f)
        .fillMaxHeight(0.90f)
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(ElvoraForest)
            .padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("QR Payment & Verification", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Pay via Machhapuchchhre Bank QR & submit proof", color = ElvoraGold, fontSize = 11.sp)
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Default.Close, contentDescription = "Close Payment Form", tint = Color.White)
          }
        }

        Column(
          modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          // Plan Selector
          Text("Selected Subscription Plan", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraCharcoal)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            availablePaidPlans.forEach { plan ->
              val pAmt = SubscriptionPlanCatalog.expectedPriceForPlan(plan) ?: 0.0
              FilterChip(
                selected = selectedPlan == plan,
                onClick = { selectedPlan = plan },
                label = {
                  Text(
                    "$plan (NPR %,.0f)".format(pAmt),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                },
                modifier = Modifier.weight(1f)
              )
            }
          }

          // Exact Machhapuchchhre Bank QR Card
          MachhapuchchhreBankQrCard(
            selectedPlanName = selectedPlan,
            amountNpr = expectedAmount,
            paymentReferenceCode = paymentReferenceHint,
            receivingAccount = bankConfig?.receivingAccount.orEmpty(),
            onFeedback = { localMessage = it }
          )

          localMessage?.let { msg ->
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = ElvoraGold.copy(alpha = 0.16f),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                msg,
                color = ElvoraCharcoal,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(10.dp)
              )
            }
          }

          HorizontalDivider()
          Text("Payment Submission Form", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraForest)

          // 1. Customer Name
          OutlinedTextField(
            value = customerName,
            onValueChange = { customerName = it },
            label = { Text("1. Customer Name *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("payment_customer_name_input")
          )

          // 2. Registered Email Address
          OutlinedTextField(
            value = customerEmail,
            onValueChange = { customerEmail = it },
            label = { Text("2. Registered Email Address *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("payment_customer_email_input")
          )

          // 3. Selected Plan & 4. Payment Amount
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = selectedPlan,
              onValueChange = {},
              readOnly = true,
              label = { Text("3. Selected Plan") },
              modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
              value = amountInput,
              onValueChange = { amountInput = it },
              label = { Text("4. Amount (NPR) *") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.weight(1f).testTag("payment_amount_input")
            )
          }

          // 5. Transaction ID / Payment Reference Code
          OutlinedTextField(
            value = transactionId,
            onValueChange = { transactionId = it },
            label = { Text("5. Transaction ID / Payment Reference Code *") },
            placeholder = { Text("e.g. MBL-90482177") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("payment_tx_id_input")
          )

          // 6. Payment Screenshot / PDF Upload (JPG, JPEG, PNG, PDF)
          Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(
              1.dp,
              if (selectedProofUri != null) ElvoraGreen else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("6. Payment Screenshot / Receipt Upload (JPG, JPEG, PNG, PDF) *", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = if (selectedProofLabel.isNotBlank()) "Attached: $selectedProofLabel" else "No file attached yet",
                  fontSize = 11.sp,
                  color = if (selectedProofUri != null) ElvoraGreen else ElvoraGrayText,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                  onClick = {
                    documentPicker.launch(arrayOf("image/jpeg", "image/png", "application/pdf"))
                  },
                  modifier = Modifier.height(40.dp).testTag("upload_payment_proof_button")
                ) {
                  Icon(Icons.Default.UploadFile, contentDescription = "Upload Proof", modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(if (selectedProofUri == null) "Choose File" else "Change", fontSize = 12.sp)
                }
              }
            }
          }

          // 7. Payment Date and Time
          Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier.padding(12.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("7. Payment Date and Time *", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Text(dateTimeFormat.format(Date(paymentDateTimeMillis)), fontSize = 12.sp, color = ElvoraCharcoal)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { paymentDateTimeMillis = System.currentTimeMillis() }) {
                  Text("Now", fontSize = 11.sp)
                }
                OutlinedButton(onClick = { launchDateTimePicker() }) {
                  Icon(Icons.Default.Schedule, contentDescription = "Select Payment Date and Time", modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Pick", fontSize = 11.sp)
                }
              }
            }
          }
        }

        // Footer Submit Bar
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.weight(0.35f).height(48.dp)
          ) {
            Text("Cancel")
          }
          Button(
            onClick = {
              val parsedAmount = amountInput.replace(",", "").trim().toDoubleOrNull()
              if (customerName.isBlank()) {
                localMessage = "Please enter Customer Name."
                return@Button
              }
              if (customerEmail.isBlank() || !customerEmail.contains("@")) {
                localMessage = "Please enter a valid Registered Email Address."
                return@Button
              }
              if (parsedAmount == null || parsedAmount <= 0.0) {
                localMessage = "Please enter a valid Payment Amount."
                return@Button
              }
              if (transactionId.isBlank()) {
                localMessage = "Please enter Transaction ID / Payment Reference Code."
                return@Button
              }
              if (selectedProofUri == null) {
                localMessage = "Please upload payment proof (JPG, JPEG, PNG, or PDF)."
                return@Button
              }
              if (viewModel == null) {
                localMessage = "Please register or sign in first to submit payment verification."
                return@Button
              }
              viewModel.submitQrSubscriptionPayment(
                customerName = customerName,
                customerEmail = customerEmail,
                planName = selectedPlan,
                submittedAmountNpr = parsedAmount,
                transactionRef = transactionId,
                paymentDateTimeMillis = paymentDateTimeMillis,
                proofUri = selectedProofUri,
                paymentMethod = "Machhapuchchhre Bank QR"
              ) { outcome ->
                onSubmittedConfirmation(
                  if (outcome.activatedSubscription) {
                    "Payment Successful! ${outcome.savedPayment.planName} has been verified and activated immediately."
                  } else {
                    context.getString(R.string.payment_submitted_confirmation)
                  }
                )
              }
            },
            enabled = viewModel?.isSubmittingPayment != true,
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
            modifier = Modifier.weight(0.65f).height(48.dp).testTag("submit_payment_verification_button")
          ) {
            Text(
              if (viewModel?.isSubmittingPayment == true) "Submitting..." else "Submit for Verification",
              fontWeight = FontWeight.Bold,
              color = Color.White,
              fontSize = 13.sp
            )
          }
        }
      }
    }
  }
}

@Composable
fun PaymentEvidenceViewerDialog(
  payment: SubscriptionPaymentEntity,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val localFile = remember(payment.proofImageUrl) {
    payment.proofImageUrl.takeIf { it.isNotBlank() }?.let { File(it) }
  }
  val isPdf = remember(payment.proofMimeType, payment.proofImageUrl) {
    payment.proofMimeType.equals("application/pdf", ignoreCase = true) ||
      payment.proofImageUrl.endsWith(".pdf", ignoreCase = true)
  }
  val previewBitmap = remember(payment.proofImageUrl, isPdf) {
    if (!isPdf && localFile != null && localFile.exists()) {
      try {
        BitmapFactory.decodeFile(localFile.absolutePath)?.asImageBitmap()
      } catch (_: Throwable) {
        null
      }
    } else {
      null
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text("Payment Proof • ${payment.transactionReference}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text("File: ${payment.proofFileName.ifBlank { "No proof uploaded" }}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        if (payment.proofFileHashSha256.isNotBlank()) {
          Text("SHA-256: ${payment.proofFileHashSha256.take(24)}...", fontSize = 10.sp, color = ElvoraGrayText)
        }
        when {
          previewBitmap != null -> {
            Image(
              bitmap = previewBitmap,
              contentDescription = "Uploaded Payment Screenshot",
              contentScale = ContentScale.Fit,
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 320.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            )
          }
          isPdf && localFile?.exists() == true -> {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = ElvoraForest.copy(alpha = 0.08f),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF Receipt", tint = Color(0xFFDC2626), modifier = Modifier.size(40.dp))
                Text("PDF Payment Receipt Ready", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Button(
                  onClick = {
                    PaymentEvidenceManager.openProofWithExternalViewer(
                      context = context,
                      localPath = localFile.absolutePath,
                      mimeType = "application/pdf"
                    )
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
                ) {
                  Text("Open PDF Document", color = Color.White)
                }
              }
            }
          }
          else -> {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                "No image or PDF screenshot file attached for this submission.",
                fontSize = 12.sp,
                color = ElvoraGrayText,
                modifier = Modifier.padding(14.dp)
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (localFile != null && localFile.exists()) {
          OutlinedButton(
            onClick = {
              PaymentEvidenceManager.openProofWithExternalViewer(
                context = context,
                localPath = localFile.absolutePath,
                mimeType = payment.proofMimeType
              )
            }
          ) {
            Text("Open External")
          }
        }
        Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)) {
          Text("Close")
        }
      }
    }
  )
}
