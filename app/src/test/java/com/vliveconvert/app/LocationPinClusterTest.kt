package com.vliveconvert.app

import com.vliveconvert.app.ui.clusterByNeighborhood
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

/**
 * 地图图钉的邻域聚类（空间桶实现）回归：
 *
 * - **逐项等价**：与「逐点扫全部分组」的朴素实现（改动前的原样逻辑）分组号完全一致，
 *   成员顺序也就一致 → 图钉数量、位置（各簇均值）逐位不变，视觉呈现不变；
 * - **更快**：散开的大样本上，朴素实现要逐点扫全部分组（O(n²)），空间桶只碰相邻 3×3 桶。
 */
class LocationPinClusterTest {

    /** 朴素实现（改动前的原样逻辑）：逐点找「第一个有成员在 cell 内的分组」 */
    private fun naiveCluster(xs: FloatArray, ys: FloatArray, cell: Float): IntArray {
        val groups = mutableListOf<MutableList<Int>>()
        val groupOf = IntArray(xs.size)
        for (i in xs.indices) {
            val hit = groups.indexOfFirst { g ->
                g.any { j -> hypot(xs[j] - xs[i], ys[j] - ys[i]) < cell }
            }
            if (hit >= 0) {
                groupOf[i] = hit
                groups[hit].add(i)
            } else {
                groupOf[i] = groups.size
                groups.add(mutableListOf(i))
            }
        }
        return groupOf
    }

    private fun assertSameAsNaive(
        label: String, xs: FloatArray, ys: FloatArray, cell: Float
    ) = assertArrayEquals(
        label, naiveCluster(xs, ys, cell), clusterByNeighborhood(xs, ys, cell))

    // ───────────────────────────── 逐项等价 ─────────────────────────────

    /** 随机散布：点数 × 画布 × 格宽的组合全部对齐 */
    @Test
    fun matchesNaiveOnRandomDatasets() {
        var seed = 1
        for (n in listOf(1, 2, 3, 17, 200, 1500)) {
            for ((w, h, cell) in listOf(
                Triple(1080f, 600f, 78f),      // 真机画布量级
                Triple(20000f, 20000f, 78f),   // 散得很开：几乎每点自成一簇
                Triple(300f, 300f, 26f)        // 小画布：几乎全并成一簇
            )) {
                val rnd = Random(seed++)
                val xs = FloatArray(n) { rnd.nextFloat() * w }
                val ys = FloatArray(n) { rnd.nextFloat() * h }
                assertSameAsNaive("n=$n 画布=${w}×${h} cell=$cell", xs, ys, cell)
            }
        }
    }

    /** 真实形态：照片聚在少数几个地点（每处几十张，抖动几像素） */
    @Test
    fun matchesNaiveOnPhotoClusters() {
        val rnd = Random(7)
        val centers = List(20) { rnd.nextFloat() * 1080f to rnd.nextFloat() * 600f }
        val n = 3000
        val xs = FloatArray(n) { centers[it % centers.size].first + (rnd.nextFloat() - 0.5f) * 30f }
        val ys = FloatArray(n) { centers[it % centers.size].second + (rnd.nextFloat() - 0.5f) * 30f }

        assertSameAsNaive("照片簇", xs, ys, 78f)
    }

    /** 边界：空表、全重合、恰好等于 cell、负坐标、大坐标 */
    @Test
    fun matchesNaiveOnEdgeCases() {
        assertArrayEquals(
            "空表", IntArray(0),
            clusterByNeighborhood(FloatArray(0), FloatArray(0), 78f))

        val same = FloatArray(10) { 5f }
        assertSameAsNaive("全重合", same, same, 78f)
        assertEquals("全重合应并成一簇", 1, clusterByNeighborhood(same, same, 78f).distinct().size)

        // 判定是「严格小于」：恰好等于 cell 不合并，差一点才合并
        val onCell = floatArrayOf(0f, 78f, 156f)
        val flat = floatArrayOf(0f, 0f, 0f)
        assertSameAsNaive("恰好等于 cell", onCell, flat, 78f)
        assertEquals("恰好等于 cell 不该合并", 3,
            clusterByNeighborhood(onCell, flat, 78f).distinct().size)

        val underCell = floatArrayOf(0f, 77.9f, 155.8f)
        assertSameAsNaive("略小于 cell", underCell, flat, 78f)
        assertEquals("略小于 cell 应合并成一簇", 1,
            clusterByNeighborhood(underCell, flat, 78f).distinct().size)

        val negative = floatArrayOf(-500f, -499f, -1000f, 5000f, -500.5f)
        val negativeY = floatArrayOf(-20f, -21f, 300f, 900f, -20.5f)
        assertSameAsNaive("负坐标", negative, negativeY, 78f)
    }

    // ───────────────────────────── 性能 ─────────────────────────────

    private fun bestOfNanos(repeats: Int, block: () -> Unit): Long {
        var best = Long.MAX_VALUE
        repeat(repeats) {
            val t0 = System.nanoTime()
            block()
            val t = System.nanoTime() - t0
            if (t < best) best = t
        }
        return best
    }

    /**
     * 散开的大样本（每点几乎自成一簇）：朴素实现逐点扫全部分组，优化版只碰相邻桶。
     * 取多轮最小值，避免被机器抖动带偏；倍率要求留足余量。
     */
    @Test
    fun spreadDatasetIsMuchFasterThanNaive() {
        val n = 5000
        val rnd = Random(11)
        val xs = FloatArray(n) { rnd.nextFloat() * 40000f }
        val ys = FloatArray(n) { rnd.nextFloat() * 40000f }
        val cell = 78f

        clusterByNeighborhood(xs, ys, cell) // 预热 JIT
        naiveCluster(xs, ys, cell)
        val fast = bestOfNanos(5) { clusterByNeighborhood(xs, ys, cell) }
        val naive = bestOfNanos(3) { naiveCluster(xs, ys, cell) }

        assertArrayEquals("性能用例同样要求逐项等价",
            naiveCluster(xs, ys, cell), clusterByNeighborhood(xs, ys, cell))
        println("散开大样本：朴素 ${naive / 1_000_000}ms / 空间桶 ${fast / 1_000_000}ms")
        // 实测约 100 倍；阈值刻意留宽，避免机器抖动把发版流水线的单测搞红
        assertTrue(
            "空间桶应远快于朴素实现（朴素 ${naive / 1_000_000}ms / 优化 ${fast / 1_000_000}ms）",
            fast * 5 < naive)
    }

    /** 真机画布量级（5000 张 / 500 个地点）：扫完那一刻不再卡顿 */
    @Test
    fun realisticLibraryIsFasterThanNaive() {
        val n = 5000
        val rnd = Random(13)
        val centers = List(500) { rnd.nextFloat() * 1080f to rnd.nextFloat() * 600f }
        val xs = FloatArray(n) { centers[it % centers.size].first + (rnd.nextFloat() - 0.5f) * 12f }
        val ys = FloatArray(n) { centers[it % centers.size].second + (rnd.nextFloat() - 0.5f) * 12f }
        val cell = 78f

        clusterByNeighborhood(xs, ys, cell)
        naiveCluster(xs, ys, cell)
        val fast = bestOfNanos(5) { clusterByNeighborhood(xs, ys, cell) }
        val naive = bestOfNanos(5) { naiveCluster(xs, ys, cell) }

        assertArrayEquals("性能用例同样要求逐项等价",
            naiveCluster(xs, ys, cell), clusterByNeighborhood(xs, ys, cell))
        println("真机量级：朴素 ${naive / 1_000_000}ms / 空间桶 ${fast / 1_000_000}ms")
        // 实测约 3 倍；这条只守「不许比朴素慢」，倍率不设死（点位分布变了会跟着变）
        assertTrue(
            "真机量级下空间桶不应慢于朴素实现（朴素 ${naive / 1_000_000}ms / 优化 ${fast / 1_000_000}ms）",
            fast < naive)
    }
}
