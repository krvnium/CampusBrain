package tech.krvnium.campusbrain.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    INBOX("inbox", "Inbox", Icons.Outlined.Inbox),
    CHAT("chat", "Chat", Icons.Outlined.ChatBubbleOutline),
    PLANNER("planner", "Planner", Icons.Outlined.Event),
    ATTENDANCE("attendance", "Attendance", Icons.Outlined.Assessment),
    SETTINGS("settings", "Settings", Icons.Outlined.Settings),
}
