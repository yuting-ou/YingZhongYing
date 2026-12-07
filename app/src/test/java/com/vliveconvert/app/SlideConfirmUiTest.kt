package com.vliveconvert.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.activity.ComponentActivity
import com.vliveconvert.app.ui.GlassSlideToConfirm
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 滑动确认组件本体：滑满必须回调一次确认（隔离 MainScreen 接线）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SlideConfirmUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun swipeFullConfirmsOnce() {
        var confirmed = 0
        compose.setContent {
            VLiveConvertTheme {
                GlassSlideToConfirm(
                    instruction = "滑动确认",
                    onConfirm = { confirmed++ }
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("slide_confirm_track").performTouchInput {
            swipe(start = centerLeft, end = centerRight)
        }
        compose.mainClock.advanceTimeBy(500) // 推过「脉搏」delay(280)
        compose.waitForIdle()
        assertEquals("滑满必须确认一次", 1, confirmed)
    }
}
