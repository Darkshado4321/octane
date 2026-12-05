package com.octane.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.util.Rational
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.octane.contract.SubtitleCue
import com.octane.contract.VideoItem
import kotlinx.coroutines.delay

private val SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f, 4.0f)

/**
 * Lecteur V1 : android.media.MediaPlayer + SurfaceView (decodage materiel).
 * Lecture/pause, seek, vitesse 0.25-4x, double-tap ±10 s, gestes volume/luminosite,
 * plein ecran, PiP, reprise de lecture, marquage "vu" a 85 %, sous-titres en surimpression.
 */
@Composable
fun PlayerScreen(
    video: VideoItem,
    settings: PlayerSettings,
    store: PlaybackStore,
    subtitleCues: List<SubtitleCue>,
    subtitleEnabled: Boolean,
    subtitleDelayMs: Int,
    subtitleFontSizeSp: Int,
    subtitleColorName: String,
    subtitleFileName: String?,
    brightnessPercent: Int,
    onExit: () -> Unit,
    onPickSubtitles: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var holder by remember { mutableStateOf<SurfaceHolder?>(null) }
    var prepared by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(video.dureeMs) }
    var speed by remember { mutableFloatStateOf(settings.defaultSpeed) }
    var controlsVisible by remember { mutableStateOf(true) }
    var gestureText by remember { mutableStateOf("") }
    var boxWidth by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    var volume by remember {
        mutableIntStateOf(
            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC),
        )
    }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }

    // Luminosite d'ecran pendant la lecture (reglage du module Rendu).
    LaunchedEffect(brightnessPercent) {
        activity?.window?.attributes = activity.window.attributes.apply {
            screenBrightness = brightnessPercent / 100f
        }
    }
    // Restaure la luminosite systeme en quittant.
    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.attributes = activity.window.attributes.apply {
                screenBrightness = -1f
            }
        }
    }

    // Creation du lecteur quand la surface est prete.
    LaunchedEffect(video.uri, holder) {
        val surfaceHolder = holder ?: return@LaunchedEffect
        val mp = MediaPlayer()
        try {
            mp.setDataSource(context, Uri.parse(video.uri))
            mp.setDisplay(surfaceHolder)
            mp.setOnPreparedListener { p ->
                prepared = true
                durationMs = p.duration.toLong()
                val resume = store.get(video.id)?.positionMs ?: 0L
                if (resume > 5_000 && resume < p.duration - 10_000) p.seekTo(resume.toInt())
                applySpeed(p, speed)
                p.start()
                playing = true
            }
            mp.setOnCompletionListener {
                playing = false
                store.save(video.id, durationMs, durationMs, settings.watchedAtPercent)
            }
            mp.setOnErrorListener { _, what, extra ->
                error = "Lecture impossible (erreur $what/$extra). Format non pris en charge par l'appareil ?"
                true
            }
            mp.prepareAsync()
            player = mp
        } catch (e: Exception) {
            error = "Impossible d'ouvrir cette video : ${e.message}"
            runCatching { mp.release() }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            player?.let { p ->
                runCatching {
                    if (prepared) store.save(video.id, p.currentPosition.toLong(), p.duration.toLong(), settings.watchedAtPercent)
                }
                p.release()
            }
            player = null
        }
    }

    // Suivi de la position.
    LaunchedEffect(playing, prepared) {
        while (playing && prepared) {
            player?.let {
                runCatching {
                    positionMs = it.currentPosition.toLong()
                    durationMs = it.duration.toLong()
                }
            }
            delay(250)
        }
    }
    // Masquage auto des controles.
    LaunchedEffect(controlsVisible, playing) {
        if (controlsVisible && playing) {
            delay(4000)
            controlsVisible = false
            gestureText = ""
        }
    }

    BackHandler { onExit() }

    val currentCue = if (subtitleEnabled) {
        val pos = positionMs + subtitleDelayMs
        subtitleCues.firstOrNull { pos in it.debutMs until it.finMs }
    } else null
    val subColor = when (subtitleColorName) {
        "Jaune" -> Color.Yellow
        "Cyan" -> Color.Cyan
        else -> Color.White
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { boxWidth = it.width }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        val p = player ?: return@detectTapGestures
                        val delta = settings.doubleTapSeconds * 1000
                        val target = if (offset.x < boxWidth / 2) {
                            (p.currentPosition - delta).coerceAtLeast(0)
                        } else {
                            (p.currentPosition + delta).coerceAtMost(p.duration)
                        }
                        p.seekTo(target)
                        positionMs = target.toLong()
                        gestureText = if (offset.x < boxWidth / 2) "-${settings.doubleTapSeconds} s" else "+${settings.doubleTapSeconds} s"
                    },
                )
            }
            .pointerInput(Unit) {
                var acc = 0f
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        acc += dragAmount
                        if (kotlin.math.abs(acc) > 60) {
                            val up = acc < 0
                            acc = 0f
                            if (change.position.x < boxWidth / 2) {
                                // Gauche : luminosite (par pas de 5 %)
                                val activity2 = activity
                                if (activity2 != null) {
                                    val current = (activity2.window.attributes.screenBrightness * 100).toInt().let { if (it < 0) 100 else it }
                                    val next = (current + if (up) 5 else -5).coerceIn(20, 100)
                                    activity2.window.attributes = activity2.window.attributes.apply { screenBrightness = next / 100f }
                                    gestureText = "Luminosite $next %"
                                }
                            } else {
                                // Droite : volume
                                volume = (volume + if (up) 1 else -1).coerceIn(0, maxVolume)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
                                gestureText = "Volume ${(volume * 100 / maxVolume)} %"
                            }
                            controlsVisible = true
                        }
                    },
                )
            },
    ) {
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    this.holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(h: SurfaceHolder) { holder = h }
                        override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, h2: Int) { holder = h }
                        override fun surfaceDestroyed(h: SurfaceHolder) { holder = null }
                    })
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (error != null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error!!, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(24.dp))
                    Button(onClick = onExit) { Text("Retour") }
                }
            }
            return@Box
        }

        // Sous-titres en surimpression.
        if (currentCue != null) {
            Box(
                Modifier.fillMaxSize().padding(bottom = 110.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Text(
                    currentCue.texte,
                    color = subColor,
                    fontSize = subtitleFontSizeSp.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .background(Color(0x88000000))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        if (gestureText.isNotEmpty() && !controlsVisible) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(gestureText, color = Color.White, fontSize = 22.sp, modifier = Modifier.background(Color(0x88000000)).padding(12.dp))
            }
        }

        if (controlsVisible) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = onExit) { Text("Retour", color = Color.White) }
                    Text(
                        video.titre, color = Color.White, fontSize = 14.sp,
                        maxLines = 1, modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    )
                    OutlinedButton(onClick = {
                        activity?.enterPictureInPictureMode(
                            PictureInPictureParams.Builder()
                                .setAspectRatio(Rational(16, 9)).build(),
                        )
                    }) { Text("PiP", color = Color.White) }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            val p = player ?: return@IconButton
                            p.seekTo((p.currentPosition - settings.doubleTapSeconds * 1000).coerceAtLeast(0))
                        },
                        modifier = Modifier.size(56.dp),
                    ) { Text("-${settings.doubleTapSeconds}s", color = Color.White, fontSize = 16.sp) }
                    Button(
                        onClick = {
                            val p = player ?: return@Button
                            if (p.isPlaying) {
                                p.pause()
                                playing = false
                                store.save(video.id, p.currentPosition.toLong(), p.duration.toLong(), settings.watchedAtPercent)
                            } else if (prepared) {
                                applySpeed(p, speed)
                                p.start()
                                playing = true
                            }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) { Text(if (playing) "Pause" else "Lecture", fontSize = 18.sp) }
                    IconButton(
                        onClick = {
                            val p = player ?: return@IconButton
                            p.seekTo((p.currentPosition + settings.doubleTapSeconds * 1000).coerceAtMost(p.duration))
                        },
                        modifier = Modifier.size(56.dp),
                    ) { Text("+${settings.doubleTapSeconds}s", color = Color.White, fontSize = 16.sp) }
                }
                Column(Modifier.fillMaxWidth().background(Color(0xAA000000)).padding(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatTime(positionMs), color = Color.White, fontSize = 13.sp)
                        Text(formatTime(durationMs), color = Color.White, fontSize = 13.sp)
                    }
                    Slider(
                        value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                        onValueChange = { frac ->
                            val target = (frac * durationMs).toLong()
                            player?.seekTo(target.toInt())
                            positionMs = target
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(onClick = {
                            val idx = SPEEDS.indexOf(speed)
                            val next = SPEEDS[(idx + 1) % SPEEDS.size]
                            speed = next
                            settings.defaultSpeed = next
                            player?.let { applySpeed(it, next) }
                        }) { Text("${speed}x", color = Color.White) }
                        OutlinedButton(onClick = onPickSubtitles) {
                            Text(
                                if (subtitleFileName.isNullOrBlank()) "Sous-titres" else "Sous-titres : $subtitleFileName",
                                color = Color.White,
                            )
                        }
                    }
                    val resume = store.get(video.id)
                    if (resume != null && resume.percent in 1..99) {
                        Text("Reprise : ${resume.percent} % vu", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun applySpeed(player: MediaPlayer, speed: Float) {
    runCatching {
        player.playbackParams = PlaybackParams().setSpeed(speed)
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
