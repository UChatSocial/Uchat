package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class StickerShapeStyle {
    SPEECH_BUBBLE,
    STARBURST_TAG,
    MOOD_CLOUD,
    LOVE_HEART_PILL
}

sealed interface ChatSticker {
    val id: String
    val label: String
    val packId: String

    data class ImageSticker(
        override val id: String,
        override val label: String,
        override val packId: String,
        @DrawableRes val drawableRes: Int
    ) : ChatSticker

    data class DieCutArtSticker(
        override val id: String,
        override val label: String,
        override val packId: String,
        val headline: String,
        val subline: String? = null,
        val heroEmoji: String,
        val accentEmoji: String,
        val startColor: Color,
        val endColor: Color,
        val textColor: Color = Color.White,
        val tiltDegrees: Float = -3f,
        val shapeStyle: StickerShapeStyle = StickerShapeStyle.SPEECH_BUBBLE
    ) : ChatSticker

    data class AnimatedTurtleSticker(
        override val id: String,
        override val label: String,
        override val packId: String,
        val variant: TurtleStickerVariant
    ) : ChatSticker

    data class AnimatedHamsterSticker(
        override val id: String,
        override val label: String,
        override val packId: String,
        val variant: HamsterStickerVariant
    ) : ChatSticker
}

data class StickerPackGroup(
    val id: String,
    val title: String,
    val tabIconEmoji: String,
    @DrawableRes val tabDrawableRes: Int? = null,
    val stickers: List<ChatSticker>
)

/**
 * Built-in UChat transparent sticker packs rendered in both the keyboard-style
 * sticker picker and borderless WhatsApp/Telegram-style chat bubbles.
 */
object UChatStickerPack {
    const val PACK_ANIMATED_HAMSTER = "pack_animated_hamster"
    const val PACK_ANIMATED_TURTLE = "pack_animated_turtle"
    const val PACK_CHIBI_BOY = "pack_chibi_boy"
    const val PACK_REPLIES = "pack_replies"
    const val PACK_MOODS = "pack_moods"
    const val PACK_LOVE_FRIENDS = "pack_love_friends"

    val packs: List<StickerPackGroup> = listOf(
        StickerPackGroup(
            id = PACK_ANIMATED_HAMSTER,
            title = "Hamster 3D",
            tabIconEmoji = "🐹",
            stickers = listOf(
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_happy_wave", "Happy Wave", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.HAPPY_WAVE),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_seed_munch", "Seed Munch", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.SEED_MUNCH),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_in_love", "In Love", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.IN_LOVE),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_sad_teary", "Sad Teary", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.SAD_TEARY),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_rofl_laugh", "ROFL Laugh", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.ROFL_LAUGH),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_steaming_mad", "Steaming Mad", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.STEAMING_MAD),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_cool_boss", "Cool Boss", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.COOL_BOSS),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_sleepy_zzz", "Sleepy Zzz", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.SLEEPY_ZZZ),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_mind_blown", "Mind Blown", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.MIND_BLOWN),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_wheel_zoomies", "Wheel Zoomies", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.WHEEL_ZOOMIES),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_shy_blush", "Shy Blush", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.SHY_BLUSH),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_party_time", "Party Time", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.PARTY_TIME),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_curious_think", "Thinking...", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.CURIOUS_THINK),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_dizzy_woozy", "Dizzy", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.DIZZY_WOOZY),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_music_vibes", "Music Vibes", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.MUSIC_VIBES),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_thumbs_up", "Thumbs Up", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.THUMBS_UP),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_burrow_peek", "Burrow Peek", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.BURROW_PEEK),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_cozy_ramen", "Cozy Ramen", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.COZY_RAMEN),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_dj_turntable", "DJ Drop", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.DJ_TURNTABLE),
                ChatSticker.AnimatedHamsterSticker("sticker_hamster_astro_float", "Space Float", PACK_ANIMATED_HAMSTER, HamsterStickerVariant.ASTRO_FLOAT)
            )
        ),
        StickerPackGroup(
            id = PACK_ANIMATED_TURTLE,
            title = "Turtle Live",
            tabIconEmoji = "🐢",
            stickers = listOf(
                ChatSticker.AnimatedTurtleSticker("sticker_turtle_panic", "Nervous Sweat", PACK_ANIMATED_TURTLE, TurtleStickerVariant.PANIC),
                ChatSticker.AnimatedTurtleSticker("sticker_turtle_happy", "Happy Bounce", PACK_ANIMATED_TURTLE, TurtleStickerVariant.HAPPY),
                ChatSticker.AnimatedTurtleSticker("sticker_turtle_love", "In Love", PACK_ANIMATED_TURTLE, TurtleStickerVariant.LOVE),
                ChatSticker.AnimatedTurtleSticker("sticker_turtle_rage", "Mega Rage", PACK_ANIMATED_TURTLE, TurtleStickerVariant.RAGE),
                ChatSticker.AnimatedTurtleSticker("sticker_turtle_cry", "Waterfall Cry", PACK_ANIMATED_TURTLE, TurtleStickerVariant.CRY),
                ChatSticker.AnimatedTurtleSticker("sticker_turtle_rofl", "ROFL Laugh", PACK_ANIMATED_TURTLE, TurtleStickerVariant.ROFL),
                ChatSticker.AnimatedTurtleSticker("sticker_turtle_boss", "Cool Boss", PACK_ANIMATED_TURTLE, TurtleStickerVariant.BOSS),
                ChatSticker.AnimatedTurtleSticker("sticker_turtle_shock", "Mind Blown", PACK_ANIMATED_TURTLE, TurtleStickerVariant.SHOCK),
                ChatSticker.AnimatedTurtleSticker("sticker_turtle_sleep", "Sleepy Zzz", PACK_ANIMATED_TURTLE, TurtleStickerVariant.SLEEP)
            )
        ),
        StickerPackGroup(
            id = PACK_CHIBI_BOY,
            title = "UChat Boy",
            tabIconEmoji = "👦",
            tabDrawableRes = R.drawable.sticker_hello,
            stickers = listOf(
                ChatSticker.ImageSticker("sticker_thumbs_up", "Thumbs Up", PACK_CHIBI_BOY, R.drawable.sticker_thumbs_up),
                ChatSticker.ImageSticker("sticker_hello", "Hello!", PACK_CHIBI_BOY, R.drawable.sticker_hello),
                ChatSticker.ImageSticker("sticker_good_morning", "Good Morning!", PACK_CHIBI_BOY, R.drawable.sticker_good_morning),
                ChatSticker.ImageSticker("sticker_bye_bye", "Bye Bye!", PACK_CHIBI_BOY, R.drawable.sticker_bye_bye),
                ChatSticker.ImageSticker("sticker_miss_you", "Miss You", PACK_CHIBI_BOY, R.drawable.sticker_miss_you),
                ChatSticker.ImageSticker("sticker_sorry", "Sorry", PACK_CHIBI_BOY, R.drawable.sticker_sorry),
                ChatSticker.ImageSticker("sticker_wow", "Wow!", PACK_CHIBI_BOY, R.drawable.sticker_wow),
                ChatSticker.ImageSticker("sticker_coffee_time", "Coffee Time", PACK_CHIBI_BOY, R.drawable.sticker_coffee_time),
                ChatSticker.ImageSticker("sticker_welcome", "Welcome", PACK_CHIBI_BOY, R.drawable.sticker_welcome),
                ChatSticker.ImageSticker("sticker_thank_you", "Thank You!", PACK_CHIBI_BOY, R.drawable.sticker_thank_you),
                ChatSticker.ImageSticker("sticker_good_night", "Good Night", PACK_CHIBI_BOY, R.drawable.sticker_good_night)
            )
        ),
        StickerPackGroup(
            id = PACK_REPLIES,
            title = "Quick Replies",
            tabIconEmoji = "💬",
            stickers = listOf(
                ChatSticker.DieCutArtSticker(
                    id = "sticker_reply_amazing",
                    label = "Amazing!",
                    packId = PACK_REPLIES,
                    headline = "Amazing!",
                    heroEmoji = "✨",
                    accentEmoji = "🌟",
                    startColor = Color(0xFF7C3AED),
                    endColor = Color(0xFFEC4899),
                    tiltDegrees = -4f,
                    shapeStyle = StickerShapeStyle.STARBURST_TAG
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_reply_really",
                    label = "Really?",
                    packId = PACK_REPLIES,
                    headline = "Really?",
                    heroEmoji = "🤨",
                    accentEmoji = "❓",
                    startColor = Color(0xFF0284C7),
                    endColor = Color(0xFF38BDF8),
                    tiltDegrees = 3f,
                    shapeStyle = StickerShapeStyle.SPEECH_BUBBLE
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_reply_no_way",
                    label = "No Way!",
                    packId = PACK_REPLIES,
                    headline = "No Way!",
                    heroEmoji = "🤯",
                    accentEmoji = "💥",
                    startColor = Color(0xFFEF4444),
                    endColor = Color(0xFFF97316),
                    tiltDegrees = -5f,
                    shapeStyle = StickerShapeStyle.STARBURST_TAG
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_reply_omw",
                    label = "On My Way",
                    packId = PACK_REPLIES,
                    headline = "On My",
                    subline = "Way!",
                    heroEmoji = "🛵",
                    accentEmoji = "💨",
                    startColor = Color(0xFF0D9488),
                    endColor = Color(0xFF2DD4BF),
                    tiltDegrees = -2f,
                    shapeStyle = StickerShapeStyle.SPEECH_BUBBLE
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_reply_great_job",
                    label = "Great Job",
                    packId = PACK_REPLIES,
                    headline = "Great",
                    subline = "Job!",
                    heroEmoji = "🏆",
                    accentEmoji = "👏",
                    startColor = Color(0xFFF59E0B),
                    endColor = Color(0xFFF97316),
                    tiltDegrees = 3f,
                    shapeStyle = StickerShapeStyle.STARBURST_TAG
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_reply_take_care",
                    label = "Take Care",
                    packId = PACK_REPLIES,
                    headline = "Take",
                    subline = "Care",
                    heroEmoji = "🌿",
                    accentEmoji = "💛",
                    startColor = Color(0xFF16A34A),
                    endColor = Color(0xFF4ADE80),
                    tiltDegrees = -2f,
                    shapeStyle = StickerShapeStyle.MOOD_CLOUD
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_reply_busy",
                    label = "I'm Busy",
                    packId = PACK_REPLIES,
                    headline = "I'm Busy",
                    heroEmoji = "💼",
                    accentEmoji = "⏳",
                    startColor = Color(0xFF475569),
                    endColor = Color(0xFF1E293B),
                    tiltDegrees = 2f,
                    shapeStyle = StickerShapeStyle.SPEECH_BUBBLE
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_reply_lets_chat",
                    label = "Let's Chat!",
                    packId = PACK_REPLIES,
                    headline = "Let's",
                    subline = "Chat!",
                    heroEmoji = "💬",
                    accentEmoji = "⚡",
                    startColor = Color(0xFF2563EB),
                    endColor = Color(0xFF7C3AED),
                    tiltDegrees = -3f,
                    shapeStyle = StickerShapeStyle.SPEECH_BUBBLE
                )
            )
        ),
        StickerPackGroup(
            id = PACK_MOODS,
            title = "Moods",
            tabIconEmoji = "😊",
            stickers = listOf(
                ChatSticker.DieCutArtSticker(
                    id = "sticker_mood_happy",
                    label = "Happy 😊",
                    packId = PACK_MOODS,
                    headline = "Happy",
                    heroEmoji = "😊",
                    accentEmoji = "☀️",
                    startColor = Color(0xFFFACC15),
                    endColor = Color(0xFFF59E0B),
                    textColor = Color(0xFF1E1B18),
                    tiltDegrees = -3f,
                    shapeStyle = StickerShapeStyle.MOOD_CLOUD
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_mood_sad",
                    label = "Sad 😢",
                    packId = PACK_MOODS,
                    headline = "Sad",
                    heroEmoji = "😢",
                    accentEmoji = "💧",
                    startColor = Color(0xFF3B82F6),
                    endColor = Color(0xFF1D4ED8),
                    tiltDegrees = 2f,
                    shapeStyle = StickerShapeStyle.MOOD_CLOUD
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_mood_angry",
                    label = "Angry 😡",
                    packId = PACK_MOODS,
                    headline = "Angry",
                    heroEmoji = "😡",
                    accentEmoji = "💢",
                    startColor = Color(0xFFDC2626),
                    endColor = Color(0xFF991B1B),
                    tiltDegrees = -4f,
                    shapeStyle = StickerShapeStyle.STARBURST_TAG
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_mood_confused",
                    label = "Confused 🤔",
                    packId = PACK_MOODS,
                    headline = "Confused",
                    heroEmoji = "🤔",
                    accentEmoji = "❓",
                    startColor = Color(0xFF8B5CF6),
                    endColor = Color(0xFF6366F1),
                    tiltDegrees = 4f,
                    shapeStyle = StickerShapeStyle.SPEECH_BUBBLE
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_mood_excited",
                    label = "Excited 🤩",
                    packId = PACK_MOODS,
                    headline = "Excited",
                    heroEmoji = "🤩",
                    accentEmoji = "🎉",
                    startColor = Color(0xFFEC4899),
                    endColor = Color(0xFFF97316),
                    tiltDegrees = -4f,
                    shapeStyle = StickerShapeStyle.STARBURST_TAG
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_mood_bored",
                    label = "Bored 🥱",
                    packId = PACK_MOODS,
                    headline = "Bored",
                    heroEmoji = "🥱",
                    accentEmoji = "💤",
                    startColor = Color(0xFF64748B),
                    endColor = Color(0xFF475569),
                    tiltDegrees = 3f,
                    shapeStyle = StickerShapeStyle.MOOD_CLOUD
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_mood_shocked",
                    label = "Shocked 😱",
                    packId = PACK_MOODS,
                    headline = "Shocked",
                    heroEmoji = "😱",
                    accentEmoji = "⚡",
                    startColor = Color(0xFF0EA5E9),
                    endColor = Color(0xFF6366F1),
                    tiltDegrees = -3f,
                    shapeStyle = StickerShapeStyle.STARBURST_TAG
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_mood_relaxed",
                    label = "Relaxed 😌",
                    packId = PACK_MOODS,
                    headline = "Relaxed",
                    heroEmoji = "😌",
                    accentEmoji = "🍃",
                    startColor = Color(0xFF10B981),
                    endColor = Color(0xFF06B6D4),
                    tiltDegrees = 2f,
                    shapeStyle = StickerShapeStyle.MOOD_CLOUD
                )
            )
        ),
        StickerPackGroup(
            id = PACK_LOVE_FRIENDS,
            title = "Love & Friends",
            tabIconEmoji = "❤️",
            stickers = listOf(
                ChatSticker.DieCutArtSticker(
                    id = "sticker_love_you",
                    label = "Love You ❤️",
                    packId = PACK_LOVE_FRIENDS,
                    headline = "Love You",
                    heroEmoji = "❤️",
                    accentEmoji = "💖",
                    startColor = Color(0xFFE11D48),
                    endColor = Color(0xFFFB7185),
                    tiltDegrees = -3f,
                    shapeStyle = StickerShapeStyle.LOVE_HEART_PILL
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_love_miss_you",
                    label = "Miss You 🥺",
                    packId = PACK_LOVE_FRIENDS,
                    headline = "Miss You",
                    heroEmoji = "🥺",
                    accentEmoji = "💕",
                    startColor = Color(0xFFDB2777),
                    endColor = Color(0xFFA855F7),
                    tiltDegrees = 3f,
                    shapeStyle = StickerShapeStyle.LOVE_HEART_PILL
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_love_best_friends",
                    label = "Best Friends!",
                    packId = PACK_LOVE_FRIENDS,
                    headline = "Best",
                    subline = "Friends!",
                    heroEmoji = "🤝",
                    accentEmoji = "⭐",
                    startColor = Color(0xFF2563EB),
                    endColor = Color(0xFF06B6D4),
                    tiltDegrees = -3f,
                    shapeStyle = StickerShapeStyle.STARBURST_TAG
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_love_hug_please",
                    label = "Hug Please 🤗",
                    packId = PACK_LOVE_FRIENDS,
                    headline = "Hug",
                    subline = "Please",
                    heroEmoji = "🤗",
                    accentEmoji = "🧡",
                    startColor = Color(0xFFF97316),
                    endColor = Color(0xFFEC4899),
                    tiltDegrees = 2f,
                    shapeStyle = StickerShapeStyle.LOVE_HEART_PILL
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_love_special",
                    label = "You're Special",
                    packId = PACK_LOVE_FRIENDS,
                    headline = "You're",
                    subline = "Special",
                    heroEmoji = "🌟",
                    accentEmoji = "💫",
                    startColor = Color(0xFF9333EA),
                    endColor = Color(0xFFEC4899),
                    tiltDegrees = -4f,
                    shapeStyle = StickerShapeStyle.LOVE_HEART_PILL
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_love_take_care",
                    label = "Take Care ❤️",
                    packId = PACK_LOVE_FRIENDS,
                    headline = "Take",
                    subline = "Care",
                    heroEmoji = "❤️",
                    accentEmoji = "🌸",
                    startColor = Color(0xFFF43F5E),
                    endColor = Color(0xFFFB923C),
                    tiltDegrees = 3f,
                    shapeStyle = StickerShapeStyle.LOVE_HEART_PILL
                ),
                ChatSticker.DieCutArtSticker(
                    id = "sticker_love_forever_friends",
                    label = "Forever Friends",
                    packId = PACK_LOVE_FRIENDS,
                    headline = "Forever",
                    subline = "Friends",
                    heroEmoji = "🫂",
                    accentEmoji = "💖",
                    startColor = Color(0xFF6366F1),
                    endColor = Color(0xFFEC4899),
                    tiltDegrees = -2f,
                    shapeStyle = StickerShapeStyle.LOVE_HEART_PILL
                )
            )
        )
    )

    val allStickers: List<ChatSticker> = packs.flatMap { it.stickers }

    private val byId: Map<String, ChatSticker> = allStickers.associateBy { it.id }

    fun findById(id: String?): ChatSticker? = id?.trim()?.let { byId[it] }
}
