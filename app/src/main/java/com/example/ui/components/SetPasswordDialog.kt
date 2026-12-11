package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.ElvoraPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SetPasswordDialog(onPasswordSet: (String) -> Unit) {
  var newPassword by remember { mutableStateOf("") }
  var confirmPassword by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var confirmVisible by remember { mutableStateOf(false) }
  var isLoading by remember { mutableStateOf(false) }
  var successMessage by remember { mutableStateOf(false) }

  val coroutineScope = rememberCoroutineScope()

  val hasMinLength = newPassword.length >= 8
  val hasUppercase = newPassword.any { it.isUpperCase() }
  val hasNumber = newPassword.any { it.isDigit() }
  val passwordsMatch = newPassword == confirmPassword && newPassword.isNotEmpty()

  val isFormValid = hasMinLength && hasUppercase && hasNumber && passwordsMatch

  Dialog(onDismissRequest = { /* Prevent accidental dismissal */ }) {
    Card(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      shape = RoundedCornerShape(20.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
      Column(
        modifier = Modifier.padding(24.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // Lock Icon Header
        Box(
          modifier =
            Modifier.size(56.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(ElvoraPrimary.copy(alpha = 0.15f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.Lock, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(28.dp))
        }

        Text("Set your Password", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(
          "Secure your account and complete your setup by setting a strong password.",
          fontSize = 13.sp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        // New Password Field
        OutlinedTextField(
          value = newPassword,
          onValueChange = { newPassword = it },
          label = { Text("Set Password") },
          placeholder = { Text("Please enter your New Password") },
          singleLine = true,
          visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
              Icon(
                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = "Toggle password visibility"
              )
            }
          },
          modifier = Modifier.fillMaxWidth()
        )

        // Confirm Password Field
        OutlinedTextField(
          value = confirmPassword,
          onValueChange = { confirmPassword = it },
          label = { Text("Confirm Password") },
          placeholder = { Text("Please confirm your Password") },
          singleLine = true,
          visualTransformation = if (confirmVisible) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { confirmVisible = !confirmVisible }) {
              Icon(
                imageVector = if (confirmVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = "Toggle confirmation visibility"
              )
            }
          },
          modifier = Modifier.fillMaxWidth()
        )

        // Password Requirements checklist
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Your password must include:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          RequirementRow("At least 8 characters", hasMinLength)
          RequirementRow("At least one uppercase letter", hasUppercase)
          RequirementRow("At least one number", hasNumber)
          if (confirmPassword.isNotEmpty()) {
            RequirementRow("Passwords match", passwordsMatch)
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (successMessage) {
          Text("Password created successfully!", color = Color(0xFF10B981), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        Button(
          onClick = {
            if (isFormValid) {
              isLoading = true
              successMessage = true
              coroutineScope.launch {
                delay(1000)
                isLoading = false
                onPasswordSet(newPassword)
              }
            }
          },
          modifier = Modifier.fillMaxWidth().height(50.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(12.dp),
          enabled = isFormValid && !isLoading
        ) {
          if (isLoading) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
          } else {
            Text("Set Password", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
          }
        }
      }
    }
  }
}

@Composable
fun RequirementRow(text: String, isSatisfied: Boolean) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Icon(
      imageVector = if (isSatisfied) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
      contentDescription = null,
      tint = if (isSatisfied) Color(0xFF10B981) else Color.Gray,
      modifier = Modifier.size(16.dp)
    )
    Text(
      text = text,
      fontSize = 12.sp,
      color = if (isSatisfied) MaterialTheme.colorScheme.onSurface else Color.Gray
    )
  }
}
