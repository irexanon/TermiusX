package com.termiusx.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.BuildConfig
import com.termiusx.R
import com.termiusx.ui.components.expressiveCookieShape
import com.termiusx.ui.components.expressiveGroupShape
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TermiVaultThemeExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val GITHUB_REPO_URL = "https://github.com/irexanon/TermiusX"
private const val GITHUB_ISSUES_URL = "https://github.com/irexanon/TermiusX/issues"
private const val GITHUB_DEVELOPER_URL = "https://github.com/iarshman"
private const val UPDATE_CHECK_ENDPOINT = "https://api.github.com/repos/irexanon/TermiusX/releases/latest"
private const val FALLBACK_DOWNLOAD_URL = "https://github.com/irexanon/TermiusX/releases"

private sealed interface UpdateCheckUiState {
    data object Idle : UpdateCheckUiState
    data object Checking : UpdateCheckUiState
    data class UpToDate(val publishedDate: String) : UpdateCheckUiState
    data class Available(
        val latestTag: String,
        val releaseName: String,
        val releaseNotes: String,
        val downloadUrl: String,
        val hasDirectApk: Boolean
    ) : UpdateCheckUiState
    data class Failed(val reason: String) : UpdateCheckUiState
}

@Composable
internal fun SettingsUpdateCard(
    onStatusMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = TermiVaultThemeExtras
    var checkState by remember { mutableStateOf<UpdateCheckUiState>(UpdateCheckUiState.Idle) }

    fun runUpdateCheck() {
        if (checkState is UpdateCheckUiState.Checking) return
        checkState = UpdateCheckUiState.Checking
        scope.launch {
            checkState = fetchLatestRelease(BuildConfig.VERSION_NAME)
        }
    }

    LaunchedEffect(Unit) {
        if (checkState is UpdateCheckUiState.Idle) {
            runUpdateCheck()
        }
    }

    val statusTint = when (checkState) {
        is UpdateCheckUiState.Available -> MaterialTheme.colorScheme.primary
        is UpdateCheckUiState.UpToDate -> extras.statusConnected
        is UpdateCheckUiState.Failed -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        onClick = {
            when (val s = checkState) {
                is UpdateCheckUiState.Available -> openExternalUrl(context, s.downloadUrl, onStatusMessage)
                is UpdateCheckUiState.Checking -> Unit
                else -> runUpdateCheck()
            }
        },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when (checkState) {
                is UpdateCheckUiState.Available -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                is UpdateCheckUiState.UpToDate -> extras.statusConnected.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_app_updates")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(expressiveCookieShape(10, 0.06f))
                        .background(statusTint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (checkState is UpdateCheckUiState.Checking) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = statusTint,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = when (checkState) {
                                is UpdateCheckUiState.UpToDate -> Icons.Filled.CheckCircle
                                is UpdateCheckUiState.Failed -> Icons.Filled.ErrorOutline
                                else -> Icons.Filled.SystemUpdate
                            },
                            contentDescription = null,
                            tint = statusTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "App Updates",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when (val s = checkState) {
                            is UpdateCheckUiState.Idle -> "Tap to check for updates · v${BuildConfig.VERSION_NAME}"
                            is UpdateCheckUiState.Checking -> "Checking for updates…"
                            is UpdateCheckUiState.UpToDate -> if (s.publishedDate.isNotBlank()) "Up to date · ${s.publishedDate}" else "You're on the latest version"
                            is UpdateCheckUiState.Available -> "${s.releaseName.ifBlank { s.latestTag }} ready to download"
                            is UpdateCheckUiState.Failed -> s.reason
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val pillText = when (val s = checkState) {
                    is UpdateCheckUiState.Idle -> "v${BuildConfig.VERSION_NAME}"
                    is UpdateCheckUiState.Checking -> "Checking"
                    is UpdateCheckUiState.UpToDate -> "Latest"
                    is UpdateCheckUiState.Available -> "${s.latestTag} New"
                    is UpdateCheckUiState.Failed -> "Retry"
                }
                Surface(
                    color = statusTint.copy(alpha = 0.18f),
                    shape = CircleShape
                ) {
                    Text(
                        text = pillText,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusTint,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            AnimatedVisibility(visible = checkState is UpdateCheckUiState.Available) {
                val avail = checkState as? UpdateCheckUiState.Available
                if (avail != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (avail.releaseNotes.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "What's new in ${avail.latestTag}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = avail.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { openExternalUrl(context, avail.downloadUrl, onStatusMessage) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_download_update")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (avail.hasDirectApk) "Download Update" else "Download ${avail.latestTag}",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AboutSubScreen(
    appName: String,
    onBack: () -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val extras = TermiVaultThemeExtras
    var showLicensesDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .testTag("screen_about_app")
        ) {
            Spacer(Modifier.height(10.dp))

            // Dedicated About Page Top Header (matching Material 3 Expressive About screen)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("btn_about_back")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "About",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Hero App Identity Card (Material 3 Expressive style)
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(expressiveCookieShape(10, 0.06f))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_splash_mark),
                                contentDescription = appName,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = appName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "SSH, SFTP & Server Monitor",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = extras.statusConnected.copy(alpha = 0.18f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = extras.statusConnected,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "Fast, private, offline-first SSH terminal, dual-pane SFTP client, and real-time server monitor — keeping all your hosts, keys, and encrypted backups safely on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Project & legal grouped expressive list
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Project & legal",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    ProjectLegalRow(
                        index = 0,
                        count = 4,
                        icon = Icons.Filled.Code,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        title = "GitHub repository",
                        subtitle = "irexanon/TermiusX",
                        isExternal = true,
                        onClick = { openExternalUrl(context, GITHUB_REPO_URL, onStatusMessage) },
                        testTag = "btn_about_github"
                    )
                    ProjectLegalRow(
                        index = 1,
                        count = 4,
                        icon = Icons.Filled.BugReport,
                        iconBg = extras.statusConnecting.copy(alpha = 0.18f),
                        iconTint = extras.statusConnecting,
                        title = "Report an issue",
                        subtitle = "Bug reports and feature requests",
                        isExternal = true,
                        onClick = { openExternalUrl(context, GITHUB_ISSUES_URL, onStatusMessage) },
                        testTag = "btn_about_issues"
                    )
                    ProjectLegalRow(
                        index = 2,
                        count = 4,
                        icon = Icons.Filled.Person,
                        iconBg = extras.statusConnected.copy(alpha = 0.18f),
                        iconTint = extras.statusConnected,
                        title = "Developer",
                        subtitle = "Muhammad Arshman · @iarshman",
                        isExternal = true,
                        onClick = { openExternalUrl(context, GITHUB_DEVELOPER_URL, onStatusMessage) },
                        testTag = "btn_about_developer"
                    )
                    ProjectLegalRow(
                        index = 3,
                        count = 4,
                        icon = Icons.Filled.Description,
                        iconBg = MaterialTheme.colorScheme.errorContainer,
                        iconTint = MaterialTheme.colorScheme.onErrorContainer,
                        title = "Open-source licenses",
                        subtitle = "License and third-party notices",
                        isExternal = false,
                        onClick = { showLicensesDialog = true },
                        testTag = "btn_about_licenses"
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "Open-source licenses",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "$appName keeps all server credentials, SSH keys, and backups strictly on your device using Android Keystore AES-256-GCM encryption.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    listOf(
                        "Jetpack Compose & Material 3" to "Apache 2.0",
                        "JSch (mwiede) & Bouncy Castle Crypto" to "BSD-3 / MIT",
                        "AndroidX Room, DataStore & Biometric" to "Apache 2.0",
                        "Kotlin Coroutines & Moshi JSON" to "Apache 2.0",
                        "JetBrains Mono & Inter Typefaces" to "OFL 1.1"
                    ).forEach { (lib, lic) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = lib,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = lic,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ProjectLegalRow(
    index: Int,
    count: Int,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    isExternal: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = expressiveGroupShape(index, count, outerRadius = 22.dp, innerRadius = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (isExternal) Icons.AutoMirrored.Filled.OpenInNew else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun openExternalUrl(
    context: Context,
    url: String,
    onStatusMessage: (String) -> Unit
) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onStatusMessage("Could not open browser")
    }
}

private suspend fun fetchLatestRelease(currentVersion: String): UpdateCheckUiState =
    withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(UPDATE_CHECK_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "TermiusX/$currentVersion")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    return@runCatching UpdateCheckUiState.Failed("Couldn't check right now · Tap to retry")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").trim()
                val releaseName = json.optString("name", "").trim()
                val publishedDate = json.optString("published_at", "").take(10)
                val htmlUrl = json.optString("html_url", FALLBACK_DOWNLOAD_URL).ifBlank { FALLBACK_DOWNLOAD_URL }
                val notes = json.optString("body", "").trim()

                var directApkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name", "")
                        val url = asset.optString("browser_download_url", "")
                        if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                            directApkUrl = url
                            break
                        }
                    }
                }

                if (tag.isBlank()) {
                    UpdateCheckUiState.Failed("Couldn't check right now · Tap to retry")
                } else if (isVersionNewer(remoteTag = tag, currentVersion = currentVersion)) {
                    UpdateCheckUiState.Available(
                        latestTag = tag,
                        releaseName = releaseName,
                        releaseNotes = notes,
                        downloadUrl = directApkUrl ?: htmlUrl,
                        hasDirectApk = directApkUrl != null
                    )
                } else {
                    UpdateCheckUiState.UpToDate(publishedDate = publishedDate)
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            UpdateCheckUiState.Failed("Offline · Tap to retry")
        }
    }

private fun isVersionNewer(remoteTag: String, currentVersion: String): Boolean {
    val remoteParts = remoteTag.removePrefix("v").removePrefix("V")
        .substringBefore('-')
        .split('.')
        .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    val currentParts = currentVersion.removePrefix("v").removePrefix("V")
        .substringBefore('-')
        .split('.')
        .map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
    val maxLen = maxOf(remoteParts.size, currentParts.size)
    for (i in 0 until maxLen) {
        val r = remoteParts.getOrElse(i) { 0 }
        val c = currentParts.getOrElse(i) { 0 }
        if (r != c) return r > c
    }
    return false
}
