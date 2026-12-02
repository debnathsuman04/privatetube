package com.privatetube.app.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.privatetube.app.ui.theme.LocalAmbientPalette
import com.privatetube.app.ui.theme.PrivateTubeLogoMark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

fun timeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good Morning"
        hour < 17 -> "Good Afternoon"
        else -> "Good Evening"
    }
}

@Composable
fun WelcomeOverlay(onFinished: () -> Unit) {
    val palette = LocalAmbientPalette.current
    val scale = remember { Animatable(0.88f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, tween(560, easing = FastOutSlowInEasing)) }
        alpha.animateTo(1f, tween(440))
        delay(560L)
        alpha.animateTo(0f, tween(320))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.atmosphereTop, palette.background, palette.background))
            )
            .alpha(alpha.value),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.scale(scale.value)
        ) {
            PrivateTubeLogoMark(modifier = Modifier.size(104.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "PrivateTube",
                style = MaterialTheme.typography.headlineSmall.copy(
                    letterSpacing = 2.5.sp,
                    fontWeight = FontWeight.Light
                ),
                color = palette.primaryText
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = timeGreeting(),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                color = palette.secondaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Enter the atmosphere of the music",
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondaryText.copy(alpha = 0.78f)
            )
        }
    }
}
