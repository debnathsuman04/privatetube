package com.privatetube.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.view.WindowManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil3.compose.AsyncImage
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.privatetube.app.data.download.DownloadManager
import com.privatetube.app.data.extractor.NetworkMeterHelper
import com.privatetube.app.data.extractor.YouTubeRepository
import com.privatetube.app.data.preferences.AppSettingsState
import com.privatetube.app.data.preferences.PlaybackPreferences
import com.privatetube.app.domain.model.ExtractorResult
import com.privatetube.app.domain.model.SearchResultItem
import com.privatetube.app.domain.model.VideoSummary
import com.privatetube.app.player.PipAspectRatioHelper
import com.privatetube.app.player.PlaybackCoordinator
import com.privatetube.app.player.PlaybackMode
import com.privatetube.app.player.PlaybackService
import com.privatetube.app.ui.about.AboutScreen
import com.privatetube.app.ui.channel.ChannelScreen
import com.privatetube.app.ui.channel.RemotePlaylistScreen
import com.privatetube.app.ui.channel.formatCount
import com.privatetube.app.ui.home.HomeScreen
import com.privatetube.app.ui.library.LibraryScreen
import com.privatetube.app.ui.player.PlayerScreen
import com.privatetube.app.ui.settings.SettingsScreen
import com.privatetube.app.ui.splash.WelcomeOverlay
import com.privatetube.app.ui.theme.LocalAmbientPalette
import com.privatetube.app.ui.theme.PrivateTubeTheme
import kotlinx.coroutines.launch

private enum class MainTab(val label: String) {
    HOME("Home"),
    FAVORITES("Favorites"),
    SEARCH("Search"),
    PROFILE("Profile")
}

class MainActivity : ComponentActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController by mutableStateOf<Player?>(null)
    private var isInPipModeState by mutableStateOf(false)
    private var isFullscreenVideoState by mutableStateOf(false)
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

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        requestNotificationPermissionIfNeeded()
        cleanupOrphanedDownloadTempDirs()

        setContent {
            val playerState by PlaybackCoordinator.uiState.collectAsState()
            var screenArtworkUrl by remember { mutableStateOf<String?>(null) }

            // Central adaptive theme: Priority 1 = playing track art, Priority 2 = active screen art, Priority 3 = neutral dark
            PrivateTubeTheme(
                playingArtworkUrl = playerState.currentItem?.thumbnailUrl,
                screenArtworkUrl = screenArtworkUrl
            ) {
                // Keep screen awake while playing video
                DisposableEffect(playerState.isPlaying, playerState.playbackMode) {
                    val keepAwake = playerState.isPlaying && playerState.playbackMode == PlaybackMode.VIDEO
                    if (keepAwake) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    onDispose {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                PrivateTubeRoot(
                    player = mediaController,
                    isInPipMode = isInPipModeState,
                    isFullscreenVideo = isFullscreenVideoState,
                    onSetFullscreenVideo = { enter -> setFullscreenVideo(enter) },
                    onActiveScreenArtworkChanged = { url -> screenArtworkUrl = url },
                    onEnterPip = { enterVideoPip() },
                    onEnsureLegacyStorage = { ensureLegacyStoragePermission() }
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
        if (state.isPlaying && state.playbackMode == PlaybackMode.VIDEO) enterVideoPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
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
            buildPipParams()?.let { runCatching { setPictureInPictureParams(it) } }
        }
    }

    private fun setFullscreenVideo(enable: Boolean) {
        isFullscreenVideoState = enable
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (enable) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun enterVideoPip() {
        if (PlaybackCoordinator.uiState.value.playbackMode != PlaybackMode.VIDEO) return
        buildPipParams()?.let { runCatching { enterPictureInPictureMode(it) } }
    }

    private fun cleanupOrphanedDownloadTempDirs() {
        runCatching {
            val cutoff = System.currentTimeMillis() - (2L * 60L * 60L * 1000L)
            cacheDir.listFiles()?.forEach { file ->
                if (file.isDirectory && file.name.startsWith("dl_") && file.lastModified() < cutoff) {
                    file.deleteRecursively()
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun ensureLegacyStoragePermission(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return true
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        if (!granted) permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        return granted
    }
}

@Composable
private fun PrivateTubeRoot(
    player: Player?,
    isInPipMode: Boolean,
    isFullscreenVideo: Boolean,
    onSetFullscreenVideo: (Boolean) -> Unit,
    onActiveScreenArtworkChanged: (String?) -> Unit,
    onEnterPip: () -> Unit,
    onEnsureLegacyStorage: () -> Boolean
) {
    val palette = LocalAmbientPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playerState by PlaybackCoordinator.uiState.collectAsState()
    val prefs = remember { PlaybackPreferences(context) }
    val settings by prefs.settingsFlow.collectAsState(initial = AppSettingsState())
    val downloadManager = remember { DownloadManager(context) }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var showWelcome by remember { mutableStateOf(true) }
    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    val tabHistory = remember { mutableStateListOf<MainTab>() }

    fun navigateToTab(target: MainTab) {
        if (target == activeTab) return
        keyboardController?.hide()
        focusManager.clearFocus()
        if (tabHistory.lastOrNull() != activeTab) {
            tabHistory.add(activeTab)
            if (tabHistory.size > 16) tabHistory.removeAt(0)
        }
        activeTab = target
    }

    fun safeTogglePlayPause() {
        if (PlaybackCoordinator.serviceCallback != null) {
            PlaybackCoordinator.togglePlayPause()
        } else {
            // If Android stopped the service while paused & minimized, restart and resume
            runCatching { context.startService(Intent(context, PlaybackService::class.java)) }
            player?.let { p ->
                if (p.isPlaying) p.pause() else {
                    if (p.playbackState == Player.STATE_IDLE) p.prepare()
                    p.play()
                }
            }
        }
    }
    var showAbout by remember { mutableStateOf(false) }
    var activeChannel by remember { mutableStateOf<Pair<String, String>?>(null) }
    var activeRemotePlaylist by remember { mutableStateOf<Pair<String, String>?>(null) }
    var isPlayerExpanded by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<SearchResultItem>>(emptyList()) }
    var recentSearches by remember { mutableStateOf<List<String>>(emptyList()) }

    fun triggerDownload(video: VideoSummary, mediaType: String) {
        if (!onEnsureLegacyStorage()) {
            Toast.makeText(context, "Storage permission needed to save downloads.", Toast.LENGTH_SHORT).show()
            return
        }
        val onMetered = NetworkMeterHelper.isMetered(context)
        val allowMobile = settings.downloadOnMobileData
        scope.launch {
            downloadManager.enqueueDownload(
                video = video,
                mediaType = mediaType,
                maxHeight = settings.maxResolution,
                targetBitrateKbps = settings.targetAudioBitrateKbps,
                allowMobileData = allowMobile
            )
            val msg = if (onMetered && !allowMobile) {
                "Download queued — waiting for Wi-Fi (or enable mobile data in Profile & Settings)"
            } else {
                "Downloading ${if (mediaType == "VIDEO") "video" else "audio"}… Check Home → Downloads"
            }
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    fun runSearch(customQuery: String? = null) {
        val trimmed = (customQuery ?: query).trim()
        if (trimmed.isEmpty()) return
        keyboardController?.hide()
        focusManager.clearFocus()
        if (customQuery != null) query = customQuery
        recentSearches = (listOf(trimmed) + recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
        scope.launch {
            isSearching = true
            searchError = null
            when (val res = YouTubeRepository.shared.search(trimmed)) {
                is ExtractorResult.Success -> {
                    results = res.data
                    val firstArt = res.data.filterIsInstance<SearchResultItem.Video>().firstOrNull()?.summary?.thumbnailUrl
                    if (firstArt != null) onActiveScreenArtworkChanged(firstArt)
                }
                is ExtractorResult.Error -> searchError = res.error.userMessage
            }
            isSearching = false
        }
    }

    BackHandler(
        enabled = isFullscreenVideo || isPlayerExpanded || activeRemotePlaylist != null || activeChannel != null || showAbout || tabHistory.isNotEmpty() || activeTab != MainTab.HOME
    ) {
        when {
            isFullscreenVideo -> onSetFullscreenVideo(false)
            isPlayerExpanded -> isPlayerExpanded = false
            activeRemotePlaylist != null -> activeRemotePlaylist = null
            activeChannel != null -> activeChannel = null
            showAbout -> showAbout = false
            tabHistory.isNotEmpty() -> activeTab = tabHistory.removeAt(tabHistory.lastIndex)
            activeTab != MainTab.HOME -> activeTab = MainTab.HOME
        }
    }

    Surface(modifier = Modifier.fillMaxSize().background(palette.background), color = palette.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isInPipMode || isFullscreenVideo) Modifier else Modifier.safeDrawingPadding())
        ) {
            if (!isInPipMode) {
                if (showAbout) {
                    AboutScreen(onBack = { showAbout = false })
                } else if (activeRemotePlaylist != null) {
                    val (plUrl, plTitle) = activeRemotePlaylist!!
                    RemotePlaylistScreen(
                        playlistUrl = plUrl,
                        initialTitle = plTitle,
                        onBack = { activeRemotePlaylist = null },
                        onPlayVideo = { summary ->
                            PlaybackCoordinator.playVideo(summary)
                            isPlayerExpanded = true
                        },
                        onPlayAll = { vids ->
                            PlaybackCoordinator.playQueue(vids, shuffle = false)
                            isPlayerExpanded = true
                        }
                    )
                } else if (activeChannel != null) {
                    val (chUrl, chName) = activeChannel!!
                    ChannelScreen(
                        channelUrl = chUrl,
                        initialName = chName,
                        onBack = { activeChannel = null },
                        onPlayVideo = { summary ->
                            PlaybackCoordinator.playVideo(summary)
                            isPlayerExpanded = true
                        },
                        onPlayAll = { vids ->
                            PlaybackCoordinator.playQueue(vids, shuffle = false)
                            isPlayerExpanded = true
                        },
                        onOpenPlaylist = { plUrl, plTitle -> activeRemotePlaylist = plUrl to plTitle },
                        onRequestDownload = ::triggerDownload
                    )
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            label = "mainTabTransition"
                        ) { currentTab ->
                            when (currentTab) {
                                MainTab.HOME -> HomeScreen(
                                    activeBackdropArtworkUrl = playerState.currentItem?.thumbnailUrl,
                                    onActiveArtworkDetected = onActiveScreenArtworkChanged,
                                    onOpenSearch = { navigateToTab(MainTab.SEARCH) },
                                    onSearchMood = { moodQuery ->
                                        navigateToTab(MainTab.SEARCH)
                                        runSearch(moodQuery)
                                    },
                                    onPlayVideo = { summary ->
                                        PlaybackCoordinator.playVideo(summary)
                                        isPlayerExpanded = true
                                    },
                                    onPlayOffline = { uri, title, uploader, thumb, isAudio ->
                                        PlaybackCoordinator.playLocalFile(uri, title, uploader, thumb, isAudio)
                                        isPlayerExpanded = true
                                    },
                                    onRequestDownload = ::triggerDownload
                                )
                                MainTab.FAVORITES -> LibraryScreen(
                                    onBack = { activeTab = MainTab.HOME },
                                    onActiveArtworkDetected = onActiveScreenArtworkChanged,
                                    onPlayVideo = { summary ->
                                        PlaybackCoordinator.playVideo(summary)
                                        isPlayerExpanded = true
                                    }
                                )
                                MainTab.SEARCH -> {
                                    val isTablet = LocalConfiguration.current.screenWidthDp >= 600
                                    Column(
                                        modifier = Modifier.fillMaxSize().background(palette.background).padding(horizontal = 20.dp, vertical = 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text("Search", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium, color = palette.primaryText)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            OutlinedTextField(
                                                value = query,
                                                onValueChange = { query = it },
                                                modifier = Modifier.weight(1f),
                                                placeholder = { Text("Search music, ambience, channels...", color = palette.secondaryText) },
                                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.primaryAccent) },
                                                singleLine = true,
                                                shape = RoundedCornerShape(24.dp),
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = palette.primaryAccent,
                                                    unfocusedBorderColor = palette.glassBorder,
                                                    focusedContainerColor = palette.cardBackground,
                                                    unfocusedContainerColor = palette.cardBackground,
                                                    focusedTextColor = palette.primaryText,
                                                    unfocusedTextColor = palette.primaryText
                                                )
                                            )
                                            Button(
                                                onClick = { runSearch() },
                                                shape = RoundedCornerShape(20.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent, contentColor = palette.background),
                                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                                            ) { Text("Go") }
                                        }
                                        if (isSearching) {
                                            Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(color = palette.primaryAccent)
                                            }
                                        }
                                        searchError?.let { err ->
                                            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = palette.cardBackground), border = BorderStroke(1.dp, palette.error)) {
                                                Text(err, modifier = Modifier.padding(14.dp), color = palette.error)
                                            }
                                        }
                                        if (results.isEmpty() && !isSearching && searchError == null) {
                                            Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp)) {
                                                if (recentSearches.isNotEmpty()) {
                                                    Text("Recent Searches", style = MaterialTheme.typography.titleSmall, color = palette.primaryAccent)
                                                    @OptIn(ExperimentalLayoutApi::class)
                                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        recentSearches.forEach { term ->
                                                            Surface(
                                                                modifier = Modifier.clip(RoundedCornerShape(50)).clickable { runSearch(term) },
                                                                shape = RoundedCornerShape(50),
                                                                color = palette.cardBackground,
                                                                border = BorderStroke(1.dp, palette.glassBorder)
                                                            ) {
                                                                Text(term, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium, color = palette.primaryText)
                                                            }
                                                        }
                                                    }
                                                }
                                                Text("Quick Explore", style = MaterialTheme.typography.titleSmall, color = palette.primaryAccent)
                                                @OptIn(ExperimentalLayoutApi::class)
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    listOf("Trending Music", "Lofi Beats", "Sleep Rain", "Meditation", "Acoustic Chill", "Podcasts", "Science", "Nature 4K").forEach { tag ->
                                                        Surface(
                                                            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { runSearch(tag) },
                                                            shape = RoundedCornerShape(50),
                                                            color = palette.elevatedSurface,
                                                            border = BorderStroke(1.dp, palette.glassBorder)
                                                        ) {
                                                            Text(tag, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium, color = palette.primaryText)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        val searchCols = if (isTablet) 2 else 1
                                        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 48.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            items(results.chunked(searchCols)) { rowItems ->
                                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    rowItems.forEach { item ->
                                                        Box(modifier = Modifier.weight(1f)) {
                                                            when (item) {
                                                                is SearchResultItem.Channel -> {
                                                                    Surface(
                                                                        modifier = Modifier.fillMaxWidth().clickable {
                                                                            keyboardController?.hide()
                                                                            focusManager.clearFocus()
                                                                            activeChannel = item.url to item.name
                                                                        },
                                                                        shape = RoundedCornerShape(18.dp),
                                                                        color = palette.elevatedSurface,
                                                                        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.55f))
                                                                    ) {
                                                                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                                            AsyncImage(model = item.thumbnailUrl, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.size(54.dp).clip(CircleShape).background(palette.cardBackground))
                                                                            Column(modifier = Modifier.weight(1f)) {
                                                                                Text(item.name, style = MaterialTheme.typography.titleSmall, color = palette.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                                val subLabel = if (item.subscriberCount > 0L) "Channel • ${formatCount(item.subscriberCount)} subscribers" else "Channel"
                                                                                Text(subLabel, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                                                                            }
                                                                            Surface(shape = RoundedCornerShape(50), color = palette.primaryAccent) {
                                                                                Text("Open", modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = palette.background)
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                                is SearchResultItem.Playlist -> {
                                                                    Surface(
                                                                        modifier = Modifier.fillMaxWidth().clickable {
                                                                            keyboardController?.hide()
                                                                            focusManager.clearFocus()
                                                                            activeRemotePlaylist = item.url to item.name
                                                                        },
                                                                        shape = RoundedCornerShape(16.dp),
                                                                        color = palette.cardBackground,
                                                                        border = BorderStroke(1.dp, palette.glassBorder)
                                                                    ) {
                                                                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                                                            AsyncImage(model = item.thumbnailUrl, contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.size(88.dp, 54.dp).clip(RoundedCornerShape(10.dp)))
                                                                            Column(modifier = Modifier.weight(1f)) {
                                                                                Text(item.name, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                                                Text("Playlist • ${item.streamCount.coerceAtLeast(0L)} tracks", style = MaterialTheme.typography.labelSmall, color = palette.primaryAccent)
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                                is SearchResultItem.Video -> {
                                                                    Surface(
                                                                        modifier = Modifier.fillMaxWidth().clickable {
                                                                            keyboardController?.hide()
                                                                            focusManager.clearFocus()
                                                                            PlaybackCoordinator.playVideo(item.summary)
                                                                            isPlayerExpanded = true
                                                                        },
                                                                        shape = RoundedCornerShape(16.dp),
                                                                        color = palette.cardBackground,
                                                                        border = BorderStroke(1.dp, palette.glassBorder)
                                                                    ) {
                                                                        Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                                            AsyncImage(model = item.summary.thumbnailUrl, contentDescription = item.summary.title, contentScale = ContentScale.Crop, modifier = Modifier.size(88.dp, 54.dp).clip(RoundedCornerShape(10.dp)))
                                                                            Column(modifier = Modifier.weight(1f)) {
                                                                                Text(item.summary.title, style = MaterialTheme.typography.bodyMedium, color = palette.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                                                Spacer(modifier = Modifier.height(3.dp))
                                                                                Text(item.summary.uploaderName, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                                            }
                                                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                                                                Surface(
                                                                                    modifier = Modifier
                                                                                        .size(38.dp)
                                                                                        .clip(RoundedCornerShape(12.dp))
                                                                                        .clickable {
                                                                                            keyboardController?.hide()
                                                                                            focusManager.clearFocus()
                                                                                            PlaybackCoordinator.addToQueue(item.summary)
                                                                                            Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                                                                                        },
                                                                                    shape = RoundedCornerShape(12.dp),
                                                                                    color = palette.controlHighlight,
                                                                                    border = BorderStroke(1.dp, palette.glassBorder)
                                                                                ) {
                                                                                    Box(contentAlignment = Alignment.Center) {
                                                                                        Text("+Q", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = palette.primaryText)
                                                                                    }
                                                                                }
                                                                                Surface(
                                                                                    modifier = Modifier
                                                                                        .size(38.dp)
                                                                                        .clip(RoundedCornerShape(12.dp))
                                                                                        .clickable {
                                                                                            keyboardController?.hide()
                                                                                            focusManager.clearFocus()
                                                                                            triggerDownload(item.summary, "AUDIO")
                                                                                        },
                                                                                    shape = RoundedCornerShape(12.dp),
                                                                                    color = palette.elevatedSurface,
                                                                                    border = BorderStroke(1.dp, palette.glassBorder)
                                                                                ) {
                                                                                    Box(contentAlignment = Alignment.Center) {
                                                                                        Icon(Icons.Default.Download, contentDescription = "Download audio", tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    if (rowItems.size < searchCols) Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                                MainTab.PROFILE -> SettingsScreen(
                                    onOpenAbout = { showAbout = true },
                                    onOpenBackup = { navigateToTab(MainTab.FAVORITES) }
                                )
                            }
                        }

                        // Non-overlapping Floating Bottom Dock: Interactive Swipe-Up Glass Mini-Player + Floating Glass Navigation Pill
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.background),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            playerState.currentItem?.let { active ->
                                var miniDragY by remember { mutableFloatStateOf(0f) }
                                val animatedLiftY by animateFloatAsState(
                                    targetValue = miniDragY.coerceIn(-90f, 110f),
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "miniPlayerLiftY"
                                )
                                val liftScale by animateFloatAsState(
                                    targetValue = when {
                                        miniDragY < -10f -> 1.03f
                                        miniDragY > 15f -> 0.96f
                                        else -> 1.0f
                                    },
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "miniPlayerScale"
                                )
                                val dismissAlpha = if (miniDragY > 0f) {
                                    (1f - (miniDragY / 130f)).coerceIn(0.25f, 1f)
                                } else 1f

                                Surface(
                                    modifier = Modifier
                                        .widthIn(max = 620.dp)
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                        .offset { IntOffset(0, animatedLiftY.roundToInt()) }
                                        .scale(liftScale)
                                        .alpha(dismissAlpha)
                                        .shadow(14.dp, RoundedCornerShape(20.dp))
                                        .pointerInput(Unit) {
                                            detectVerticalDragGestures(
                                                onDragStart = { miniDragY = 0f },
                                                onDragCancel = { miniDragY = 0f },
                                                onDragEnd = {
                                                    when {
                                                        miniDragY < -45f -> isPlayerExpanded = true
                                                        miniDragY > 55f -> {
                                                            isPlayerExpanded = false
                                                            PlaybackCoordinator.stopAndDismiss()
                                                        }
                                                    }
                                                    miniDragY = 0f
                                                },
                                                onVerticalDrag = { _, dragAmount ->
                                                    miniDragY = (miniDragY + dragAmount).coerceIn(-120f, 140f)
                                                    if (miniDragY <= -95f) {
                                                        isPlayerExpanded = true
                                                        miniDragY = 0f
                                                    } else if (miniDragY >= 115f) {
                                                        isPlayerExpanded = false
                                                        PlaybackCoordinator.stopAndDismiss()
                                                        miniDragY = 0f
                                                    }
                                                }
                                            )
                                        }
                                        .pointerInput(playerState.hasNext, playerState.hasPrevious) {
                                            var miniDragX = 0f
                                            detectHorizontalDragGestures(
                                                onDragStart = { miniDragX = 0f },
                                                onDragEnd = {
                                                    if (miniDragX < -80f && playerState.hasNext) {
                                                        PlaybackCoordinator.skipNext()
                                                    } else if (miniDragX > 80f) {
                                                        PlaybackCoordinator.skipPrevious()
                                                    }
                                                    miniDragX = 0f
                                                },
                                                onHorizontalDrag = { _, dragAmount -> miniDragX += dragAmount }
                                            )
                                        }
                                        .clickable { isPlayerExpanded = true },
                                    shape = RoundedCornerShape(20.dp),
                                    color = palette.elevatedSurface.copy(alpha = 0.94f),
                                    border = BorderStroke(1.dp, palette.glassBorder)
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            AsyncImage(model = active.thumbnailUrl, contentDescription = active.title, contentScale = ContentScale.Crop, modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(active.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif), color = palette.primaryText)
                                                Text(active.uploaderName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = palette.secondaryText)
                                            }
                                            IconButton(onClick = { safeTogglePlayPause() }) {
                                                Icon(if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play/Pause", tint = palette.primaryText)
                                            }
                                            if (playerState.hasNext) {
                                                IconButton(onClick = { PlaybackCoordinator.skipNext() }) {
                                                    Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = palette.secondaryText)
                                                }
                                            } else {
                                                IconButton(onClick = { isPlayerExpanded = true }) {
                                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Expand player", tint = palette.secondaryText)
                                                }
                                            }
                                        }
                                        if (playerState.durationMs > 0L && !playerState.isLive) {
                                            val progress = (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
                                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(2.dp), color = palette.progressBar, trackColor = palette.glassBorder)
                                        }
                                    }
                                }
                            }

                            AmbientBottomBar(activeTab = activeTab, onSelect = ::navigateToTab)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = isInPipMode || (isPlayerExpanded && playerState.currentItem != null),
                enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(380, easing = FastOutSlowInEasing)) + scaleIn(initialScale = 0.94f, animationSpec = tween(380, easing = FastOutSlowInEasing)) + fadeIn(tween(260)),
                exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(320, easing = FastOutSlowInEasing)) + scaleOut(targetScale = 0.96f, animationSpec = tween(300)) + fadeOut(tween(220))
            ) {
                PlayerScreen(
                    state = playerState,
                    player = player,
                    isInPipMode = isInPipMode,
                    isFullscreenVideo = isFullscreenVideo,
                    onSetFullscreenVideo = onSetFullscreenVideo,
                    onCollapse = {
                        if (isFullscreenVideo) onSetFullscreenVideo(false)
                        isPlayerExpanded = false
                    },
                    onEnterPip = onEnterPip,
                    onOpenChannel = { chUrl, chName ->
                        if (isFullscreenVideo) onSetFullscreenVideo(false)
                        activeChannel = chUrl to chName
                    },
                    onOpenSettings = {
                        if (isFullscreenVideo) onSetFullscreenVideo(false)
                        activeTab = MainTab.PROFILE
                    },
                    onRequestDownload = ::triggerDownload
                )
            }

            if (showWelcome && !isInPipMode) {
                WelcomeOverlay(onFinished = { showWelcome = false })
            }
        }
    }
}

@Composable
private fun AmbientBottomBar(activeTab: MainTab, onSelect: (MainTab) -> Unit) {
    val palette = LocalAmbientPalette.current
    val glassGradient = Brush.verticalGradient(
        listOf(
            palette.elevatedSurface.copy(alpha = 0.94f),
            palette.background.copy(alpha = 0.90f)
        )
    )
    Box(
        modifier = Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 14.dp)
            .shadow(18.dp, RoundedCornerShape(28.dp))
            .clip(RoundedCornerShape(28.dp))
            .background(glassGradient)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        palette.primaryText.copy(alpha = 0.28f),
                        palette.glassBorder.copy(alpha = 0.14f)
                    )
                ),
                shape = RoundedCornerShape(28.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavDockItem(MainTab.HOME, activeTab == MainTab.HOME, Icons.Default.Home, Icons.Outlined.Home, onSelect)
            NavDockItem(MainTab.FAVORITES, activeTab == MainTab.FAVORITES, Icons.Default.Favorite, Icons.Outlined.FavoriteBorder, onSelect)
            NavDockItem(MainTab.SEARCH, activeTab == MainTab.SEARCH, Icons.Default.Search, Icons.Outlined.Search, onSelect)
            NavDockItem(MainTab.PROFILE, activeTab == MainTab.PROFILE, Icons.Default.Person, Icons.Outlined.Person, onSelect)
        }
    }
}

@Composable
private fun NavDockItem(
    tab: MainTab,
    selected: Boolean,
    filledIcon: ImageVector,
    outlinedIcon: ImageVector,
    onSelect: (MainTab) -> Unit
) {
    val palette = LocalAmbientPalette.current
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navScale"
    )
    Box(
        modifier = Modifier
            .scale(scale)
            .size(46.dp)
            .shadow(if (selected) 8.dp else 0.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) palette.navSelectionBackground else Color.Transparent)
            .clickable { onSelect(tab) },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (selected) filledIcon else outlinedIcon,
            contentDescription = tab.label,
            tint = if (selected) palette.navSelectionIcon else palette.secondaryText,
            modifier = Modifier.size(22.dp)
        )
    }
}
