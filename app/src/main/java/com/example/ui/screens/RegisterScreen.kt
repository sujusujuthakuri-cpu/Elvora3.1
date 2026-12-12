package com.example.ui.screens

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
  viewModel: ElvoraViewModel,
  onBackClick: () -> Unit,
  onLoginClick: () -> Unit
) {
  var fullName by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var mobile by remember { mutableStateOf("") }
  var country by remember { mutableStateOf("Nepal") }
  var password by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var termsAccepted by remember { mutableStateOf(false) }
  var passwordVisible by remember { mutableStateOf(false) }
  var confirmVisible by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf("") }
  var isSubmitting by remember { mutableStateOf(false) }

  val hasLength = password.length >= 8
  val hasUpper = password.any { it.isUpperCase() }
  val hasDigit = password.any { it.isDigit() }
  val passwordStrong = hasLength && hasUpper && hasDigit
  val isFormValid = fullName.isNotBlank() &&
    email.contains("@") &&
    mobile.filter { it.isDigit() }.length >= 10 &&
    passwordStrong &&
    password == confirmPassword &&
    termsAccepted

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("ELVORA Client Registration", fontWeight = FontWeight.Bold) },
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
      contentAlignment = Alignment.TopCenter
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxWidth().widthIn(max = 560.dp).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        item {
          Text("Create Your ELVORA Account", fontWeight = FontWeight.Bold, fontSize = 22.sp)
          Text("Start your free trial and manage your restaurant like a pro.", fontSize = 13.sp, color = ElvoraGrayText)
        }

        if (errorMessage.isNotBlank()) {
          item {
            Surface(shape = RoundedCornerShape(8.dp), color = ElvoraPrimary.copy(alpha = 0.15f), modifier = Modifier.fillMaxWidth()) {
              Text(errorMessage, color = ElvoraPrimary, modifier = Modifier.padding(12.dp), fontSize = 13.sp)
            }
          }
        }

        item {
          OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        item {
          OutlinedTextField(value = email, onValueChange = { email = it; errorMessage = "" }, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        item {
          OutlinedTextField(value = mobile, onValueChange = { mobile = it; errorMessage = "" }, label = { Text("Mobile Number (10+ digits)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        item {
          OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        item {
          OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password (8+ chars, 1 uppercase, 1 number)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle password")
              }
            }
          )
          if (password.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            val strengthLabel = when {
              passwordStrong -> "Strong password"
              hasLength -> "Medium — add uppercase & digit"
              else -> "Weak — minimum 8 characters"
            }
            val strengthColor = when {
              passwordStrong -> ElvoraGreen
              hasLength -> ElvoraYellow
              else -> ElvoraPrimary
            }
            Text(strengthLabel, fontSize = 12.sp, color = strengthColor, fontWeight = FontWeight.SemiBold)
          }
        }
        item {
          OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = { Text("Confirm Password") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { confirmVisible = !confirmVisible }) {
                Icon(imageVector = if (confirmVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle confirm password")
              }
            }
          )
        }
        item {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = termsAccepted, onCheckedChange = { termsAccepted = it })
            Text("I agree to Terms & Conditions and Privacy Policy", fontSize = 13.sp)
          }
        }
        item {
          Button(
            onClick = {
              if (!isFormValid) {
                errorMessage = "Please fill all fields, use a strong password, and accept terms."
              } else if (!isSubmitting) {
                isSubmitting = true
                viewModel.registerUser(fullName, email, mobile, country, password) { ok, msg ->
                  isSubmitting = false
                  if (!ok) errorMessage = msg else viewModel.showMessage(msg)
                }
              }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            enabled = !isSubmitting,
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(12.dp)
          ) {
            if (isSubmitting) {
              CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
            } else {
              Text("Continue to Email Verification", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
            }
          }
        }
        item {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("Already have an account? ", color = ElvoraGrayText, fontSize = 13.sp)
            TextButton(onClick = onLoginClick, contentPadding = PaddingValues(0.dp)) {
              Text("Login here", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          }
        }
      }
    }
  }
}
