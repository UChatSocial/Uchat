package com.example

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmojiBasePicker
import com.example.ui.components.SpecialAnimatedEmoji
import com.example.ui.components.SpecialEmojiCatalog
import com.example.ui.components.StickerKeyboardTray
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.UChatTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EmojiTrayCrashTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun renderStickerKeyboardTrayOpenCloseAndSwitchTabs() {
        composeTestRule.setContent {
            UChatTheme(themeModeOverride = ThemeMode.DARK) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth())
                    StickerKeyboardTray(
                        customerId = "test_uid",
                        onSelectEmoji = {},
                        onBackspaceEmoji = {},
                        onSelectKlipyGif = {},
                        onSelectKlipySticker = {},
                        onSwitchToKeyboard = {},
                        navBarBottomPadding = 48.dp
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tray_tab_gifs", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tray_tab_stickers", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tray_tab_emojis", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun renderAllSpecialEmojisAcrossPhases() {
        composeTestRule.mainClock.autoAdvance = false
        val all = SpecialEmojiCatalog.flashLetters +
            SpecialEmojiCatalog.neonLetters +
            SpecialEmojiCatalog.candleNumbers +
            SpecialEmojiCatalog.birthdayIcons

        composeTestRule.setContent {
            UChatTheme(themeModeOverride = ThemeMode.DARK) {
                Box(modifier = Modifier.fillMaxSize()) {
                    all.forEach { def ->
                        SpecialAnimatedEmoji(
                            def = def,
                            timeSecProvider = { 1.3f },
                            size = 33.dp,
                            modifier = Modifier.size(33.dp)
                        )
                    }
                }
            }
        }
        repeat(4) { composeTestRule.mainClock.advanceTimeByFrame() }
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.waitForIdle()
    }

    @Test
    fun renderStandaloneEmojiBasePicker() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            UChatTheme(themeModeOverride = ThemeMode.LIGHT) {
                EmojiBasePicker(
                    onEmojiSelected = {},
                    onBackspace = null,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        repeat(4) { composeTestRule.mainClock.advanceTimeByFrame() }
        composeTestRule.mainClock.advanceTimeBy(800L)
        composeTestRule.waitForIdle()
    }

    @Test
    fun duplicateEmojiJsonIsDeduplicated() {
        val raw = """
            [
              {"group":0,"unicode":"😀","label":"grinning face","tags":["smile"]},
              {"group":0,"unicode":"😀","label":"grinning face dup","tags":["happy"]},
              {"group":0,"unicode":"😂","label":"tears of joy","tags":["lol"]}
            ]
        """.trimIndent()
        val cats = com.example.ui.components.EmojiBaseRepository.parseCompactJsonForTest(raw)
        val group0 = cats.firstOrNull { it.id == 0 }
        val unicodes = group0?.emojis?.map { it.unicode }.orEmpty()
        org.junit.Assert.assertEquals(unicodes.distinct().size, unicodes.size)
    }
}
