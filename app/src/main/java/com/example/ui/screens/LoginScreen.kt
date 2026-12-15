package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
  val context = LocalContext.current
  var isPhoneRegisterMode by remember { mutableStateOf(false) }

  var emailOrPhone by remember { mutableStateOf(viewModel.getRememberedLoginEmail()) }
  var password by remember { mutableStateOf(viewModel.getRememberedLoginPassword()) }
  var passwordVisible by remember { mutableStateOf(false) }
  var rememberMe by remember { mutableStateOf(viewModel.isRememberMeEnabled()) }

  var regPhone by remember { mutableStateOf("") }
  var regFullName by remember { mutableStateOf("") }
  var regPassword by remember { mutableStateOf("") }
  var regConfirmPassword by remember { mutableStateOf("") }
  var regPasswordVisible by remember { mutableStateOf(false) }
  var regConfirmPasswordVisible by remember { mutableStateOf(false) }

  var errorMessage by remember { mutableStateOf("") }
  var isLoading by remember { mutableStateOf(false) }

  var showForgotDialog by remember { mutableStateOf(false) }
  var resetEmail by remember { mutableStateOf("") }
  var resetOtpInput by remember { mutableStateOf("") }
  var resetOtpSentBanner by remember { mutableStateOf("") }
  var resetStepVerify by remember { mutableStateOf(false) }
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
            Text(
              if (isPhoneRegisterMode) "ELVORA Phone Registration" else "ELVORA Login",
              fontWeight = FontWeight.Bold,
              fontSize = 19.sp
            )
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
    Box(
      modifier = Modifier.padding(padding).fillMaxSize(),
      contentAlignment = Alignment.TopCenter
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 560.dp)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            if (isPhoneRegisterMode) "Register with Phone Number" else "Welcome Back to ELVORA",
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp
          )
          Text(
            if (isPhoneRegisterMode) {
              "Create your restaurant owner account with your mobile number and password."
            } else {
              "Log in to access your restaurant workspace."
            },
            fontSize = 12.sp,
            color = ElvoraGrayText
          )
        }

        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Button(
              onClick = {
                isPhoneRegisterMode = false
                errorMessage = ""
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("login_mode_signin"),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (!isPhoneRegisterMode) ElvoraPrimary else Color.Transparent,
                contentColor = if (!isPhoneRegisterMode) Color.White else ElvoraCharcoal
              ),
              elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
              shape = RoundedCornerShape(10.dp)
            ) {
              Text("Sign In", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Button(
              onClick = {
                isPhoneRegisterMode = true
                errorMessage = ""
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("login_mode_phone_register"),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (isPhoneRegisterMode) ElvoraPrimary else Color.Transparent,
                contentColor = if (isPhoneRegisterMode) Color.White else ElvoraCharcoal
              ),
              elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
              shape = RoundedCornerShape(10.dp)
            ) {
              Text("Register (Phone)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
          }
        }

        if (errorMessage.isNotBlank()) {
          Surface(shape = RoundedCornerShape(8.dp), color = ElvoraPrimary.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
            Text(errorMessage, color = ElvoraPrimary, modifier = Modifier.padding(12.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          }
        }

        if (!isPhoneRegisterMode) {
          OutlinedTextField(
            value = emailOrPhone,
            onValueChange = { emailOrPhone = it; errorMessage = "" },
            label = { Text("Email Address or Phone") },
            modifier = Modifier.fillMaxWidth().testTag("login_email_input"),
            singleLine = true
          )

          OutlinedTextField(
            value = password,
            onValueChange = { password = it; errorMessage = "" },
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { passwordVisible = !passwordVisible }) {
                Icon(imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle password visibility")
              }
            }
          )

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
              resetOtpInput = ""
              resetOtpSentBanner = ""
              resetStepVerify = false
              resetNewPassword = ""
              resetFeedback = ""
              showForgotDialog = true
            }) {
              Text("Forgot Password?", fontSize = 13.sp, color = ElvoraPrimary, fontWeight = FontWeight.SemiBold)
            }
          }

          Button(
            onClick = {
              isLoading = true
              viewModel.saveRememberedLoginCredentials(emailOrPhone, password, rememberMe)
              viewModel.login(emailOrPhone, password) { success, msg ->
                isLoading = false
                if (!success) errorMessage = msg else viewModel.showMessage(msg)
              }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("login_submit_button"),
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
        } else {
          OutlinedTextField(
            value = regPhone,
            onValueChange = { regPhone = it; errorMessage = "" },
            label = { Text("Phone Number (e.g. +977 98XXXXXXXX)") },
            leadingIcon = { Icon(Icons.Default.Phone, contentDescription = "Phone number") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().testTag("login_reg_phone_input"),
            singleLine = true
          )

          OutlinedTextField(
            value = regFullName,
            onValueChange = { regFullName = it; errorMessage = "" },
            label = { Text("Full Name / Cafe Name (Optional)") },
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = "Full name") },
            modifier = Modifier.fillMaxWidth().testTag("login_reg_name_input"),
            singleLine = true
          )

          OutlinedTextField(
            value = regPassword,
            onValueChange = { regPassword = it; errorMessage = "" },
            label = { Text("Password (min 6 chars)") },
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = "Password") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().testTag("login_reg_password_input"),
            singleLine = true,
            visualTransformation = if (regPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { regPasswordVisible = !regPasswordVisible }) {
                Icon(
                  imageVector = if (regPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = "Toggle registration password visibility"
                )
              }
            }
          )

          OutlinedTextField(
            value = regConfirmPassword,
            onValueChange = { regConfirmPassword = it; errorMessage = "" },
            label = { Text("Confirm Password") },
            leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = "Confirm password") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().testTag("login_reg_confirm_password_input"),
            singleLine = true,
            visualTransformation = if (regConfirmPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { regConfirmPasswordVisible = !regConfirmPasswordVisible }) {
                Icon(
                  imageVector = if (regConfirmPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = "Toggle confirm password visibility"
                )
              }
            }
          )

          Button(
            onClick = {
              isLoading = true
              viewModel.registerWithPhoneAndPassword(
                phone = regPhone,
                password = regPassword,
                confirmPassword = regConfirmPassword,
                fullName = regFullName
              ) { success, msg ->
                isLoading = false
                if (!success) {
                  errorMessage = msg
                } else {
                  emailOrPhone = regPhone.trim()
                  viewModel.showMessage(msg)
                }
              }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("login_reg_submit_button"),
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(12.dp),
            enabled = !isLoading
          ) {
            if (isLoading) {
              CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
            } else {
              Text("Create Account", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
            }
          }
        }

        OutlinedButton(
          onClick = {
            isLoading = true
            viewModel.signInWithFirebaseGoogle(context = context, navigateToDashboardOnSuccess = true) { success, msg ->
              isLoading = false
              if (!success) errorMessage = msg else viewModel.showMessage(msg)
            }
          },
          enabled = !isLoading,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("login_google_button"),
          shape = RoundedCornerShape(12.dp)
        ) {
          Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color(0xFFEA4335))
          Spacer(modifier = Modifier.width(8.dp))
          Text("Sign in with Google", fontWeight = FontWeight.Bold, color = ElvoraCharcoal)
        }

        if (!isPhoneRegisterMode) {
          OutlinedButton(
            onClick = onSuperAdminClick,
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("login_super_admin_button"),
            shape = RoundedCornerShape(12.dp)
          ) {
            Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = ElvoraPrimary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Super Admin Dashboard", color = ElvoraPrimary, fontWeight = FontWeight.Bold)
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
          if (isPhoneRegisterMode) {
            Text("Already registered? ", color = ElvoraGrayText, fontSize = 13.sp)
            TextButton(
              onClick = {
                isPhoneRegisterMode = false
                errorMessage = ""
              },
              contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
              Text("Sign In", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Text("•", color = ElvoraGrayText, fontSize = 13.sp)
            TextButton(onClick = onRegisterClick, contentPadding = PaddingValues(horizontal = 6.dp)) {
              Text("Full Onboarding", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          } else {
            Text("Don't have an account? ", color = ElvoraGrayText, fontSize = 13.sp)
            TextButton(onClick = onRegisterClick, contentPadding = PaddingValues(0.dp)) {
              Text("Register Free", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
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
            OutlinedTextField(
              value = resetEmail,
              onValueChange = { resetEmail = it; resetFeedback = "" },
              label = { Text("Registered Email or Phone") },
              singleLine = true,
              enabled = !resetStepVerify,
              modifier = Modifier.fillMaxWidth()
            )
            if (resetStepVerify) {
              if (resetOtpSentBanner.isNotBlank()) {
                Surface(shape = RoundedCornerShape(8.dp), color = ElvoraBlue.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                  Text(resetOtpSentBanner, fontSize = 12.sp, color = ElvoraBlue, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                }
              }
              OutlinedTextField(
                value = resetOtpInput,
                onValueChange = { resetOtpInput = it; resetFeedback = "" },
                label = { Text("6-Digit Verification Code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
              )
              OutlinedTextField(
                value = resetNewPassword,
                onValueChange = { resetNewPassword = it; resetFeedback = "" },
                label = { Text("New Password (min 6 chars)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
              )
            }
            if (resetFeedback.isNotBlank()) {
              Text(resetFeedback, fontSize = 12.sp, color = ElvoraPrimary, fontWeight = FontWeight.SemiBold)
            }
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (!resetStepVerify) {
                viewModel.requestPasswordResetOtp(resetEmail) { ok, msg, code ->
                  if (ok && code != null) {
                    resetStepVerify = true
                    resetOtpSentBanner = "Verification code: $code"
                    resetFeedback = ""
                  } else {
                    resetFeedback = msg
                  }
                }
              } else {
                viewModel.resetPasswordByEmail(resetEmail, resetOtpInput, resetNewPassword) { ok, msg ->
                  if (ok) {
                    password = ""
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
          ) { Text(if (!resetStepVerify) "Send Reset Code" else "Verify & Update", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = { showForgotDialog = false }) { Text("Cancel") } }
      )
    }
  }
}
