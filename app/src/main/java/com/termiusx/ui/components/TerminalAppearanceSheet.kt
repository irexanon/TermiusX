package com.termiusx.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.termiusx.data.preferences.CursorStyle
import com.termiusx.ui.theme.TerminalColorScheme
import com.termiusx.ui.theme.TerminalFontOption
import com.termiusx.ui.theme.TerminalThemes

private enum class ThemeToneFilter(val label: String) {
    ALL("All"),
    DARK("Dark"),
    LIGHT("Light")
}

/**
 * Unified Terminal Appearance sheet shared by Settings and active Terminal sessions.
 * Features a live miniature terminal preview, searchable/filterable color schemes,
 * font family list, precision font size controls, and cursor settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalAppearanceSheet(
    selectedThemeId: String,
    selectedFontId: String,
    fontSizeSp: Float,
    cursorStyle: CursorStyle,
    cursorBlink: Boolean,
    initialTab: Int = 0,
    onSelectTheme: (String) -> Unit,
    onSelectFont: (String) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onCursorStyleChange: (CursorStyle) -> Unit,
    onCursorBlinkChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var themeSearch by remember { mutableStateOf("") }
    var toneFilter by remember { mutableStateOf(ThemeToneFilter.ALL) }

    val activeScheme = remember(selectedThemeId) { TerminalThemes.byId(selectedThemeId) }
    val activeFont = remember(selectedFontId) { TerminalFontOption.fromId(selectedFontId) }

    val filteredThemes = remember(themeSearch, toneFilter) {
        TerminalThemes.allThemes.filter { scheme ->
            val matchesQuery = themeSearch.isBlank() || scheme.name.contains(themeSearch, ignoreCase = true)
            val isLight = scheme.background.luminance() > 0.5f
            val matchesTone = when (toneFilter) {
                ThemeToneFilter.ALL -> true
                ThemeToneFilter.DARK -> !isLight
                ThemeToneFilter.LIGHT -> isLight
            }
            matchesQuery && matchesTone
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Terminal Appearance",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close appearance sheet",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live miniature terminal preview
            LiveTerminalPreview(
                scheme = activeScheme,
                fontOption = activeFont,
                fontSizeSp = fontSizeSp,
                cursorStyle = cursorStyle
            )

            // 2-segment tab switcher: Color Schemes | Font & Cursor
            SegmentedPillBar(
                items = listOf("Color Schemes (${TerminalThemes.allThemes.size})", "Font & Cursor"),
                selectedIndex = activeTab,
                onSelect = { activeTab = it }
            )

            if (activeTab == 0) {
                // Search + Dark/Light filter row
                OutlinedTextField(
                    value = themeSearch,
                    onValueChange = { themeSearch = it },
                    placeholder = { Text("Search ${TerminalThemes.allThemes.size} themes…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (themeSearch.isNotEmpty()) {
                            IconButton(onClick = { themeSearch = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear theme search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeToneFilter.entries.forEach { tone ->
                        FilterChip(
                            selected = toneFilter == tone,
                            onClick = { toneFilter = tone },
                            shape = CircleShape,
                            border = null,
                            label = { Text(tone.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    items(filteredThemes, key = { it.id }) { scheme ->
                        TerminalThemePreviewCard(
                            scheme = scheme,
                            selected = scheme.id == activeScheme.id,
                            onClick = { onSelectTheme(scheme.id) }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Font Family Segmented Selector
                    SectionHeading("Typeface")
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        val fonts = TerminalFontOption.entries
                        fonts.forEachIndexed { idx, opt ->
                            val selected = opt == activeFont
                            Surface(
                                onClick = { onSelectFont(opt.id) },
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                shape = expressiveGroupShape(idx, fonts.size),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chip_font_${opt.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 13.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = opt.displayName,
                                            fontFamily = opt.fontFamily,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Text(
                                            text = "ssh -i ~/.ssh/id_ed25519 root@10.0.0.1",
                                            fontFamily = opt.fontFamily,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Font Size Card
                    SectionHeading("Text Size")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${fontSizeSp.toInt()} sp",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalIconButton(
                                        onClick = { onFontSizeChange((fontSizeSp - 1f).coerceAtLeast(8f)) }
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Decrease font size")
                                    }
                                    FilledTonalIconButton(
                                        onClick = { onFontSizeChange((fontSizeSp + 1f).coerceAtMost(24f)) }
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Increase font size")
                                    }
                                }
                            }
                            Slider(
                                value = fontSizeSp,
                                onValueChange = onFontSizeChange,
                                valueRange = 8f..24f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }

                    // Cursor Shape & Blink
                    SectionHeading("Cursor")
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = expressiveGroupShape(0, 2),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Cursor Shape",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SegmentedPillBar(
                                    items = CursorStyle.entries.map { it.label },
                                    selectedIndex = CursorStyle.entries.indexOf(cursorStyle).coerceAtLeast(0),
                                    onSelect = { idx -> onCursorStyleChange(CursorStyle.entries[idx]) }
                                )
                            }
                        }
                        Surface(
                            onClick = { onCursorBlinkChange(!cursorBlink) },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = expressiveGroupShape(1, 2),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Cursor Blink",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Pulse the active cursor indicator",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = cursorBlink, onCheckedChange = onCursorBlinkChange)
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun LiveTerminalPreview(
    scheme: TerminalColorScheme,
    fontOption: TerminalFontOption,
    fontSizeSp: Float,
    cursorStyle: CursorStyle
) {
    val previewSize = fontSizeSp.coerceIn(10f, 16f).sp
    Surface(
        color = scheme.background,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = scheme.ansiColors.getOrElse(2) { scheme.cursor }, fontWeight = FontWeight.Bold)) {
                        append("ops@prod-01")
                    }
                    withStyle(SpanStyle(color = scheme.foreground)) {
                        append(":")
                    }
                    withStyle(SpanStyle(color = scheme.ansiColors.getOrElse(4) { scheme.foreground })) {
                        append("~/deploy")
                    }
                    withStyle(SpanStyle(color = scheme.foreground)) {
                        append("$ docker ps --format '{{.Names}}'")
                    }
                },
                fontFamily = fontOption.fontFamily,
                fontSize = previewSize,
                maxLines = 1
            )
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = scheme.ansiColors.getOrElse(6) { scheme.foreground })) {
                        append("api-gateway   ")
                    }
                    withStyle(SpanStyle(color = scheme.ansiColors.getOrElse(3) { scheme.foreground })) {
                        append("Up 14d (healthy)")
                    }
                },
                fontFamily = fontOption.fontFamily,
                fontSize = previewSize,
                maxLines = 1
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$ ",
                    color = scheme.ansiColors.getOrElse(2) { scheme.cursor },
                    fontFamily = fontOption.fontFamily,
                    fontSize = previewSize
                )
                Text(
                    text = "tail -f app.log",
                    color = scheme.foreground,
                    fontFamily = fontOption.fontFamily,
                    fontSize = previewSize
                )
                Spacer(Modifier.width(2.dp))
                when (cursorStyle) {
                    CursorStyle.BLOCK -> Box(
                        Modifier
                            .size(width = 8.dp, height = 15.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(scheme.cursor)
                    )
                    CursorStyle.UNDERLINE -> Box(
                        Modifier
                            .padding(top = 11.dp)
                            .size(width = 9.dp, height = 2.5.dp)
                            .clip(CircleShape)
                            .background(scheme.cursor)
                    )
                    CursorStyle.BAR -> Box(
                        Modifier
                            .size(width = 2.5.dp, height = 15.dp)
                            .clip(CircleShape)
                            .background(scheme.cursor)
                    )
                }
            }
        }
    }
}

/**
 * Cohesive pill-track segmented selector (iOS/Pixel Pro Settings style) with guaranteed 48dp touch targets.
 */
@Composable
fun SegmentedPillBar(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CircleShape,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                Surface(
                    onClick = { onSelect(idx) },
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .let { mod ->
                            if (testTagPrefix != null) mod.testTag("${testTagPrefix}_${label.lowercase()}") else mod
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
