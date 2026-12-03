package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vliveconvert.app.ui.opticalCenter
import com.vliveconvert.app.ui.opticalOffset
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

/**
 * 图标光学重心标定台（**只用于人工目视，不做断言**）。
 *
 * Material 图标的字形边界框 ≠ 视觉重心：PlayArrow 的三角偏左、Check 偏左下、
 * ArrowBack 的箭头偏左、LocationOn 的钉头偏上……
 * 几何居中（Box 的 Alignment.Center）会让这些图标看着「歪」。
 *
 * 两个产物：
 * - `icon-optical-measure.png`：**离屏**渲染的纯图标条（每格 240px），
 *   交给 `tools/measure_icon_optical.py` 按像素求重心 → 得到需要的偏移比例。
 *   离屏是为了避开窗口主题背景（不透明，扫 decorView 只会量到整屏）。
 * - `icon-optical.png`：带十字准线的目视对照（左＝几何居中，右＝光学修正后），
 *   用来肉眼确认修正后的图标确实压在准线上。
 *
 * 改偏移数值 → 重跑本测试 → 跑 Python 分析 → 看图 → 再调。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IconOpticalDiagnosticTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    /** 离屏测量条每格边长（px），必须与 tools/measure_icon_optical.py 的 CELL_PX 一致 */
    private val cellPx = 240

    private val targets = listOf(
        "PlayArrow" to Icons.Filled.PlayArrow,
        "Check" to Icons.Filled.Check,
        "ArrowBack" to Icons.Filled.ArrowBack,
        "LocationOn" to Icons.Filled.LocationOn,
        "Delete" to Icons.Filled.Delete,
        "Refresh" to Icons.Filled.Refresh,
        "Share" to Icons.Filled.Share,
        "Close" to Icons.Filled.Close
    )

    /** 离屏渲染纯图标条：每格一个图标，透明背景，供 Python 按像素求重心 */
    @Composable
    private fun OffscreenStrip(onRendered: (ImageBitmap) -> Unit) {
        val image = remember { ImageBitmap(cellPx * targets.size, cellPx) }
        val painters = targets.map { rememberVectorPainter(it.second) }
        val density = LocalDensity.current
        LaunchedEffect(Unit) {
            val canvas = androidx.compose.ui.graphics.Canvas(image)
            CanvasDrawScope().draw(
                density = density,
                layoutDirection = LayoutDirection.Ltr,
                canvas = canvas,
                size = Size(cellPx * targets.size.toFloat(), cellPx.toFloat())
            ) {
                painters.forEachIndexed { i, painter ->
                    with(painter) {
                        translate(i * cellPx.toFloat(), 0f) {
                            draw(size = Size(cellPx.toFloat(), cellPx.toFloat()))
                        }
                    }
                }
            }
            onRendered(image)
        }
    }
    /** 带十字准线的图标格：准线穿过容器几何中心 */
    @Composable
    private fun Probe(label: String, icon: ImageVector, box: Int, iconSize: Int, corrected: Boolean) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(box.dp)
                    .background(Color(0xFFE8EAF0), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val c = size.width / 2f
                    val t = 1f
                    drawRect(
                        color = Color(0xFFE11D48),
                        topLeft = Offset(c - t, 0f),
                        size = Size(t * 2, size.height)
                    )
                    drawRect(
                        color = Color(0xFFE11D48),
                        topLeft = Offset(0f, c - t),
                        size = Size(size.width, t * 2)
                    )
                }
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Color(0xFF1B1D29),
                    modifier = Modifier
                        .size(iconSize.dp)
                        .then(
                            if (corrected) Modifier.opticalCenter(icon, iconSize.dp)
                            else Modifier
                        )
                )
            }
            Text(
                "$label $iconSize",
                fontSize = 9.sp,
                color = Color(0xFF4B4F63),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }

    /**
     * 回归防线：光学偏移表是按 `icon.name` 匹配的，而页面用的是
     * `Icons.AutoMirrored.Filled.ArrowBack` / `ArrowForward` 变体。
     * 一旦变体的 name 与表里的键对不上，**返回/前向箭头会静默地拿不到任何偏移**
     * （表匹配不到就返回 0，页面照常渲染，看不出任何异常）。
     */
    @Test
    fun opticalTableMatchesAutoMirroredArrows() {
        println("NAME ArrowBack=${Icons.AutoMirrored.Filled.ArrowBack.name}")
        println("NAME ArrowForward=${Icons.AutoMirrored.Filled.ArrowForward.name}")
        val back = opticalOffset(Icons.AutoMirrored.Filled.ArrowBack, 18.dp)
        val forward = opticalOffset(Icons.AutoMirrored.Filled.ArrowForward, 18.dp)
        println("OFFSET back=$back forward=$forward")
        assertTrue("AutoMirrored 返回箭头必须拿到光学偏移（name 对不上就会是 0）",
            back.x != 0.dp || back.y != 0.dp)
        assertTrue("AutoMirrored 前向箭头必须拿到光学偏移",
            forward.x != 0.dp || forward.y != 0.dp)
        // 对称性：前向箭头是返回箭头的镜像
        assertEquals("前向箭头应是返回箭头的镜像偏移",
            -back.x.value, forward.x.value, 0.01f)
    }

    /**
     * RTL 防线：应用声明了 `android:supportsRtl="true"`，RTL 语言下
     * AutoMirrored 箭头会被镜像成朝右，字形也左右翻转——
     * 水平偏移的符号必须跟着反过来，否则 RTL 下箭头是反方向偏的。
     */
    @Test
    fun opticalOffsetFlipsInRtl() {
        val backLtr = opticalOffset(Icons.AutoMirrored.Filled.ArrowBack, 18.dp, ltr = true)
        val backRtl = opticalOffset(Icons.AutoMirrored.Filled.ArrowBack, 18.dp, ltr = false)
        assertEquals("RTL 下水平偏移必须取反",
            -backLtr.x.value, backRtl.x.value, 0.001f)
        assertEquals("垂直偏移不随书写方向变",
            backLtr.y.value, backRtl.y.value, 0.001f)
    }

    /**
     * RTL 防线（对**物理**偏移的断言）：
     * 应用声明了 `android:supportsRtl="true"`，RTL 下 AutoMirrored 箭头会整体镜像，
     * 它的重心也跟着镜像 → 物理偏移方向必须反过来；
     * 而 PlayArrow 这类**非镜像**字形在 RTL 下字形不变，物理偏移方向也不该变。
     */
    @Test
    fun opticalOffsetFlipsOnlyMirroredGlyphsInRtl() {
        // 镜像字形（AutoMirrored 箭头）：RTL 下物理偏移取反
        val backLtr = opticalOffset(Icons.AutoMirrored.Filled.ArrowBack, 18.dp, ltr = true)
        val backRtl = opticalOffset(Icons.AutoMirrored.Filled.ArrowBack, 18.dp, ltr = false)
        assertEquals("镜像字形在 RTL 下物理偏移必须取反",
            -backLtr.x.value, backRtl.x.value, 0.001f)
        // 非镜像字形：RTL 下物理偏移方向不变
        val playLtr = opticalOffset(Icons.Filled.PlayArrow, 18.dp, ltr = true)
        val playRtl = opticalOffset(Icons.Filled.PlayArrow, 18.dp, ltr = false)
        assertEquals("非镜像字形在 RTL 下物理偏移方向不应变",
            playLtr.x.value, playRtl.x.value, 0.001f)
        // 垂直方向两者都不随书写方向变
        assertEquals("垂直偏移不随书写方向变",
            backLtr.y.value, backRtl.y.value, 0.001f)
    }
    @Test
    fun shotIconOpticalMeasure() {
        var saved = false
        compose.setContent {
            VLiveConvertTheme(darkTheme = false, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(Color.White)) {
                    OffscreenStrip { image ->
                        if (!saved) {
                            saved = true
                            val dir = File("build/ui-shots").apply { mkdirs() }
                            File(dir, "icon-optical-measure.png").outputStream().use {
                                image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
                            }
                            // 名单与格宽一起输出：Python 侧不再硬编码，
                            // 两处列表漂移时不会「静默测错」而是对不上号
                            File(dir, "icon-optical-meta.txt").writeText(
                                buildString {
                                    appendLine("cell=$cellPx")
                                    targets.forEach { (name, _) -> appendLine(name) }
                                }
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** 目视对照：左＝几何居中，右＝光学修正后 */
    @Test
    fun shotIconOptical() {
        compose.setContent {
            VLiveConvertTheme(darkTheme = false, dynamicColor = false) {
                Row(
                    Modifier
                        .fillMaxSize()
                        .background(Color.White)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("几何居中", fontSize = 12.sp)
                        targets.forEach { (name, icon) ->
                            Probe(name, icon, 40, 18, corrected = false)
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("光学修正后", fontSize = 12.sp)
                        targets.forEach { (name, icon) ->
                            Probe(name, icon, 40, 18, corrected = true)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val w = if (view.width > 0) view.width else 1080
        val h = if (view.height > 0) view.height else 2280
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/ui-shots").apply { mkdirs() }
        File(dir, "icon-optical.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
