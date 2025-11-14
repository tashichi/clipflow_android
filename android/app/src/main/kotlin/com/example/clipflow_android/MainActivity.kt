package com.example.clipflow_android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.clipflow_android.ui.CameraScreen
import com.example.clipflow_android.ui.PlayerScreen
import com.example.clipflow_android.ui.ProjectListScreen
import com.example.clipflow_android.ui.theme.ClipFlowTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            ClipFlowTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ClipFlowApp()
                }
            }
        }
    }
}

@Composable
fun ClipFlowApp() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "projectList"
    ) {
        composable("projectList") {
            ProjectListScreen(
                onProjectClick = { projectId ->
                    navController.navigate("camera/$projectId")
                }
            )
        }

        composable("camera/{projectId}") { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            CameraScreen(
                projectId = projectId,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToPlayer = { pId ->
                    navController.navigate("player/$pId")
                }
            )
        }

        composable("player/{projectId}") { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId") ?: ""
            PlayerScreen(
                projectId = projectId,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}