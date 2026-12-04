package com.vliveconvert.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vliveconvert.app.picker.OriginalViewerErrorState
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
class OriginalViewerErrorStateTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun showsRecoveryActionsAndInvokesCallbacks() {
        var retried = false
        var opened = false
        var removed = false
        compose.setContent {
            VLiveConvertTheme(darkTheme = true, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    OriginalViewerErrorState(
                        onRetry = { retried = true },
                        onOpenInGallery = { opened = true },
                        onRemove = { removed = true }
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("暂时无法打开这张照片").assertExists()
        compose.onNodeWithText("重试").performClick()
        compose.onNodeWithText("在相册中打开").performClick()
        compose.onNodeWithText("从列表移除").performClick()

        assertTrue(retried)
        assertTrue(opened)
        assertTrue(removed)
    }

    @Test
    fun removeActionIsHiddenOutsideMainQueue() {
        compose.setContent {
            VLiveConvertTheme(darkTheme = true, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    OriginalViewerErrorState(
                        onRetry = {},
                        onOpenInGallery = {},
                        onRemove = null
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("从列表移除").assertDoesNotExist()
    }
}
