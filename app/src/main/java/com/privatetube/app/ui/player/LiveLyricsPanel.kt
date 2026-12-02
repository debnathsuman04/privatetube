package com.privatetube.app.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.privatetube.app.data.lyrics.LrcParser
import com.privatetube.app.data.lyrics.LyricsState
import com.privatetube.app.ui.theme.LocalAmbientPalette
import kotlin.math.abs

@Composable
fun LiveLyricsPanel(
    lyricsState: LyricsState,
    positionMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAmbientPalette.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = palette.glassOverlay,
        border = BorderStroke(1.dp, palette.glassBorder)
    ) {
        when (lyricsState) {
            LyricsState.Idle, LyricsState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.primaryAccent)
                }
            }
            LyricsState.NotFound -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No synced lyrics found for this track.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is LyricsState.Plain -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp)
                ) {
                    Text(
                        text = lyricsState.text,
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
                        color = palette.primaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            is LyricsState.Synced -> {
                val listState = rememberLazyListState()
                val activeIdx = LrcParser.activeLineIndex(lyricsState.lines, positionMs)

                LaunchedEffect(activeIdx) {
                    if (activeIdx >= 0) {
                        val target = (activeIdx - 1).coerceAtLeast(0)
                        listState.animateScrollToItem(target)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        itemsIndexed(lyricsState.lines) { idx, line ->
                            val isActive = idx == activeIdx
                            val distance = if (activeIdx >= 0) abs(idx - activeIdx) else 1

                            val targetAlpha = when {
                                isActive -> 1.0f
                                distance == 1 -> 0.58f
                                distance == 2 -> 0.36f
                                else -> 0.24f
                            }
                            val lineAlpha by animateFloatAsState(
                                targetValue = targetAlpha,
                                animationSpec = tween(360, easing = FastOutSlowInEasing),
                                label = "lyricAlpha"
                            )
                            val lineScale by animateFloatAsState(
                                targetValue = if (isActive) 1.08f else 0.94f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessLow
                                ),
                                label = "lyricScale"
                            )
                            val liftY by animateDpAsState(
                                targetValue = if (isActive) (-2).dp else 0.dp,
                                animationSpec = tween(320),
                                label = "lyricLift"
                            )
                            val textColor by animateColorAsState(
                                targetValue = if (isActive) palette.primaryText else palette.secondaryText,
                                animationSpec = tween(340),
                                label = "lyricColor"
                            )
                            val pillBg by animateColorAsState(
                                targetValue = if (isActive) palette.controlHighlight.copy(alpha = 0.28f) else Color.Transparent,
                                animationSpec = tween(360),
                                label = "lyricPillBg"
                            )

                            // Smooth live progress underline across the active line's duration
                            val nextTimeMs = lyricsState.lines.getOrNull(idx + 1)?.timeMs
                                ?: (line.timeMs + 4500L)
                            val lineDuration = (nextTimeMs - line.timeMs).coerceAtLeast(600L)
                            val rawFraction = if (isActive) {
                                ((positionMs - line.timeMs).toFloat() / lineDuration.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val animatedFraction by animateFloatAsState(
                                targetValue = rawFraction,
                                animationSpec = tween(260),
                                label = "lyricLineProgress"
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset(y = liftY)
                                    .scale(lineScale)
                                    .alpha(lineAlpha)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(pillBg)
                                    .clickable { onSeekTo(line.timeMs) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = line.text,
                                    textAlign = TextAlign.Center,
                                    style = if (isActive) {
                                        MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Serif)
                                    } else {
                                        MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif)
                                    },
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                    color = textColor
                                )
                                if (isActive) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.55f)
                                            .height(2.5.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(palette.glassBorder)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(animatedFraction)
                                                .height(2.5.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(palette.primaryAccent)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Soft top & bottom gradient edge fades for cinema-style lyrics scroll
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(34.dp)
                            .background(
                                Brush.verticalGradient(listOf(palette.background.copy(alpha = 0.65f), Color.Transparent))
                            )
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(34.dp)
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, palette.background.copy(alpha = 0.65f)))
                            )
                    )
                }
            }
        }
    }
}
