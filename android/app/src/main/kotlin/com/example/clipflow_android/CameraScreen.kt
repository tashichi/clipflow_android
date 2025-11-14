package com.example.clipflow_android

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File

/**
 * カメラ画面（Jetpack Compose）
 * iOS版 CameraView.swift に基づく実装
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(
    viewModel: CameraViewModel = viewModel(),
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsState()

    // カメラプレビュー
    var previewView: PreviewView? by remember { mutableStateOf(null) }

    // 出力ディレクトリ
    val outputDirectory = remember {
        File(context.cacheDir, "videos").apply { mkdirs() }
    }

    // 権限リクエストランチャー
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.all { it.value }
        if (allGranted) {
            viewModel.checkPermissions(context)
            previewView?.let { preview ->
                viewModel.initializeCamera(context, lifecycleOwner, preview)
            }
        }
    }

    // 初期化
    LaunchedEffect(Unit) {
        viewModel.checkPermissions(context)
        if (!state.hasPermissions) {
            permissionLauncher.launch(CameraViewModel.REQUIRED_PERMISSIONS)
        }
    }

    // カメラ初期化（権限取得後）
    LaunchedEffect(state.hasPermissions, previewView) {
        if (state.hasPermissions && previewView != null) {
            viewModel.initializeCamera(context, lifecycleOwner, previewView!!)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // カメラプレビュー
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).also { preview ->
                    previewView = preview
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // エラーメッセージ
        state.errorMessage?.let { error ->
            Text(
                text = error,
                color = Color.Red,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(8.dp)
            )
        }

        // 権限がない場合
        if (!state.hasPermissions) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "カメラと音声の権限が必要です",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        permissionLauncher.launch(CameraViewModel.REQUIRED_PERMISSIONS)
                    }
                ) {
                    Text("権限を許可")
                }
            }
        }

        // UIコントロール
        if (state.hasPermissions) {
            // 戻るボタン（左上）
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "戻る",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }

            // 撮影時間表示（上部中央）
            if (state.isRecording) {
                Text(
                    text = "${state.recordingTimeSeconds}秒",
                    color = Color.Red,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp)
                        .background(
                            color = Color.Black.copy(alpha = 0.5f),
                            shape = MaterialTheme.shapes.small
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // カメラ切り替えボタン（右上）
            IconButton(
                onClick = {
                    previewView?.let { preview ->
                        viewModel.switchCamera(context, lifecycleOwner, preview)
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
                enabled = !state.isRecording
            ) {
                Icon(
                    imageVector = Icons.Default.Cameraswitch,
                    contentDescription = "カメラ切り替え",
                    tint = if (state.isRecording) Color.Gray else Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }

            // 下部コントロール
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 48.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // ライトボタン（黄色ON/グレーOFF）
                FloatingActionButton(
                    onClick = { viewModel.toggleTorch() },
                    containerColor = if (state.isTorchOn) Color.Yellow else Color.Gray,
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    enabled = !state.isRecording &&
                              state.lensFacing == androidx.camera.core.CameraSelector.LENS_FACING_BACK
                ) {
                    Icon(
                        imageVector = if (state.isTorchOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                        contentDescription = "ライト",
                        tint = Color.Black,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // RECボタン（赤色）
                FloatingActionButton(
                    onClick = {
                        if (!state.isRecording) {
                            viewModel.startRecording(context, outputDirectory)
                        }
                    },
                    containerColor = Color.Red,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    enabled = !state.isRecording
                ) {
                    if (state.isRecording) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.FiberManualRecord,
                            contentDescription = "録画",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                // スペーサー（レイアウトバランス用）
                Spacer(modifier = Modifier.size(56.dp))
            }
        }
    }
}
