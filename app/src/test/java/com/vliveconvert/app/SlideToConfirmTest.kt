package com.vliveconvert.app

import com.vliveconvert.app.ui.slideConfirms
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 滑动确认的数学（liquid-glass GlassSlideToConfirm 的 flick 规则移植）：
 * 拖到 85% 即确认；松手时仍以 >600px/s 向前甩且过半，按甩速确认。
 * 边界值直测——阈值写错（比如把 0.85 写成 0.5）会让「误触即清空」，
 * 回弹规则写反则让「甩不动」，两向都要钉死。
 */
class SlideToConfirmTest {

    @Test
    fun draggedToEndConfirms() {
        assertTrue(slideConfirms(0.86f, 0f))
        assertTrue(slideConfirms(1f, 0f))
    }

    @Test
    fun shortDragDoesNotConfirm() {
        assertFalse(slideConfirms(0.84f, 0f))
        assertFalse(slideConfirms(0.5f, 0f))
        assertFalse(slideConfirms(0f, 0f))
    }

    @Test
    fun flickConfirmsOnlyWhenFastAndPastHalf() {
        // 快甩 + 已过半 → 确认（不必拖满）
        assertTrue(slideConfirms(0.6f, 800f))
        assertTrue(slideConfirms(0.51f, 601f))
        // 慢甩不认：速度不够就不给免死金牌
        assertFalse(slideConfirms(0.6f, 600f))
        assertFalse(slideConfirms(0.6f, 100f))
        // 快但没过半 → 回弹（甩得再猛也不越过「一半」这条线）
        assertFalse(slideConfirms(0.49f, 5000f))
        // 反向甩（速度为负）永远不确认：过半但未到 85% 的区间才测得出方向
        assertFalse(slideConfirms(0.6f, -800f))
    }
}
