package com.example

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.EmojiBasePicker
import com.example.ui.components.EmojiBaseRepository
import com.example.ui.components.SpecialAnimatedEmoji
import com.example.ui.components.SpecialEmojiCatalog
import com.example.ui.components.StickerKeyboardTray
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.UChatTheme
import org.junit.Assert.assertEquals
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
    fun renderStickerKeyboardTrayWithFadeVisibilityAndSwitchTabs() {
        val showTray = mutableStateOf(false)
        val appCtx = ApplicationProvider.getApplicationContext<android.content.Context>()
        EmojiBaseRepository.recordRecentEmoji(appCtx, "[ue:fl_a]")
        EmojiBaseRepository.recordRecentEmoji(appCtx, "😀")

        composeTestRule.setContent {
            UChatTheme(themeModeOverride = ThemeMode.DARK) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth())
                    AnimatedVisibility(
                        visible = showTray.value,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(110))
                    ) {
                        StickerKeyboardTray(
                            customerId = "test_uid",
                            onSelectEmoji = {},
                            onBackspaceEmoji = {},
                            onSelectKlipyGif = {},
                            onSelectKlipySticker = {},
                            onSwitchToKeyboard = { showTray.value = false },
                            navBarBottomPadding = 48.dp
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle { showTray.value = true }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tray_tab_gifs", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tray_tab_stickers", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tray_tab_emojis", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle { showTray.value = false }
        composeTestRule.waitForIdle()
    }

    @Test
    fun renderAllSpecialEmojisAcrossPhasesAndCheckUniqueIds() {
        val all = SpecialEmojiCatalog.flashLetters +
            SpecialEmojiCatalog.neonLetters +
            SpecialEmojiCatalog.candleNumbers +
            SpecialEmojiCatalog.birthdayIcons
        assertEquals(all.map { it.id }.distinct().size, all.size)

        composeTestRule.mainClock.autoAdvance = false
        val phase = mutableStateOf(0f)

        composeTestRule.setContent {
            UChatTheme(themeModeOverride = ThemeMode.DARK) {
                Box(modifier = Modifier.fillMaxSize()) {
                    all.forEach { def ->
                        SpecialAnimatedEmoji(
                            def = def,
                            timeSecProvider = { phase.value },
                            size = 33.dp,
                            modifier = Modifier.size(33.dp)
                        )
                    }
                }
            }
        }
        listOf(0f, 0.5f, 1.3f, 2.6f, 62.4f).forEach { t ->
            phase.value = t
            composeTestRule.mainClock.advanceTimeByFrame()
        }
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
        val cats = EmojiBaseRepository.parseCompactJsonForTest(raw)
        val group0 = cats.firstOrNull { it.id == 0 }
        val unicodes = group0?.emojis?.map { it.unicode }.orEmpty()
        assertEquals(unicodes.distinct().size, unicodes.size)
    }

    @Test
    fun defaultCatalogHasAllNineCategoriesWithoutDuplicates() {
        val cats = com.example.ui.components.DefaultEmojiCatalog.categories
        assertEquals(listOf(0, 1, 3, 4, 5, 6, 7, 8, 9), cats.map { it.id })
        val allNormalized = cats.flatMap { it.emojis }.map { it.unicode.replace("\uFE0F", "") }
        assertEquals(allNormalized.distinct().size, allNormalized.size)
        org.junit.Assert.assertTrue(allNormalized.size >= 700)
        org.junit.Assert.assertNotNull(SpecialEmojiCatalog.findById("fl_a"))
        org.junit.Assert.assertNotNull(SpecialEmojiCatalog.findById("ne_b"))
        org.junit.Assert.assertNotNull(SpecialEmojiCatalog.findById("bd_2"))
    }
}
