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

    data class AnimatedPineappleSticker(
        override val id: String,
        override val label: String,
        override val packId: String,
        val variant: PineappleStickerVariant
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
 * Built-in UChat transparent sticker pack consolidating Pineapple Anna, Turtle Live,
 * and UChat Boy under one "Uchat Original" tab, with backward-compatible rendering
 * for previously sent legacy stickers.
 */
object UChatStickerPack {
    const val PACK_UCHAT_ORIGINAL = "pack_uchat_original"

    private val originalStickers: List<ChatSticker> = buildList {
        // Pineapple Anna (20 animated 3D stickers)
        PineappleStickerVariant.entries.forEach { variant ->
            add(
                ChatSticker.AnimatedPineappleSticker(
                    id = variant.id,
                    label = variant.label,
                    packId = PACK_UCHAT_ORIGINAL,
                    variant = variant
                )
            )
        }
        // Turtle Live (9 animated turtle stickers)
        add(ChatSticker.AnimatedTurtleSticker("sticker_turtle_panic", "Nervous Sweat", PACK_UCHAT_ORIGINAL, TurtleStickerVariant.PANIC))
        add(ChatSticker.AnimatedTurtleSticker("sticker_turtle_happy", "Happy Bounce", PACK_UCHAT_ORIGINAL, TurtleStickerVariant.HAPPY))
        add(ChatSticker.AnimatedTurtleSticker("sticker_turtle_love", "In Love", PACK_UCHAT_ORIGINAL, TurtleStickerVariant.LOVE))
        add(ChatSticker.AnimatedTurtleSticker("sticker_turtle_rage", "Mega Rage", PACK_UCHAT_ORIGINAL, TurtleStickerVariant.RAGE))
        add(ChatSticker.AnimatedTurtleSticker("sticker_turtle_cry", "Waterfall Cry", PACK_UCHAT_ORIGINAL, TurtleStickerVariant.CRY))
        add(ChatSticker.AnimatedTurtleSticker("sticker_turtle_rofl", "ROFL Laugh", PACK_UCHAT_ORIGINAL, TurtleStickerVariant.ROFL))
        add(ChatSticker.AnimatedTurtleSticker("sticker_turtle_boss", "Cool Boss", PACK_UCHAT_ORIGINAL, TurtleStickerVariant.BOSS))
        add(ChatSticker.AnimatedTurtleSticker("sticker_turtle_shock", "Mind Blown", PACK_UCHAT_ORIGINAL, TurtleStickerVariant.SHOCK))
        add(ChatSticker.AnimatedTurtleSticker("sticker_turtle_sleep", "Sleepy Zzz", PACK_UCHAT_ORIGINAL, TurtleStickerVariant.SLEEP))

        // UChat Boy (11 expressive stickers)
        add(ChatSticker.ImageSticker("sticker_thumbs_up", "Thumbs Up", PACK_UCHAT_ORIGINAL, R.drawable.sticker_thumbs_up))
        add(ChatSticker.ImageSticker("sticker_hello", "Hello!", PACK_UCHAT_ORIGINAL, R.drawable.sticker_hello))
        add(ChatSticker.ImageSticker("sticker_good_morning", "Good Morning!", PACK_UCHAT_ORIGINAL, R.drawable.sticker_good_morning))
        add(ChatSticker.ImageSticker("sticker_bye_bye", "Bye Bye!", PACK_UCHAT_ORIGINAL, R.drawable.sticker_bye_bye))
        add(ChatSticker.ImageSticker("sticker_miss_you", "Miss You", PACK_UCHAT_ORIGINAL, R.drawable.sticker_miss_you))
        add(ChatSticker.ImageSticker("sticker_sorry", "Sorry", PACK_UCHAT_ORIGINAL, R.drawable.sticker_sorry))
        add(ChatSticker.ImageSticker("sticker_wow", "Wow!", PACK_UCHAT_ORIGINAL, R.drawable.sticker_wow))
        add(ChatSticker.ImageSticker("sticker_coffee_time", "Coffee Time", PACK_UCHAT_ORIGINAL, R.drawable.sticker_coffee_time))
        add(ChatSticker.ImageSticker("sticker_welcome", "Welcome", PACK_UCHAT_ORIGINAL, R.drawable.sticker_welcome))
        add(ChatSticker.ImageSticker("sticker_thank_you", "Thank You!", PACK_UCHAT_ORIGINAL, R.drawable.sticker_thank_you))
        add(ChatSticker.ImageSticker("sticker_good_night", "Good Night", PACK_UCHAT_ORIGINAL, R.drawable.sticker_good_night))
    }

    val packs: List<StickerPackGroup> = listOf(
        StickerPackGroup(
            id = PACK_UCHAT_ORIGINAL,
            title = "Uchat Original",
            tabIconEmoji = "🍍",
            tabDrawableRes = R.drawable.sticker_hello,
            stickers = originalStickers
        )
    )

    val allStickers: List<ChatSticker> = packs.flatMap { it.stickers }

    // Legacy stickers removed from the picker but preserved strictly for rendering old chat messages
    private val legacyReplyMoodLoveStickers: List<ChatSticker> = listOf(
        ChatSticker.DieCutArtSticker("sticker_reply_amazing", "Amazing!", "legacy", "Amazing!", null, "✨", "🌟", Color(0xFF7C3AED), Color(0xFFEC4899), Color.White, -4f, StickerShapeStyle.STARBURST_TAG),
        ChatSticker.DieCutArtSticker("sticker_reply_really", "Really?", "legacy", "Really?", null, "🤨", "❓", Color(0xFF0284C7), Color(0xFF38BDF8), Color.White, 3f, StickerShapeStyle.SPEECH_BUBBLE),
        ChatSticker.DieCutArtSticker("sticker_reply_no_way", "No Way!", "legacy", "No Way!", null, "🤯", "💥", Color(0xFFEF4444), Color(0xFFF97316), Color.White, -5f, StickerShapeStyle.STARBURST_TAG),
        ChatSticker.DieCutArtSticker("sticker_reply_omw", "On My Way", "legacy", "On My", "Way!", "🛵", "💨", Color(0xFF0D9488), Color(0xFF2DD4BF), Color.White, -2f, StickerShapeStyle.SPEECH_BUBBLE),
        ChatSticker.DieCutArtSticker("sticker_reply_great_job", "Great Job", "legacy", "Great", "Job!", "🏆", "👏", Color(0xFFF59E0B), Color(0xFFF97316), Color.White, 3f, StickerShapeStyle.STARBURST_TAG),
        ChatSticker.DieCutArtSticker("sticker_reply_take_care", "Take Care", "legacy", "Take", "Care", "🌿", "💛", Color(0xFF16A34A), Color(0xFF4ADE80), Color.White, -2f, StickerShapeStyle.MOOD_CLOUD),
        ChatSticker.DieCutArtSticker("sticker_reply_busy", "I'm Busy", "legacy", "I'm Busy", null, "💼", "⏳", Color(0xFF475569), Color(0xFF1E293B), Color.White, 2f, StickerShapeStyle.SPEECH_BUBBLE),
        ChatSticker.DieCutArtSticker("sticker_reply_lets_chat", "Let's Chat!", "legacy", "Let's", "Chat!", "💬", "⚡", Color(0xFF2563EB), Color(0xFF7C3AED), Color.White, -3f, StickerShapeStyle.SPEECH_BUBBLE),
        ChatSticker.DieCutArtSticker("sticker_mood_happy", "Happy 😊", "legacy", "Happy", null, "😊", "☀️", Color(0xFFFACC15), Color(0xFFF59E0B), Color(0xFF1E1B18), -3f, StickerShapeStyle.MOOD_CLOUD),
        ChatSticker.DieCutArtSticker("sticker_mood_sad", "Sad 😢", "legacy", "Sad", null, "😢", "💧", Color(0xFF3B82F6), Color(0xFF1D4ED8), Color.White, 2f, StickerShapeStyle.MOOD_CLOUD),
        ChatSticker.DieCutArtSticker("sticker_mood_angry", "Angry 😡", "legacy", "Angry", null, "😡", "💢", Color(0xFFDC2626), Color(0xFF991B1B), Color.White, -4f, StickerShapeStyle.STARBURST_TAG),
        ChatSticker.DieCutArtSticker("sticker_mood_confused", "Confused 🤔", "legacy", "Confused", null, "🤔", "❓", Color(0xFF8B5CF6), Color(0xFF6366F1), Color.White, 4f, StickerShapeStyle.SPEECH_BUBBLE),
        ChatSticker.DieCutArtSticker("sticker_mood_excited", "Excited 🤩", "legacy", "Excited", null, "🤩", "🎉", Color(0xFFEC4899), Color(0xFFF97316), Color.White, -4f, StickerShapeStyle.STARBURST_TAG),
        ChatSticker.DieCutArtSticker("sticker_mood_bored", "Bored 🥱", "legacy", "Bored", null, "🥱", "💤", Color(0xFF64748B), Color(0xFF475569), Color.White, 3f, StickerShapeStyle.MOOD_CLOUD),
        ChatSticker.DieCutArtSticker("sticker_mood_shocked", "Shocked 😱", "legacy", "Shocked", null, "😱", "⚡", Color(0xFF0EA5E9), Color(0xFF6366F1), Color.White, -3f, StickerShapeStyle.STARBURST_TAG),
        ChatSticker.DieCutArtSticker("sticker_mood_relaxed", "Relaxed 😌", "legacy", "Relaxed", null, "😌", "🍃", Color(0xFF10B981), Color(0xFF06B6D4), Color.White, 2f, StickerShapeStyle.MOOD_CLOUD),
        ChatSticker.DieCutArtSticker("sticker_love_you", "Love You ❤️", "legacy", "Love You", null, "❤️", "💖", Color(0xFFE11D48), Color(0xFFFB7185), Color.White, -3f, StickerShapeStyle.LOVE_HEART_PILL),
        ChatSticker.DieCutArtSticker("sticker_love_miss_you", "Miss You 🥺", "legacy", "Miss You", null, "🥺", "💕", Color(0xFFDB2777), Color(0xFFA855F7), Color.White, 3f, StickerShapeStyle.LOVE_HEART_PILL),
        ChatSticker.DieCutArtSticker("sticker_love_best_friends", "Best Friends!", "legacy", "Best", "Friends!", "🤝", "⭐", Color(0xFF2563EB), Color(0xFF06B6D4), Color.White, -3f, StickerShapeStyle.STARBURST_TAG),
        ChatSticker.DieCutArtSticker("sticker_love_hug_please", "Hug Please 🤗", "legacy", "Hug", "Please", "🤗", "🧡", Color(0xFFF97316), Color(0xFFEC4899), Color.White, 2f, StickerShapeStyle.LOVE_HEART_PILL),
        ChatSticker.DieCutArtSticker("sticker_love_special", "You're Special", "legacy", "You're", "Special", "🌟", "💫", Color(0xFF9333EA), Color(0xFFEC4899), Color.White, -4f, StickerShapeStyle.LOVE_HEART_PILL),
        ChatSticker.DieCutArtSticker("sticker_love_take_care", "Take Care ❤️", "legacy", "Take", "Care", "❤️", "🌸", Color(0xFFF43F5E), Color(0xFFFB923C), Color.White, 3f, StickerShapeStyle.LOVE_HEART_PILL),
        ChatSticker.DieCutArtSticker("sticker_love_forever_friends", "Forever Friends", "legacy", "Forever", "Friends", "🫂", "💖", Color(0xFF6366F1), Color(0xFFEC4899), Color.White, -2f, StickerShapeStyle.LOVE_HEART_PILL)
    )

    private val byId: Map<String, ChatSticker> =
        (allStickers + legacyReplyMoodLoveStickers).associateBy { it.id }

    fun findById(id: String?): ChatSticker? = id?.trim()?.let { byId[it] }
}
