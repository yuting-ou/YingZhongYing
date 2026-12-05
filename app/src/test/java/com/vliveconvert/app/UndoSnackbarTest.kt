package com.vliveconvert.app

import androidx.activity.ComponentActivity
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vliveconvert.app.ui.ThemedSnackbar
import com.vliveconvert.app.ui.UndoSnackbarVisuals
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
class UndoSnackbarTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun undoThumbnailMessageAndActionShareVisualCenter() {
        val visuals = UndoSnackbarVisuals(
            message = "已移除 IMG_20250801_153402.jpg",
            actionLabel = "撤销",
            withDismissAction = true,
            duration = SnackbarDuration.Long,
            thumbnailUri = "content://media/external/images/media/1"
        )
        val data = object : SnackbarData {
            override val visuals: SnackbarVisuals = visuals
            override fun performAction() {}
            override fun dismiss() {}
        }
        compose.setContent {
            VLiveConvertTheme(dynamicColor = false) {
                ThemedSnackbar(data)
            }
        }
        compose.waitForIdle()

        val thumb = compose.onNodeWithTag("undoThumbnail", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val message = compose.onNodeWithTag("undoMessage", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val action = compose.onNodeWithTag("undoAction", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(thumb.center.y, message.center.y, 1f)
        assertEquals(thumb.center.y, action.center.y, 1f)
    }

    @Test
    fun undoSnackbarShowsThumbnailMessageAndActions() {
        var acted = false
        var dismissed = false
        val visuals = UndoSnackbarVisuals(
            message = "已移除 IMG_20250801_153402.jpg",
            actionLabel = "撤销",
            withDismissAction = true,
            duration = SnackbarDuration.Long,
            thumbnailUri = "content://media/external/images/media/1"
        )
        val data = object : SnackbarData {
            override val visuals: SnackbarVisuals = visuals
            override fun performAction() { acted = true }
            override fun dismiss() { dismissed = true }
        }
        compose.setContent {
            VLiveConvertTheme(dynamicColor = false) {
                ThemedSnackbar(data)
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("undoThumbnail", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("已移除 IMG_20250801_153402.jpg").assertExists()
        compose.onNodeWithText("撤销").performClick()
        compose.onNodeWithContentDescription("关闭").performClick()
        assertTrue(acted)
        assertTrue(dismissed)
    }
}
