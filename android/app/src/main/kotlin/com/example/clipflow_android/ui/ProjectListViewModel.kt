package com.example.clipflow_android.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.clipflow_android.data.Project
import com.example.clipflow_android.data.ProjectDatabase
import com.example.clipflow_android.data.ProjectRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ProjectListViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProjectRepository
    private val _projects = MutableStateFlow<List<Project>>(emptyList())
    val projects: StateFlow<List<Project>> = _projects.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        val database = ProjectDatabase.getDatabase(application)
        repository = ProjectRepository(database.projectDao())

        // プロジェクト一覧を監視
        viewModelScope.launch {
            repository.allProjects.collect { projectList ->
                _projects.value = projectList
            }
        }
    }

    fun createProject(name: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                repository.createProject(name)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun deleteProject(project: Project) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                repository.deleteProject(project)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateProjectName(projectId: String, newName: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                repository.updateProjectName(projectId, newName)
            } finally {
                _isLoading.value = false
            }
        }
    }
}
