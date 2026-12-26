package com.example.easytv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // Publieke test-stream (.m3u8)
            val testStreamUrl = "https://mcncdndigital.com/WorldPunjabiTV/livestream/playlist.m3u8"
            VideoSpeler(url = testStreamUrl)
        }
    }
}

@Composable
fun VideoSpeler(url: String) {
    val context = LocalContext.current

    // Maak de ExoPlayer aan
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = MediaItem.fromUri(url)
            setMediaItem(mediaItem)
            prepare()
            playWhenReady = true // Start automatisch met afspelen
        }
    }

    // Zorg dat de speler netjes stopt als je de app sluit
    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    // Toon de speler op het volledige scherm
    AndroidView(
        factory = {
            PlayerView(context).apply {
                player = exoPlayer
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
