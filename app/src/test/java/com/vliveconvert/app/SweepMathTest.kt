package com.vliveconvert.app

import com.vliveconvert.app.ui.sweepBandAlpha
import com.vliveconvert.app.ui.sweepBandCenter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 页面扫光转场的数学（liquid-glass glass-sweep 移植）：
 * 波带中心从屏幕外 12% 扫到 112%（两端拖尾）；波峰是高斯 crest exp(−d²×28)。
 * 端点写死——拖尾不够会让波带「从屏幕边缘硬冒出来」，crest 系数写错会让
 * 波带腰粗腰细不成「波」。
 */
class SweepMathTest {

    @Test
    fun bandCenterTravelsOffscreenToOffscreen() {
        assertEquals(-0.12f, sweepBandCenter(0f), 0.0001f)
        assertEquals(1.12f, sweepBandCenter(1f), 0.0001f)
        assertEquals(0.5f, sweepBandCenter(0.5f), 0.0001f)
    }

    @Test
    fun crestPeaksAtCenterAndDecaysSymmetrically() {
        assertEquals(1f, sweepBandAlpha(0f), 0.0001f)
        // 对称衰减：±1 标准差处
        assertEquals(sweepBandAlpha(1f), sweepBandAlpha(-1f), 0.0001f)
        assertTrue("半标准差处应已明显衰减", sweepBandAlpha(0.5f) < 0.25f)
        assertTrue("两个标准差外近乎消失", sweepBandAlpha(2f) < 0.004f)
    }
}
