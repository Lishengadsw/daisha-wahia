package com.lanileigh.astrbotchat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.lanileigh.astrbotchat.repository.ChatRepository

private val AppColors = lightColorScheme(
    primary = Color(0xFF9C4F63),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF7DDE1),
    onPrimaryContainer = Color(0xFF3E1520),
    secondary = Color(0xFF8A6A2F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E6C8),
    onSecondaryContainer = Color(0xFF2E210A),
    surface = Color(0xFFFFFBFB),
    surfaceVariant = Color(0xFFF7EFF0),
    onSurfaceVariant = Color(0xFF5A4C50),
    background = Color(0xFFFFFBFB),
    outlineVariant = Color(0xFFE0D2D4)
)

@Composable
fun AstrBotChatApp() {
    val repo = ChatRepository.Provider.get(LocalContext.current)
    val navController = rememberNavController()

    MaterialTheme(colorScheme = AppColors) {
        NavHost(navController = navController, startDestination = "profiles") {
            composable("profiles") {
                ProfileRoute(
                    repo = repo,
                    onOpenHome = { profileId -> navController.navigate("home/$profileId") },
                    onSettings = { navController.navigate("settings") }
                )
            }
            composable("home/{profileId}") { entry ->
                val profileId = entry.arguments?.getString("profileId").orEmpty()
                HomeRoute(
                    repo = repo,
                    profileId = profileId,
                    onOpenChat = { sessionId -> navController.navigate("chat/$sessionId") },
                    onOpenGroup = { groupId -> navController.navigate("group/$groupId") },
                    onBack = { navController.popBackStack() },
                    onSettings = { navController.navigate("settings") },
                    onCreateGroup = { id -> navController.navigate("creategroup/$id") }
                )
            }
            composable("chat/{sessionId}") { entry ->
                val sessionId = entry.arguments?.getString("sessionId").orEmpty()
                ChatRoute(
                    repo = repo,
                    sessionId = sessionId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("group/{groupId}") { entry ->
                val groupId = entry.arguments?.getString("groupId").orEmpty()
                GroupRoute(
                    repo = repo,
                    groupId = groupId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("creategroup/{profileId}") { entry ->
                val profileId = entry.arguments?.getString("profileId").orEmpty()
                CreateGroupRoute(
                    repo = repo,
                    profileId = profileId,
                    onCreated = { groupId ->
                        navController.navigate("group/$groupId") {
                            popUpTo("creategroup/$profileId") { inclusive = true }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }
            composable("settings") {
                SettingsRoute(repo = repo, onBack = { navController.popBackStack() })
            }
        }
    }
}
