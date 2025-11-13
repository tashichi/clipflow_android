package com.example.clipflow_android.activities

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.text.SimpleDateFormat
import java.util.*

/**
 * ProjectListActivity - プロジェクト一覧画面
 *
 * 機能:
 * - プロジェクト一覧の表示
 * - 新規プロジェクト作成
 * - プロジェクト選択でCameraActivityへ遷移
 */
class ProjectListActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var fab: FloatingActionButton
    private val projects = mutableListOf<Project>()
    private lateinit var adapter: ProjectAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // ダークテーマ設定
        setTheme(android.R.style.Theme_Material_NoActionBar)

        setupUI()
        loadProjects()
    }

    override fun onResume() {
        super.onResume()
        loadProjects()
    }

    private fun setupUI() {
        // RecyclerViewをプログラムで作成
        recyclerView = RecyclerView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            layoutManager = LinearLayoutManager(this@ProjectListActivity)
        }

        // FABをプログラムで作成
        fab = FloatingActionButton(this).apply {
            setImageResource(android.R.drawable.ic_input_add)
            setOnClickListener { showCreateProjectDialog() }
        }

        // FrameLayoutにビューを追加
        val frameLayout = android.widget.FrameLayout(this).apply {
            addView(recyclerView)
            addView(fab, android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = android.view.Gravity.BOTTOM or android.view.Gravity.END
                setMargins(0, 0, 64, 64)
            })
        }

        setContentView(frameLayout)

        // Adapter設定
        adapter = ProjectAdapter(projects) { project ->
            openProject(project)
        }
        recyclerView.adapter = adapter
    }

    private fun loadProjects() {
        projects.clear()

        // SharedPreferencesからプロジェクトを読み込む（他のAgentが実装）
        val sharedPref = getSharedPreferences("clipflow_prefs", MODE_PRIVATE)
        val projectIds = sharedPref.getStringSet("project_ids", setOf()) ?: setOf()

        for (id in projectIds) {
            val name = sharedPref.getString("project_${id}_name", "") ?: ""
            val createdAt = sharedPref.getLong("project_${id}_created_at", System.currentTimeMillis())
            val segmentCount = sharedPref.getInt("project_${id}_segment_count", 0)

            if (name.isNotEmpty()) {
                projects.add(Project(id, name, createdAt, segmentCount))
            }
        }

        // 作成日時の降順でソート
        projects.sortByDescending { it.createdAt }
        adapter.notifyDataSetChanged()
    }

    private fun showCreateProjectDialog() {
        val input = EditText(this).apply {
            hint = "プロジェクト名"
            setPadding(64, 32, 64, 32)
        }

        AlertDialog.Builder(this)
            .setTitle("新規プロジェクト")
            .setView(input)
            .setPositiveButton("作成") { _, _ ->
                val projectName = input.text.toString().trim()
                if (projectName.isNotEmpty()) {
                    createProject(projectName)
                } else {
                    Toast.makeText(this, "プロジェクト名を入力してください", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    private fun createProject(name: String) {
        val projectId = UUID.randomUUID().toString()
        val createdAt = System.currentTimeMillis()

        // SharedPreferencesに保存
        val sharedPref = getSharedPreferences("clipflow_prefs", MODE_PRIVATE)
        val projectIds = sharedPref.getStringSet("project_ids", setOf())?.toMutableSet() ?: mutableSetOf()
        projectIds.add(projectId)

        sharedPref.edit().apply {
            putStringSet("project_ids", projectIds)
            putString("project_${projectId}_name", name)
            putLong("project_${projectId}_created_at", createdAt)
            putInt("project_${projectId}_segment_count", 0)
            apply()
        }

        // プロジェクトを開く
        val project = Project(projectId, name, createdAt, 0)
        openProject(project)
    }

    private fun openProject(project: Project) {
        val intent = Intent(this, CameraActivity::class.java).apply {
            putExtra("project_id", project.id)
            putExtra("project_name", project.name)
        }
        startActivity(intent)
    }

    // データクラス（他のAgentが実装するModels.ktを想定）
    data class Project(
        val id: String,
        val name: String,
        val createdAt: Long,
        val segmentCount: Int
    )

    // RecyclerView Adapter
    private class ProjectAdapter(
        private val projects: List<Project>,
        private val onProjectClick: (Project) -> Unit
    ) : RecyclerView.Adapter<ProjectAdapter.ProjectViewHolder>() {

        class ProjectViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val nameText: TextView = itemView.findViewById(android.R.id.text1)
            val detailText: TextView = itemView.findViewById(android.R.id.text2)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProjectViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(
                android.R.layout.simple_list_item_2,
                parent,
                false
            )
            return ProjectViewHolder(view)
        }

        override fun onBindViewHolder(holder: ProjectViewHolder, position: Int) {
            val project = projects[position]
            holder.nameText.text = project.name

            val dateFormat = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
            val dateStr = dateFormat.format(Date(project.createdAt))
            holder.detailText.text = "作成: $dateStr | セグメント: ${project.segmentCount}個"

            holder.itemView.setOnClickListener {
                onProjectClick(project)
            }
        }

        override fun getItemCount() = projects.size
    }
}
