package com.example.ui.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ArtworkPosition
import com.example.model.MusicButtonStyle
import com.example.model.MusicLayout
import com.example.model.MusicSource
import com.example.model.WidgetConfig
import com.example.model.WidgetDecoration
import com.example.music.LocalMusicRepository
import com.example.music.MusicBridge
import com.example.music.MusicPlaybackService
import com.example.ui.components.ColorSwatchRowButton
import com.example.ui.components.FontStyleSelectorRow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun MusicSourceSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mc = config.musicConfig
    val localTracks by MusicBridge.localTracks.collectAsStateWithLifecycle()
    var hasAudioPerm by remember { mutableStateOf(LocalMusicRepository.hasAudioPermission(context)) }
    var hasNotifPerm by remember { mutableStateOf(MusicBridge.isNotificationAccessEnabled(context)) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPerm = granted
        if (granted) {
            scope.launch { LocalMusicRepository.queryLocalTracks(context) }
        }
    }

    LaunchedEffect(mc.source, hasAudioPerm) {
        if (mc.source == MusicSource.LOCAL_MUSIC && hasAudioPerm && localTracks.isEmpty()) {
            LocalMusicRepository.queryLocalTracks(context)
        }
        hasNotifPerm = MusicBridge.isNotificationAccessEnabled(context)
        if (hasNotifPerm) MusicBridge.refreshExternalSessions(context)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Choose Music Source", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MusicSource.entries.forEach { src ->
                FilterChip(
                    selected = mc.source == src,
                    onClick = { onConfigChange(config.copy(musicConfig = mc.copy(source = src))) },
                    label = { Text(src.displayName) }
                )
            }
        }

        when (mc.source) {
            MusicSource.LOCAL_MUSIC -> {
                if (!hasAudioPerm) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Local Audio Access", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Allow audio permission so MY WIDGET can display and play music files stored on your device.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(onClick = { audioPermLauncher.launch(LocalMusicRepository.requiredAudioPermission()) }) {
                                Icon(Icons.Filled.LibraryMusic, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Allow Local Audio")
                            }
                        }
                    }
                } else if (localTracks.isEmpty()) {
                    Text(
                        "No local audio tracks found on this device. Add MP3/M4A files to your Music folder to play them here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text("Device Songs (${localTracks.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    localTracks.take(8).forEachIndexed { idx, track ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    MusicPlaybackService.sendAction(context, MusicPlaybackService.ACTION_PLAY_INDEX, idx)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play ${track.title}", tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            MusicSource.SPOTIFY, MusicSource.YOUTUBE_MUSIC -> {
                val installed = MusicBridge.isPackageInstalled(context, mc.source.packageName)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("${mc.source.displayName} Media Session", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (hasNotifPerm) {
                                "Notification access is active. Play a track in ${mc.source.displayName} to sync song title, artist, album art, and playback controls."
                            } else {
                                "Android requires Notification Access to read live track info and send Play/Pause/Skip controls to ${mc.source.displayName}."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!hasNotifPerm) {
                                Button(onClick = { MusicBridge.openNotificationListenerSettings(context) }) {
                                    Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Connect Access")
                                }
                            } else {
                                OutlinedButton(onClick = { MusicBridge.refreshExternalSessions(context) }) {
                                    Text("Refresh Session")
                                }
                            }
                            if (installed) {
                                OutlinedButton(onClick = { MusicBridge.openExternalMusicApp(context, mc.source) }) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open ${mc.source.displayName}")
                                }
                            }
                        }
                        if (!installed) {
                            Text(
                                "${mc.source.displayName} is not currently installed on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MusicLayoutSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val mc = config.musicConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Player Layout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MusicLayout.entries.forEach { layout ->
                FilterChip(
                    selected = mc.layout == layout,
                    onClick = { onConfigChange(config.copy(musicConfig = mc.copy(layout = layout))) },
                    label = { Text(layout.displayName) }
                )
            }
        }

        Text("Album Artwork Position", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ArtworkPosition.entries.forEach { pos ->
                FilterChip(
                    selected = mc.artworkPosition == pos,
                    onClick = { onConfigChange(config.copy(musicConfig = mc.copy(artworkPosition = pos))) },
                    label = { Text(pos.displayName) }
                )
            }
        }

        LabeledSlider("Artwork Size", "${mc.artworkSizeDp.roundToInt()} dp", mc.artworkSizeDp, 40f..110f) {
            onConfigChange(config.copy(musicConfig = mc.copy(artworkSizeDp = it)))
        }
        LabeledSlider("Artwork Corner Radius", "${mc.artworkCornerRadiusDp.roundToInt()} dp", mc.artworkCornerRadiusDp, 0f..48f) {
            onConfigChange(config.copy(musicConfig = mc.copy(artworkCornerRadiusDp = it)))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Show Progress Bar", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = mc.showProgressBar,
                onCheckedChange = { onConfigChange(config.copy(musicConfig = mc.copy(showProgressBar = it))) }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Show Music Source Label", style = MaterialTheme.typography.bodyLarge)
            Switch(
                checked = mc.showSourceBadge,
                onCheckedChange = { onConfigChange(config.copy(musicConfig = mc.copy(showSourceBadge = it))) }
            )
        }
    }
}

@Composable
fun MusicControlsSection(
    config: WidgetConfig,
    onConfigChange: (WidgetConfig) -> Unit
) {
    val mc = config.musicConfig
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Playback Button Style", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MusicButtonStyle.entries.forEach { style ->
                FilterChip(
                    selected = mc.buttonStyle == style,
                    onClick = { onConfigChange(config.copy(musicConfig = mc.copy(buttonStyle = style))) },
                    label = { Text(style.displayName) }
                )
            }
        }

        FontStyleSelectorRow(
            selectedFont = config.fontStyle,
            onSelectFont = { onConfigChange(config.copy(fontStyle = it)) }
        )
        LabeledSlider("Track Title Size", "${mc.fontSizeSp.roundToInt()} sp", mc.fontSizeSp, 11f..22f) {
            onConfigChange(config.copy(musicConfig = mc.copy(fontSizeSp = it)))
        }

        Text("Decorations", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetDecoration.entries.forEach { dec ->
                FilterChip(
                    selected = mc.decoration == dec,
                    onClick = { onConfigChange(config.copy(musicConfig = mc.copy(decoration = dec))) },
                    label = { Text(dec.displayName) }
                )
            }
        }
    }
}

@Composable
fun MusicColorsSection(
    config: WidgetConfig,
    onPickColor: (String, Long, (WidgetConfig, Long) -> WidgetConfig) -> Unit
) {
    val mc = config.musicConfig
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Music Element Colors", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        ColorSwatchRowButton("Song Title Color", mc.titleColor) {
            onPickColor("Song Title Color", mc.titleColor) { cfg, c -> cfg.copy(musicConfig = cfg.musicConfig.copy(titleColor = c)) }
        }
        ColorSwatchRowButton("Artist & Source Color", mc.artistColor) {
            onPickColor("Artist Color", mc.artistColor) { cfg, c -> cfg.copy(musicConfig = cfg.musicConfig.copy(artistColor = c)) }
        }
        ColorSwatchRowButton("Album Art Placeholder Bg", mc.artworkBgColor) {
            onPickColor("Artwork Background", mc.artworkBgColor) { cfg, c -> cfg.copy(musicConfig = cfg.musicConfig.copy(artworkBgColor = c)) }
        }
        ColorSwatchRowButton("Control Button Color", mc.buttonBgColor) {
            onPickColor("Button Color", mc.buttonBgColor) { cfg, c -> cfg.copy(musicConfig = cfg.musicConfig.copy(buttonBgColor = c)) }
        }
        ColorSwatchRowButton("Button Icon Color", mc.buttonIconColor) {
            onPickColor("Button Icon Color", mc.buttonIconColor) { cfg, c -> cfg.copy(musicConfig = cfg.musicConfig.copy(buttonIconColor = c)) }
        }
        ColorSwatchRowButton("Progress Active Color", mc.progressActiveColor) {
            onPickColor("Progress Active", mc.progressActiveColor) { cfg, c -> cfg.copy(musicConfig = cfg.musicConfig.copy(progressActiveColor = c)) }
        }
        ColorSwatchRowButton("Progress Track Color", mc.progressTrackColor) {
            onPickColor("Progress Track", mc.progressTrackColor) { cfg, c -> cfg.copy(musicConfig = cfg.musicConfig.copy(progressTrackColor = c)) }
        }
        if (mc.decoration != WidgetDecoration.NONE) {
            ColorSwatchRowButton("Decoration Color", mc.decorationColor) {
                onPickColor("Decoration Color", mc.decorationColor) { cfg, c -> cfg.copy(musicConfig = cfg.musicConfig.copy(decorationColor = c)) }
            }
        }
    }
}
