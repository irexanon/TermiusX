package com.termiusx.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.termiusx.R
import com.termiusx.data.preferences.AppThemeMode
import com.termiusx.ui.TermiVaultViewModel
import com.termiusx.ui.components.SegmentedPillBar
import com.termiusx.ui.theme.JetBrainsMonoFamily
import com.termiusx.ui.theme.TerminalThemes

@Composable
fun WelcomeOnboardingScreen(
    viewModel: TermiVaultViewModel,
    onFinish: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val appName = stringResource(R.string.app_name)
    val activeScheme = remember(prefs.defaultThemeId) { TerminalThemes.byId(prefs.defaultThemeId) }
    val previewBg by animateColorAsState(targetValue = activeScheme.background, label = "preview_bg")
    val featuredSchemes = remember {
        listOf("termius_dark", "dracula", "tokyo_night", "nord", "catppuccin_mocha", "matrix")
            .map { TerminalThemes.byId(it) }
            .distinctBy { it.id }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal top row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onFinish,
                    shape = CircleShape,
                    modifier = Modifier.testTag("btn_onboarding_skip")
                ) {
                    Text("Skip", fontWeight = FontWeight.SemiBold)
                }
            }

            // Single scrollable content body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero card
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xFF081327),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(186.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_welcome_hero),
                            contentDescription = "$appName welcome artwork",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, Color(0xCC061022))
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = Color(0xFF0A1931),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_splash_mark),
                                        contentDescription = null,
                                        tint = Color.Unspecified,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = appName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "SSH, SFTP & Terminal",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF9BE7FF)
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Your servers, one tap away.",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Pick your theme and dive straight into your hosts, tabs, and files.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // App theme mode (System / Dark / Light)
                SegmentedPillBar(
                    items = AppThemeMode.entries.map { it.label },
                    selectedIndex = AppThemeMode.entries.indexOf(prefs.appThemeMode).coerceAtLeast(0),
                    onSelect = { idx -> viewModel.setAppThemeMode(AppThemeMode.entries[idx]) },
                    testTagPrefix = "onboarding_theme"
                )

                // Live miniature terminal preview
                Surface(
                    color = previewBg,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(Modifier.size(9.dp).clip(CircleShape).background(activeScheme.ansiColors.getOrElse(1) { Color.Red }))
                            Box(Modifier.size(9.dp).clip(CircleShape).background(activeScheme.ansiColors.getOrElse(3) { Color.Yellow }))
                            Box(Modifier.size(9.dp).clip(CircleShape).background(activeScheme.ansiColors.getOrElse(2) { Color.Green }))
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = activeScheme.name,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                color = activeScheme.foreground.copy(alpha = 0.7f)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "dev@prod-01:~$ uptime -p",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = activeScheme.ansiColors.getOrElse(2) { activeScheme.foreground }
                        )
                        Text(
                            text = "up 18 days, 4 hours, 12 minutes",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = activeScheme.foreground
                        )
                        Text(
                            text = "dev@prod-01:~$ _",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = activeScheme.cursor
                        )
                    }
                }

                // Compact scrollable terminal palette row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    featuredSchemes.forEach { scheme ->
                        val selected = prefs.defaultThemeId == scheme.id
                        Surface(
                            onClick = { viewModel.setDefaultTheme(scheme.id) },
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(scheme.background),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(scheme.cursor)
                                    )
                                }
                                Text(
                                    text = scheme.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
            }

            // Single bold Get Started button
            Button(
                onClick = onFinish,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp)
                    .padding(top = 8.dp, bottom = 4.dp)
                    .height(54.dp)
                    .testTag("btn_onboarding_finish")
            ) {
                Text(
                    text = "Get Started",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
