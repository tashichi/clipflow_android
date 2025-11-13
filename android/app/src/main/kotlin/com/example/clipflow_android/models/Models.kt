package com.example.clipflow_android.models

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import java.text.SimpleDateFormat
import java.util.*

/**
 * VideoSegment data class
 * 動画セグメントを表すデータモデル
 * iOS版と同じデータ構造を維持
 */
data class VideoSegment(
    val id: Long,
    val uri: String,
    val timestamp: Date,
    val cameraPosition: String,
    var order: Int
) {
    /**
     * JSONオブジェクトに変換
     */
    fun toJson(): JsonObject {
        val json = JsonObject()
        json.addProperty("id", id)
        json.addProperty("uri", uri)
        json.addProperty("timestamp", timestamp.toIso8601String())
        json.addProperty("cameraPosition", cameraPosition)
        json.addProperty("order", order)
        return json
    }

    companion object {
        /**
         * JSONからVideoSegmentオブジェクトを生成
         */
        fun fromJson(json: JsonObject): VideoSegment {
            return VideoSegment(
                id = json.get("id").asLong,
                uri = json.get("uri").asString,
                timestamp = json.get("timestamp").asString.toDate(),
                cameraPosition = json.get("cameraPosition").asString,
                order = json.get("order").asInt
            )
        }
    }
}

/**
 * Project data class
 * プロジェクトを表すデータモデル
 * iOS版と同じデータ構造を維持
 */
data class Project(
    val id: Long,
    var name: String,
    var segments: MutableList<VideoSegment>,
    val createdAt: Date,
    var lastModified: Date
) {
    /**
     * JSONオブジェクトに変換
     */
    fun toJson(): JsonObject {
        val json = JsonObject()
        json.addProperty("id", id)
        json.addProperty("name", name)

        // segments配列をJSONに変換
        val gson = Gson()
        val segmentsArray = segments.map { it.toJson() }
        json.add("segments", gson.toJsonTree(segmentsArray))

        json.addProperty("createdAt", createdAt.toIso8601String())
        json.addProperty("lastModified", lastModified.toIso8601String())
        return json
    }

    companion object {
        /**
         * JSONからProjectオブジェクトを生成
         */
        fun fromJson(json: JsonObject): Project {
            val segmentsArray = json.getAsJsonArray("segments")
            val segments = segmentsArray.map {
                VideoSegment.fromJson(it.asJsonObject)
            }.toMutableList()

            return Project(
                id = json.get("id").asLong,
                name = json.get("name").asString,
                segments = segments,
                createdAt = json.get("createdAt").asString.toDate(),
                lastModified = json.get("lastModified").asString.toDate()
            )
        }
    }
}

/**
 * Date拡張関数: ISO8601形式の文字列に変換
 */
private fun Date.toIso8601String(): String {
    val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.format(this)
}

/**
 * String拡張関数: ISO8601形式の文字列をDateに変換
 */
private fun String.toDate(): Date {
    val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return format.parse(this) ?: Date()
}
