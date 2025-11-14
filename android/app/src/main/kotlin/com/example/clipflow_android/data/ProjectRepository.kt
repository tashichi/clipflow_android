package com.example.clipflow_android.data

import kotlinx.coroutines.flow.Flow

class ProjectRepository(private val projectDao: ProjectDao) {

    val allProjects: Flow<List<Project>> = projectDao.getAllProjects()

    suspend fun getProjectById(projectId: String): Project? {
        return projectDao.getProjectById(projectId)
    }

    suspend fun createProject(name: String): Project {
        val project = Project(name = name)
        projectDao.insertProject(project)
        return project
    }

    suspend fun updateProjectName(projectId: String, newName: String) {
        val project = projectDao.getProjectById(projectId)
        if (project != null) {
            val updatedProject = project.copy(
                name = newName,
                updatedAt = System.currentTimeMillis()
            )
            projectDao.updateProject(updatedProject)
        }
    }

    suspend fun deleteProject(project: Project) {
        projectDao.deleteProject(project)
    }

    suspend fun deleteProjectById(projectId: String) {
        projectDao.deleteProjectById(projectId)
    }
}
