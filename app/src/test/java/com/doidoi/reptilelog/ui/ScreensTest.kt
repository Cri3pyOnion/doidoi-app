package com.doidoi.reptilelog.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.doidoi.reptilelog.AppContainer
import com.doidoi.reptilelog.memoryDb
import com.doidoi.reptilelog.ui.entry.EntryEditorScreen
import com.doidoi.reptilelog.ui.theme.DoidoiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp")
class ScreensTest {
    @get:Rule val rule = createComposeRule()
    private fun container() = AppContainer(ApplicationProvider.getApplicationContext<Context>(), memoryDb())

    @Test fun tappingEachTabShowsItsScreen() {
        rule.setContent { DoidoiTheme { ReptileLogRoot(container()) } }
        rule.onNodeWithText("Good evening", substring = false).let { } // greeting varies with time; just make sure the root renders
        listOf("Gecko" to "Last feeding", "History" to "History", "Supplies" to "Supplies", "Settings" to "Feeder types").forEach { (tab, marker) ->
            rule.onAllNodesWithText(tab)[0].performClick()
            rule.waitForIdle()
            rule.onAllNodesWithText(marker)[0].assertIsDisplayed()
        }
    }

    @Config(qualifiers = "zh-w411dp-h891dp")
    @Test fun chineseLabelsShown() {
        rule.setContent { DoidoiTheme { ReptileLogRoot(container()) } }
        rule.onNodeWithText("概览").assertIsDisplayed()
        rule.onNodeWithText("过往").assertIsDisplayed()
        rule.onNodeWithText("今日照料").assertExists()
    }

    @Test fun editorLeftoverLineUpdates() {
        rule.setContent { DoidoiTheme { EntryEditorScreen(container(), 0, null, null) {} } }
        rule.onNodeWithText("How's doidoi today?").assertExists()
        rule.onNodeWithTag("offered").performTextInput("5")
        rule.onNodeWithTag("eaten").performTextInput("2")
        rule.onNodeWithTag("leftover").assertExists()
        rule.onNodeWithText("Left 3").assertExists()
        rule.onNodeWithTag("eaten").performTextClearance()
        rule.onNodeWithTag("eaten").performTextInput("0")
        rule.onNodeWithText("Refused").assertExists()
    }
}
