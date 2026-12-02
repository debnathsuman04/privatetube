package com.privatetube.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil3.compose.AsyncImage
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.privatetube.app.data.extractor.YouTubeRepository
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.domain.model.SearchResultItem
import com.privatetube.app.player.PipAspectRatioHelper
import com.privatetube.app.player.PlaybackCoordinator
import com.privatetube.app.player.PlaybackMode
import com.privatetube.app.player.PlaybackService
import com.privatetube.app.ui.about.AboutScreen
import com.privatetube.app.ui.player.PlayerScreen
import com.privatetube.app.ui.theme.AmoledBlack
import com.privatetube.app.ui.theme.ErrorRed
import com.privatetube.app.ui.theme.GlassBorder
import com.privatetube.app.ui.theme.GlassSurface
import com.privatetube.app.ui.theme.OnWarmAmber
import com.privatetube.app.ui.theme.PrivateTubeTheme
import com.privatetube.app.ui.theme.TextPrimary
import com.privatetube.app.ui.theme.TextSecondary
import com.privatetube.app.ui.theme.WarmAmber
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController by mutableStateOf<Player?>(null)
    private var isInPipModeState by mutableStateOf(false)
    private var currentVideoWidth: Int = 16
    private var currentVideoHeight: Int = 9

    private val videoSizeListener = object : Player.Listener {
        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                currentVideoWidth = videoSize.width
                currentVideoHeight = videoSize.height
                updatePipParamsIfSupported()
            }
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        requestNotificationPermissionIfNeeded()

        setContent {
            PrivateTubeTheme {
                PrivateTubeRoot(
                    player = mediaController,
                    isInPipMode = isInPipModeState,
                    onEnterPip = { enterVideoPip() }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { controller ->
                    controller.addListener(videoSizeListener)
                    val size = controller.videoSize
                    if (size.width > 0 && size.height > 0) {
                        currentVideoWidth = size.width
                        currentVideoHeight = size.height
                    }
                    mediaController = controller
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    override fun onStop() {
        super.onStop()
        mediaController?.removeListener(videoSizeListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val state = PlaybackCoordinator.uiState.value
        // Only enter PiP in VIDEO mode; AUDIO mode falls through to normal background audio
        if (state.isPlaying && state.playbackMode == PlaybackMode.VIDEO) {
            enterVideoPip()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun buildPipParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val size = mediaController?.videoSize
        val w = if (size != null && size.width > 0) size.width else currentVideoWidth
        val h = if (size != null && size.height > 0) size.height else currentVideoHeight
        return PictureInPictureParams.Builder()
            .setAspectRatio(PipAspectRatioHelper.toSafeRational(w, h))
            .build()
    }

    private fun updatePipParamsIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            PlaybackCoordinator.uiState.value.playbackMode == PlaybackMode.VIDEO
        ) {
            buildPipParams()?.let { params ->
                runCatching { setPictureInPictureParams(params) }
            }
        }
    }

    private fun enterVideoPip() {
        val state = PlaybackCoordinator.uiState.value
        if (state.playbackMode != PlaybackMode.VIDEO) return
        buildPipParams()?.let { params ->
            runCatching { enterPictureInPictureMode(params) }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun PrivateTubeRoot(
    player: Player?,
    isInPipMode: Boolean,
    onEnterPip: () -> Unit
) {
    val playerState by PlaybackCoordinator.uiState.collectAsState()
    val scope = rememberCoroutineScope()

    var showAbout by remember { mutableStateOf(false) }
    var isPlayerExpanded by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<SearchResultItem>>(emptyList()) }

    fun runSearch() {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        scope.launch {
            isSearching = true
            searchError = null
            when (val res = YouTubeRepository.shared.search(trimmed)) {
                is ExtractorResult.Success -> results = res.data
                is ExtractorResult.Error -> searchError = res.error.userMessage
            }
            isSearching = false
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack),
        color = AmoledBlack
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isInPipMode) Modifier else Modifier.safeDrawingPadding())
        ) {
            when {
                isInPipMode || (isPlayerExpanded && playerState.currentItem != null) -> {
                    PlayerScreen(
                        state = playerState,
                        player = player,
                        isInPipMode = isInPipMode,
                        onCollapse = { isPlayerExpanded = false },
                        onEnterPip = onEnterPip
                    )
                }
                showAbout -> {
                    AboutScreen(onBack = { showAbout = false })
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PrivateTube",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(onClick = { showAbout = true }) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "About PrivateTube",
                                    tint = WarmAmber
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("Search YouTube...", color = TextSecondary) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = WarmAmber) },
                                singleLine = true,
                                shape = RoundedCornerShape(28.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = WarmAmber,
                                    unfocusedBorderColor = GlassBorder,
                                    focusedContainerColor = GlassSurface,
                                    unfocusedContainerColor = GlassSurface,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary
                                )
                            )
                            Button(
                                onClick = { runSearch() },
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WarmAmber,
                                    contentColor = OnWarmAmber
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                            ) {
                                Text("Go", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isSearching) {
                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = WarmAmber)
                            }
                        }

                        searchError?.let { err ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                                border = BorderStroke(1.dp, ErrorRed)
                            ) {
                                Text(err, modifier = Modifier.padding(14.dp), color = ErrorRed)
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(results) { item ->
                                if (item is SearchResultItem.Video) {
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                PlaybackCoordinator.playVideo(item.summary)
                                                isPlayerExpanded = true
                                            },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(containerColor = GlassSurface),
                                        border = BorderStroke(1.dp, GlassBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = item.summary.thumbnailUrl,
                                                contentDescription = item.summary.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(width = 112.dp, height = 64.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = item.summary.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = "${item.summary.uploaderName} • ${formatDuration(item.summary.durationSeconds, item.summary.isLive)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Button(
                                                onClick = { PlaybackCoordinator.addToQueue(item.summary) },
                                                colors = ButtonDefaults.buttonColors(containerColor = GlassSurface, contentColor = WarmAmber),
                                                border = BorderStroke(1.dp, GlassBorder),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text("+Q", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Persistent Mini-Player
                        playerState.currentItem?.let { active ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isPlayerExpanded = true },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = GlassSurface),
                                border = BorderStroke(1.dp, WarmAmber)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AsyncImage(
                                            model = active.thumbnailUrl,
                                            contentDescription = active.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(active.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${active.uploaderName} • ${if (playerState.playbackMode == PlaybackMode.AUDIO) "Audio" else "Video"}",
                                                maxLines = 1,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        IconButton(onClick = {
                                            if (player?.isPlaying == true) player.pause() else player?.play()
                                        }) {
                                            Icon(
                                                imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                contentDescription = "Play or Pause",
                                                tint = WarmAmber
                                            )
                                        }
                                        if (playerState.hasNext) {
                                            IconButton(onClick = { PlaybackCoordinator.skipNext() }) {
                                                Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = TextPrimary)
                                            }
                                        }
                                    }
                                    if (playerState.durationMs > 0L && !playerState.isLive) {
                                        val progress = (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
                                        LinearProgressIndicator(
                                            progress = { progress },
                                            modifier = Modifier.fillMaxWidth().height(2.dp),
                                            color = WarmAmber,
                                            trackColor = GlassBorder
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(seconds: Long, isLive: Boolean): String {
    if (isLive) return "LIVE"
    if (seconds <= 0) return "--:--"
    val mins = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(mins, secs)
}
