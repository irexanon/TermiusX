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
    selection: Long = ((cursor and 0x00FFFFFFL) or 0x80000000L),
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
    return TerminalColorScheme(
        id = id,
        name = name,
        background = Color(bg),
        foreground = Color(fg),
        cursor = Color(cursor),
        selection = Color(selection),
        ansiColors = listOf(
            Color(black), Color(red), Color(green), Color(yellow),
            Color(blue), Color(magenta), Color(cyan), Color(white),
            Color(brightBlack), Color(brightRed), Color(brightGreen), Color(brightYellow),
            Color(brightBlue), Color(brightMagenta), Color(brightCyan), Color(brightWhite)
        )
    )
}

object TerminalThemes {
    val TermiusDark = scheme(
        id = "termius_dark", name = "Midnight Dark",
        bg = 0xFF141729, fg = 0xFF21B568, cursor = 0xFF21B568, selection = 0x8021B568,
        black = 0xFF343851, red = 0xFFF24E50, green = 0xFF008463, yellow = 0xFFECA855,
        blue = 0xFF08639F, magenta = 0xFFC13282, cyan = 0xFF2091F6, white = 0xFFE2E3E8,
        brightBlack = 0xFF8D91A5, brightRed = 0xFFFF7375, brightGreen = 0xFF3ED7BE, brightYellow = 0xFFFDC47D,
        brightBlue = 0xFF6BA0C3, brightMagenta = 0xFFFF7DC5, brightCyan = 0xFF44A7FF, brightWhite = 0xFFFFFFFF
    )
    val TermiusLight = scheme(
        id = "termius_light", name = "Porcelain Light",
        bg = 0xFFD5DDE0, fg = 0xFF32364A, cursor = 0xFF32364A, selection = 0x8032364A,
        black = 0xFF141729, red = 0xFFF24E50, green = 0xFF198C51, yellow = 0xFFF8AA4B,
        blue = 0xFF004878, magenta = 0xFF8F3C91, cyan = 0xFF2091F6, white = 0xFFEEEEEE,
        brightBlack = 0xFF3E4257, brightRed = 0xFFFF7375, brightGreen = 0xFF21B568, brightYellow = 0xFFFDC47D,
        brightBlue = 0xFF1D6DA2, brightMagenta = 0xFFFF7DC5, brightCyan = 0xFF44A7FF, brightWhite = 0xFFFFFFFF
    )
    val FlexokiDark = scheme(
        id = "flexoki_dark", name = "Flexoki Dark",
        bg = 0xFF100F0F, fg = 0xFFCECDC3, cursor = 0xFFCECDC3, selection = 0x80CECDC3,
        black = 0xFF100F0F, red = 0xFFAF3029, green = 0xFF66800B, yellow = 0xFFAD8301,
        blue = 0xFF205EA6, magenta = 0xFFA02F6F, cyan = 0xFF24837B, white = 0xFF878580,
        brightBlack = 0xFF6F6E69, brightRed = 0xFFD14D41, brightGreen = 0xFF879A39, brightYellow = 0xFFD0A215,
        brightBlue = 0xFF4385BE, brightMagenta = 0xFFCE5D97, brightCyan = 0xFF3AA99F, brightWhite = 0xFFCECDC3
    )
    val FlexokiLight = scheme(
        id = "flexoki_light", name = "Flexoki Light",
        bg = 0xFFFFFCF0, fg = 0xFF100F0F, cursor = 0xFF100F0F, selection = 0x80100F0F,
        black = 0xFF100F0F, red = 0xFFD14D41, green = 0xFF879A39, yellow = 0xFFD0A215,
        blue = 0xFF4385BE, magenta = 0xFFCE5D97, cyan = 0xFF3AA99F, white = 0xFFFFFCF0,
        brightBlack = 0xFF6F6E69, brightRed = 0xFFAF3029, brightGreen = 0xFF66800B, brightYellow = 0xFFAD8301,
        brightBlue = 0xFF205EA6, brightMagenta = 0xFFA02F6F, brightCyan = 0xFF24837B, brightWhite = 0xFFF2F0E5
    )
    val KanagawaWave = scheme(
        id = "kanagawa_wave", name = "Kanagawa Wave",
        bg = 0xFF1F1F28, fg = 0xFFDCD7BA, cursor = 0xFFC8C093, selection = 0x80D7BA80,
        black = 0xFF16161D, red = 0xFFC34043, green = 0xFF5D864D, yellow = 0xFFC0A36E,
        blue = 0xFF7E9CD8, magenta = 0xFF6F549B, cyan = 0xFF6A9589, white = 0xFFC8C093,
        brightBlack = 0xFF727169, brightRed = 0xFFE9585B, brightGreen = 0xFF98BB6C, brightYellow = 0xFFE6C384,
        brightBlue = 0xFF7FB4CA, brightMagenta = 0xFFA18BC4, brightCyan = 0xFF8BC5B9, brightWhite = 0xFFDCD7BA
    )
    val KanagawaDragon = scheme(
        id = "kanagawa_dragon", name = "Kanagawa Dragon",
        bg = 0xFF181616, fg = 0xFFC5C9C5, cursor = 0xFFC8C093, selection = 0x80C9C580,
        black = 0xFF0D0C0C, red = 0xFFC4746E, green = 0xFF596F44, yellow = 0xFFC4B28A,
        blue = 0xFF8BA4B0, magenta = 0xFF9C5F9F, cyan = 0xFF5A948F, white = 0xFFE6E2C7,
        brightBlack = 0xFFA6A69C, brightRed = 0xFFE88A83, brightGreen = 0xFF9CCD9C, brightYellow = 0xFFE6C384,
        brightBlue = 0xFF7FB4CA, brightMagenta = 0xFFD7BDD9, brightCyan = 0xFF77C7C0, brightWhite = 0xFFFFFAD9
    )
    val KanagawaLotus = scheme(
        id = "kanagawa_lotus", name = "Kanagawa Lotus",
        bg = 0xFFF2ECBC, fg = 0xFF545464, cursor = 0xFF43436C, selection = 0x80546480,
        black = 0xFF1F1F28, red = 0xFFC84053, green = 0xFF6F894E, yellow = 0xFFCBBC41,
        blue = 0xFF4871AF, magenta = 0xFFE56792, cyan = 0xFF5FA99C, white = 0xFF545464,
        brightBlack = 0xFF555448, brightRed = 0xFFE65569, brightGreen = 0xFF88A760, brightYellow = 0xFFE5D978,
        brightBlue = 0xFF6693BF, brightMagenta = 0xFFC299FF, brightCyan = 0xFF7CC4B0, brightWhite = 0xFF43436C
    )
    val HackerBlue = scheme(
        id = "hacker_blue", name = "Hacker Blue",
        bg = 0xFF010515, fg = 0xFF11B7FF, cursor = 0xFF10B6FF, selection = 0x80C1E4FF,
        black = 0xFF1E2644, red = 0xFF0D7EAF, green = 0xFF529CBD, yellow = 0xFF00608A,
        blue = 0xFF034765, magenta = 0xFF648593, cyan = 0xFF7AD6FF, white = 0xFFD1F1FF,
        brightBlack = 0xFF2F385A, brightRed = 0xFF0FBDFF, brightGreen = 0xFF6FB7D3, brightYellow = 0xFF43C3F4,
        brightBlue = 0xFF5CC0E6, brightMagenta = 0xFF7AB2C7, brightCyan = 0xFF4DCEFF, brightWhite = 0xFFFEFEFE
    )
    val HackerGreen = scheme(
        id = "hacker_green", name = "Hacker Green",
        bg = 0xFF020F01, fg = 0xFF16B10E, cursor = 0xFF15D00D, selection = 0x80D4FFC1,
        black = 0xFF243128, red = 0xFF14AF0D, green = 0xFF86CE83, yellow = 0xFF068A00,
        blue = 0xFF50BE4B, magenta = 0xFF4B7649, cyan = 0xFFA8F0A4, white = 0xFFD6FCD4,
        brightBlack = 0xFF36463B, brightRed = 0xFF28F11D, brightGreen = 0xFF90E08B, brightYellow = 0xFF4CF443,
        brightBlue = 0xFF63E65C, brightMagenta = 0xFFA8D9A5, brightCyan = 0xFF59EA51, brightWhite = 0xFFFEFEFE
    )
    val HackerRed = scheme(
        id = "hacker_red", name = "Hacker Red",
        bg = 0xFF200000, fg = 0xFFB10E0E, cursor = 0xFFB00D0D, selection = 0x80EBC1FF,
        black = 0xFF381313, red = 0xFFB00D0D, green = 0xFF5D2020, yellow = 0xFF890000,
        blue = 0xFFBE4A4A, magenta = 0xFF7A3B3B, cyan = 0xFFFF7979, white = 0xFFFFD2D2,
        brightBlack = 0xFF993F3F, brightRed = 0xFFFF1111, brightGreen = 0xFFD26D6D, brightYellow = 0xFFF54242,
        brightBlue = 0xFFE55B5B, brightMagenta = 0xFFC87B7B, brightCyan = 0xFFFF4D4D, brightWhite = 0xFFFEFEFE
    )
    val EverforestDark = scheme(
        id = "everforest_dark", name = "Everforest Dark",
        bg = 0xFF282E32, fg = 0xFFD3C6AA, cursor = 0xFFD3C6AA, selection = 0x80D3C6AA,
        black = 0xFF42494E, red = 0xFFA1484A, green = 0xFF778E54, yellow = 0xFFBA9E68,
        blue = 0xFF388084, magenta = 0xFF906378, cyan = 0xFF6CA37A, white = 0xFFC0DAC6,
        brightBlack = 0xFF575656, brightRed = 0xFFE67E80, brightGreen = 0xFFA7C080, brightYellow = 0xFFDBBC7F,
        brightBlue = 0xFF7FBBB3, brightMagenta = 0xFFD699B6, brightCyan = 0xFF83C092, brightWhite = 0xFFE8F4EB
    )
    val EverforestLight = scheme(
        id = "everforest_light", name = "Everforest Light",
        bg = 0xFFFEFBF1, fg = 0xFF5C6A72, cursor = 0xFF5C6A72, selection = 0x805C6A72,
        black = 0xFF42494E, red = 0xFFD2413E, green = 0xFF919D45, yellow = 0xFFD89902,
        blue = 0xFF2B7BA7, magenta = 0xFFBC72A5, cyan = 0xFF50B08C, white = 0xFFC8D0C9,
        brightBlack = 0xFF575656, brightRed = 0xFFE67E80, brightGreen = 0xFFA7C080, brightYellow = 0xFFDBBC7F,
        brightBlue = 0xFF7FBBB3, brightMagenta = 0xFFD699B6, brightCyan = 0xFF83C092, brightWhite = 0xFFD7E2D8
    )
    val NightOwl = scheme(
        id = "night_owl", name = "Night Owl",
        bg = 0xFF011627, fg = 0xFFD6DEEB, cursor = 0xFF80A4C2, selection = 0x80D6DEEB,
        black = 0xFF072945, red = 0xFFEF5350, green = 0xFF22DA6E, yellow = 0xFFC5E478,
        blue = 0xFF82AAFF, magenta = 0xFFC792EA, cyan = 0xFF21C7A8, white = 0xFFE1F1FF,
        brightBlack = 0xFF575656, brightRed = 0xFFFF7472, brightGreen = 0xFF40FA8D, brightYellow = 0xFFFFEB95,
        brightBlue = 0xFFA0BEFF, brightMagenta = 0xFFDAA4FF, brightCyan = 0xFF7FDBCA, brightWhite = 0xFFFFFFFF
    )
    val LightOwl = scheme(
        id = "light_owl", name = "Light Owl",
        bg = 0xFFFBFBFB, fg = 0xFF403F53, cursor = 0xFF90A7B2, selection = 0x80403F53,
        black = 0xFF403F53, red = 0xFFDE3D3B, green = 0xFF08916A, yellow = 0xFFE0AF02,
        blue = 0xFF288ED7, magenta = 0xFFD6438A, cyan = 0xFF2AA298, white = 0xFFE8E5E5,
        brightBlack = 0xFF57566D, brightRed = 0xFFFA5D5B, brightGreen = 0xFF1ABF90, brightYellow = 0xFFF4C315,
        brightBlue = 0xFF3CA3EC, brightMagenta = 0xFFF559A4, brightCyan = 0xFF39C6BA, brightWhite = 0xFFF6F6F6
    )
    val Aura = scheme(
        id = "aura", name = "Aura",
        bg = 0xFF21202E, fg = 0xFFEDECEE, cursor = 0xFFEDECEE, selection = 0x80EDECEE,
        black = 0xFF1C1B22, red = 0xFFFF6767, green = 0xFF4DEEB8, yellow = 0xFFF4BE77,
        blue = 0xFF5B72EE, magenta = 0xFFA277FF, cyan = 0xFF51FAFA, white = 0xFFDDDBFA,
        brightBlack = 0xFF4D4D4D, brightRed = 0xFFFFA285, brightGreen = 0xFF99FFDD, brightYellow = 0xFFFFD49D,
        brightBlue = 0xFF8296FF, brightMagenta = 0xFFB592FF, brightCyan = 0xFF8CFFFF, brightWhite = 0xFFFFFFFF
    )
    val RosePine = scheme(
        id = "rose_pine", name = "Rosé Pine",
        bg = 0xFF191724, fg = 0xFFE0DEF4, cursor = 0xFFE0DEF4, selection = 0x80E0DEF4,
        black = 0xFF26233A, red = 0xFFBE5D78, green = 0xFF78B1BB, yellow = 0xFFE4AD5F,
        blue = 0xFF266782, magenta = 0xFF9C7AC5, cyan = 0xFFC28987, white = 0xFFE0DEF4,
        brightBlack = 0xFF6E6A86, brightRed = 0xFFEB6F92, brightGreen = 0xFF9CCFD8, brightYellow = 0xFFF6C177,
        brightBlue = 0xFF4386A1, brightMagenta = 0xFFD5B2FF, brightCyan = 0xFFEBBCBA, brightWhite = 0xFFF0EEFF
    )
    val RosePineDawn = scheme(
        id = "rose_pine_dawn", name = "Rosé Pine Dawn",
        bg = 0xFFFAF4ED, fg = 0xFF575279, cursor = 0xFF575279, selection = 0x80575279,
        black = 0xFFC9C0B9, red = 0xFFB4637A, green = 0xFF56949F, yellow = 0xFFEA9D34,
        blue = 0xFF286983, magenta = 0xFF875FB5, cyan = 0xFFC47874, white = 0xFF3E3A5B,
        brightBlack = 0xFFE5DCD3, brightRed = 0xFFE8829F, brightGreen = 0xFFA0D5DF, brightYellow = 0xFFF6C177,
        brightBlue = 0xFF46AFD9, brightMagenta = 0xFFBE96EC, brightCyan = 0xFFDD8F8C, brightWhite = 0xFFAAA2E2
    )
    val RosePineMoon = scheme(
        id = "rose_pine_moon", name = "Rosé Pine Moon",
        bg = 0xFF232136, fg = 0xFFE0DEF4, cursor = 0xFFE0DEF4, selection = 0x80E0DEF4,
        black = 0xFF393552, red = 0xFFBE5D78, green = 0xFF78B1BB, yellow = 0xFFE4AD5F,
        blue = 0xFF307997, magenta = 0xFF9C7AC5, cyan = 0xFFDA8C8A, white = 0xFFE0DEF4,
        brightBlack = 0xFF6E6A86, brightRed = 0xFFEB6F92, brightGreen = 0xFF9CCFD8, brightYellow = 0xFFF6C177,
        brightBlue = 0xFF3E8FB0, brightMagenta = 0xFFD5B2FF, brightCyan = 0xFFEBBCBA, brightWhite = 0xFFF0EEFF
    )
    val Cobalt2 = scheme(
        id = "cobalt2", name = "Cobalt2",
        bg = 0xFF132738, fg = 0xFFFFFFFF, cursor = 0xFFF0CC09, selection = 0x80FFFFFF,
        black = 0xFF000000, red = 0xFFFF0000, green = 0xFF38DE21, yellow = 0xFFFFE50A,
        blue = 0xFF1460D2, magenta = 0xFFFF4387, cyan = 0xFF00BBBB, white = 0xFFCFCFCF,
        brightBlack = 0xFF555555, brightRed = 0xFFFF757A, brightGreen = 0xFF69FB79, brightYellow = 0xFFFFF285,
        brightBlue = 0xFF77ADFF, brightMagenta = 0xFFFF92CC, brightCyan = 0xFF6BFFFF, brightWhite = 0xFFFFFFFF
    )
    val OctocatDark = scheme(
        id = "octocat_dark", name = "Octocat Dark",
        bg = 0xFF101216, fg = 0xFF8B949E, cursor = 0xFFC9D1D9, selection = 0x808B949E,
        black = 0xFF000000, red = 0xFFF78166, green = 0xFF56D364, yellow = 0xFFE3B341,
        blue = 0xFF6CA4F8, magenta = 0xFFDB61A2, cyan = 0xFF2B7489, white = 0xFFDADADA,
        brightBlack = 0xFF4D4D4D, brightRed = 0xFFFFB5A5, brightGreen = 0xFF69FB79, brightYellow = 0xFFFFCF5F,
        brightBlue = 0xFFB0D0FF, brightMagenta = 0xFFFF92CC, brightCyan = 0xFF54D8FF, brightWhite = 0xFFFFFFFF
    )
    val OctocatLight = scheme(
        id = "octocat_light", name = "Octocat Light",
        bg = 0xFFF4F4F4, fg = 0xFF3E3E3E, cursor = 0xFF3F3F3F, selection = 0x803E3E3E,
        black = 0xFF000000, red = 0xFF970B16, green = 0xFF07962A, yellow = 0xFFF1D007,
        blue = 0xFF0053B9, magenta = 0xFFE94691, cyan = 0xFF89D1EC, white = 0xFFDFDDDD,
        brightBlack = 0xFF666666, brightRed = 0xFFDE0000, brightGreen = 0xFF87D5A2, brightYellow = 0xFFFFE689,
        brightBlue = 0xFF2E6CBA, brightMagenta = 0xFFFFA29F, brightCyan = 0xFF1CFAFE, brightWhite = 0xFFFFFFFF
    )
    val AyuDark = scheme(
        id = "ayu_dark", name = "Ayu Dark",
        bg = 0xFF0F1419, fg = 0xFFE6E1CF, cursor = 0xFFF29718, selection = 0x80E6E1CF,
        black = 0xFF000000, red = 0xFFFF3333, green = 0xFFB8CC52, yellow = 0xFFDBB012,
        blue = 0xFF36A3D9, magenta = 0xFFDF7A80, cyan = 0xFF6CEEDF, white = 0xFFABABAB,
        brightBlack = 0xFF323232, brightRed = 0xFFFF8181, brightGreen = 0xFFEAFE84, brightYellow = 0xFFFFE174,
        brightBlue = 0xFF68D5FF, brightMagenta = 0xFFFFA3AA, brightCyan = 0xFF94FFF1, brightWhite = 0xFFFFFFFF
    )
    val AyuLight = scheme(
        id = "ayu_light", name = "Ayu Light",
        bg = 0xFFFAFAFA, fg = 0xFF5C6773, cursor = 0xFFFF6A00, selection = 0x805C6773,
        black = 0xFF000000, red = 0xFFFF3333, green = 0xFF319900, yellow = 0xFFF29718,
        blue = 0xFF41A6D9, magenta = 0xFFE07EAD, cyan = 0xFF1DD1B0, white = 0xFFDFDDDD,
        brightBlack = 0xFF323232, brightRed = 0xFFFF5959, brightGreen = 0xFFB8E532, brightYellow = 0xFFFFC94A,
        brightBlue = 0xFF73D8FF, brightMagenta = 0xFFFFA3AA, brightCyan = 0xFF7FF1CB, brightWhite = 0xFFFFFFFF
    )
    val Cyberpunk = scheme(
        id = "cyberpunk", name = "Cyberpunk",
        bg = 0xFF332A57, fg = 0xFFE5E5E5, cursor = 0xFF21F6BC, selection = 0x80E5E5E5,
        black = 0xFF100C1D, red = 0xFFFF7092, green = 0xFF01DA7F, yellow = 0xFFDDD84F,
        blue = 0xFF00A0D6, magenta = 0xFFBE4EEE, cyan = 0xFF28E3CC, white = 0xFFEAEAEA,
        brightBlack = 0xFF221B3A, brightRed = 0xFFFF9999, brightGreen = 0xFF00F890, brightYellow = 0xFFFFF787,
        brightBlue = 0xFF28BFE9, brightMagenta = 0xFFE4A7FF, brightCyan = 0xFF95FFF2, brightWhite = 0xFFFFFFFF
    )
    val CyberpunkScarlet = scheme(
        id = "cyberpunk_scarlet", name = "Cyberpunk Scarlet",
        bg = 0xFF101116, fg = 0xFFFF0055, cursor = 0xFF00FFC8, selection = 0x80FF0055,
        black = 0xFF272831, red = 0xFFC5123D, green = 0xFF019540, yellow = 0xFFFFED30,
        blue = 0xFF00B0FF, magenta = 0xFFC77BFF, cyan = 0xFF4AE3C2, white = 0xFF6E7281,
        brightBlack = 0xFF3F4352, brightRed = 0xFFFF8AA4, brightGreen = 0xFF44D884, brightYellow = 0xFFFFF7AC,
        brightBlue = 0xFFC2ECFF, brightMagenta = 0xFFE6AEFE, brightCyan = 0xFF7BFFE2, brightWhite = 0xFFFFFFFF
    )
    val RomaniaNight = scheme(
        id = "romania_night", name = "Romania Night",
        bg = 0xFF0B141F, fg = 0xFFF5F5EA, cursor = 0xFFF7D382, selection = 0x80F5F5EA,
        black = 0xFF0B141F, red = 0xFFB50011, green = 0xFF124150, yellow = 0xFF8D562D,
        blue = 0xFF444F60, magenta = 0xFF5B2928, cyan = 0xFF80252D, white = 0xFF917D7C,
        brightBlack = 0xFF1D2D41, brightRed = 0xFFDE1016, brightGreen = 0xFFB16749, brightYellow = 0xFFD74D29,
        brightBlue = 0xFFE69148, brightMagenta = 0xFFC2B1AD, brightCyan = 0xFFF7D382, brightWhite = 0xFFF5F5EA
    )
    val RomaniaDay = scheme(
        id = "romania_day", name = "Romania Day",
        bg = 0xFFF5E8E7, fg = 0xFF632228, cursor = 0xFFD7B25E, selection = 0x80632228,
        black = 0xFF300F0D, red = 0xFFB50011, green = 0xFF1C817B, yellow = 0xFFB4A667,
        blue = 0xFF798CB1, magenta = 0xFFCF7751, cyan = 0xFFFD7D89, white = 0xFFBFB3A4,
        brightBlack = 0xFF5B2C29, brightRed = 0xFF000000, brightGreen = 0xFF5BC2B1, brightYellow = 0xFFFFCD87,
        brightBlue = 0xFFE69148, brightMagenta = 0xFFC2B1AD, brightCyan = 0xFFDDB763, brightWhite = 0xFFFFFEFD
    )
    val Aubergine = scheme(
        id = "aubergine", name = "Aubergine",
        bg = 0xFF2C001E, fg = 0xFFEEEEEC, cursor = 0xFFBBBBBB, selection = 0x80EEEEEC,
        black = 0xFF47233B, red = 0xFFAE3120, green = 0xFF4E9A06, yellow = 0xFFC4A000,
        blue = 0xFF3465A4, magenta = 0xFF8F6696, cyan = 0xFF5DBDAC, white = 0xFFCDC2B6,
        brightBlack = 0xFF682E59, brightRed = 0xFFE95420, brightGreen = 0xFF8AE234, brightYellow = 0xFFFCE94F,
        brightBlue = 0xFF729FCF, brightMagenta = 0xFFB188AD, brightCyan = 0xFF34E2E2, brightWhite = 0xFFEEEEEC
    )
    val PeachFresh = scheme(
        id = "peach_fresh", name = "Peach Fresh",
        bg = 0xFFF5C19E, fg = 0xFF520701, cursor = 0xFFB33A00, selection = 0x80E67601,
        black = 0xFF220200, red = 0xFFCB4434, green = 0xFF65A06A, yellow = 0xFFE6A200,
        blue = 0xFF3C5672, magenta = 0xFF7A1A48, cyan = 0xFF517E9A, white = 0xFFFDDAC3,
        brightBlack = 0xFF61201B, brightRed = 0xFFDB6355, brightGreen = 0xFF7DB882, brightYellow = 0xFFFFCF5C,
        brightBlue = 0xFF5F7C9D, brightMagenta = 0xFFD06397, brightCyan = 0xFF82ADC9, brightWhite = 0xFFFFFFFF
    )
    val Theme1984Dark = scheme(
        id = "1984_dark", name = "1984 Dark",
        bg = 0xFF0D1030, fg = 0xFFDEDEE1, cursor = 0xFFDEDEE1, selection = 0x80DEDEE1,
        black = 0xFF2A2A54, red = 0xFFDB229D, green = 0xFF89B15C, yellow = 0xFFDDCA34,
        blue = 0xFF377FD2, magenta = 0xFFC124DB, cyan = 0xFF4497A2, white = 0xFFDEDEF4,
        brightBlack = 0xFF363666, brightRed = 0xFFFD27B5, brightGreen = 0xFF9ED262, brightYellow = 0xFFF3E049,
        brightBlue = 0xFF44A6E0, brightMagenta = 0xFFE42CF4, brightCyan = 0xFF6BCDDA, brightWhite = 0xFFECECF9
    )
    val Theme1984Light = scheme(
        id = "1984_light", name = "1984 Light",
        bg = 0xFFE4ECF4, fg = 0xFF353247, cursor = 0xFF353247, selection = 0x80353247,
        black = 0xFF1F2022, red = 0xFFF93BB8, green = 0xFF2CB569, yellow = 0xFFEA9033,
        blue = 0xFF0380D9, magenta = 0xFFCF29EA, cyan = 0xFF0698A4, white = 0xFFDEDEF4,
        brightBlack = 0xFF1F2022, brightRed = 0xFFFF89D6, brightGreen = 0xFF59D08E, brightYellow = 0xFFFFB76D,
        brightBlue = 0xFF6DC2FF, brightMagenta = 0xFFE26EFF, brightCyan = 0xFF3BCFDB, brightWhite = 0xFFFBFBFE
    )
    val WinterNight = scheme(
        id = "winter_night", name = "Winter Night",
        bg = 0xFF00192C, fg = 0xFFE4D5CC, cursor = 0xFFF8CFA6, selection = 0x80E4D5CC,
        black = 0xFF1E2C37, red = 0xFF933911, green = 0xFF51876B, yellow = 0xFFCC9867,
        blue = 0xFF3E5F7E, magenta = 0xFF82658A, cyan = 0xFF7CB298, white = 0xFFF9EDCC,
        brightBlack = 0xFF35424C, brightRed = 0xFFD85751, brightGreen = 0xFF7B9A8A, brightYellow = 0xFFE7CF91,
        brightBlue = 0xFF6098AA, brightMagenta = 0xFFB690E6, brightCyan = 0xFF94D2B5, brightWhite = 0xFFFFF9EA
    )
    val WinterDay = scheme(
        id = "winter_day", name = "Winter Day",
        bg = 0xFFECE3D1, fg = 0xFF1A2720, cursor = 0xFF5C6370, selection = 0x80ABB2BF,
        black = 0xFF685B3F, red = 0xFF9C3B12, green = 0xFF5A9F79, yellow = 0xFFDCA067,
        blue = 0xFF546F88, magenta = 0xFF5D4864, cyan = 0xFF2E8E9A, white = 0xFFD1C6AF,
        brightBlack = 0xFF857554, brightRed = 0xFFB26848, brightGreen = 0xFF7CB596, brightYellow = 0xFFFFC48D,
        brightBlue = 0xFF6D8FB0, brightMagenta = 0xFFD3B3DD, brightCyan = 0xFF56B6C2, brightWhite = 0xFFFFF7E4
    )
    val TokyoNight = scheme(
        id = "tokyo_night", name = "Tokyo Night",
        bg = 0xFF1A1B26, fg = 0xFFCDD6FF, cursor = 0xFFC0CAF5, selection = 0x80C0CAF5,
        black = 0xFF373947, red = 0xFFF7768E, green = 0xFF92BA68, yellow = 0xFFE8BE80,
        blue = 0xFF5D91FF, magenta = 0xFFA079E5, cyan = 0xFF7DCFFF, white = 0xFF6D759A,
        brightBlack = 0xFF414868, brightRed = 0xFFFF8DA2, brightGreen = 0xFFB8E785, brightYellow = 0xFFFFD292,
        brightBlue = 0xFF739FFF, brightMagenta = 0xFFB288FF, brightCyan = 0xFFB1E2FF, brightWhite = 0xFFDBE2FF
    )
    val TokyoDay = scheme(
        id = "tokyo_day", name = "Tokyo Day",
        bg = 0xFFE1E2E7, fg = 0xFF2F54A8, cursor = 0xFF3760BF, selection = 0x803760BF,
        black = 0xFFF4F4FB, red = 0xFFF52A65, green = 0xFF506D31, yellow = 0xFFA07433,
        blue = 0xFF4782D4, magenta = 0xFF9854F1, cyan = 0xFF004B65, white = 0xFF465484,
        brightBlack = 0xFFBFC2D0, brightRed = 0xFFFF6692, brightGreen = 0xFF819966, brightYellow = 0xFF9F8662,
        brightBlue = 0xFF5898F0, brightMagenta = 0xFFCBA4FF, brightCyan = 0xFF00A6DE, brightWhite = 0xFFB6C4F9
    )
    val CatppuccinLatte = scheme(
        id = "catppuccin_latte", name = "Catppuccin Latte",
        bg = 0xFFEFF1F5, fg = 0xFF4C4F69, cursor = 0xFFDC8A78, selection = 0x80DC8A78,
        black = 0xFF5C5F77, red = 0xFFC41037, green = 0xFF389524, yellow = 0xFFD58515,
        blue = 0xFF3167D2, magenta = 0xFFD26EB7, cyan = 0xFF09908E, white = 0xFFACB0BE,
        brightBlack = 0xFF7A7D92, brightRed = 0xFFE6224C, brightGreen = 0xFF4CB435, brightYellow = 0xFFEB9926,
        brightBlue = 0xFF2F75FF, brightMagenta = 0xFFFF99E3, brightCyan = 0xFF1EABB3, brightWhite = 0xFFD3D7E3
    )
    val CatppuccinMocha = scheme(
        id = "catppuccin_mocha", name = "Catppuccin Mocha",
        bg = 0xFF1E1E2E, fg = 0xFFCDD6F4, cursor = 0xFFF5E0DC, selection = 0x80F5E0DC,
        black = 0xFF45475A, red = 0xFFAD626B, green = 0xFF95CB91, yellow = 0xFFB09E76,
        blue = 0xFF4C82D9, magenta = 0xFFBC81AE, cyan = 0xFF71B2AA, white = 0xFF5A5D74,
        brightBlack = 0xFF64698A, brightRed = 0xFFFB99B4, brightGreen = 0xFFAEECA9, brightYellow = 0xFFFFE7B4,
        brightBlue = 0xFF67BFFF, brightMagenta = 0xFFFFCCF1, brightCyan = 0xFFA2F3E5, brightWhite = 0xFFD7DDF3
    )
    val Diwali = scheme(
        id = "diwali", name = "Diwali",
        bg = 0xFF311652, fg = 0xFFFDF6F6, cursor = 0xFFFFA900, selection = 0x80FFA900,
        black = 0xFF1E0B34, red = 0xFFAD0656, green = 0xFF00B45D, yellow = 0xFFF8D203,
        blue = 0xFF4548E1, magenta = 0xFFE869EA, cyan = 0xFF00D5DD, white = 0xFF856DA2,
        brightBlack = 0xFF5A3F7E, brightRed = 0xFFF02889, brightGreen = 0xFF35EF96, brightYellow = 0xFFFFE769,
        brightBlue = 0xFF7578FF, brightMagenta = 0xFFFC99FF, brightCyan = 0xFF47EEF4, brightWhite = 0xFFF8EFFF
    )
    val Movember = scheme(
        id = "movember", name = "Movember",
        bg = 0xFF1F0900, fg = 0xFFFFE7C3, cursor = 0xFFE6C03C, selection = 0x803B2626,
        black = 0xFF421400, red = 0xFFA43219, green = 0xFF4B6D21, yellow = 0xFFCAA630,
        blue = 0xFF1E4888, magenta = 0xFF7C2F4A, cyan = 0xFF357B6E, white = 0xFFCDBA9E,
        brightBlack = 0xFF561900, brightRed = 0xFFD04325, brightGreen = 0xFF749C43, brightYellow = 0xFFFAC04F,
        brightBlue = 0xFF4080E0, brightMagenta = 0xFFB44C72, brightCyan = 0xFF52BCA8, brightWhite = 0xFFFFF1DD
    )
    val AtomOneDark = scheme(
        id = "atom_one_dark", name = "Atom One Dark",
        bg = 0xFF1E2127, fg = 0xFFABB2BF, cursor = 0xFF5C6370, selection = 0x80ABB2BF,
        black = 0xFF000000, red = 0xFFCA6169, green = 0xFF82A568, yellow = 0xFFBF8C5D,
        blue = 0xFF56A2E1, magenta = 0xFFB76CCD, cyan = 0xFF4E9AA3, white = 0xFFC5CBD6,
        brightBlack = 0xFF5C6370, brightRed = 0xFFE77C84, brightGreen = 0xFFB4E294, brightYellow = 0xFFE9B17B,
        brightBlue = 0xFF7EC5FF, brightMagenta = 0xFFDB8DF2, brightCyan = 0xFF64CFDD, brightWhite = 0xFFFFFFFF
    )
    val AtomOneLight = scheme(
        id = "atom_one_light", name = "Atom One Light",
        bg = 0xFFF9F9F9, fg = 0xFF383A42, cursor = 0xFF383A42, selection = 0x80383A42,
        black = 0xFF000000, red = 0xFFE45649, green = 0xFF4C9B4B, yellow = 0xFFC99525,
        blue = 0xFF4078F2, magenta = 0xFFA626A4, cyan = 0xFF0184BC, white = 0xFFB8B9BF,
        brightBlack = 0xFF474747, brightRed = 0xFFFF7468, brightGreen = 0xFF74CA72, brightYellow = 0xFFDBA633,
        brightBlue = 0xFF6A99FF, brightMagenta = 0xFFC142BF, brightCyan = 0xFF00B1FD, brightWhite = 0xFFFFFFFF
    )
    val Halloween = scheme(
        id = "halloween", name = "Halloween",
        bg = 0xFF22012B, fg = 0xFFE5E5E5, cursor = 0xFFFFA900, selection = 0x80FFA900,
        black = 0xFF100015, red = 0xFFA31736, green = 0xFF887225, yellow = 0xFFFF7600,
        blue = 0xFF5C50A6, magenta = 0xFF6D008D, cyan = 0xFFAE4FA4, white = 0xFFC7C7C6,
        brightBlack = 0xFF694A71, brightRed = 0xFFFF2E5D, brightGreen = 0xFFC3A640, brightYellow = 0xFFFFA85E,
        brightBlue = 0xFF8E7CFF, brightMagenta = 0xFFC500FF, brightCyan = 0xFFF491EA, brightWhite = 0xFFFAFAFA
    )
    val DiaDeMuertos = scheme(
        id = "dia_de_muertos", name = "Día de muertos",
        bg = 0xFFFFFDF5, fg = 0xFF281F63, cursor = 0xFFB33A00, selection = 0x80E67601,
        black = 0xFF020018, red = 0xFFEB1670, green = 0xFF23816C, yellow = 0xFFFB6633,
        blue = 0xFF5C439E, magenta = 0xFF9D2686, cyan = 0xFFE29B00, white = 0xFFD2CBB4,
        brightBlack = 0xFF3F3B64, brightRed = 0xFFF63B7B, brightGreen = 0xFF28AA8B, brightYellow = 0xFFFFA85E,
        brightBlue = 0xFF7A54DF, brightMagenta = 0xFFFF81C7, brightCyan = 0xFFFFBE30, brightWhite = 0xFFF1EBD9
    )
    val GruvboxDark = scheme(
        id = "gruvbox_dark", name = "Gruvbox Dark",
        bg = 0xFF282828, fg = 0xFFEBDBB2, cursor = 0xFFEBDBB2, selection = 0x80EBDBB2,
        black = 0xFF151515, red = 0xFFCC241D, green = 0xFF98971A, yellow = 0xFFD79921,
        blue = 0xFF458588, magenta = 0xFFB16286, cyan = 0xFF689D6A, white = 0xFFC3B198,
        brightBlack = 0xFF695C50, brightRed = 0xFFFB4934, brightGreen = 0xFFB8BB26, brightYellow = 0xFFFABD2F,
        brightBlue = 0xFF83A598, brightMagenta = 0xFFF59DB5, brightCyan = 0xFF8EC07C, brightWhite = 0xFFEBDBB2
    )
    val GruvboxLight = scheme(
        id = "gruvbox_light", name = "Gruvbox Light",
        bg = 0xFFFBF1C7, fg = 0xFF282828, cursor = 0xFF282828, selection = 0x80282828,
        black = 0xFFDFD6B1, red = 0xFF9D0006, green = 0xFF79740E, yellow = 0xFFB57614,
        blue = 0xFF076678, magenta = 0xFF8F3F71, cyan = 0xFF427B58, white = 0xFF3C3836,
        brightBlack = 0xFF9D8374, brightRed = 0xFFCC241D, brightGreen = 0xFF98971A, brightYellow = 0xFFD79921,
        brightBlue = 0xFF458588, brightMagenta = 0xFFD180A5, brightCyan = 0xFF689D69, brightWhite = 0xFF7C6F64
    )
    val MaterialDark = scheme(
        id = "material_dark", name = "Material Dark",
        bg = 0xFF232322, fg = 0xFFE5E5E5, cursor = 0xFF16AFCA, selection = 0x80E5E5E5,
        black = 0xFF040404, red = 0xFFB7141F, green = 0xFF457B24, yellow = 0xFFF6981E,
        blue = 0xFF134EB2, magenta = 0xFF560088, cyan = 0xFF0E717C, white = 0xFFEFEFEF,
        brightBlack = 0xFF424242, brightRed = 0xFFE83B3F, brightGreen = 0xFF7ABA3A, brightYellow = 0xFFFFEA2E,
        brightBlue = 0xFF54A4F3, brightMagenta = 0xFFAA4DBC, brightCyan = 0xFF26BBD1, brightWhite = 0xFFD9D9D9
    )
    val MaterialLight = scheme(
        id = "material_light", name = "Material Light",
        bg = 0xFFEAEAEA, fg = 0xFF2F2F2F, cursor = 0xFF16AFCA, selection = 0x80232322,
        black = 0xFF000000, red = 0xFFB7141F, green = 0xFF457B24, yellow = 0xFFF6981E,
        blue = 0xFF134EB2, magenta = 0xFF560088, cyan = 0xFF0E717C, white = 0xFFF5F5F5,
        brightBlack = 0xFF424242, brightRed = 0xFFE83B3F, brightGreen = 0xFF7ABA3A, brightYellow = 0xFFFFEA2E,
        brightBlue = 0xFF54A4F3, brightMagenta = 0xFFAA4DBC, brightCyan = 0xFF26BBD1, brightWhite = 0xFFD9D9D9
    )
    val Manhattan = scheme(
        id = "manhattan", name = "Manhattan",
        bg = 0xFF0A0A0A, fg = 0xFFB8B9B4, cursor = 0xFFDFE0DB, selection = 0x80B8B9B4,
        black = 0xFF0A0A0A, red = 0xFF840F02, green = 0xFF5E5E5C, yellow = 0xFFC3A421,
        blue = 0xFF727370, magenta = 0xFFD1D1CB, cyan = 0xFF4F4F4C, white = 0xFFAAABA6,
        brightBlack = 0xFF2E2E2C, brightRed = 0xFFD15510, brightGreen = 0xFF636361, brightYellow = 0xFFD8B741,
        brightBlue = 0xFF777875, brightMagenta = 0xFFD6D6D0, brightCyan = 0xFF696966, brightWhite = 0xFFAFB0AB
    )
    val PlasticWorld = scheme(
        id = "plastic_world", name = "Plastic World",
        bg = 0xFFEA56C1, fg = 0xFFFFE9DA, cursor = 0xFFBAFC8B, selection = 0x80FFE9DA,
        black = 0xFF581743, red = 0xFFDE0000, green = 0xFF99D76D, yellow = 0xFFF2D66F,
        blue = 0xFFEB8DD7, magenta = 0xFF9B37FF, cyan = 0xFF68B9DC, white = 0xFFF6B8EC,
        brightBlack = 0xFF86316B, brightRed = 0xFFFF7BA3, brightGreen = 0xFFD3FFAF, brightYellow = 0xFFFFE383,
        brightBlue = 0xFFFE9BE8, brightMagenta = 0xFFA65CF0, brightCyan = 0xFFB0E6FE, brightWhite = 0xFFFFE6F7
    )
    val Basic = scheme(
        id = "basic", name = "Basic",
        bg = 0xFFFFFFFF, fg = 0xFF000000, cursor = 0xFF7F7F7F, selection = 0x80000000,
        black = 0xFF2E2E2E, red = 0xFFC61A1A, green = 0xFF007900, yellow = 0xFF999900,
        blue = 0xFF0F48CD, magenta = 0xFFB200B2, cyan = 0xFF3FC1DD, white = 0xFFACACAC,
        brightBlack = 0xFF757575, brightRed = 0xFFFF3E3E, brightGreen = 0xFF00B300, brightYellow = 0xFFD4D400,
        brightBlue = 0xFF316FFF, brightMagenta = 0xFFFF60C9, brightCyan = 0xFF6CE5FF, brightWhite = 0xFFCAC5C5
    )
    val Homebrew = scheme(
        id = "homebrew", name = "Homebrew",
        bg = 0xFF000000, fg = 0xFF00FF00, cursor = 0xFF23FF18, selection = 0x8000FF00,
        black = 0xFF2E2E2E, red = 0xFFC93434, green = 0xFF348E48, yellow = 0xFFE09E00,
        blue = 0xFF0031E0, magenta = 0xFFE235FF, cyan = 0xFF3FC1DD, white = 0xFFD0CFCF,
        brightBlack = 0xFF5B5B5B, brightRed = 0xFFFF6767, brightGreen = 0xFF31FF31, brightYellow = 0xFFFFDCA8,
        brightBlue = 0xFF4465DA, brightMagenta = 0xFFFF5FC8, brightCyan = 0xFF8DEBFF, brightWhite = 0xFFE6E6E6
    )
    val Grass = scheme(
        id = "grass", name = "Grass",
        bg = 0xFF13773D, fg = 0xFFFFF0A5, cursor = 0xFF8C2800, selection = 0x80FFF0A5,
        black = 0xFF000000, red = 0xFF9A183C, green = 0xFF6EB95E, yellow = 0xFFFFA673,
        blue = 0xFF00378A, magenta = 0xFF771361, cyan = 0xFF3BCBEA, white = 0xFF939393,
        brightBlack = 0xFF393939, brightRed = 0xFFE0692F, brightGreen = 0xFFB2FFA2, brightYellow = 0xFFFFC27B,
        brightBlue = 0xFF2380C4, brightMagenta = 0xFFEC88C2, brightCyan = 0xFF70E4FF, brightWhite = 0xFFFFFFFF
    )
    val ManPage = scheme(
        id = "man_page", name = "Man Page",
        bg = 0xFFFEF49C, fg = 0xFF000000, cursor = 0xFF7F7F7F, selection = 0x80000000,
        black = 0xFF383838, red = 0xFF9A183C, green = 0xFF009100, yellow = 0xFFBE6600,
        blue = 0xFF114695, magenta = 0xFFB72FB9, cyan = 0xFF3BCBEA, white = 0xFF959595,
        brightBlack = 0xFFA7A7A7, brightRed = 0xFFE0692F, brightGreen = 0xFF00B400, brightYellow = 0xFFFFB571,
        brightBlue = 0xFF3392D6, brightMagenta = 0xFFEC88C2, brightCyan = 0xFF70E4FF, brightWhite = 0xFFDADADA
    )
    val Novel = scheme(
        id = "novel", name = "Novel",
        bg = 0xFFDFDBC3, fg = 0xFF3B2322, cursor = 0xFF73635A, selection = 0x803B2322,
        black = 0xFF000000, red = 0xFFD30F0F, green = 0xFF00933B, yellow = 0xFFD38B40,
        blue = 0xFF00528E, magenta = 0xFFCC32CF, cyan = 0xFF26C3E6, white = 0xFFA6A6A6,
        brightBlack = 0xFF5C5C5C, brightRed = 0xFFE0692F, brightGreen = 0xFF00B400, brightYellow = 0xFFFFF284,
        brightBlue = 0xFF3BA6F3, brightMagenta = 0xFFEC88C2, brightCyan = 0xFF38DAFF, brightWhite = 0xFFF2F2F2
    )
    val Ocean = scheme(
        id = "ocean", name = "Ocean",
        bg = 0xFF224FBC, fg = 0xFFFFFFFF, cursor = 0xFF7F7F7F, selection = 0x80FFFFFF,
        black = 0xFF000000, red = 0xFF881616, green = 0xFF399518, yellow = 0xFFDDA114,
        blue = 0xFF00A3FF, magenta = 0xFFA83AFF, cyan = 0xFF28CCD6, white = 0xFFD3D3D3,
        brightBlack = 0xFFD2D2D2, brightRed = 0xFFFF7658, brightGreen = 0xFF00FF47, brightYellow = 0xFFF5C147,
        brightBlue = 0xFF79CEFF, brightMagenta = 0xFFEA6FFF, brightCyan = 0xFF58F4FF, brightWhite = 0xFFFFFFFF
    )
    val Pro = scheme(
        id = "pro", name = "Pro",
        bg = 0xFF000000, fg = 0xFFF2F2F2, cursor = 0xFF4D4D4D, selection = 0x80F2F2F2,
        black = 0xFF2E2E2E, red = 0xFFC93434, green = 0xFF348E48, yellow = 0xFFE09E00,
        blue = 0xFF002BC7, magenta = 0xFFE235FF, cyan = 0xFF3FC1DD, white = 0xFFD0CFCF,
        brightBlack = 0xFF5B5B5B, brightRed = 0xFFFF6767, brightGreen = 0xFF31FF31, brightYellow = 0xFFFFDCA8,
        brightBlue = 0xFF4465DA, brightMagenta = 0xFFFF5FC8, brightCyan = 0xFF8DEBFF, brightWhite = 0xFFE6E6E6
    )
    val RedSands = scheme(
        id = "red_sands", name = "Red Sands",
        bg = 0xFF7A251E, fg = 0xFFD7C9A7, cursor = 0xFFFFFFFF, selection = 0x80D7C9A7,
        black = 0xFF000000, red = 0xFFD30E0E, green = 0xFF58AA47, yellow = 0xFFFFA673,
        blue = 0xFF0072FF, magenta = 0xFFFF57EE, cyan = 0xFF3BCBEA, white = 0xFFE6E6E6,
        brightBlack = 0xFF606060, brightRed = 0xFFE0692F, brightGreen = 0xFFB2FFA2, brightYellow = 0xFFFFC27B,
        brightBlue = 0xFF0193FC, brightMagenta = 0xFFFFBCE2, brightCyan = 0xFF70E4FF, brightWhite = 0xFFFFFFFF
    )
    val SolarizedDark = scheme(
        id = "solarized_dark", name = "Solarized Dark",
        bg = 0xFF002B36, fg = 0xFF839496, cursor = 0xFF657779, selection = 0x80657779,
        black = 0xFF11586A, red = 0xFFDC322F, green = 0xFF8EA20A, yellow = 0xFFB58900,
        blue = 0xFF268BD2, magenta = 0xFFC41F6F, cyan = 0xFF2AA198, white = 0xFFE7E0CC,
        brightBlack = 0xFF003B4A, brightRed = 0xFFF15C59, brightGreen = 0xFF677558, brightYellow = 0xFF7E7A61,
        brightBlue = 0xFF83A8AD, brightMagenta = 0xFF886CC4, brightCyan = 0xFF72B6B6, brightWhite = 0xFFFDF6E3
    )
    val SolarizedLight = scheme(
        id = "solarized_light", name = "Solarized Light",
        bg = 0xFFFDF6E3, fg = 0xFF657B83, cursor = 0xFF657B83, selection = 0x80657B83,
        black = 0xFF073642, red = 0xFFDC322F, green = 0xFF8FA30A, yellow = 0xFFB58900,
        blue = 0xFF268BD2, magenta = 0xFFC41F6F, cyan = 0xFF2AA198, white = 0xFFE6E0CB,
        brightBlack = 0xFF00252F, brightRed = 0xFFE05319, brightGreen = 0xFF667558, brightYellow = 0xFF7E7960,
        brightBlue = 0xFF83A8AD, brightMagenta = 0xFF886CC4, brightCyan = 0xFF72B6B6, brightWhite = 0xFFFFF0C7
    )
    val SilverAerogel = scheme(
        id = "silver_aerogel", name = "Silver Aerogel",
        bg = 0xFF919191, fg = 0xFF000000, cursor = 0xFFD9D9D9, selection = 0x80000000,
        black = 0xFF262424, red = 0xFFCA3535, green = 0xFF09672F, yellow = 0xFFFFBE73,
        blue = 0xFF004582, magenta = 0xFFCF41E6, cyan = 0xFF45ADCE, white = 0xFFEAE9E9,
        brightBlack = 0xFFB6B6B6, brightRed = 0xFFFF7658, brightGreen = 0xFF57CC5C, brightYellow = 0xFFFFF06B,
        brightBlue = 0xFF487BFF, brightMagenta = 0xFFFF60C9, brightCyan = 0xFF2CC6F7, brightWhite = 0xFFFFFFFF
    )
    val Dracula = scheme(
        id = "dracula", name = "Dracula",
        bg = 0xFF282A36, fg = 0xFFF8F8F2, cursor = 0xFFBBBBBB, selection = 0x80F8F8F2,
        black = 0xFF000000, red = 0xFFE04242, green = 0xFF45E16C, yellow = 0xFFE3EC7D,
        blue = 0xFF9B7DC6, magenta = 0xFFE469B0, cyan = 0xFF8BE9FD, white = 0xFFCAC5C5,
        brightBlack = 0xFF4A4A4A, brightRed = 0xFFFF5555, brightGreen = 0xFFB5FFC8, brightYellow = 0xFFFFF9C8,
        brightBlue = 0xFFC8A1FF, brightMagenta = 0xFFFF8CCE, brightCyan = 0xFFC8F5FF, brightWhite = 0xFFFFFFFF
    )
    val Monokai = scheme(
        id = "monokai", name = "Monokai",
        bg = 0xFF0C0C0C, fg = 0xFFD9D9D9, cursor = 0xFFFC971F, selection = 0x80D9D9D9,
        black = 0xFF1A1A1A, red = 0xFFDD0056, green = 0xFF92D526, yellow = 0xFFFD971F,
        blue = 0xFF874DEB, magenta = 0xFFEA095A, cyan = 0xFF48BFD8, white = 0xFFC4C5B5,
        brightBlack = 0xFF625E4C, brightRed = 0xFFFF3382, brightGreen = 0xFFA6F12F, brightYellow = 0xFFE0D561,
        brightBlue = 0xFF9D65FF, brightMagenta = 0xFFFF116D, brightCyan = 0xFF58D1EB, brightWhite = 0xFFF6F6EF
    )
    val NordLight = scheme(
        id = "nord_light", name = "Nord Light",
        bg = 0xFFE5E9F0, fg = 0xFF414858, cursor = 0xFF88C0D0, selection = 0x80414858,
        black = 0xFF2C3344, red = 0xFFAE545D, green = 0xFF8CA377, yellow = 0xFFDABE84,
        blue = 0xFF718FAE, magenta = 0xFF95728E, cyan = 0xFF78ACBB, white = 0xFFD8DEE9,
        brightBlack = 0xFF4C556A, brightRed = 0xFFD97982, brightGreen = 0xFFA3BE8B, brightYellow = 0xFFEACB8A,
        brightBlue = 0xFFA4C7E9, brightMagenta = 0xFFB48DAC, brightCyan = 0xFF8FBCBB, brightWhite = 0xFFECEFF4
    )
    val NordDark = scheme(
        id = "nord_dark", name = "Nord Dark",
        bg = 0xFF2E3440, fg = 0xFFD8DEE9, cursor = 0xFFECEFF4, selection = 0x80ECEFF4,
        black = 0xFF3B4252, red = 0xFFAE545D, green = 0xFF8CA377, yellow = 0xFFDABE84,
        blue = 0xFF718FAE, magenta = 0xFF95728E, cyan = 0xFF78ACBB, white = 0xFFD8DEE9,
        brightBlack = 0xFF4C556A, brightRed = 0xFFD97982, brightGreen = 0xFFA3BE8B, brightYellow = 0xFFEACB8A,
        brightBlue = 0xFFA4C7E9, brightMagenta = 0xFFB48DAC, brightCyan = 0xFF8FBCBB, brightWhite = 0xFFECEFF4
    )

    val allThemes: List<TerminalColorScheme> = listOf(
        TermiusDark,
        TermiusLight,
        FlexokiDark,
        FlexokiLight,
        KanagawaWave,
        KanagawaDragon,
        KanagawaLotus,
        HackerBlue,
        HackerGreen,
        HackerRed,
        EverforestDark,
        EverforestLight,
        NightOwl,
        LightOwl,
        Aura,
        RosePine,
        RosePineDawn,
        RosePineMoon,
        Cobalt2,
        OctocatDark,
        OctocatLight,
        AyuDark,
        AyuLight,
        Cyberpunk,
        CyberpunkScarlet,
        RomaniaNight,
        RomaniaDay,
        Aubergine,
        PeachFresh,
        Theme1984Dark,
        Theme1984Light,
        WinterNight,
        WinterDay,
        TokyoNight,
        TokyoDay,
        CatppuccinLatte,
        CatppuccinMocha,
        Diwali,
        Movember,
        AtomOneDark,
        AtomOneLight,
        Halloween,
        DiaDeMuertos,
        GruvboxDark,
        GruvboxLight,
        MaterialDark,
        MaterialLight,
        Manhattan,
        PlasticWorld,
        Basic,
        Homebrew,
        Grass,
        ManPage,
        Novel,
        Ocean,
        Pro,
        RedSands,
        SolarizedDark,
        SolarizedLight,
        SilverAerogel,
        Dracula,
        Monokai,
        NordLight,
        NordDark
    )

    fun byId(id: String?): TerminalColorScheme = when (id) {
        "monokai_pro" -> Monokai
        "nord" -> NordDark
        "one_dark" -> AtomOneDark
        else -> allThemes.firstOrNull { it.id == id } ?: TermiusDark
    }
}
