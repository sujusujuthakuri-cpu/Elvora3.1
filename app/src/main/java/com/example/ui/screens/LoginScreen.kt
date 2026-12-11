package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
  viewModel: ElvoraViewModel,
  onBackClick: () -> Unit,
  onRegisterClick: () -> Unit,
  onSuperAdminClick: () -> Unit
) {
  var emailOrPhone by remember { mutableStateOf("bishwasaayush7@gmail.com") }
  var password by remember { mutableStateOf("Password123") }
  var passwordVisible by remember { mutableStateOf(false) }
  var rememberMe by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf("") }
  var isLoading by remember { mutableStateOf(false) }

  var showForgotDialog by remember { mutableStateOf(false) }
  var resetEmail by remember { mutableStateOf("") }
  var resetNewPassword by remember { mutableStateOf("") }
  var resetFeedback by remember { mutableStateOf("") }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
              painter = painterResource(id = R.drawable.ic_elvora_logo),
              contentDescription = "ELVORA Logo",
              modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text("ELVORA Login", fontWeight = FontWeight.Bold, fontSize = 19.sp)
          }
        },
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
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      item {
        Spacer(modifier = Modifier.height(10.dp))
        Text("Welcome Back to ELVORA", fontWeight = FontWeight.Bold, fontSize = 24.sp)
        Text("Log in to access your restaurant workspace.", fontSize = 13.sp, color = ElvoraGrayText)
      }

      if (errorMessage.isNotBlank()) {
        item {
          Surface(shape = RoundedCornerShape(8.dp), color = ElvoraPrimary.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
            Text(errorMessage, color = ElvoraPrimary, modifier = Modifier.padding(12.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }

      item {
        OutlinedTextField(
          value = emailOrPhone,
          onValueChange = { emailOrPhone = it; errorMessage = "" },
          label = { Text("Email Address or Phone") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true
        )
      }

      item {
        OutlinedTextField(
          value = password,
          onValueChange = { password = it; errorMessage = "" },
          label = { Text("Password") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true,
          visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
              Icon(imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle password visibility")
            }
          }
        )
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = rememberMe, onCheckedChange = { rememberMe = it })
            Text("Remember me", fontSize = 13.sp)
          }
          TextButton(onClick = {
            resetEmail = emailOrPhone
            resetNewPassword = ""
            resetFeedback = ""
            showForgotDialog = true
          }) {
            Text("Forgot Password?", fontSize = 13.sp, color = ElvoraPrimary, fontWeight = FontWeight.SemiBold)
          }
        }
      }

      item {
        Button(
          onClick = {
            isLoading = true
            viewModel.login(emailOrPhone, password) { success, msg ->
              isLoading = false
              if (!success) errorMessage = msg else viewModel.showMessage(msg)
            }
          },
          modifier = Modifier.fillMaxWidth().height(50.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(12.dp),
          enabled = !isLoading
        ) {
          if (isLoading) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
          } else {
            Text("Login to Dashboard", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
          }
        }
      }

      item {
        OutlinedButton(
          onClick = onSuperAdminClick,
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = ElvoraPrimary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Super Admin Dashboard", color = ElvoraPrimary, fontWeight = FontWeight.Bold)
        }
      }

      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
          Text("Don't have an account? ", color = ElvoraGrayText, fontSize = 13.sp)
          TextButton(onClick = onRegisterClick, contentPadding = PaddingValues(0.dp)) {
            Text("Register Free", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
          }
        }
      }
    }

    if (showForgotDialog) {
      AlertDialog(
        onDismissRequest = { showForgotDialog = false },
        title = { Text("Reset Password", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = resetEmail, onValueChange = { resetEmail = it }, label = { Text("Registered Email or Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
              value = resetNewPassword,
              onValueChange = { resetNewPassword = it },
              label = { Text("New Password (min 8 chars)") },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              modifier = Modifier.fillMaxWidth()
            )
            if (resetFeedback.isNotBlank()) {
              Text(resetFeedback, fontSize = 12.sp, color = ElvoraPrimary)
            }
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (resetNewPassword.length < 8) {
                resetFeedback = "Password must be at least 8 characters."
              } else {
                viewModel.resetPasswordByEmail(resetEmail, resetNewPassword) { ok, msg ->
                  if (ok) {
                    password = resetNewPassword
                    emailOrPhone = resetEmail
                    showForgotDialog = false
                    viewModel.showMessage(msg)
                  } else {
                    resetFeedback = msg
                  }
                }
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
          ) { Text("Update Password", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = { showForgotDialog = false }) { Text("Cancel") } }
      )
    }
  }
}
