package com.termiusx.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class HostIconStyle(
    val id: String,
    val label: String,
    val darkTint: Color,
    val lightTint: Color,
    val icon: ImageVector
) {
    LINUX("linux", "Linux", Color(0xFF34D88A), Color(0xFF047857), Icons.Filled.Dns),
    UBUNTU("ubuntu", "Ubuntu", Color(0xFFFF7A45), Color(0xFFC2410C), Icons.Filled.Terminal),
    DEBIAN("debian", "Debian", Color(0xFFFF6B9D), Color(0xFFBE123C), Icons.Filled.Code),
    DOCKER("docker", "Container", Color(0xFF66B2FF), Color(0xFF0369A1), Icons.Filled.ViewInAr),
    CLOUD("cloud", "Cloud / VPS", Color(0xFFFFB547), Color(0xFFB45309), Icons.Filled.Cloud),
    RASPBERRY("pi", "Board", Color(0xFFF472B6), Color(0xFF9F1239), Icons.Filled.Memory),
    DATABASE("db", "Database", Color(0xFF4FD1FF), Color(0xFF0284C7), Icons.Filled.Storage),
    ROUTER("router", "Network", Color(0xFFC084FC), Color(0xFF7E22CE), Icons.Filled.Router);

    fun tintFor(isDark: Boolean): Color = if (isDark) darkTint else lightTint

    fun containerFor(isDark: Boolean): Color =
        if (isDark) darkTint.copy(alpha = 0.18f) else lightTint.copy(alpha = 0.14f)

    companion object {
        fun fromId(id: String?): HostIconStyle =
            entries.firstOrNull { it.id == id } ?: LINUX
    }
}
