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
    val tint: Color,
    val icon: ImageVector
) {
    LINUX("linux", "Linux", Color(0xFF00C48C), Icons.Filled.Dns),
    UBUNTU("ubuntu", "Ubuntu", Color(0xFFE95420), Icons.Filled.Terminal),
    DEBIAN("debian", "Debian", Color(0xFFD70A53), Icons.Filled.Code),
    DOCKER("docker", "Container", Color(0xFF2496ED), Icons.Filled.ViewInAr),
    CLOUD("cloud", "Cloud / VPS", Color(0xFFFF9900), Icons.Filled.Cloud),
    RASPBERRY("pi", "Single Board", Color(0xFFC51A4A), Icons.Filled.Memory),
    DATABASE("db", "Database", Color(0xFF38BDF8), Icons.Filled.Storage),
    ROUTER("router", "Network", Color(0xFFA855F7), Icons.Filled.Router),
    LOCAL("local", "Local Shell", Color(0xFFF59E0B), Icons.Filled.Terminal);

    companion object {
        fun fromId(id: String?): HostIconStyle =
            entries.firstOrNull { it.id == id } ?: LINUX
    }
}
