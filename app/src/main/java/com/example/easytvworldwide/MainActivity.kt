package com.example.easytv

import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

private const val TEST_STREAM =
    "https://mcncdndigital.com/WorldPunjabiTV/livestream/playlist.m3u8"
private const val M3U_URL =
    "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TvAppScreen()
        }
    }
}

data class Channel(
    val name: String,
    val streamUrl: String
)

fun parseM3u(m3uContent: String): List<Channel> {
    val channels = mutableListOf<Channel>()
    var currentName: String? = null

    for (line in m3uContent.lines()) {
        val trimmed = line.trim()
        if (trimmed.startsWith("#EXTINF:")) {
            currentName = trimmed.substringAfterLast(",").trim()
        } else if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
            if (currentName != null) {
                val isPlayable = trimmed.startsWith("http") &&
                        !trimmed.contains("youtube.com") &&
                        !trimmed.contains("twitch.tv")

                if (isPlayable) {
                    channels.add(Channel(name = currentName, streamUrl = trimmed))
                }
                currentName = null
            }
        }
    }
    return channels
}

suspend fun downloadM3u(urlString: String): String {
    return withContext(Dispatchers.IO) {
        try {
            URL(urlString).readText()
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }
}

@Composable
fun TvAppScreen() {
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var status by remember { mutableStateOf("Zenders laden...") }
    // rememberSaveable: blijft bewaard als je je telefoon draait
    var currentStreamUrl by rememberSaveable { mutableStateOf(TEST_STREAM) }
    var showList by rememberSaveable { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val listFocus = remember { FocusRequester() }
    val videoFocus = remember { FocusRequester() }
    val selectedIndex = channels.indexOfFirst { it.streamUrl == currentStreamUrl }
        .coerceAtLeast(0)

    LaunchedEffect(Unit) {
        channels = parseM3u(downloadM3u(M3U_URL))
        if (channels.isEmpty()) status = "Zenderlijst kon niet geladen worden"
    }

    // Beeld vullend + terugknop = zenderlijst tonen.
    // Staat de lijst al open, dan is dit uitgeschakeld en sluit Android de app.
    BackHandler(enabled = !showList) {
        showList = true
    }

    // Zet de focus op de juiste plek voor de afstandsbediening
    LaunchedEffect(showList, channels) {
        withFrameNanos { }
        if (!showList) {
            videoFocus.requestFocus()
        } else if (channels.isNotEmpty()) {
            listState.scrollToItem(selectedIndex)
            withFrameNanos { }
            runCatching { listFocus.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // De speler blijft altijd bestaan, de lijst komt er overheen
        VideoSpeler(url = currentStreamUrl, modifier = Modifier.fillMaxSize())

        if (!showList) {
            // Onzichtbare laag: tikken (mobiel) of OK (tv) opent ook de lijst
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(videoFocus)
                    .clickable(interactionSource = null, indication = null) {
                        showList = true
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.5f)
                    .background(Color.Black.copy(alpha = 0.85f))
                    .safeDrawingPadding()
            ) {
                if (channels.isEmpty()) {
                    Text(
                        text = status,
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(channels) { index, channel ->
                            ChannelRow(
                                name = channel.name,
                                modifier = if (index == selectedIndex) {
                                    Modifier.focusRequester(listFocus)
                                } else {
                                    Modifier
                                },
                                onClick = {
                                    currentStreamUrl = channel.streamUrl
                                    showList = false
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChannelRow(name: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var isFocused by remember { mutableStateOf(false) }

    Text(
        text = name,
        color = if (isFocused) Color.Black else Color.White,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .background(if (isFocused) Color.White else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(16.dp)
    )
}

@OptIn(UnstableApi::class)
@Composable
fun VideoSpeler(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var error by remember { mutableStateOf(false) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply { playWhenReady = true }
    }

    LaunchedEffect(url) {
        error = false
        exoPlayer.setMediaItem(MediaItem.fromUri(url))
        exoPlayer.prepare()
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onPlayerError(playbackError: PlaybackException) {
                error = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Stop het geluid als de app naar de achtergrond gaat
    LifecycleStartEffect(Unit) {
        exoPlayer.seekToDefaultPosition()
        exoPlayer.prepare()
        exoPlayer.play()
        onStopOrDispose { exoPlayer.pause() }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    isFocusable = false
                    descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (error) {
            Text(
                text = "Deze zender werkt nu niet",
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
