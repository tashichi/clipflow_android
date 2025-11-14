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
    var clipCount by remember { mutableStateOf(0) }
    var recordingTime by remember { mutableStateOf(0) }
    var statusMessage by remember { mutableStateOf("Ready") }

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

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "ClipFlow",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Recording indicator
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .background(
                        if (isRecording) Color.Red.copy(alpha = 0.3f) else Color.Gray.copy(alpha = 0.1f),
                        shape = MaterialTheme.shapes.large
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isRecording) {
                        Text(
                            text = "RECORDING",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.Red
                        )
                        Text(
                            text = String.format("%.1fs", recordingTime / 1000.0),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    } else {
                        Text(
                            text = "Ready",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Clip counter
            Text(
                text = "Clips recorded: $clipCount",
                style = MaterialTheme.typography.bodyLarge
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Status message
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Record button
            Button(
                onClick = {
                    if (!isRecording) {
                        val success = onStartRecording()
                        if (success) {
                            isRecording = true
                            statusMessage = "Recording..."
                        } else {
                            statusMessage = "Failed to start recording"
                        }
                    } else {
                        scope.launch {
                            val clipPath = onStopRecording()
                            isRecording = false
                            if (clipPath != null) {
                                clipCount++
                                statusMessage = "Clip saved: $clipCount"
                            } else {
                                statusMessage = "Failed to save clip"
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) Color.Red else MaterialTheme.colorScheme.primary
                )
            ) {
                Text(
                    text = if (isRecording) "STOP RECORDING" else "START RECORDING",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Compose button
            Button(
                onClick = {
                    scope.launch {
                        statusMessage = "Composing videos..."
                        val success = onCompose()
                        if (success) {
                            statusMessage = "Videos composed successfully!"
                            clipCount = 0
                        } else {
                            statusMessage = "Failed to compose (need at least 2 clips)"
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = clipCount >= 2 && !isRecording
            ) {
                Text(
                    text = "COMPOSE VIDEOS",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
