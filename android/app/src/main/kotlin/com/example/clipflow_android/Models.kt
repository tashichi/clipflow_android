package com.example.clipflow_android

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.Serializable

/**
 * 動画クリップのデータモデル
 */
data class VideoClip(
    val id: String,
    val filePath: String,
    val timestamp: Long,
    val duration: Long = 1000L, // 1秒 (ミリ秒)
    val fileSize: Long = 0L
) : Serializable {
    companion object {
        fun generateId(): String = System.currentTimeMillis().toString()
    }
}

/**
 * プロジェクト（動画クリップのコレクション）
 */
data class Project(
    val id: String,
    val name: String,
    val clips: MutableList<VideoClip> = mutableListOf(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) : Serializable {
    companion object {
        fun generateId(): String = "project_${System.currentTimeMillis()}"
    }
}

/**
 * アプリ設定
 */
data class AppSettings(
    val videoWidth: Int = 1920,
    val videoHeight: Int = 1080,
    val videoFrameRate: Int = 30,
    val videoBitRate: Int = 10_000_000, // 10Mbps
    val audioBitRate: Int = 128_000,    // 128kbps
    val clipDuration: Long = 1000L,      // 1秒 (ミリ秒)
    val autoSaveEnabled: Boolean = true
) {
    companion object {
        val DEFAULT = AppSettings()
    }
}

/**
 * JSON シリアライゼーション用のヘルパー
 */
object JsonHelper {
    private val gson = Gson()

    fun <T> toJson(obj: T): String = gson.toJson(obj)

    inline fun <reified T> fromJson(json: String): T? {
        return try {
            gson.fromJson(json, object : TypeToken<T>() {}.type)
        } catch (e: Exception) {
            null
        }
    }
}
