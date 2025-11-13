package com.example.clipflow_android.managers

import android.content.Context
import android.content.SharedPreferences
import com.example.clipflow_android.models.Project
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonParser
import java.util.*

/**
 * SharedPreferencesManager
 * プロジェクトの永続化を管理するクラス
 * iOS版のProjectManagerと同じ機能を提供
 */
class SharedPreferencesManager(context: Context) {
    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val gson = Gson()

    // プロジェクト一覧（メモリキャッシュ）
    var projects: MutableList<Project> = mutableListOf()
        private set

    companion object {
        private const val PREFS_NAME = "clipflow_prefs"
        private const val PROJECTS_KEY = "projects"
    }

    /**
     * プロジェクト一覧を読み込み
     * SharedPreferencesからJSON形式で保存されたプロジェクトを読み込む
     */
    fun loadProjects() {
        try {
            val projectsJson = sharedPreferences.getString(PROJECTS_KEY, null)

            if (projectsJson != null) {
                val jsonArray = JsonParser.parseString(projectsJson).asJsonArray
                projects = jsonArray.map {
                    Project.fromJson(it.asJsonObject)
                }.toMutableList()
            } else {
                projects = mutableListOf()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            projects = mutableListOf()
        }
    }

    /**
     * プロジェクト一覧を保存
     * SharedPreferencesにJSON形式で保存
     */
    fun saveProjects() {
        try {
            val jsonArray = JsonArray()
            projects.forEach { project ->
                jsonArray.add(project.toJson())
            }

            val jsonString = gson.toJson(jsonArray)
            sharedPreferences.edit()
                .putString(PROJECTS_KEY, jsonString)
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * 新規プロジェクト作成
     * @param name プロジェクト名
     * @return 作成されたProjectオブジェクト
     */
    fun createProject(name: String): Project {
        val now = Date()
        val project = Project(
            id = now.time, // 現在時刻のミリ秒をIDとして使用（Dart版と同じ）
            name = name,
            segments = mutableListOf(),
            createdAt = now,
            lastModified = now
        )

        projects.add(project)
        saveProjects()
        return project
    }

    /**
     * プロジェクト削除
     * @param project 削除するProjectオブジェクト
     */
    fun deleteProject(project: Project) {
        projects.remove(project)
        saveProjects()
    }

    /**
     * プロジェクト削除（IDで指定）
     * @param projectId 削除するプロジェクトのID
     * @return 削除に成功した場合true
     */
    fun deleteProjectById(projectId: Long): Boolean {
        val project = projects.find { it.id == projectId }
        return if (project != null) {
            deleteProject(project)
            true
        } else {
            false
        }
    }

    /**
     * プロジェクト名変更
     * @param project 変更するProjectオブジェクト
     * @param newName 新しいプロジェクト名
     */
    fun renameProject(project: Project, newName: String) {
        project.name = newName
        project.lastModified = Date()
        saveProjects()
    }

    /**
     * プロジェクト名変更（IDで指定）
     * @param projectId 変更するプロジェクトのID
     * @param newName 新しいプロジェクト名
     * @return 変更に成功した場合true
     */
    fun renameProjectById(projectId: Long, newName: String): Boolean {
        val project = projects.find { it.id == projectId }
        return if (project != null) {
            renameProject(project, newName)
            true
        } else {
            false
        }
    }

    /**
     * プロジェクトをIDで検索
     * @param projectId 検索するプロジェクトのID
     * @return 見つかったProjectオブジェクト、見つからない場合はnull
     */
    fun getProjectById(projectId: Long): Project? {
        return projects.find { it.id == projectId }
    }

    /**
     * プロジェクトを更新
     * セグメントが追加/削除された際など、プロジェクトの内容を更新して保存
     * @param project 更新するProjectオブジェクト
     */
    fun updateProject(project: Project) {
        project.lastModified = Date()
        saveProjects()
    }

    /**
     * 全プロジェクトをクリア（デバッグ用）
     */
    fun clearAllProjects() {
        projects.clear()
        sharedPreferences.edit()
            .remove(PROJECTS_KEY)
            .apply()
    }

    /**
     * プロジェクト一覧を最終更新日時でソート（降順）
     * @return ソートされたプロジェクトリスト
     */
    fun getProjectsSortedByLastModified(): List<Project> {
        return projects.sortedByDescending { it.lastModified }
    }

    /**
     * プロジェクト一覧を作成日時でソート（降順）
     * @return ソートされたプロジェクトリスト
     */
    fun getProjectsSortedByCreated(): List<Project> {
        return projects.sortedByDescending { it.createdAt }
    }
}
