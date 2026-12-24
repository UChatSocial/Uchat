package com.example.ui.components

import androidx.compose.ui.graphics.Color

enum class SpecialEmojiKind {
    FLASH_LETTER,
    NEON_LETTER,
    CANDLE_NUMBER,
    BIRTHDAY_ICON
}

data class NeonColorPalette(
    val outer: Color,
    val mid: Color,
    val light: Color
)

data class CandlePalette(
    val rim: Color,
    val side: Color,
    val flameX: Float,
    val flameY: Float,
    val fontSize: Float
)

data class SpecialEmojiDef(
    val id: String,
    val kind: SpecialEmojiKind,
    val label: String,
    val fallbackText: String,
    val keywords: String,
    val phaseIndex: Int,
    val displayGlyph: String = fallbackText,
    val neonPalette: NeonColorPalette? = null,
    val candlePalette: CandlePalette? = null
) {
    val token: String get() = "[ue:$id]"
}

data class SpecialEmojiPack(
    val id: String,
    val title: String,
    val iconEmoji: String,
    val items: List<SpecialEmojiDef>
)

object SpecialEmojiCatalog {
    val TOKEN_REGEX = Regex("""\[ue:([a-z0-9_]+)\]""")

    private val NEON_PALETTES = listOf(
        NeonColorPalette(Color(0xFFFF1744), Color(0xFFFF5252), Color(0xFFFFCDD2)),
        NeonColorPalette(Color(0xFF00B0FF), Color(0xFF40C4FF), Color(0xFFE1F5FE)),
        NeonColorPalette(Color(0xFFFF9100), Color(0xFFFFAB40), Color(0xFFFFF3E0)),
        NeonColorPalette(Color(0xFFFF2E93), Color(0xFFFF6EC7), Color(0xFFFCE4EC)),
        NeonColorPalette(Color(0xFF2979FF), Color(0xFF448AFF), Color(0xFFE3F2FD)),
        NeonColorPalette(Color(0xFF00E676), Color(0xFF69F0AE), Color(0xFFE8F5E9)),
        NeonColorPalette(Color(0xFFAA00FF), Color(0xFFD500F9), Color(0xFFF3E5F5)),
        NeonColorPalette(Color(0xFFFF3D00), Color(0xFFFF6E40), Color(0xFFFBE9E7))
    )

    val DOT_COLORS = listOf(
        Color(0xFFFF2E63),
        Color(0xFF2979FF),
        Color(0xFF00C853),
        Color(0xFFFFAB00),
        Color(0xFFAA00FF),
        Color(0xFFFF6D00),
        Color(0xFF00B8D4)
    )

    private fun flashIdSuffix(ch: String): String = when (ch) {
        "+" -> "plus"
        "-" -> "minus"
        "=" -> "eq"
        else -> ch.lowercase()
    }

    private fun neonIdSuffix(ch: String): String = when (ch) {
        "!" -> "excl"
        "?" -> "qmark"
        "%" -> "pct"
        "@" -> "at"
        "#" -> "hash"
        "&" -> "amp"
        "+" -> "plus"
        "-" -> "minus"
        "×" -> "mul"
        "/" -> "div"
        "=" -> "eq"
        else -> ch.lowercase()
    }

    val flashLetters: List<SpecialEmojiDef> = buildList {
        val chars = ("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789").map { it.toString() } + listOf("+", "-", "=")
        chars.forEachIndexed { idx, ch ->
            add(
                SpecialEmojiDef(
                    id = "fl_${flashIdSuffix(ch)}",
                    kind = SpecialEmojiKind.FLASH_LETTER,
                    label = "Flash $ch",
                    fallbackText = ch,
                    keywords = "flash letter glow blue white $ch",
                    phaseIndex = idx,
                    displayGlyph = ch
                )
            )
        }
    }

    val neonLetters: List<SpecialEmojiDef> = buildList {
        val chars = ("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789").map { it.toString() } +
            listOf("!", "?", "%", "@", "#", "&", "+", "-", "×", "/", "=")
        chars.forEachIndexed { idx, ch ->
            add(
                SpecialEmojiDef(
                    id = "ne_${neonIdSuffix(ch)}",
                    kind = SpecialEmojiKind.NEON_LETTER,
                    label = "Neon $ch",
                    fallbackText = ch,
                    keywords = "neon glow letter colorful telegram $ch",
                    phaseIndex = idx,
                    displayGlyph = ch,
                    neonPalette = NEON_PALETTES[idx % NEON_PALETTES.size]
                )
            )
        }
    }

    val candleNumbers: List<SpecialEmojiDef> = listOf(
        CandleSpec("0", "0", Color(0xFF8E44AD), Color(0xFF6C3483), 50f, 20f, 68f),
        CandleSpec("1", "1", Color(0xFF2980B9), Color(0xFF1F618D), 52f, 20f, 68f),
        CandleSpec("2", "2", Color(0xFF27AE60), Color(0xFF1E8449), 51f, 20f, 68f),
        CandleSpec("3", "3", Color(0xFFE84393), Color(0xFFB3306F), 50f, 20f, 68f),
        CandleSpec("4", "4", Color(0xFF3B5BDB), Color(0xFF2B42A6), 56f, 20f, 68f),
        CandleSpec("5", "5", Color(0xFFE53935), Color(0xFFB71C1C), 50f, 20f, 68f),
        CandleSpec("6", "6", Color(0xFF64DD17), Color(0xFF43A000), 54f, 20f, 68f),
        CandleSpec("7", "7", Color(0xFFC2185B), Color(0xFF880E4F), 51f, 20f, 68f),
        CandleSpec("8", "8", Color(0xFF7E57C2), Color(0xFF5E35B1), 50f, 20f, 68f),
        CandleSpec("9", "9", Color(0xFFFF7043), Color(0xFFD84315), 50f, 20f, 68f),
        CandleSpec("+1", "p1", Color(0xFF64DD17), Color(0xFF3E9B00), 64f, 22f, 52f)
    ).mapIndexed { idx, s ->
        SpecialEmojiDef(
            id = "bd_${s.suffix}",
            kind = SpecialEmojiKind.CANDLE_NUMBER,
            label = "Birthday candle ${s.label}",
            fallbackText = s.label,
            keywords = "birthday candle number cake wax flame ${s.label}",
            phaseIndex = idx,
            displayGlyph = s.label,
            candlePalette = CandlePalette(s.rim, s.side, s.fx, s.fy, s.size)
        )
    }

    val birthdayIcons: List<SpecialEmojiDef> = listOf(
        IconSpec("happy", "Happy Birthday", "🎂", "happy bday badge flame birthday party"),
        IconSpec("candles3", "Three Birthday Candles", "🕯️", "candles striped flame birthday"),
        IconSpec("cake", "Birthday Cake", "🎂", "cake tiers sprinkles candle birthday"),
        IconSpec("slice", "Cake Slice", "🍰", "cake slice cherry candle sweet"),
        IconSpec("gift", "Gift Box", "🎁", "gift present red bow lid box birthday"),
        IconSpec("heartgift", "Heart Gift Box", "💝", "heart gift purple love present"),
        IconSpec("popper", "Party Popper", "🎉", "party popper confetti celebrate"),
        IconSpec("hat", "Party Hat", "🥳", "party hat cone birthday celebrate"),
        IconSpec("crown", "Crown", "👑", "crown golden king queen birthday"),
        IconSpec("star", "Shooting Star", "🌠", "shooting star rainbow trail wish"),
        IconSpec("fireworks", "Fireworks", "🎆", "fireworks burst rays celebrate"),
        IconSpec("sparkler", "Sparkler", "🎇", "sparkler golden fire birthday"),
        IconSpec("disco", "Disco Ball", "🪩", "disco ball dance party music"),
        IconSpec("balloon", "Heart Balloon", "🎈", "balloon pink heart float party"),
        IconSpec("bear", "Teddy Bear", "🧸", "teddy bear bow cute gift"),
        IconSpec("champagne", "Champagne", "🍾", "champagne bottle toast celebrate"),
        IconSpec("money", "Money Bag", "💰", "money bag cash gift dollar"),
        IconSpec("rainbow", "Rainbow", "🌈", "rainbow clouds colorful wish"),
        IconSpec("clover", "Lucky Clover", "🍀", "clover four leaf lucky green"),
        IconSpec("rose", "Rose", "🌹", "rose red flower love birthday"),
        IconSpec("icecream", "Ice Cream", "🍦", "ice cream cone sweet dessert"),
        IconSpec("wine", "Wine Glass", "🍷", "wine glass toast drink party"),
        IconSpec("bag", "Gift Bag", "🛍️", "gift bag pink shopping present"),
        IconSpec("pinata", "Pinata", "🪅", "pinata party colorful swing"),
        IconSpec("milkshake", "Milkshake", "🥤", "milkshake sundae cherry sweet"),
        IconSpec("sparkheart", "Sparkling Heart", "💖", "sparkling heart love shine"),
        IconSpec("candies", "Candies", "🍭", "lollipop candy sweet wrapped"),
        IconSpec("cat", "Birthday Cat", "🐱", "cat gift bag cute kitten"),
        IconSpec("puppy", "Birthday Puppy", "🐶", "puppy dog gift box cute"),
        IconSpec("kiss", "Birthday Kiss", "💋", "kiss lips sparkle love"),
        IconSpec("clap", "Applause", "👏", "clap applause hands party"),
        IconSpec("fingerheart", "Finger Heart", "🫰", "finger heart love korean")
    ).mapIndexed { idx, s ->
        SpecialEmojiDef(
            id = "bi_${s.suffix}",
            kind = SpecialEmojiKind.BIRTHDAY_ICON,
            label = s.label,
            fallbackText = s.emoji,
            keywords = s.keywords,
            phaseIndex = idx + 3,
            displayGlyph = s.emoji
        )
    }

    val packs: List<SpecialEmojiPack> = listOf(
        SpecialEmojiPack("pack_flash", "Flash Letters (A–Z)", "⚡", flashLetters),
        SpecialEmojiPack("pack_neon", "Glowing Neon Letters (A–Z)", "✨", neonLetters),
        SpecialEmojiPack("pack_birthday", "Birthday Collection", "🎂", candleNumbers + birthdayIcons)
    )

    private val byId: Map<String, SpecialEmojiDef> =
        (flashLetters + neonLetters + candleNumbers + birthdayIcons).associateBy { it.id }

    fun findById(id: String): SpecialEmojiDef? = byId[id]

    fun findByToken(token: String): SpecialEmojiDef? {
        val m = TOKEN_REGEX.matchEntire(token.trim()) ?: return null
        return byId[m.groupValues[1]]
    }

    fun isSpecialEmojiToken(value: String): Boolean = findByToken(value) != null

    fun containsSpecialEmoji(raw: String): Boolean = raw.contains("[ue:") && TOKEN_REGEX.containsMatchIn(raw)

    fun extractTokenIds(raw: String): List<String> {
        if (!raw.contains("[ue:")) return emptyList()
        return TOKEN_REGEX.findAll(raw)
            .map { it.groupValues[1] }
            .filter { it in byId }
            .distinct()
            .toList()
    }

    fun extractOrderedDefs(raw: String): List<SpecialEmojiDef> {
        if (!raw.contains("[ue:")) return emptyList()
        return TOKEN_REGEX.findAll(raw)
            .mapNotNull { byId[it.groupValues[1]] }
            .toList()
    }

    fun replaceTokensWithFallback(raw: String): String {
        if (!raw.contains("[ue:")) return raw
        return TOKEN_REGEX.replace(raw) { m ->
            byId[m.groupValues[1]]?.fallbackText ?: ""
        }
    }

    fun isOnlySpecialEmojis(raw: String): Boolean {
        if (!raw.contains("[ue:")) return false
        val stripped = TOKEN_REGEX.replace(raw) { m ->
            if (m.groupValues[1] in byId) "" else m.value
        }
        return stripped.isBlank() && extractTokenIds(raw).isNotEmpty()
    }

    fun countSpecialEmojiOccurrences(raw: String): Int {
        if (!raw.contains("[ue:")) return 0
        return TOKEN_REGEX.findAll(raw).count { it.groupValues[1] in byId }
    }

    private data class CandleSpec(
        val label: String,
        val suffix: String,
        val rim: Color,
        val side: Color,
        val fx: Float,
        val fy: Float,
        val size: Float
    )

    private data class IconSpec(
        val suffix: String,
        val label: String,
        val emoji: String,
        val keywords: String
    )
}
