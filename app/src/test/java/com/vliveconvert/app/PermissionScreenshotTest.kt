package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.PermissionScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 权限引导页：必需 / 建议分组、影响说明与真机同宽验收截图。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PermissionScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun render(
        dark: Boolean = false,
        fontScale: Float = 1f,
        statusText: String = "",
        onRequest: () -> Unit = {}
    ) {
        compose.setContent {
            VLiveConvertTheme(darkTheme = dark, dynamicColor = false) {
                CompositionLocalProvider(
                    LocalReduceMotion provides true,
                    LocalDensity provides Density(density = 3f, fontScale = fontScale)
                ) {
                    PermissionScreen(
                        onRequest = onRequest,
                        statusText = statusText,
                        appName = "影中影"
                    )
                }
            }
        }
    }

    private fun shot(name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val width = if (view.width > 0) view.width else 1080
        val height = if (view.height > 0) view.height else 2376
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/ui-shots").apply { mkdirs() }
        File("build/ui-shots", "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun layoutAB_groupsImpactsAndButtonAlign() {
        var requested = false
        render(onRequest = { requested = true })
        compose.waitForIdle()

        val required = compose.onNodeWithTag("permissionRequiredGroup", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val suggested = compose.onNodeWithTag("permissionSuggestedGroup", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val privacy = compose.onNodeWithTag("permissionPrivacyNote", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithTag("permissionRequestButton", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val page = compose.onNodeWithTag("permissionPageContent", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot

        assertTrue("required permissions should precede suggested permissions", required.bottom <= suggested.top)
        assertTrue("suggested permissions should precede the privacy note", suggested.bottom <= privacy.top)
        assertTrue("privacy note should precede the request button", privacy.bottom <= button.top)
        assertEquals("request button should align with page content",
            page.right - 16f * compose.activity.resources.displayMetrics.density, button.right, 1f)
        assertTrue("request button must keep a 48dp touch target",
            button.height >= 48f * compose.activity.resources.displayMetrics.density)

        // 四条说明的句尾词被 unbreakable() 粘过（字间有不可见的 WORD JOINER），按前缀包含匹配
        compose.onNodeWithText("没有它，无法扫描相册中的实况照", substring = true).assertExists()
        compose.onNodeWithText("没有它，找不到伴生 MP4，无法完成转", substring = true).assertExists()
        compose.onNodeWithText("没有它，无法开始转换：系统读取照片时会抹", substring = true).assertExists()
        compose.onNodeWithText("没有它，仍可转换，但不会显示完成通", substring = true).assertExists()

        compose.onNodeWithTag("permissionRequestButton").performClick()
        assertTrue("request button should invoke the permission request", requested)
    }

    @Test
    fun shotPermissionLight() {
        render()
        compose.waitForIdle()
        shot("permission_grouped_light")
    }

    @Test
    fun shotPermissionDark() {
        render(dark = true)
        compose.waitForIdle()
        shot("permission_grouped_dark")
    }

    @Test
    fun shotPermissionLargeFont() {
        render(
            fontScale = 1.5f,
            statusText = "请在系统设置中允许访问照片和视频，然后重新打开应用。"
        )
        compose.onNodeWithTag("permissionRequestButton").performScrollTo()
        compose.waitForIdle()
        shot("permission_grouped_largefont")
    }
}
