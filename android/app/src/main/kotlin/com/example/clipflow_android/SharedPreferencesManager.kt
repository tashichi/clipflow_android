package com.example.clipflow_android

import android.content.Context
import android.content.SharedPreferences
import android.util.Log

/**
 * SharedPreferences を使ったデータ永続化マネージャー
 */
class SharedPreferencesManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val TAG = "SharedPreferencesManager"
        private const val PREFS_NAME = "ClipFlowPrefs"

        // Keys
        private const val KEY_CURRENT_PROJECT = "current_project"
        private const val KEY_PROJECTS_LIST = "projects_list"
        private const val KEY_APP_SETTINGS = "app_settings"
        private const val KEY_LAST_PROJECT_ID = "last_project_id"
    }

    // アプリ設定
    var appSettings: AppSettings
        get() {
            val json = prefs.getString(KEY_APP_SETTINGS, null)
            return if (json != null) {
                JsonHelper.fromJson<AppSettings>(json) ?: AppSettings.DEFAULT
            } else {
                AppSettings.DEFAULT
            }
        }
        set(value) {
            prefs.edit().putString(KEY_APP_SETTINGS, JsonHelper.toJson(value)).apply()
            Log.d(TAG, "App settings saved")
        }

    // 現在のプロジェクト
    var currentProject: Project?
        get() {
            val json = prefs.getString(KEY_CURRENT_PROJECT, null)
            return json?.let { JsonHelper.fromJson<Project>(it) }
        }
        set(value) {
            if (value != null) {
                prefs.edit().putString(KEY_CURRENT_PROJECT, JsonHelper.toJson(value)).apply()
                prefs.edit().putString(KEY_LAST_PROJECT_ID, value.id).apply()
                Log.d(TAG, "Current project saved: ${value.name}")
            } else {
                prefs.edit().remove(KEY_CURRENT_PROJECT).apply()
                Log.d(TAG, "Current project cleared")
            }
        }

    // プロジェクト一覧
    var projects: List<Project>
        get() {
            val json = prefs.getString(KEY_PROJECTS_LIST, null)
            return json?.let { JsonHelper.fromJson<List<Project>>(it) } ?: emptyList()
        }
        set(value) {
            prefs.edit().putString(KEY_PROJECTS_LIST, JsonHelper.toJson(value)).apply()
            Log.d(TAG, "Projects list saved: ${value.size} projects")
        }

    // 最後のプロジェクトID
    var lastProjectId: String?
        get() = prefs.getString(KEY_LAST_PROJECT_ID, null)
        set(value) {
            if (value != null) {
                prefs.edit().putString(KEY_LAST_PROJECT_ID, value).apply()
            } else {
                prefs.edit().remove(KEY_LAST_PROJECT_ID).apply()
            }
        }

    /**
     * プロジェクトを追加または更新
     */
    fun saveProject(project: Project) {
        val projectsList = projects.toMutableList()
        val index = projectsList.indexOfFirst { it.id == project.id }

        if (index != -1) {
            // 既存のプロジェクトを更新
            projectsList[index] = project.copy(updatedAt = System.currentTimeMillis())
            Log.d(TAG, "Project updated: ${project.name}")
        } else {
            // 新しいプロジェクトを追加
            projectsList.add(project)
            Log.d(TAG, "New project added: ${project.name}")
        }

        projects = projectsList

        // 現在のプロジェクトとして設定
        currentProject = project
    }

    /**
     * プロジェクトを削除
     */
    fun deleteProject(projectId: String) {
        val projectsList = projects.toMutableList()
        projectsList.removeAll { it.id == projectId }
        projects = projectsList

        // 削除したプロジェクトが現在のプロジェクトの場合はクリア
        if (currentProject?.id == projectId) {
            currentProject = null
        }

        Log.d(TAG, "Project deleted: $projectId")
    }

    /**
     * プロジェクトにクリップを追加
     */
    fun addClipToCurrentProject(clip: VideoClip) {
        currentProject?.let { project ->
            project.clips.add(clip)
            saveProject(project)
            Log.d(TAG, "Clip added to project: ${clip.id}")
        } ?: Log.w(TAG, "No current project to add clip to")
    }

    /**
     * プロジェクトからクリップを削除
     */
    fun removeClipFromCurrentProject(clipId: String) {
        currentProject?.let { project ->
            project.clips.removeAll { it.id == clipId }
            saveProject(project)
            Log.d(TAG, "Clip removed from project: $clipId")
        }
    }

    /**
     * 全データをクリア
     */
    fun clearAll() {
        prefs.edit().clear().apply()
        Log.d(TAG, "All data cleared")
    }
}
