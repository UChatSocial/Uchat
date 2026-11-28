package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

enum class EmojiMotionStyle {
    BOUNCE_TILT,
    HEARTBEAT,
    FLOAT_SPARKLE,
    WAVE_NOD,
    SOFT_BOB
}

data class AnimatedEmojiItem(
    val id: String,
    val emoji: String,
    val label: String,
    val motion: EmojiMotionStyle
)

data class AnimatedEmojiPack(
    val id: String,
    val title: String,
    val iconEmoji: String,
    val items: List<AnimatedEmojiItem>
)

/**
 * Telegram-style animated emoji packs across 5 distinct themes (Expressions,
 * Love & Hearts, Party & Hype, Hands & Gestures, Food & Nature).
 */
object UChatAnimatedEmojiPacks {
    val packs: List<AnimatedEmojiPack> = listOf(
        AnimatedEmojiPack(
            id = "anim_expressions",
            title = "Expressions",
            iconEmoji = "😂",
            items = listOf(
                AnimatedEmojiItem("ae_joy", "😂", "Laughing", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_smiling_hearts", "🥰", "Adoring", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_heart_eyes", "😍", "Heart Eyes", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_star_struck", "🤩", "Star Struck", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_party_face", "🥳", "Party Face", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_cool", "😎", "Cool", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_mind_blown", "🤯", "Mind Blown", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_crying", "😭", "Crying", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_angry", "😡", "Angry", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_pleading", "🥺", "Pleading", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_thinking", "🤔", "Thinking", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_shocked", "😱", "Shocked", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_sleeping", "😴", "Sleepy", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_wink_tongue", "😜", "Playful", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_hugging", "🤗", "Warm Hug", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_halo", "😇", "Angel", EmojiMotionStyle.FLOAT_SPARKLE)
            )
        ),
        AnimatedEmojiPack(
            id = "anim_love",
            title = "Love & Hearts",
            iconEmoji = "❤️",
            items = listOf(
                AnimatedEmojiItem("ae_red_heart", "❤️", "Red Heart", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_sparkling_heart", "💖", "Sparkling Heart", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_cupid", "💘", "Cupid Heart", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_gift_heart", "💝", "Gift Heart", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_two_hearts", "💕", "Two Hearts", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_beating_heart", "💓", "Beating Heart", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_revolving_hearts", "💞", "Revolving Hearts", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_heart_hands", "🫶", "Heart Hands", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_blowing_kiss", "😘", "Kiss", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_rose", "🌹", "Rose", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_bouquet", "💐", "Bouquet", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_teddy", "🧸", "Teddy Bear", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_love_letter", "💌", "Love Letter", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_hug_people", "🫂", "Big Hug", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_ring", "💍", "Ring", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_heart_fire", "❤️‍🔥", "Heart on Fire", EmojiMotionStyle.HEARTBEAT)
            )
        ),
        AnimatedEmojiPack(
            id = "anim_party",
            title = "Celebration",
            iconEmoji = "🎉",
            items = listOf(
                AnimatedEmojiItem("ae_tada", "🎉", "Party Popper", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_confetti", "🎊", "Confetti", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_balloon", "🎈", "Balloon", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_cake", "🎂", "Birthday Cake", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_gift", "🎁", "Gift Box", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_trophy", "🏆", "Trophy", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_fire", "🔥", "Fire", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_lightning", "⚡", "Lightning", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_sparkles", "✨", "Sparkles", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_glowing_star", "🌟", "Glowing Star", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_dizzy_star", "💫", "Shooting Star", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_fireworks", "🎆", "Fireworks", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_rocket", "🚀", "Rocket", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_music", "🎶", "Music Notes", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_gamepad", "🎮", "Gaming", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_crown", "👑", "Crown", EmojiMotionStyle.FLOAT_SPARKLE)
            )
        ),
        AnimatedEmojiPack(
            id = "anim_hands",
            title = "Gestures",
            iconEmoji = "👍",
            items = listOf(
                AnimatedEmojiItem("ae_thumbs_up", "👍", "Thumbs Up", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_clap", "👏", "Applause", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_raised_hands", "🙌", "Celebrate", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_folded_hands", "🙏", "Thank You", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_handshake", "🤝", "Handshake", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_peace", "✌️", "Peace", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_fingers_crossed", "🤞", "Good Luck", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_love_you_gesture", "🤟", "Love Gesture", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_call_me", "🤙", "Call Me", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_wave", "👋", "Wave", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_flex", "💪", "Strong", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_salute", "🫡", "Salute", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_eyes", "👀", "Eyes", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_100", "💯", "100 Percent", EmojiMotionStyle.HEARTBEAT),
                AnimatedEmojiItem("ae_check", "✅", "Done", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_ok", "👌", "Perfect", EmojiMotionStyle.SOFT_BOB)
            )
        ),
        AnimatedEmojiPack(
            id = "anim_vibes",
            title = "Food & Vibes",
            iconEmoji = "☕",
            items = listOf(
                AnimatedEmojiItem("ae_coffee", "☕", "Coffee", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_pizza", "🍕", "Pizza", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_burger", "🍔", "Burger", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_donut", "🍩", "Donut", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_ice_cream", "🍦", "Ice Cream", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_cake_slice", "🍰", "Cake Slice", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_boba", "🧋", "Boba Tea", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_strawberry", "🍓", "Strawberry", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_rainbow", "🌈", "Rainbow", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_sun", "☀️", "Sunshine", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_moon", "🌙", "Crescent Moon", EmojiMotionStyle.SOFT_BOB),
                AnimatedEmojiItem("ae_cherry_blossom", "🌸", "Blossom", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_butterfly", "🦋", "Butterfly", EmojiMotionStyle.FLOAT_SPARKLE),
                AnimatedEmojiItem("ae_puppy", "🐶", "Puppy", EmojiMotionStyle.BOUNCE_TILT),
                AnimatedEmojiItem("ae_kitty", "🐱", "Kitty", EmojiMotionStyle.WAVE_NOD),
                AnimatedEmojiItem("ae_panda", "🐼", "Panda", EmojiMotionStyle.BOUNCE_TILT)
            )
        )
    )

    val allItems: List<AnimatedEmojiItem> = packs.flatMap { it.items }

    private val byId: Map<String, AnimatedEmojiItem> = allItems.associateBy { it.id }
    private val byEmoji: Map<String, AnimatedEmojiItem> = allItems.associateBy { it.emoji }

    fun findByIdOrEmoji(value: String?): AnimatedEmojiItem? {
        val clean = value?.trim() ?: return null
        return byId[clean] ?: byEmoji[clean]
    }
}

/**
 * Renders a looping Telegram-style animated emoji with motion tailored to its emotion.
 */
@Composable
fun AnimatedEmojiGlyph(
    item: AnimatedEmojiItem,
    fontSize: TextUnit = 34.sp,
    phaseOffsetMs: Int = 0,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "emoji_${item.id}")

    val animModifier = when (item.motion) {
        EmojiMotionStyle.HEARTBEAT -> {
            val scale by transition.animateFloat(
                initialValue = 0.92f,
                targetValue = 1.16f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 680, delayMillis = phaseOffsetMs % 200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "heartbeat_scale"
            )
            Modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        }

        EmojiMotionStyle.BOUNCE_TILT -> {
            val translateY by transition.animateFloat(
                initialValue = 3f,
                targetValue = -6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 740, delayMillis = phaseOffsetMs % 180, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bounce_y"
            )
            val rot by transition.animateFloat(
                initialValue = -7f,
                targetValue = 7f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bounce_rot"
            )
            Modifier.graphicsLayer {
                translationY = translateY
                rotationZ = rot
            }
        }

        EmojiMotionStyle.FLOAT_SPARKLE -> {
            val floatY by transition.animateFloat(
                initialValue = 4f,
                targetValue = -5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1200, delayMillis = phaseOffsetMs % 240, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "float_y"
            )
            val scale by transition.animateFloat(
                initialValue = 0.95f,
                targetValue = 1.10f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "sparkle_scale"
            )
            Modifier.graphicsLayer {
                translationY = floatY
                scaleX = scale
                scaleY = scale
            }
        }

        EmojiMotionStyle.WAVE_NOD -> {
            val rot by transition.animateFloat(
                initialValue = -11f,
                targetValue = 11f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 820, delayMillis = phaseOffsetMs % 160, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "wave_rot"
            )
            Modifier.graphicsLayer {
                rotationZ = rot
            }
        }

        EmojiMotionStyle.SOFT_BOB -> {
            val bobY by transition.animateFloat(
                initialValue = -3f,
                targetValue = 3f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1350, delayMillis = phaseOffsetMs % 220, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bob_y"
            )
            Modifier.graphicsLayer {
                translationY = bobY
            }
        }
    }

    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        Text(
            text = item.emoji,
            fontSize = fontSize,
            modifier = animModifier
        )
    }
}
