package com.vliveconvert.app

import androidx.compose.ui.unit.sp
import com.vliveconvert.app.ui.theme.DesignTokens
import org.junit.Assert.assertEquals
import org.junit.Test

class DesignTokensTest {
    @Test
    fun polishTypographyTokens_matchApprovedDirection() {
        assertEquals(14.sp, DesignTokens.SectionLabel)
        assertEquals(13.sp, DesignTokens.Body)
        assertEquals(12.sp, DesignTokens.BodySmall)
        assertEquals(13.sp, DesignTokens.RowTitle)
    }
}
