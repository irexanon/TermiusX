package com.termiusx.ui.theme

import androidx.compose.ui.graphics.Color

data class TerminalColorScheme(
    val id: String,
    val name: String,
    val background: Color,
    val foreground: Color,
    val cursor: Color,
    val selection: Color,
    val ansiColors: List<Color> // 16 ANSI colors: 0..7 normal, 8..15 bright
)

private fun scheme(
    id: String,
    name: String,
    bg: Long,
    fg: Long,
    cursor: Long,
    black: Long = 0xFF1B1F2A,
    red: Long = 0xFFFF5555,
    green: Long = 0xFF26D07C,
    yellow: Long = 0xFFF5C542,
    blue: Long = 0xFF4DA3FF,
    magenta: Long = 0xFFC77DFF,
    cyan: Long = 0xFF4CD4E0,
    white: Long = 0xFFE2E8F0,
    brightBlack: Long = 0xFF5A657D,
    brightRed: Long = 0xFFFF7A7A,
    brightGreen: Long = 0xFF50FA9A,
    brightYellow: Long = 0xFFFFE074,
    brightBlue: Long = 0xFF7AC0FF,
    brightMagenta: Long = 0xFFDC9EFF,
    brightCyan: Long = 0xFF7EE9F2,
    brightWhite: Long = 0xFFFFFFFF
): TerminalColorScheme {
    val selAlpha = ((cursor and 0x00FFFFFFL) or 0x44000000L)
    return TerminalColorScheme(
        id = id,
        name = name,
        background = Color(bg),
        foreground = Color(fg),
        cursor = Color(cursor),
        selection = Color(selAlpha),
        ansiColors = listOf(
            Color(black), Color(red), Color(green), Color(yellow),
            Color(blue), Color(magenta), Color(cyan), Color(white),
            Color(brightBlack), Color(brightRed), Color(brightGreen), Color(brightYellow),
            Color(brightBlue), Color(brightMagenta), Color(brightCyan), Color(brightWhite)
        )
    )
}

object TerminalThemes {
    // 1–2: Signature Midnight Dark & Porcelain Light
    val TermiusDark = scheme(
        id = "termius_dark", name = "Midnight Dark",
        bg = 0xFF141724, fg = 0xFF2CE574, cursor = 0xFF2CE574,
        black = 0xFF1D2233, red = 0xFFFF5A5F, green = 0xFF2CE574, yellow = 0xFFF7B93E,
        blue = 0xFF3E9BFF, magenta = 0xFFB87FFF, cyan = 0xFF2DD4BF, white = 0xFFD9E4EC,
        brightBlack = 0xFF54617A, brightRed = 0xFFFF8084, brightGreen = 0xFF59F296, brightYellow = 0xFFFFD166,
        brightBlue = 0xFF70B6FF, brightMagenta = 0xFFD0A8FF, brightCyan = 0xFF5EEAD4, brightWhite = 0xFFFFFFFF
    )
    val TermiusLight = scheme(
        id = "termius_light", name = "Porcelain Light",
        bg = 0xFFE9EEF3, fg = 0xFF233044, cursor = 0xFF0FA968,
        black = 0xFF1E293B, red = 0xFFDC2626, green = 0xFF0FA968, yellow = 0xFFD97706,
        blue = 0xFF2563EB, magenta = 0xFF9333EA, cyan = 0xFF0891B2, white = 0xFFE2E8F0,
        brightBlack = 0xFF64748B, brightRed = 0xFFEF4444, brightGreen = 0xFF10B981, brightYellow = 0xFFF59E0B,
        brightBlue = 0xFF3B82F6, brightMagenta = 0xFFA855F7, brightCyan = 0xFF06B6D4, brightWhite = 0xFFFFFFFF
    )

    // 3–4: Flexoki Dark & Light
    val FlexokiDark = scheme(
        id = "flexoki_dark", name = "Flexoki Dark",
        bg = 0xFF100F0F, fg = 0xFFCECDC3, cursor = 0xFF879A39,
        black = 0xFF1C1B1A, red = 0xFFD14D41, green = 0xFF879A39, yellow = 0xFFD0A215,
        blue = 0xFF4385BE, magenta = 0xFFCE5D97, cyan = 0xFF3AA99F, white = 0xFFCECDC3,
        brightBlack = 0xFF575653, brightRed = 0xFFAF3029, brightGreen = 0xFF66800B, brightYellow = 0xFFAD8301,
        brightBlue = 0xFF205EA6, brightMagenta = 0xFFA02F6F, brightCyan = 0xFF24837B, brightWhite = 0xFFFFFCF0
    )
    val FlexokiLight = scheme(
        id = "flexoki_light", name = "Flexoki Light",
        bg = 0xFFFFFCF0, fg = 0xFF100F0F, cursor = 0xFF66800B,
        black = 0xFF100F0F, red = 0xFFAF3029, green = 0xFF66800B, yellow = 0xFFAD8301,
        blue = 0xFF205EA6, magenta = 0xFFA02F6F, cyan = 0xFF24837B, white = 0xFFF2F0E5,
        brightBlack = 0xFF6F6E69, brightRed = 0xFFD14D41, brightGreen = 0xFF879A39, brightYellow = 0xFFD0A215,
        brightBlue = 0xFF4385BE, brightMagenta = 0xFFCE5D97, brightCyan = 0xFF3AA99F, brightWhite = 0xFFFFFCF0
    )

    // 5–7: Kanagawa Wave, Dragon, Lotus
    val KanagawaWave = scheme(
        id = "kanagawa_wave", name = "Kanagawa Wave",
        bg = 0xFF1F1F28, fg = 0xFFDCD7BA, cursor = 0xFF76946A,
        black = 0xFF16161D, red = 0xFFC34043, green = 0xFF76946A, yellow = 0xFFC0A36E,
        blue = 0xFF7E9CD8, magenta = 0xFF957FB8, cyan = 0xFF6A9589, white = 0xFFC8C093,
        brightBlack = 0xFF727169, brightRed = 0xFFE82424, brightGreen = 0xFF98BB6C, brightYellow = 0xFFE6C384,
        brightBlue = 0xFF7FB4CA, brightMagenta = 0xFF938AA9, brightCyan = 0xFF7AA89F, brightWhite = 0xFFDCD7BA
    )
    val KanagawaDragon = scheme(
        id = "kanagawa_dragon", name = "Kanagawa Dragon",
        bg = 0xFF181616, fg = 0xFFC5C9C5, cursor = 0xFF8A9A7B,
        black = 0xFF0D0C0C, red = 0xFFC4746E, green = 0xFF8A9A7B, yellow = 0xFFC4B28A,
        blue = 0xFF8BA4B0, magenta = 0xFFA292A3, cyan = 0xFF8EA4A2, white = 0xFFC8C093,
        brightBlack = 0xFFA6A69C, brightRed = 0xFFE46876, brightGreen = 0xFF87A987, brightYellow = 0xFFE6C384,
        brightBlue = 0xFF7FB4CA, brightMagenta = 0xFF938AA9, brightCyan = 0xFF7AA89F, brightWhite = 0xFFC5C9C5
    )
    val KanagawaLotus = scheme(
        id = "kanagawa_lotus", name = "Kanagawa Lotus",
        bg = 0xFFF2ECBC, fg = 0xFF545464, cursor = 0xFF6F894E,
        black = 0xFF1F1F28, red = 0xFFC84053, green = 0xFF6F894E, yellow = 0xFF77713F,
        blue = 0xFF4D699B, magenta = 0xFFB35B79, cyan = 0xFF597B75, white = 0xFF545464,
        brightBlack = 0xFF8A8980, brightRed = 0xFFD7474B, brightGreen = 0xFF6E915F, brightYellow = 0xFF836F4A,
        brightBlue = 0xFF6693BF, brightMagenta = 0xFF624C83, brightCyan = 0xFF5E857A, brightWhite = 0xFF43436C
    )

    // 8–10: Hacker Blue, Green, Red
    val HackerBlue = scheme(
        id = "hacker_blue", name = "Hacker Blue",
        bg = 0xFF040914, fg = 0xFF28B5FF, cursor = 0xFF28B5FF,
        black = 0xFF0A162B, red = 0xFFFF5370, green = 0xFF38BDF8, yellow = 0xFF7DD3FC,
        blue = 0xFF28B5FF, magenta = 0xFF60A5FA, cyan = 0xFF22D3EE, white = 0xFFBAE6FD,
        brightBlack = 0xFF334155, brightRed = 0xFFFF7A90, brightGreen = 0xFF7DD3FC, brightYellow = 0xFFBAE6FD,
        brightBlue = 0xFF67C9FF, brightMagenta = 0xFF93C5FD, brightCyan = 0xFF67E8F9, brightWhite = 0xFFE0F2FE
    )
    val HackerGreen = scheme(
        id = "hacker_green", name = "Hacker Green",
        bg = 0xFF031105, fg = 0xFF2CE62C, cursor = 0xFF2CE62C,
        black = 0xFF07210B, red = 0xFFFF4D4D, green = 0xFF2CE62C, yellow = 0xFF86EFAC,
        blue = 0xFF34D399, magenta = 0xFF4ADE80, cyan = 0xFF22C55E, white = 0xFFBBF7D0,
        brightBlack = 0xFF1E4620, brightRed = 0xFFFF6B6B, brightGreen = 0xFF6BFF6B, brightYellow = 0xFFD9F99D,
        brightBlue = 0xFF6EE7B7, brightMagenta = 0xFF86EFAC, brightCyan = 0xFF4ADE80, brightWhite = 0xFFDCFCE7
    )
    val HackerRed = scheme(
        id = "hacker_red", name = "Hacker Red",
        bg = 0xFF1C0404, fg = 0xFFE82B2B, cursor = 0xFFE82B2B,
        black = 0xFF2E0909, red = 0xFFE82B2B, green = 0xFFF87171, yellow = 0xFFFCA5A5,
        blue = 0xFFFB7185, magenta = 0xFFF43F5E, cyan = 0xFFEF4444, white = 0xFFFECACA,
        brightBlack = 0xFF6B2020, brightRed = 0xFFFF5252, brightGreen = 0xFFFCA5A5, brightYellow = 0xFFFEE2E2,
        brightBlue = 0xFFFDA4AF, brightMagenta = 0xFFFB7185, brightCyan = 0xFFF87171, brightWhite = 0xFFFFF1F2
    )

    // 11–12: Everforest Dark & Light
    val EverforestDark = scheme(
        id = "everforest_dark", name = "Everforest Dark",
        bg = 0xFF2D353B, fg = 0xFFD3C6AA, cursor = 0xFFA7C080,
        black = 0xFF343F44, red = 0xFFE67E80, green = 0xFFA7C080, yellow = 0xFFDBBC7F,
        blue = 0xFF7FBBB3, magenta = 0xFFD699B6, cyan = 0xFF83C092, white = 0xFFD3C6AA,
        brightBlack = 0xFF5C6A72, brightRed = 0xFFE67E80, brightGreen = 0xFFA7C080, brightYellow = 0xFFDBBC7F,
        brightBlue = 0xFF7FBBB3, brightMagenta = 0xFFD699B6, brightCyan = 0xFF83C092, brightWhite = 0xFFEFEBD4
    )
    val EverforestLight = scheme(
        id = "everforest_light", name = "Everforest Light",
        bg = 0xFFFDF6E3, fg = 0xFF5C6A72, cursor = 0xFF8DA101,
        black = 0xFF5C6A72, red = 0xFFF85552, green = 0xFF8DA101, yellow = 0xFFDFA000,
        blue = 0xFF3A94C5, magenta = 0xFFDF69BA, cyan = 0xFF35A77C, white = 0xFFF4F0D9,
        brightBlack = 0xFF939F91, brightRed = 0xFFF85552, brightGreen = 0xFF8DA101, brightYellow = 0xFFDFA000,
        brightBlue = 0xFF3A94C5, brightMagenta = 0xFFDF69BA, brightCyan = 0xFF35A77C, brightWhite = 0xFFFFFBEF
    )

    // 13–14: Night Owl & Light Owl
    val NightOwl = scheme(
        id = "night_owl", name = "Night Owl",
        bg = 0xFF011627, fg = 0xFFD6DEEB, cursor = 0xFF22DA6E,
        black = 0xFF011627, red = 0xFFEF5350, green = 0xFF22DA6E, yellow = 0xFFADDB67,
        blue = 0xFF82AAFF, magenta = 0xFFC792EA, cyan = 0xFF21C7A8, white = 0xFFFFFFFF,
        brightBlack = 0xFF575656, brightRed = 0xFFEF5350, brightGreen = 0xFF22DA6E, brightYellow = 0xFFFFEB95,
        brightBlue = 0xFF82AAFF, brightMagenta = 0xFFC792EA, brightCyan = 0xFF7FDBCA, brightWhite = 0xFFFFFFFF
    )
    val LightOwl = scheme(
        id = "light_owl", name = "Light Owl",
        bg = 0xFFFBFBFB, fg = 0xFF403F53, cursor = 0xFF08916A,
        black = 0xFF403F53, red = 0xFFDE3D3B, green = 0xFF08916A, yellow = 0xFFE0AF02,
        blue = 0xFF288ED7, magenta = 0xFFD6438A, cyan = 0xFF2AA298, white = 0xFFF0F0F0,
        brightBlack = 0xFF90A7B2, brightRed = 0xFFDE3D3B, brightGreen = 0xFF08916A, brightYellow = 0xFFDA7E00,
        brightBlue = 0xFF288ED7, brightMagenta = 0xFFD6438A, brightCyan = 0xFF2AA298, brightWhite = 0xFFFFFFFF
    )

    // 15: Aura
    val Aura = scheme(
        id = "aura", name = "Aura",
        bg = 0xFF15141B, fg = 0xFFEDECEE, cursor = 0xFF61FFCA,
        black = 0xFF110F18, red = 0xFFFF6767, green = 0xFF61FFCA, yellow = 0xFFFFCA85,
        blue = 0xFFA277FF, magenta = 0xFFA277FF, cyan = 0xFF61FFCA, white = 0xFFEDECEE,
        brightBlack = 0xFF6D6D6D, brightRed = 0xFFFF6767, brightGreen = 0xFF61FFCA, brightYellow = 0xFFFFCA85,
        brightBlue = 0xFFA277FF, brightMagenta = 0xFFF694FF, brightCyan = 0xFF61FFCA, brightWhite = 0xFFFFFFFF
    )

    // 16–18: Rosé Pine, Dawn, Moon
    val RosePine = scheme(
        id = "rose_pine", name = "Rosé Pine",
        bg = 0xFF191724, fg = 0xFFE0DEF4, cursor = 0xFF9CCFD8,
        black = 0xFF26233A, red = 0xFFEB6F92, green = 0xFF31748F, yellow = 0xFFF6C177,
        blue = 0xFF9CCFD8, magenta = 0xFFC4A7E7, cyan = 0xFFEBBCBA, white = 0xFFE0DEF4,
        brightBlack = 0xFF6E6A86, brightRed = 0xFFEB6F92, brightGreen = 0xFF31748F, brightYellow = 0xFFF6C177,
        brightBlue = 0xFF9CCFD8, brightMagenta = 0xFFC4A7E7, brightCyan = 0xFFEBBCBA, brightWhite = 0xFFE0DEF4
    )
    val RosePineDawn = scheme(
        id = "rose_pine_dawn", name = "Rosé Pine Dawn",
        bg = 0xFFFAF4ED, fg = 0xFF575279, cursor = 0xFF56949F,
        black = 0xFFF2E9E1, red = 0xFFB4637A, green = 0xFF286983, yellow = 0xFFEA9D34,
        blue = 0xFF56949F, magenta = 0xFF907AA9, cyan = 0xFFD7827E, white = 0xFF575279,
        brightBlack = 0xFF9893A5, brightRed = 0xFFB4637A, brightGreen = 0xFF286983, brightYellow = 0xFFEA9D34,
        brightBlue = 0xFF56949F, brightMagenta = 0xFF907AA9, brightCyan = 0xFFD7827E, brightWhite = 0xFF575279
    )
    val RosePineMoon = scheme(
        id = "rose_pine_moon", name = "Rosé Pine Moon",
        bg = 0xFF232136, fg = 0xFFE0DEF4, cursor = 0xFF9CCFD8,
        black = 0xFF393552, red = 0xFFEB6F92, green = 0xFF3E8FB0, yellow = 0xFFF6C177,
        blue = 0xFF9CCFD8, magenta = 0xFFC4A7E7, cyan = 0xFFEA9A97, white = 0xFFE0DEF4,
        brightBlack = 0xFF6E6A86, brightRed = 0xFFEB6F92, brightGreen = 0xFF3E8FB0, brightYellow = 0xFFF6C177,
        brightBlue = 0xFF9CCFD8, brightMagenta = 0xFFC4A7E7, brightCyan = 0xFFEA9A97, brightWhite = 0xFFE0DEF4
    )

    // 19: Cobalt2
    val Cobalt2 = scheme(
        id = "cobalt2", name = "Cobalt2",
        bg = 0xFF193549, fg = 0xFFFFFFFF, cursor = 0xFFFFC600,
        black = 0xFF000000, red = 0xFFFF0000, green = 0xFF38DE21, yellow = 0xFFFFE50A,
        blue = 0xFF1460D2, magenta = 0xFFFF005D, cyan = 0xFF00BBBB, white = 0xFFBBBBBB,
        brightBlack = 0xFF555555, brightRed = 0xFFF40E17, brightGreen = 0xFF3BD01D, brightYellow = 0xFFEDC809,
        brightBlue = 0xFF5555FF, brightMagenta = 0xFFFF55FF, brightCyan = 0xFF6AE3FA, brightWhite = 0xFFFFFFFF
    )

    // 20–21: Octocat Dark & Light
    val OctocatDark = scheme(
        id = "octocat_dark", name = "Octocat Dark",
        bg = 0xFF0D1117, fg = 0xFFC9D1D9, cursor = 0xFF3FB950,
        black = 0xFF484F58, red = 0xFFFF7B72, green = 0xFF3FB950, yellow = 0xFFD29922,
        blue = 0xFF58A6FF, magenta = 0xFFBC8CFF, cyan = 0xFF39C5CF, white = 0xFFB1BAC4,
        brightBlack = 0xFF6E7681, brightRed = 0xFFFFA198, brightGreen = 0xFF56D364, brightYellow = 0xFFE3B341,
        brightBlue = 0xFF79C0FF, brightMagenta = 0xFFD2A8FF, brightCyan = 0xFF56D4DD, brightWhite = 0xFFF0F6FC
    )
    val OctocatLight = scheme(
        id = "octocat_light", name = "Octocat Light",
        bg = 0xFFFFFFFF, fg = 0xFF24292F, cursor = 0xFF1A7F37,
        black = 0xFF24292F, red = 0xFFCF222E, green = 0xFF116329, yellow = 0xFF4D2D00,
        blue = 0xFF0969DA, magenta = 0xFF8250DF, cyan = 0xFF1B7C83, white = 0xFF6E7781,
        brightBlack = 0xFF57606A, brightRed = 0xFFA40E26, brightGreen = 0xFF1A7F37, brightYellow = 0xFF633C01,
        brightBlue = 0xFF218BFF, brightMagenta = 0xFFA475F9, brightCyan = 0xFF3192AA, brightWhite = 0xFF8C959F
    )

    // 22–23: Ayu Dark & Light
    val AyuDark = scheme(
        id = "ayu_dark", name = "Ayu Dark",
        bg = 0xFF0B0E14, fg = 0xFFBFBDB6, cursor = 0xFFE6B450,
        black = 0xFF131721, red = 0xFFEA6C73, green = 0xFF7FD962, yellow = 0xFFE6B450,
        blue = 0xFF53BDFA, magenta = 0xFFCDA1FA, cyan = 0xFF90E1C6, white = 0xFFC7C7C7,
        brightBlack = 0xFF686868, brightRed = 0xFFF07178, brightGreen = 0xFFAAD94C, brightYellow = 0xFFFFB454,
        brightBlue = 0xFF59C2FF, brightMagenta = 0xFFD2A6FF, brightCyan = 0xFF95E6CB, brightWhite = 0xFFFFFFFF
    )
    val AyuLight = scheme(
        id = "ayu_light", name = "Ayu Light",
        bg = 0xFFFAFAFA, fg = 0xFF5C6166, cursor = 0xFFFF9940,
        black = 0xFF000000, red = 0xFFF07171, green = 0xFF86B300, yellow = 0xFFF2AE49,
        blue = 0xFF399EE6, magenta = 0xFFA37ACC, cyan = 0xFF4CBF99, white = 0xFFC7C7C7,
        brightBlack = 0xFF686868, brightRed = 0xFFD66565, brightGreen = 0xFF6E9300, brightYellow = 0xFFCC923D,
        brightBlue = 0xFF2D85C7, brightMagenta = 0xFF8C63B5, brightCyan = 0xFF399E7D, brightWhite = 0xFF5C6166
    )

    // 24–25: Cyberpunk & Cyberpunk Scarlet
    val Cyberpunk = scheme(
        id = "cyberpunk", name = "Cyberpunk",
        bg = 0xFF332A57, fg = 0xFFE5E5E5, cursor = 0xFF00FF9C,
        black = 0xFF1F1936, red = 0xFFFF2A6D, green = 0xFF00FF9C, yellow = 0xFFF9F871,
        blue = 0xFF05D9E8, magenta = 0xFFD300C4, cyan = 0xFF00FFCE, white = 0xFFF4F4F9,
        brightBlack = 0xFF6E5FA8, brightRed = 0xFFFF5C8D, brightGreen = 0xFF66FFB8, brightYellow = 0xFFFCFC9C,
        brightBlue = 0xFF66ECFF, brightMagenta = 0xFFFF66F4, brightCyan = 0xFF72FFE2, brightWhite = 0xFFFFFFFF
    )
    val CyberpunkScarlet = scheme(
        id = "cyberpunk_scarlet", name = "Cyberpunk Scarlet",
        bg = 0xFF100718, fg = 0xFFFF2E63, cursor = 0xFF00F0B5,
        black = 0xFF1E0D2B, red = 0xFFFF1E56, green = 0xFF00F0B5, yellow = 0xFFFFAC41,
        blue = 0xFF3282B8, magenta = 0xFFFF2E63, cyan = 0xFF08D9D6, white = 0xFFEAEAEA,
        brightBlack = 0xFF563B6B, brightRed = 0xFFFF577F, brightGreen = 0xFF5EFFD4, brightYellow = 0xFFFFC978,
        brightBlue = 0xFF65B2E8, brightMagenta = 0xFFFF6B91, brightCyan = 0xFF5CEAE8, brightWhite = 0xFFFFFFFF
    )

    // 26–27: Romania Night & Day
    val RomaniaNight = scheme(
        id = "romania_night", name = "Romania Night",
        bg = 0xFF141824, fg = 0xFFECEFF4, cursor = 0xFF2EA8D9,
        black = 0xFF1D2333, red = 0xFFE05252, green = 0xFF3BBD7D, yellow = 0xFFF5C242,
        blue = 0xFF2EA8D9, magenta = 0xFFB87FFF, cyan = 0xFF4CD4E0, white = 0xFFE5E9F0,
        brightBlack = 0xFF4C566A, brightRed = 0xFFF07178, brightGreen = 0xFF5CE09D, brightYellow = 0xFFFFD866,
        brightBlue = 0xFF62C3EB, brightMagenta = 0xFFD0A8FF, brightCyan = 0xFF7BE8F2, brightWhite = 0xFFFFFFFF
    )
    val RomaniaDay = scheme(
        id = "romania_day", name = "Romania Day",
        bg = 0xFFF5EDE8, fg = 0xFF4A2525, cursor = 0xFFB43232,
        black = 0xFF3D1F1F, red = 0xFFB43232, green = 0xFF2F855A, yellow = 0xFFB7791F,
        blue = 0xFF2B6CB0, magenta = 0xFF805AD5, cyan = 0xFF2C7A7B, white = 0xFF5C3A3A,
        brightBlack = 0xFF8C6B6B, brightRed = 0xFFD14848, brightGreen = 0xFF38A169, brightYellow = 0xFFD69E2E,
        brightBlue = 0xFF3182CE, brightMagenta = 0xFF9F7AEA, brightCyan = 0xFF319795, brightWhite = 0xFF2B1313
    )

    // 28–29: Aubergine & Peach Fresh
    val Aubergine = scheme(
        id = "aubergine", name = "Aubergine",
        bg = 0xFF300A24, fg = 0xFFFFFFFF, cursor = 0xFF4E9A06,
        black = 0xFF2E3436, red = 0xFFCC0000, green = 0xFF4E9A06, yellow = 0xFFC4A000,
        blue = 0xFF3465A4, magenta = 0xFF75507B, cyan = 0xFF06989A, white = 0xFFD3D7CF,
        brightBlack = 0xFF555753, brightRed = 0xFFEF2929, brightGreen = 0xFF8AE234, brightYellow = 0xFFFCE94F,
        brightBlue = 0xFF729FCF, brightMagenta = 0xFFAD7FA8, brightCyan = 0xFF34E2E2, brightWhite = 0xFFEEEEEC
    )
    val PeachFresh = scheme(
        id = "peach_fresh", name = "Peach Fresh",
        bg = 0xFFF7BE94, fg = 0xFF3B2416, cursor = 0xFF7E4925,
        black = 0xFF3B2416, red = 0xFFB83B28, green = 0xFF4B7F3F, yellow = 0xFF9E6B15,
        blue = 0xFF2E6396, magenta = 0xFF8B4774, cyan = 0xFF2D7675, white = 0xFF5C3A28,
        brightBlack = 0xFF7A5640, brightRed = 0xFFD44C37, brightGreen = 0xFF5D964E, brightYellow = 0xFFB88021,
        brightBlue = 0xFF3B79B5, brightMagenta = 0xFFA65B8D, brightCyan = 0xFF388E8D, brightWhite = 0xFF24140B
    )

    // 30–31: 1984 Dark & Light
    val Theme1984Dark = scheme(
        id = "1984_dark", name = "1984 Dark",
        bg = 0xFF10172C, fg = 0xFFDAE4F4, cursor = 0xFF42DF9D,
        black = 0xFF1B2440, red = 0xFFFF4D6D, green = 0xFF42DF9D, yellow = 0xFFF9C80E,
        blue = 0xFF4EA8DE, magenta = 0xFFE066FF, cyan = 0xFF64DFDF, white = 0xFFE2E8F0,
        brightBlack = 0xFF526085, brightRed = 0xFFFF758F, brightGreen = 0xFF6FFFB8, brightYellow = 0xFFFFDE59,
        brightBlue = 0xFF7CC6FE, brightMagenta = 0xFFEE99FF, brightCyan = 0xFF98F5F5, brightWhite = 0xFFFFFFFF
    )
    val Theme1984Light = scheme(
        id = "1984_light", name = "1984 Light",
        bg = 0xFFEAF2F8, fg = 0xFF1A2538, cursor = 0xFF0096C7,
        black = 0xFF1A2538, red = 0xFFD90429, green = 0xFF0A8754, yellow = 0xFFD4A300,
        blue = 0xFF0077B6, magenta = 0xFF9D4EDD, cyan = 0xFF0096C7, white = 0xFF4A5568,
        brightBlack = 0xFF718096, brightRed = 0xFFEF233C, brightGreen = 0xFF10B981, brightYellow = 0xFFF59E0B,
        brightBlue = 0xFF0096C7, brightMagenta = 0xFFC77DFF, brightCyan = 0xFF48CAE4, brightWhite = 0xFF0F172A
    )

    // 32–33: Winter Night & Day
    val WinterNight = scheme(
        id = "winter_night", name = "Winter Night",
        bg = 0xFF0A1926, fg = 0xFFCFE2EE, cursor = 0xFF57C7FF,
        black = 0xFF12273B, red = 0xFFEF6B73, green = 0xFF77D59C, yellow = 0xFFE6C86E,
        blue = 0xFF57C7FF, magenta = 0xFFC099FF, cyan = 0xFF67E8F9, white = 0xFFCFE2EE,
        brightBlack = 0xFF4A6680, brightRed = 0xFFFF8E96, brightGreen = 0xFF98E8B8, brightYellow = 0xFFF5DC8E,
        brightBlue = 0xFF82D6FF, brightMagenta = 0xFFD5B8FF, brightCyan = 0xFF93F2FF, brightWhite = 0xFFFFFFFF
    )
    val WinterDay = scheme(
        id = "winter_day", name = "Winter Day",
        bg = 0xFFE3E0C9, fg = 0xFF2B3538, cursor = 0xFF2A7B6F,
        black = 0xFF2B3538, red = 0xFFB83A3A, green = 0xFF2A7B6F, yellow = 0xFF9A6F18,
        blue = 0xFF28649A, magenta = 0xFF7B4B94, cyan = 0xFF287C88, white = 0xFF4D595C,
        brightBlack = 0xFF758082, brightRed = 0xFFD14B4B, brightGreen = 0xFF399688, brightYellow = 0xFFB58624,
        brightBlue = 0xFF357AB8, brightMagenta = 0xFF9461B0, brightCyan = 0xFF3596A3, brightWhite = 0xFF1A2224
    )

    // 34–35: Tokyo Night & Day
    val TokyoNight = scheme(
        id = "tokyo_night", name = "Tokyo Night",
        bg = 0xFF1A1B26, fg = 0xFFA9B1D6, cursor = 0xFF7AA2F7,
        black = 0xFF15161E, red = 0xFFF7768E, green = 0xFF9ECE6A, yellow = 0xFFE0AF68,
        blue = 0xFF7AA2F7, magenta = 0xFFBB9AF7, cyan = 0xFF7DCFFF, white = 0xFFA9B1D6,
        brightBlack = 0xFF414868, brightRed = 0xFFF7768E, brightGreen = 0xFF9ECE6A, brightYellow = 0xFFE0AF68,
        brightBlue = 0xFF7AA2F7, brightMagenta = 0xFFBB9AF7, brightCyan = 0xFF7DCFFF, brightWhite = 0xFFC0CAF5
    )
    val TokyoDay = scheme(
        id = "tokyo_day", name = "Tokyo Day",
        bg = 0xFFE1E2E7, fg = 0xFF3760BF, cursor = 0xFF2E7DE9,
        black = 0xFFE9E9ED, red = 0xFFF52A65, green = 0xFF587539, yellow = 0xFF8C6C3E,
        blue = 0xFF2E7DE9, magenta = 0xFF9854F1, cyan = 0xFF007197, white = 0xFF6172B0,
        brightBlack = 0xFFA1A6C5, brightRed = 0xFFF52A65, brightGreen = 0xFF587539, brightYellow = 0xFF8C6C3E,
        brightBlue = 0xFF2E7DE9, brightMagenta = 0xFF9854F1, brightCyan = 0xFF007197, brightWhite = 0xFF3760BF
    )

    // 36–37: Catppuccin Latte & Mocha
    val CatppuccinLatte = scheme(
        id = "catppuccin_latte", name = "Catppuccin Latte",
        bg = 0xFFEFF1F5, fg = 0xFF4C4F69, cursor = 0xFF40A02B,
        black = 0xFF5C5F77, red = 0xFFD20F39, green = 0xFF40A02B, yellow = 0xFFDF8E1D,
        blue = 0xFF1E66F5, magenta = 0xFFEA76CB, cyan = 0xFF179299, white = 0xFFACB0BE,
        brightBlack = 0xFF6C6F85, brightRed = 0xFFD20F39, brightGreen = 0xFF40A02B, brightYellow = 0xFFDF8E1D,
        brightBlue = 0xFF1E66F5, brightMagenta = 0xFFEA76CB, brightCyan = 0xFF179299, brightWhite = 0xFFBCC0CC
    )
    val CatppuccinMocha = scheme(
        id = "catppuccin_mocha", name = "Catppuccin Mocha",
        bg = 0xFF1E1E2E, fg = 0xFFCDD6F4, cursor = 0xFFA6E3A1,
        black = 0xFF45475A, red = 0xFFF38BA8, green = 0xFFA6E3A1, yellow = 0xFFF9E2AF,
        blue = 0xFF89B4FA, magenta = 0xFFF5C2E7, cyan = 0xFF94E2D5, white = 0xFFBAC2DE,
        brightBlack = 0xFF585B70, brightRed = 0xFFF38BA8, brightGreen = 0xFFA6E3A1, brightYellow = 0xFFF9E2AF,
        brightBlue = 0xFF89B4FA, brightMagenta = 0xFFF5C2E7, brightCyan = 0xFF94E2D5, brightWhite = 0xFFA6ADC8
    )

    // 38–39: Diwali & Movember
    val Diwali = scheme(
        id = "diwali", name = "Diwali",
        bg = 0xFF280B4A, fg = 0xFFFFB74D, cursor = 0xFFFFD54F,
        black = 0xFF391463, red = 0xFFFF5252, green = 0xFF4ADE80, yellow = 0xFFFFD54F,
        blue = 0xFF60A5FA, magenta = 0xFFE879F9, cyan = 0xFF2DD4BF, white = 0xFFFDE68A,
        brightBlack = 0xFF6D3E9E, brightRed = 0xFFFF7A7A, brightGreen = 0xFF6EE7B7, brightYellow = 0xFFFFE57F,
        brightBlue = 0xFF93C5FD, brightMagenta = 0xFFF0ABFC, brightCyan = 0xFF5EEAD4, brightWhite = 0xFFFFFFFF
    )
    val Movember = scheme(
        id = "movember", name = "Movember",
        bg = 0xFF210E05, fg = 0xFFFFD6B0, cursor = 0xFFD9823B,
        black = 0xFF33180A, red = 0xFFE05A47, green = 0xFF7CB342, yellow = 0xFFF5B041,
        blue = 0xFF5C8DC2, magenta = 0xFFB97AA1, cyan = 0xFF52A89C, white = 0xFFFFE4C4,
        brightBlack = 0xFF694028, brightRed = 0xFFF07867, brightGreen = 0xFF9CCC65, brightYellow = 0xFFF8C471,
        brightBlue = 0xFF85B0DE, brightMagenta = 0xFFD299BC, brightCyan = 0xFF76C7BC, brightWhite = 0xFFFFFFFF
    )

    // 40–41: Atom One Dark & Light
    val AtomOneDark = scheme(
        id = "atom_one_dark", name = "Atom One Dark",
        bg = 0xFF282C34, fg = 0xFFABB2BF, cursor = 0xFF528BFF,
        black = 0xFF1E2127, red = 0xFFE06C75, green = 0xFF98C379, yellow = 0xFFD19A66,
        blue = 0xFF61AFEF, magenta = 0xFFC678DD, cyan = 0xFF56B6C2, white = 0xFFABB2BF,
        brightBlack = 0xFF5C6370, brightRed = 0xFFE06C75, brightGreen = 0xFF98C379, brightYellow = 0xFFE5C07B,
        brightBlue = 0xFF61AFEF, brightMagenta = 0xFFC678DD, brightCyan = 0xFF56B6C2, brightWhite = 0xFFFFFFFF
    )
    val AtomOneLight = scheme(
        id = "atom_one_light", name = "Atom One Light",
        bg = 0xFFFAFAFA, fg = 0xFF383A42, cursor = 0xFF526FFF,
        black = 0xFF383A42, red = 0xFFE45649, green = 0xFF50A14F, yellow = 0xFFC18401,
        blue = 0xFF4078F2, magenta = 0xFFA626A4, cyan = 0xFF0184BC, white = 0xFFA0A1A7,
        brightBlack = 0xFF696C77, brightRed = 0xFFE45649, brightGreen = 0xFF50A14F, brightYellow = 0xFF986801,
        brightBlue = 0xFF4078F2, brightMagenta = 0xFFA626A4, brightCyan = 0xFF0184BC, brightWhite = 0xFF000000
    )

    // 42–43: Halloween & Día de muertos
    val Halloween = scheme(
        id = "halloween", name = "Halloween",
        bg = 0xFF21072A, fg = 0xFFFF9E3D, cursor = 0xFFFF7A00,
        black = 0xFF2E0E3B, red = 0xFFFF4D4D, green = 0xFF7BE86B, yellow = 0xFFFFB74D,
        blue = 0xFF7A9EFF, magenta = 0xFFD96BFF, cyan = 0xFF45E0D0, white = 0xFFFFE0B2,
        brightBlack = 0xFF603770, brightRed = 0xFFFF7070, brightGreen = 0xFF9AF28C, brightYellow = 0xFFFFCC80,
        brightBlue = 0xFFA3BDFF, brightMagenta = 0xFFE89EFF, brightCyan = 0xFF7BECE0, brightWhite = 0xFFFFFFFF
    )
    val DiaDeMuertos = scheme(
        id = "dia_de_muertos", name = "Día de muertos",
        bg = 0xFFFDFBF6, fg = 0xFF2D1E3E, cursor = 0xFFE65100,
        black = 0xFF2D1E3E, red = 0xFFD81B60, green = 0xFF00897B, yellow = 0xFFF4511E,
        blue = 0xFF1E88E5, magenta = 0xFF8E24AA, cyan = 0xFF00ACC1, white = 0xFF5D4E6D,
        brightBlack = 0xFF7A6A8A, brightRed = 0xFFEC407A, brightGreen = 0xFF26A69A, brightYellow = 0xFFFF7043,
        brightBlue = 0xFF42A5F5, brightMagenta = 0xFFAB47BC, brightCyan = 0xFF26C6DA, brightWhite = 0xFF1A1026
    )

    // 44–45: Gruvbox Dark & Light
    val GruvboxDark = scheme(
        id = "gruvbox_dark", name = "Gruvbox Dark",
        bg = 0xFF282828, fg = 0xFFEBDBB2, cursor = 0xFFB8BB26,
        black = 0xFF282828, red = 0xFFCC241D, green = 0xFF98971A, yellow = 0xFFD79921,
        blue = 0xFF458588, magenta = 0xFFB16286, cyan = 0xFF689D6A, white = 0xFFA89984,
        brightBlack = 0xFF928374, brightRed = 0xFFFB4934, brightGreen = 0xFFB8BB26, brightYellow = 0xFFFABD2F,
        brightBlue = 0xFF83A598, brightMagenta = 0xFFD3869B, brightCyan = 0xFF8EC07C, brightWhite = 0xFFEBDBB2
    )
    val GruvboxLight = scheme(
        id = "gruvbox_light", name = "Gruvbox Light",
        bg = 0xFFFBF1C7, fg = 0xFF3C3836, cursor = 0xFF79740E,
        black = 0xFFFBF1C7, red = 0xFFCC241D, green = 0xFF98971A, yellow = 0xFFD79921,
        blue = 0xFF458588, magenta = 0xFFB16286, cyan = 0xFF689D6A, white = 0xFF7C6F64,
        brightBlack = 0xFF928374, brightRed = 0xFF9D0006, brightGreen = 0xFF79740E, brightYellow = 0xFFB57614,
        brightBlue = 0xFF076678, brightMagenta = 0xFF8F3F71, brightCyan = 0xFF427B58, brightWhite = 0xFF3C3836
    )

    // 46–47: Material Dark & Light
    val MaterialDark = scheme(
        id = "material_dark", name = "Material Dark",
        bg = 0xFF212121, fg = 0xFFEEFFFF, cursor = 0xFF80CBC4,
        black = 0xFF000000, red = 0xFFF07178, green = 0xFFC3E88D, yellow = 0xFFFFCB6B,
        blue = 0xFF82AAFF, magenta = 0xFFC792EA, cyan = 0xFF89DDFF, white = 0xFFEEFFFF,
        brightBlack = 0xFF545454, brightRed = 0xFFF07178, brightGreen = 0xFFC3E88D, brightYellow = 0xFFFFCB6B,
        brightBlue = 0xFF82AAFF, brightMagenta = 0xFFC792EA, brightCyan = 0xFF89DDFF, brightWhite = 0xFFFFFFFF
    )
    val MaterialLight = scheme(
        id = "material_light", name = "Material Light",
        bg = 0xFFFAFAFA, fg = 0xFF272727, cursor = 0xFF00BCD4,
        black = 0xFF272727, red = 0xFFE53935, green = 0xFF91B859, yellow = 0xFFF6A434,
        blue = 0xFF6182B8, magenta = 0xFF7C4DFF, cyan = 0xFF39ADB5, white = 0xFF7E7E7E,
        brightBlack = 0xFF90A4AE, brightRed = 0xFFE53935, brightGreen = 0xFF91B859, brightYellow = 0xFFF6A434,
        brightBlue = 0xFF6182B8, brightMagenta = 0xFF7C4DFF, brightCyan = 0xFF39ADB5, brightWhite = 0xFF000000
    )

    // 48–50: Manhattan, Plastic World, Basic
    val Manhattan = scheme(
        id = "manhattan", name = "Manhattan",
        bg = 0xFF1F2321, fg = 0xFFC5CEC8, cursor = 0xFF68B684,
        black = 0xFF2A302D, red = 0xFFD46A6A, green = 0xFF68B684, yellow = 0xFFD6B665,
        blue = 0xFF6B99C4, magenta = 0xFFB085B8, cyan = 0xFF5CAFB2, white = 0xFFD5DDD8,
        brightBlack = 0xFF59635E, brightRed = 0xFFE58282, brightGreen = 0xFF85CE9F, brightYellow = 0xFFE8CA7E,
        brightBlue = 0xFF85B0D8, brightMagenta = 0xFFC89FD0, brightCyan = 0xFF78C7C9, brightWhite = 0xFFFFFFFF
    )
    val PlasticWorld = scheme(
        id = "plastic_world", name = "Plastic World",
        bg = 0xFFFF5EB8, fg = 0xFFFFFFFF, cursor = 0xFF33262E,
        black = 0xFF2E1E27, red = 0xFFD91E5B, green = 0xFF0B8A5C, yellow = 0xFFFFEB3B,
        blue = 0xFF2962FF, magenta = 0xFFAA00FF, cyan = 0xFF00E5FF, white = 0xFFFFFFFF,
        brightBlack = 0xFF5E4253, brightRed = 0xFFFF80AB, brightGreen = 0xFF69F0AE, brightYellow = 0xFFFFFF8D,
        brightBlue = 0xFF82B1FF, brightMagenta = 0xFFEA80FC, brightCyan = 0xFF84FFFF, brightWhite = 0xFFFFFFFF
    )
    val Basic = scheme(
        id = "basic", name = "Basic",
        bg = 0xFFFFFFFF, fg = 0xFF000000, cursor = 0xFF00A859,
        black = 0xFF000000, red = 0xFF990000, green = 0xFF00A600, yellow = 0xFF999900,
        blue = 0xFF0000B2, magenta = 0xFFB200B2, cyan = 0xFF00A6B2, white = 0xFFBFBFBF,
        brightBlack = 0xFF666666, brightRed = 0xFFE50000, brightGreen = 0xFF00D900, brightYellow = 0xFFE5E500,
        brightBlue = 0xFF0000FF, brightMagenta = 0xFFE500E5, brightCyan = 0xFF00E5E5, brightWhite = 0xFF000000
    )

    // 51–57: Classic Terminal Presets (Homebrew, Grass, Man Page, Novel, Ocean, Pro, Red Sands)
    val Homebrew = scheme(
        id = "homebrew", name = "Homebrew",
        bg = 0xFF000000, fg = 0xFF00FF00, cursor = 0xFF00FF00,
        black = 0xFF000000, red = 0xFF990000, green = 0xFF00A600, yellow = 0xFF999900,
        blue = 0xFF0000B2, magenta = 0xFFB200B2, cyan = 0xFF00A6B2, white = 0xFFBFBFBF,
        brightBlack = 0xFF666666, brightRed = 0xFFE50000, brightGreen = 0xFF00FF00, brightYellow = 0xFFE5E500,
        brightBlue = 0xFF0000FF, brightMagenta = 0xFFE500E5, brightCyan = 0xFF00E5E5, brightWhite = 0xFFFFFFFF
    )
    val Grass = scheme(
        id = "grass", name = "Grass",
        bg = 0xFF13773D, fg = 0xFFFFF0A5, cursor = 0xFF8E2800,
        black = 0xFF000000, red = 0xFFBB0000, green = 0xFF00BB00, yellow = 0xFFBBBB00,
        blue = 0xFF0000BB, magenta = 0xFF950062, cyan = 0xFF00BBBB, white = 0xFFBBBBBB,
        brightBlack = 0xFF555555, brightRed = 0xFFFF5555, brightGreen = 0xFF55FF55, brightYellow = 0xFFFFFF55,
        brightBlue = 0xFF5555FF, brightMagenta = 0xFFFF55FF, brightCyan = 0xFF55FFFF, brightWhite = 0xFFFFFFFF
    )
    val ManPage = scheme(
        id = "man_page", name = "Man Page",
        bg = 0xFFFEF49C, fg = 0xFF000000, cursor = 0xFF7F7F7F,
        black = 0xFF000000, red = 0xFFCC0000, green = 0xFF00A600, yellow = 0xFF999900,
        blue = 0xFF0000B2, magenta = 0xFFB200B2, cyan = 0xFF00A6B2, white = 0xFFBFBFBF,
        brightBlack = 0xFF666666, brightRed = 0xFFE50000, brightGreen = 0xFF00D900, brightYellow = 0xFFE5E500,
        brightBlue = 0xFF0000FF, brightMagenta = 0xFFE500E5, brightCyan = 0xFF00E5E5, brightWhite = 0xFF000000
    )
    val Novel = scheme(
        id = "novel", name = "Novel",
        bg = 0xFFDFDBC3, fg = 0xFF3B2322, cursor = 0xFF73635A,
        black = 0xFF000000, red = 0xFFCC0000, green = 0xFF009600, yellow = 0xFFD06B00,
        blue = 0xFF0000CC, magenta = 0xFFCC00CC, cyan = 0xFF0087CC, white = 0xFFCCCCCC,
        brightBlack = 0xFF808080, brightRed = 0xFFCC0000, brightGreen = 0xFF009600, brightYellow = 0xFFD06B00,
        brightBlue = 0xFF0000CC, brightMagenta = 0xFFCC00CC, brightCyan = 0xFF0087CC, brightWhite = 0xFF3B2322
    )
    val Ocean = scheme(
        id = "ocean", name = "Ocean",
        bg = 0xFF224FBC, fg = 0xFFFFFFFF, cursor = 0xFF7F7F7F,
        black = 0xFF000000, red = 0xFF990000, green = 0xFF00A600, yellow = 0xFF999900,
        blue = 0xFF0000B2, magenta = 0xFFB200B2, cyan = 0xFF00A6B2, white = 0xFFBFBFBF,
        brightBlack = 0xFF666666, brightRed = 0xFFE50000, brightGreen = 0xFF00D900, brightYellow = 0xFFE5E500,
        brightBlue = 0xFF6B8FFF, brightMagenta = 0xFFE500E5, brightCyan = 0xFF00E5E5, brightWhite = 0xFFFFFFFF
    )
    val Pro = scheme(
        id = "pro", name = "Pro",
        bg = 0xFF000000, fg = 0xFFF2F2F2, cursor = 0xFF4D4D4D,
        black = 0xFF000000, red = 0xFF990000, green = 0xFF00A600, yellow = 0xFF999900,
        blue = 0xFF2009DB, magenta = 0xFFB200B2, cyan = 0xFF00A6B2, white = 0xFFBFBFBF,
        brightBlack = 0xFF666666, brightRed = 0xFFE50000, brightGreen = 0xFF00D900, brightYellow = 0xFFE5E500,
        brightBlue = 0xFF0000FF, brightMagenta = 0xFFE500E5, brightCyan = 0xFF00E5E5, brightWhite = 0xFFFFFFFF
    )
    val RedSands = scheme(
        id = "red_sands", name = "Red Sands",
        bg = 0xFF7A251E, fg = 0xFFD7C9A7, cursor = 0xFFFFFFFF,
        black = 0xFF000000, red = 0xFFFF3F00, green = 0xFF00BB00, yellow = 0xFFE7B000,
        blue = 0xFF0072FF, magenta = 0xFFBB00BB, cyan = 0xFF00BBBB, white = 0xFFBBBBBB,
        brightBlack = 0xFF555555, brightRed = 0xFFBB0000, brightGreen = 0xFF00BB00, brightYellow = 0xFFFFFF55,
        brightBlue = 0xFF0072AE, brightMagenta = 0xFFFF55FF, brightCyan = 0xFF55FFFF, brightWhite = 0xFFFFFFFF
    )

    // 58–60: Solarized Dark, Solarized Light, Silver Aerogel
    val SolarizedDark = scheme(
        id = "solarized_dark", name = "Solarized Dark",
        bg = 0xFF002B36, fg = 0xFF839496, cursor = 0xFF93A1A1,
        black = 0xFF073642, red = 0xFFDC322F, green = 0xFF859900, yellow = 0xFFB58900,
        blue = 0xFF268BD2, magenta = 0xFFD33682, cyan = 0xFF2AA198, white = 0xFFEEE8D5,
        brightBlack = 0xFF002B36, brightRed = 0xFFCB4B16, brightGreen = 0xFF586E75, brightYellow = 0xFF657B83,
        brightBlue = 0xFF839496, brightMagenta = 0xFF6C71C4, brightCyan = 0xFF93A1A1, brightWhite = 0xFFFDF6E3
    )
    val SolarizedLight = scheme(
        id = "solarized_light", name = "Solarized Light",
        bg = 0xFFFDF6E3, fg = 0xFF586E75, cursor = 0xFF657B83,
        black = 0xFF073642, red = 0xFFDC322F, green = 0xFF859900, yellow = 0xFFB58900,
        blue = 0xFF268BD2, magenta = 0xFFD33682, cyan = 0xFF2AA198, white = 0xFFEEE8D5,
        brightBlack = 0xFF002B36, brightRed = 0xFFCB4B16, brightGreen = 0xFF586E75, brightYellow = 0xFF657B83,
        brightBlue = 0xFF839496, brightMagenta = 0xFF6C71C4, brightCyan = 0xFF93A1A1, brightWhite = 0xFF586E75
    )
    val SilverAerogel = scheme(
        id = "silver_aerogel", name = "Silver Aerogel",
        bg = 0xFF7F7F7F, fg = 0xFF000000, cursor = 0xFFE5E5E5,
        black = 0xFF000000, red = 0xFFCC0000, green = 0xFF00A600, yellow = 0xFF999900,
        blue = 0xFF0000B2, magenta = 0xFFB200B2, cyan = 0xFF00A6B2, white = 0xFFBFBFBF,
        brightBlack = 0xFF404040, brightRed = 0xFFE50000, brightGreen = 0xFF00D900, brightYellow = 0xFFE5E500,
        brightBlue = 0xFF0000FF, brightMagenta = 0xFFE500E5, brightCyan = 0xFF00E5E5, brightWhite = 0xFFFFFFFF
    )

    // 61–64: Dracula, Monokai, Nord Light, Nord Dark
    val Dracula = scheme(
        id = "dracula", name = "Dracula",
        bg = 0xFF282A36, fg = 0xFFF8F8F2, cursor = 0xFF50FA7B,
        black = 0xFF21222C, red = 0xFFFF5555, green = 0xFF50FA7B, yellow = 0xFFF1FA8C,
        blue = 0xFFBD93F9, magenta = 0xFFFF79C6, cyan = 0xFF8BE9FD, white = 0xFFF8F8F2,
        brightBlack = 0xFF6272A4, brightRed = 0xFFFF6E6E, brightGreen = 0xFF69FF94, brightYellow = 0xFFFFFFA5,
        brightBlue = 0xFFD6ACFF, brightMagenta = 0xFFFF92DF, brightCyan = 0xFFA4FFFF, brightWhite = 0xFFFFFFFF
    )
    val Monokai = scheme(
        id = "monokai", name = "Monokai",
        bg = 0xFF141414, fg = 0xFFF8F8F2, cursor = 0xFFA6E22E,
        black = 0xFF272822, red = 0xFFF92672, green = 0xFFA6E22E, yellow = 0xFFF4BF75,
        blue = 0xFF66D9EF, magenta = 0xFFAE81FF, cyan = 0xFFA1EFE4, white = 0xFFF8F8F2,
        brightBlack = 0xFF75715E, brightRed = 0xFFF92672, brightGreen = 0xFFA6E22E, brightYellow = 0xFFF4BF75,
        brightBlue = 0xFF66D9EF, brightMagenta = 0xFFAE81FF, brightCyan = 0xFFA1EFE4, brightWhite = 0xFFF9F8F5
    )
    val NordLight = scheme(
        id = "nord_light", name = "Nord Light",
        bg = 0xFFE5E9F0, fg = 0xFF2E3440, cursor = 0xFF5E81AC,
        black = 0xFF3B4252, red = 0xFFBF616A, green = 0xFFA3BE8C, yellow = 0xFFD08770,
        blue = 0xFF5E81AC, magenta = 0xFFB48EAD, cyan = 0xFF88C0D0, white = 0xFF4C566A,
        brightBlack = 0xFF616E88, brightRed = 0xFFBF616A, brightGreen = 0xFF8FBCBB, brightYellow = 0xFFD08770,
        brightBlue = 0xFF5E81AC, brightMagenta = 0xFFB48EAD, brightCyan = 0xFF81A1C1, brightWhite = 0xFF2E3440
    )
    val NordDark = scheme(
        id = "nord_dark", name = "Nord Dark",
        bg = 0xFF2E3440, fg = 0xFFD8DEE9, cursor = 0xFF88C0D0,
        black = 0xFF3B4252, red = 0xFFBF616A, green = 0xFFA3BE8C, yellow = 0xFFEBCB8B,
        blue = 0xFF81A1C1, magenta = 0xFFB48EAD, cyan = 0xFF88C0D0, white = 0xFFE5E9F0,
        brightBlack = 0xFF4C566A, brightRed = 0xFFBF616A, brightGreen = 0xFFA3BE8C, brightYellow = 0xFFEBCB8B,
        brightBlue = 0xFF81A1C1, brightMagenta = 0xFFB48EAD, brightCyan = 0xFF8FBCBB, brightWhite = 0xFFECEFF4
    )

    val allThemes: List<TerminalColorScheme> = listOf(
        TermiusDark, TermiusLight,
        FlexokiDark, FlexokiLight,
        KanagawaWave, KanagawaDragon, KanagawaLotus,
        HackerBlue, HackerGreen, HackerRed,
        EverforestDark, EverforestLight,
        NightOwl, LightOwl,
        Aura,
        RosePine, RosePineDawn, RosePineMoon,
        Cobalt2,
        OctocatDark, OctocatLight,
        AyuDark, AyuLight,
        Cyberpunk, CyberpunkScarlet,
        RomaniaNight, RomaniaDay,
        Aubergine, PeachFresh,
        Theme1984Dark, Theme1984Light,
        WinterNight, WinterDay,
        TokyoNight, TokyoDay,
        CatppuccinLatte, CatppuccinMocha,
        Diwali, Movember,
        AtomOneDark, AtomOneLight,
        Halloween, DiaDeMuertos,
        GruvboxDark, GruvboxLight,
        MaterialDark, MaterialLight,
        Manhattan, PlasticWorld, Basic,
        Homebrew, Grass, ManPage, Novel, Ocean, Pro, RedSands,
        SolarizedDark, SolarizedLight, SilverAerogel,
        Dracula, Monokai,
        NordLight, NordDark
    )

    fun byId(id: String?): TerminalColorScheme = when (id) {
        "monokai_pro" -> Monokai
        "nord" -> NordDark
        "one_dark" -> AtomOneDark
        else -> allThemes.firstOrNull { it.id == id } ?: TermiusDark
    }
}
