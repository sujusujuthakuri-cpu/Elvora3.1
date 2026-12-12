package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmailVerificationScreen(
  viewModel: ElvoraViewModel,
  onBackClick: () -> Unit
) {
  var otpCode by remember { mutableStateOf(viewModel.pendingOtp) }
  var errorText by remember { mutableStateOf("") }
  var infoText by remember { mutableStateOf("Verification code: ${viewModel.pendingOtp}") }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Email Verification", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBackClick) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    Box(
      modifier = Modifier.padding(padding).fillMaxSize(),
      contentAlignment = Alignment.Center
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Box(modifier = Modifier.size(72.dp).clip(CircleShape).background(ElvoraPrimary.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
          Icon(Icons.Default.MarkEmailRead, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(36.dp))
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text("Verify Your Email Address", fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          "We sent a 4-digit OTP to ${viewModel.pendingVerificationEmail}.",
          fontSize = 13.sp,
          color = ElvoraGrayText,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(infoText, fontSize = 12.sp, color = ElvoraBlue, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
          value = otpCode,
          onValueChange = { otpCode = it; errorText = "" },
          label = { Text("Verification OTP") },
          modifier = Modifier.fillMaxWidth(0.75f),
          singleLine = true
        )

        if (errorText.isNotBlank()) {
          Spacer(modifier = Modifier.height(8.dp))
          Text(errorText, color = ElvoraPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
          onClick = {
            viewModel.verifyOtp(otpCode) { ok, msg ->
              if (!ok) errorText = msg else viewModel.showMessage(msg)
            }
          },
          modifier = Modifier.fillMaxWidth().height(50.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(12.dp)
        ) {
          Text("Verify & Continue", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(10.dp))
        TextButton(onClick = {
          val newOtp = viewModel.resendOtp()
          otpCode = newOtp
          infoText = "New verification code: $newOtp"
          errorText = ""
        }) {
          Text("Resend OTP", color = ElvoraPrimary, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
