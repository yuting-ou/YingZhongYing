package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.vliveconvert.app.ui.AboutScreen
import com.vliveconvert.app.ui.LocalReduceMotion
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

/** 关于页：简洁信息层级、折叠许可与真机同宽验收截图。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AboutScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun render(
        dark: Boolean = false,
        fontScale: Float = 1f,
        onCheckUpdates: () -> Unit = {}
    ) {
        compose.setContent {
            VLiveConvertTheme(darkTheme = dark, dynamicColor = false) {
                CompositionLocalProvider(
                    LocalReduceMotion provides true,
                    LocalDensity provides Density(density = 3f, fontScale = fontScale)
                ) {
                    AboutScreen(
                        appName = "影中影",
                        versionName = "2.9.1-test5",
                        onBack = {},
                        onCheckUpdates = onCheckUpdates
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
    fun layoutB_brandActionsAndDisclosuresStackAndAlign() {
        var updateClicked = false
        render(onCheckUpdates = { updateClicked = true })
        compose.waitForIdle()

        val brand = compose.onNodeWithTag("aboutBrandHeader", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val actions = compose.onNodeWithTag("aboutActions", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val license = compose.onNodeWithTag("aboutLicenseCard", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val thirdParty = compose.onNodeWithTag("aboutThirdPartyCard", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val source = compose.onNodeWithTag("aboutSourceButton", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val update = compose.onNodeWithTag("aboutUpdateButton", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot

        assertTrue("brand header should precede actions", brand.bottom <= actions.top)
        assertTrue("actions should precede license card", actions.bottom <= license.top)
        assertTrue("license card should precede third-party card", license.bottom <= thirdParty.top)
        assertEquals("source and update buttons should have equal width", source.width, update.width, 1f)
        assertTrue("source button should keep a 48dp touch target",
            source.height >= 48f * compose.activity.resources.displayMetrics.density)

        compose.onNodeWithTag("aboutLicenseExpanded").assertDoesNotExist()
        compose.onNodeWithText("查看许可证").performClick()
        compose.onNodeWithTag("aboutLicenseExpanded").assertExists()
        compose.onNodeWithText("收起").performClick()
        compose.onNodeWithTag("aboutLicenseExpanded").assertDoesNotExist()

        compose.onNodeWithTag("aboutThirdPartyExpanded").assertDoesNotExist()
        compose.onNodeWithText("展开").performClick()
        compose.onNodeWithTag("aboutThirdPartyExpanded").assertExists()

        compose.onNodeWithTag("aboutUpdateButton").performClick()
        assertTrue("update button should invoke the existing callback", updateClicked)
    }

    @Test
    fun shotAboutCompactLight() {
        render()
        compose.waitForIdle()
        shot("about_compact_light")
    }

    @Test
    fun shotAboutCompactDark() {
        render(dark = true)
        compose.waitForIdle()
        shot("about_compact_dark")
    }

    @Test
    fun shotAboutCompactLargeFont() {
        render(fontScale = 1.5f)
        compose.waitForIdle()
        shot("about_compact_largefont")
    }

    @Test
    fun shotAboutLicenseExpanded() {
        render()
        compose.onNodeWithText("查看许可证").performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithTag("aboutLicenseText").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("aboutLicenseExpanded").performScrollTo()
        compose.waitForIdle()
        shot("about_license_expanded")
    }

    @Test
    fun shotAboutThirdPartyExpanded() {
        render()
        compose.onNodeWithText("展开").performClick()
        compose.onNodeWithTag("aboutThirdPartyExpanded").performScrollTo()
        compose.waitForIdle()
        shot("about_thirdparty_expanded")
    }
}
