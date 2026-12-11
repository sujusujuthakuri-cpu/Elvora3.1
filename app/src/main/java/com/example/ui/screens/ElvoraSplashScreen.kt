package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ElvoraCream
import com.example.ui.theme.ElvoraForest
import com.example.ui.theme.ElvoraGold
import com.example.ui.theme.ElvoraGrayText
import com.example.ui.theme.ElvoraPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ElvoraLaunchSplashScreen(
  onFinish: () -> Unit
) {
  val logoScale = remember { Animatable(0.86f) }
  val contentAlpha = remember { Animatable(0f) }

  LaunchedEffect(Unit) {
    val scaleJob = launch {
      logoScale.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMediumLow
        )
      )
    }
    val alphaJob = launch {
      contentAlpha.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 360)
      )
    }
    scaleJob.join()
    alphaJob.join()
    delay(1100L)
    onFinish()
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            ElvoraCream,
            ElvoraCream,
            ElvoraGold.copy(alpha = 0.08f)
          )
        )
      )
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onFinish
      )
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(24.dp)
      .testTag("elvora_splash_screen"),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
      modifier = Modifier
        .alpha(contentAlpha.value)
        .scale(logoScale.value)
    ) {
      Surface(
        shape = RoundedCornerShape(36.dp),
        color = ElvoraCream,
        shadowElevation = 10.dp,
        modifier = Modifier
          .size(188.dp)
          .border(2.dp, ElvoraGold.copy(alpha = 0.35f), RoundedCornerShape(36.dp))
      ) {
        Box(
          modifier = Modifier.fillMaxSize().padding(14.dp),
          contentAlignment = Alignment.Center
        ) {
          Image(
            painter = painterResource(id = R.drawable.ic_elvora_logo),
            contentDescription = "ALVORAZ Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .clip(RoundedCornerShape(24.dp))
              .testTag("elvora_splash_logo")
          )
        }
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "ALVORAZ",
          fontSize = 36.sp,
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 6.sp,
          color = ElvoraForest,
          textAlign = TextAlign.Center
        )

        Box(
          modifier = Modifier
            .width(64.dp)
            .height(3.dp)
            .clip(CircleShape)
            .background(
              Brush.horizontalGradient(
                colors = listOf(ElvoraForest, ElvoraGold, ElvoraPrimary)
              )
            )
        )

        Text(
          text = "RESTAURANT POS • QR DIGITAL MENU",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          letterSpacing = 1.8.sp,
          color = ElvoraGrayText,
          textAlign = TextAlign.Center
        )
      }
    }

    Text(
      text = "Tap anywhere to continue",
      fontSize = 12.sp,
      color = ElvoraGrayText.copy(alpha = 0.75f),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 18.dp)
        .alpha(contentAlpha.value)
    )
  }
}
