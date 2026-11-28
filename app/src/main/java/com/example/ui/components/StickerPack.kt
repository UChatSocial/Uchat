package com.example.ui.components

import androidx.annotation.DrawableRes
import com.example.R

data class ChatSticker(
    val id: String,
    val label: String,
    @DrawableRes val drawableRes: Int
)

/**
 * Built-in UChat transparent sticker pack rendered in both the keyboard-style
 * sticker picker and borderless WhatsApp/Telegram-style chat bubbles.
 */
object UChatStickerPack {
    const val PACK_NAME = "UChat Boy Pack"

    val allStickers: List<ChatSticker> = listOf(
        ChatSticker("sticker_thumbs_up", "Thumbs Up", R.drawable.sticker_thumbs_up),
        ChatSticker("sticker_hello", "Hello!", R.drawable.sticker_hello),
        ChatSticker("sticker_good_morning", "Good Morning!", R.drawable.sticker_good_morning),
        ChatSticker("sticker_bye_bye", "Bye Bye!", R.drawable.sticker_bye_bye),
        ChatSticker("sticker_miss_you", "Miss You", R.drawable.sticker_miss_you),
        ChatSticker("sticker_sorry", "Sorry", R.drawable.sticker_sorry),
        ChatSticker("sticker_wow", "Wow!", R.drawable.sticker_wow),
        ChatSticker("sticker_coffee_time", "Coffee Time", R.drawable.sticker_coffee_time),
        ChatSticker("sticker_welcome", "Welcome", R.drawable.sticker_welcome),
        ChatSticker("sticker_thank_you", "Thank You!", R.drawable.sticker_thank_you),
        ChatSticker("sticker_good_night", "Good Night", R.drawable.sticker_good_night)
    )

    private val byId: Map<String, ChatSticker> = allStickers.associateBy { it.id }

    fun findById(id: String?): ChatSticker? = id?.trim()?.let { byId[it] }
}
