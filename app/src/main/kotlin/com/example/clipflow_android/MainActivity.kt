package com.example.clipflow_android

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.clipflow_android.ui.theme.ClipFlowTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    private val TAG = "MainActivity"
    private var videoRecorder: VideoRecorder? = null
    private val recordedClips = mutableListOf<String>()

    private val requiredPermissions = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO
    )

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            Log.d(TAG, "All permissions granted")
        } else {
            Log.e(TAG, "Permissions denied")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        videoRecorder = VideoRecorder(applicationContext)

        // Check and request permissions
        checkPermissions()

        setContent {
            ClipFlowTheme {
                ClipFlowApp(
                    onStartRecording = { startRecording() },
                    onStopRecording = { stopRecording() },
                    onCompose = { composeVideos() }
                )
            }
        }
    }

    private fun checkPermissions() {
        val permissionsToRequest = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (permissionsToRequest.isNotEmpty()) {
            requestPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }

    private fun allPermissionsGranted() = requiredPermissions.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }

    private fun startRecording(): Boolean {
        if (!allPermissionsGranted()) {
            Log.e(TAG, "Permissions not granted")
            return false
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.getDefault()).format(Date())
        val clipDir = File(getExternalFilesDir(null), "clips")
        clipDir.mkdirs()
        val outputFile = File(clipDir, "clip_$timestamp.mp4")

        return videoRecorder?.startRecording(outputFile.absolutePath) ?: false
    }

    private fun stopRecording(): String? {
        val success = videoRecorder?.stopRecording() ?: false
        if (!success) return null

        // Get the latest recorded clip
        val clipDir = File(getExternalFilesDir(null), "clips")
        val clips = clipDir.listFiles()?.filter { it.extension == "mp4" }?.sortedByDescending { it.lastModified() }

        return clips?.firstOrNull()?.absolutePath?.also {
            recordedClips.add(it)
            Log.d(TAG, "Clip recorded: $it")
        }
    }

    private fun composeVideos(): Boolean {
        if (recordedClips.size < 2) {
            Log.w(TAG, "Need at least 2 clips to compose")
            return false
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val outputDir = File(getExternalFilesDir(null), "composed")
        outputDir.mkdirs()
        val outputFile = File(outputDir, "composed_$timestamp.mp4")

        val composer = VideoComposer(applicationContext)
        val success = composer.composeVideos(recordedClips.toList(), outputFile.absolutePath)

        if (success) {
            Log.d(TAG, "Videos composed successfully: ${outputFile.absolutePath}")
            recordedClips.clear()
        }

        return success
    }

    override fun onDestroy() {
        super.onDestroy()
        videoRecorder?.release()
    }
}

@Composable
fun ClipFlowApp(
    onStartRecording: () -> Boolean,
    onStopRecording: () -> String?,
    onCompose: () -> Boolean
) {
    var isRecording by remember { mutableStateOf(false) }
    var isFlashlightOn by remember { mutableStateOf(false) }
    var clipCount by remember { mutableStateOf(0) }
    var recordingTime by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var showToast by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    // Recording timer
    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingTime = 0
            while (isRecording) {
                delay(100)
                recordingTime += 100
            }
        }
    }

    // Toast auto-hide after 1.5 seconds
    LaunchedEffect(showToast) {
        if (showToast) {
            delay(1500)
            showToast = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Main content
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Header(
                    projectName = "Project 1",
                    currentSegment = clipCount + 1,
                    totalSegments = 5,
                    onBackClick = { /* Handle back navigation */ }
                )

                // Video preview area (Black background)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    // Camera preview will be added here later
                    if (isRecording) {
                        Text(
                            text = "REC ${String.format("%.1fs", recordingTime / 1000.0)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.Red
                        )
                    } else {
                        Text(
                            text = "Preview",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.Gray
                        )
                    }
                }

                // Bottom controls
                BottomControls(
                    isRecording = isRecording,
                    isFlashlightOn = isFlashlightOn,
                    onFlashlightToggle = { isFlashlightOn = !isFlashlightOn },
                    onRecordClick = {
                        if (!isRecording) {
                            val success = onStartRecording()
                            if (success) {
                                isRecording = true
                            } else {
                                toastMessage = "Failed to start recording"
                                showToast = true
                            }
                        } else {
                            scope.launch {
                                isLoading = true
                                val clipPath = onStopRecording()
                                isRecording = false
                                isLoading = false
                                if (clipPath != null) {
                                    clipCount++
                                    toastMessage = "Clip saved!"
                                    showToast = true

                                    // Auto-compose when 5 clips are recorded
                                    if (clipCount >= 5) {
                                        isLoading = true
                                        val success = onCompose()
                                        isLoading = false
                                        if (success) {
                                            toastMessage = "Compose complete!"
                                            showToast = true
                                            clipCount = 0
                                        } else {
                                            toastMessage = "Compose failed"
                                            showToast = true
                                        }
                                    }
                                } else {
                                    toastMessage = "Failed to save clip"
                                    showToast = true
                                }
                            }
                        }
                    }
                )
            }
        }

        // Loading overlay
        if (isLoading) {
            LoadingOverlay()
        }

        // Toast message
        if (showToast && toastMessage != null) {
            Toast(
                message = toastMessage!!,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 100.dp)
            )
        }
    }
}

@Composable
fun Header(
    projectName: String,
    currentSegment: Int,
    totalSegments: Int,
    onBackClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Back button
        TextButton(onClick = onBackClick) {
            Text(
                text = "< Back",
                color = MaterialTheme.colorScheme.primary
            )
        }

        // Project name
        Text(
            text = projectName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Segment counter
        Text(
            text = "$currentSegment / $totalSegments",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}

@Composable
fun BottomControls(
    isRecording: Boolean,
    isFlashlightOn: Boolean,
    onFlashlightToggle: () -> Unit,
    onRecordClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Flashlight button (left)
        IconButton(
            onClick = onFlashlightToggle,
            modifier = Modifier.size(60.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(
                        color = if (isFlashlightOn)
                            MaterialTheme.colorScheme.tertiary
                        else
                            Color.Gray,
                        shape = MaterialTheme.shapes.medium
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "💡",
                    style = MaterialTheme.typography.headlineSmall
                )
            }
        }

        // Record button (center, large)
        IconButton(
            onClick = onRecordClick,
            modifier = Modifier.size(90.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(
                        color = if (isRecording) Color.Red else Color.White,
                        shape = androidx.compose.foundation.shape.CircleShape
                    )
                    .then(
                        if (!isRecording) {
                            Modifier.padding(8.dp)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (!isRecording) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                color = Color.Red,
                                shape = androidx.compose.foundation.shape.CircleShape
                            )
                    )
                }
            }
        }

        // Right spacer (same size as left button for balance)
        Spacer(modifier = Modifier.size(60.dp))
    }
}

@Composable
fun LoadingOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f)),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(60.dp),
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 6.dp
        )
    }
}

@Composable
fun Toast(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        tonalElevation = 8.dp
    ) {
        Text(
            text = message,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = if (message.contains("success", ignoreCase = true) ||
                       message.contains("saved", ignoreCase = true) ||
                       message.contains("complete", ignoreCase = true))
                MaterialTheme.colorScheme.tertiary
            else
                MaterialTheme.colorScheme.onSurface
        )
    }
}
