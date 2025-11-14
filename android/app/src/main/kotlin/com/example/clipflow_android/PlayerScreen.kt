package com.example.clipflow_android

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.ui.PlayerView

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel = viewModel(),
    segments: List<VideoSegment>,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val playbackInfo by viewModel.playbackInfo.collectAsStateWithLifecycle()
    val compositionInfo by viewModel.compositionInfo.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    // プレーヤー初期化
    LaunchedEffect(Unit) {
        viewModel.initializePlayer(context)
        viewModel.createComposition(context, segments)
    }

    // エラーダイアログ
    error?.let { err ->
        AlertDialog(
            onDismissRequest = { viewModel.clearError() },
            title = { Text("エラー") },
            text = { Text(err.message) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearError() }) {
                    Text("OK")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("ClipFlow Player")
                        if (compositionInfo.segments.isNotEmpty()) {
                            Text(
                                text = "Segment ${playbackInfo.currentSegmentIndex + 1} / ${playbackInfo.totalSegments}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "戻る")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // ビデオプレーヤー
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // ExoPlayer View
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    ExoPlayerView(
                        viewModel = viewModel,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // コントロールパネル
                PlayerControls(
                    viewModel = viewModel,
                    playbackInfo = playbackInfo,
                    playerState = playerState
                )
            }

            // ローディングオーバーレイ
            if (playerState == PlayerState.LOADING || playerState == PlayerState.BUFFERING) {
                LoadingOverlay()
            }
        }
    }
}

@Composable
fun ExoPlayerView(
    viewModel: PlayerViewModel,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            PlayerView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                useController = false // カスタムコントロールを使用
                player = viewModel.getExoPlayer()
            }
        },
        modifier = modifier
    )
}

@Composable
fun PlayerControls(
    viewModel: PlayerViewModel,
    playbackInfo: PlaybackInfo,
    playerState: PlayerState
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // プログレスバー
            ProgressBar(
                currentPositionMs = playbackInfo.currentPositionMs,
                durationMs = playbackInfo.durationMs,
                onSeek = { position -> viewModel.seekTo(position) }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 時間表示
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = playbackInfo.getFormattedPosition(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = playbackInfo.getFormattedDuration(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 再生コントロールボタン
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 前のセグメント
                IconButton(
                    onClick = { viewModel.previousSegment() },
                    enabled = playerState == PlayerState.READY ||
                             playerState == PlayerState.PLAYING ||
                             playerState == PlayerState.PAUSED
                ) {
                    Icon(
                        Icons.Default.SkipPrevious,
                        contentDescription = "前のセグメント",
                        modifier = Modifier.size(32.dp)
                    )
                }

                // 10秒戻る
                IconButton(
                    onClick = { viewModel.seekRelative(-10) },
                    enabled = playerState == PlayerState.READY ||
                             playerState == PlayerState.PLAYING ||
                             playerState == PlayerState.PAUSED
                ) {
                    Icon(
                        Icons.Default.Replay10,
                        contentDescription = "10秒戻る",
                        modifier = Modifier.size(32.dp)
                    )
                }

                // 再生/一時停止
                FilledIconButton(
                    onClick = { viewModel.togglePlayPause() },
                    modifier = Modifier.size(64.dp),
                    enabled = playerState == PlayerState.READY ||
                             playerState == PlayerState.PLAYING ||
                             playerState == PlayerState.PAUSED,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = if (playbackInfo.isPlaying)
                            Icons.Default.Pause
                        else
                            Icons.Default.PlayArrow,
                        contentDescription = if (playbackInfo.isPlaying) "一時停止" else "再生",
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }

                // 10秒進む
                IconButton(
                    onClick = { viewModel.seekRelative(10) },
                    enabled = playerState == PlayerState.READY ||
                             playerState == PlayerState.PLAYING ||
                             playerState == PlayerState.PAUSED
                ) {
                    Icon(
                        Icons.Default.Forward10,
                        contentDescription = "10秒進む",
                        modifier = Modifier.size(32.dp)
                    )
                }

                // 次のセグメント
                IconButton(
                    onClick = { viewModel.nextSegment() },
                    enabled = playerState == PlayerState.READY ||
                             playerState == PlayerState.PLAYING ||
                             playerState == PlayerState.PAUSED
                ) {
                    Icon(
                        Icons.Default.SkipNext,
                        contentDescription = "次のセグメント",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ProgressBar(
    currentPositionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit
) {
    var isUserSeeking by remember { mutableStateOf(false) }
    var seekPosition by remember { mutableStateOf(0f) }

    val progress = if (isUserSeeking) {
        seekPosition
    } else {
        if (durationMs > 0) currentPositionMs.toFloat() / durationMs.toFloat() else 0f
    }

    Slider(
        value = progress,
        onValueChange = { value ->
            isUserSeeking = true
            seekPosition = value
        },
        onValueChangeFinished = {
            val newPosition = (seekPosition * durationMs).toLong()
            onSeek(newPosition)
            isUserSeeking = false
        },
        modifier = Modifier.fillMaxWidth(),
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    )
}

@Composable
fun LoadingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.size(80.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(48.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
