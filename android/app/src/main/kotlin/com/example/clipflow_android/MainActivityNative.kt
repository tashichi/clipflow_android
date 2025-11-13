package com.example.clipflow_android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File

/**
 * メイン画面
 * プロジェクト管理とクリップ一覧を表示
 */
class MainActivityNative : AppCompatActivity() {

    private lateinit var prefsManager: SharedPreferencesManager
    private var currentProject: Project? = null

    private lateinit var projectNameText: TextView
    private lateinit var clipCountText: TextView
    private lateinit var recordButton: Button
    private lateinit var playButton: Button
    private lateinit var clipsRecyclerView: RecyclerView

    companion object {
        private const val TAG = "MainActivityNative"
        private const val PERMISSION_REQUEST_CODE = 100
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main_native)

        // SharedPreferencesManager を初期化
        prefsManager = SharedPreferencesManager(this)

        // ビューを初期化
        initViews()

        // 権限をチェック
        if (!hasPermissions()) {
            requestPermissions()
        }

        // プロジェクトをロードまたは作成
        loadOrCreateProject()

        // UI を更新
        updateUI()
    }

    private fun initViews() {
        projectNameText = findViewById(R.id.projectNameText)
        clipCountText = findViewById(R.id.clipCountText)
        recordButton = findViewById(R.id.recordButton)
        playButton = findViewById(R.id.playButton)
        clipsRecyclerView = findViewById(R.id.clipsRecyclerView)

        // 録画ボタン
        recordButton.setOnClickListener {
            if (hasPermissions()) {
                startCameraActivity()
            } else {
                requestPermissions()
            }
        }

        // 再生ボタン
        playButton.setOnClickListener {
            startPlayerActivity()
        }

        // RecyclerView の設定
        clipsRecyclerView.layoutManager = LinearLayoutManager(this)
    }

    private fun loadOrCreateProject() {
        currentProject = prefsManager.currentProject

        if (currentProject == null) {
            // 新しいプロジェクトを作成
            val newProject = Project(
                id = Project.generateId(),
                name = "ClipFlow Project"
            )
            prefsManager.saveProject(newProject)
            currentProject = newProject
        }
    }

    private fun updateUI() {
        currentProject?.let { project ->
            projectNameText.text = project.name
            clipCountText.text = "Clips: ${project.clips.size}"

            // 再生ボタンの有効/無効
            playButton.isEnabled = project.clips.isNotEmpty()
        }
    }

    private fun startCameraActivity() {
        val intent = Intent(this, CameraActivityNative::class.java)
        startActivity(intent)
    }

    private fun startPlayerActivity() {
        currentProject?.let { project ->
            if (project.clips.isNotEmpty()) {
                val intent = Intent(this, PlayerActivityNative::class.java)
                startActivity(intent)
            } else {
                Toast.makeText(this, "No clips to play", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun hasPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestPermissions() {
        ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, PERMISSION_REQUEST_CODE)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                Toast.makeText(this, "Permissions granted", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Permissions required to use this app", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // プロジェクトをリロード
        currentProject = prefsManager.currentProject
        updateUI()
    }

    private fun getClipsDirectory(): File {
        val dir = File(filesDir, "clips")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }
}
