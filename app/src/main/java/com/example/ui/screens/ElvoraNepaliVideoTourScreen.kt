package com.example.ui.screens

import android.speech.tts.TextToSpeech
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElvoraNepaliVideoTourScreen(viewModel: ElvoraViewModel) {
    val context = LocalContext.current
    var tts: TextToSpeech? by remember { mutableStateOf(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentSlideIndex by remember { mutableStateOf(0) }

    val slides = listOf(
        Triple(
            "नमस्ते! एल्भोरामा स्वागत छ",
            "एल्भोरा क्याफे र रेस्टुरेन्ट म्यानेजमेन्ट सिस्टममा तपाईंलाई स्वागत छ। यो भिडियो टुर मार्फत तपाईंले एपका सबै सुविधाहरू नेपाली आवाजमा बुझ्न सक्नुहुन्छ।",
            Icons.Default.Restaurant
        ),
        Triple(
            "डिजिटल QR मेनु र अर्डरिङ",
            "तपाईंको रेस्टुरेन्टको टेबलको लागि स्वतः QR कोड जेनेरेट गर्नुहोस्। ग्राहकहरूले मोबाइल क्यामेरा स्क्यान गरी बिना कुनै एप इन्स्टल गरि सिधै क्रोम ब्राउजरमा मेनु हेरेर अर्डर गर्न सक्छन्।",
            Icons.Default.QrCode2
        ),
        Triple(
            "किचेन डिस्प्ले सिस्टम (KDS)",
            "ग्राहकले अर्डर गर्दा बित्तिकै मुख्य किचेन, बार र बेकरी स्टेसनमा अर्डर पुग्दछ। ढिलाइ हुँदा टाइमर र साउन्ड चिन अलर्ट बज्दछ।",
            Icons.Default.Kitchen
        ),
        Triple(
            "ग्राहक लोयल्टी र रिवार्ड्स",
            "ग्राहकहरूको खर्च अनुसार लोयल्टी पोइन्ट जम्मा हुन्छ र उनीहरूले निःशुल्क कफी वा छुट भाउचर रिडिम गर्न सक्छन्।",
            Icons.Default.CardGiftcard
        ),
        Triple(
            "सजिलो व्यवस्थापन र समर्थन",
            "स्टक म्यानेजमेन्ट, फाइनान्स, शिफ्ट क्लोजिङ र २४/७ ह्वाट्सएप समर्थन केन्द्र सधैं तपाईंको सेवामा उपलब्ध छ। धन्यवाद!",
            Icons.Default.SupportAgent
        )
    )

    val nepaliVoiceScripts = listOf(
        "नमस्ते! एल्भोरा क्याफे र रेस्टुरेन्ट म्यानेजमेन्ट सिस्टममा तपाईंलाई स्वागत छ। यो भिडियो टुर मार्फत तपाईंले एपका सबै सुविधाहरू नेपाली आवाजमा बुझ्न सक्नुहुन्छ।",
        "डिजिटल क्युआर मेनु र अर्डरिङ। तपाईंको रेस्टुरेन्टको टेबलको लागि स्वतः क्युआर कोड जेनेरेट गर्नुहोस्। ग्राहकहरूले मोबाइल क्यामेरा स्क्यान गरी बिना कुनै एप इन्स्टल गरि सिधै क्रोम ब्राउजरमा मेनु हेरेर अर्डर गर्न सक्छन्।",
        "किचेन डिस्प्ले सिस्टम। ग्राहकले अर्डर गर्दा बित्तिकै मुख्य किचेन, बार र बेकरी स्टेसनमा अर्डर पुग्दछ। ढिलाइ हुँदा साउन्ड चिन अलर्ट बज्दछ।",
        "ग्राहक लोयल्टी र रिवार्ड्स। ग्राहकहरूको खर्च अनुसार लोयल्टी पोइन्ट जम्मा हुन्छ र उनीहरूले निःशुल्क कफी वा छुट भाउचर रिडिम गर्न सक्छन्।",
        "सजिलो व्यवस्थापन र समर्थन। स्टक म्यानेजमेन्ट, फाइनान्स, शिफ्ट क्लोजिङ र ह्वाट्सएप समर्थन केन्द्र सधैं तपाईंको सेवामा उपलब्ध छ। धन्यवाद!"
    )

    // Initialize TTS
    DisposableEffect(Unit) {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // Try setting Nepali or Hindi locale for natural pronunciation
                val result = tts?.setLanguage(Locale("ne", "NP"))
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale("hi", "IN"))
                }
            }
        }
        onDispose {
            tts?.stop()
            tts?.shutdown()
        }
    }

    // Slide autoplay when playing
    LaunchedEffect(isPlaying, currentSlideIndex) {
        if (isPlaying) {
            val script = nepaliVoiceScripts[currentSlideIndex]
            tts?.speak(script, TextToSpeech.QUEUE_FLUSH, null, "nepali_tour_$currentSlideIndex")
            // Wait based on text length (approx 150-200ms per character or 6 seconds per slide)
            delay(7000L)
            if (isPlaying) {
                if (currentSlideIndex < slides.size - 1) {
                    currentSlideIndex++
                } else {
                    isPlaying = false
                    currentSlideIndex = 0
                }
            }
        } else {
            tts?.stop()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ELVORA Nepali Voice Video Tour", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = {
                        tts?.stop()
                        viewModel.navigateBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Video / Animation Mock Player Frame
            Card(
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(ElvoraForest, ElvoraPrimary, ElvoraCharcoal)
                            )
                        )
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    slides[currentSlideIndex].third,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        Text(
                            slides[currentSlideIndex].first,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            "Slide ${currentSlideIndex + 1} of ${slides.size}",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.8f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Subtitle / Nepali Script Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth().weight(1f)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(6.dp), color = ElvoraTerracotta) {
                                Text("नेपाली अडियो आवाज (Pure Voice)", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                            Text("Audio Narration Script", fontSize = 12.sp, color = ElvoraGrayText, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            slides[currentSlideIndex].second,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = ElvoraCharcoal,
                            lineHeight = 22.sp
                        )
                    }

                    // Playback Controls Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (currentSlideIndex > 0) currentSlideIndex--
                            },
                            enabled = currentSlideIndex > 0,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Previous")
                        }

                        // Play/Pause Big Button
                        Button(
                            onClick = { isPlaying = !isPlaying },
                            colors = ButtonDefaults.buttonColors(containerColor = if (isPlaying) ElvoraTerracotta else ElvoraForest),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp).width(140.dp)
                        ) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isPlaying) "Pause" else "Play Audio", fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        OutlinedButton(
                            onClick = {
                                if (currentSlideIndex < slides.size - 1) currentSlideIndex++
                                else currentSlideIndex = 0
                            },
                            enabled = currentSlideIndex < slides.size - 1,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Next")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.Default.SkipNext, contentDescription = null)
                        }
                    }
                }
            }
        }
    }
}
