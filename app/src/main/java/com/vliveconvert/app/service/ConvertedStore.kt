package com.vliveconvert.app.service

import android.content.Context
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream

/**
 * 精确「已转」索引：源图片绝对路径（小写）→ 转换产物 URI。
 *
 * 选择器此前只能按「同名/同基名(n)」启发式猜，同名碰撞时会误标；转换成功时
 * 服务知道确切的源路径与产物 URI，落盘成一张小映射即可精确判定。上限 5000
 * （超出淘汰最旧），损坏容错照 BatchLog：辅助索引绝不能拖垮主流程。
 *
 * 写入策略（v2.9.1 性能批次）：**追加写**——record() 只把新记录追加一行，
 * 不再每次全量重写整表（此前每转一张就把全表读出+重写，千张批次即千次
 * 全表 IO）。去重与截断在 load() 时完成（后写覆盖先写，取最新语义不变）；
 * 追加行数超过 CAP×2 才触发一次全量整理（摊销后均摊 O(1)）。
 *
 * 格式：JSONL，每行一条 `[path, uri]`。兼容上一版的 JSONArray 格式
 * （文件以 `[[` 开头时按旧格式解析）。半行（崩溃时写了一半）由行级解析
 * 跳过——最多丢最后一条，不会像「截断+写」那样毁掉整表。
 */
internal object ConvertedStore {

    private const val FILE = "converted_store.json"
    private const val CAP = 5000
    private const val COMPACT_THRESHOLD = CAP * 2
    private val lock = Any()

    fun record(context: Context, sourcePath: String, outUri: String) {
        if (sourcePath.isBlank() || outUri.isBlank()) return
        synchronized(lock) {
            try {
                val f = File(context.filesDir, FILE)
                val line = JSONArray().put(sourcePath.lowercase()).put(outUri).toString()
                if (f.exists() && countLines(f) >= COMPACT_THRESHOLD) {
                    // 追加行数过多（大量重转/重复记录）：整理一次，去重并截回 CAP
                    compact(context)
                } else {
                    FileOutputStream(f, true).use { it.write("$line\n".toByteArray()) }
                }
            } catch (_: Exception) {
            }
        }
    }

    fun load(context: Context): Map<String, String> =
        try { readPairs(context).toMap() } catch (_: Exception) { emptyMap() }

    fun clear(context: Context) {
        try { File(context.filesDir, FILE).delete() } catch (_: Exception) {}
    }

    private fun readPairs(context: Context): List<Pair<String, String>> {
        val f = File(context.filesDir, FILE)
        if (!f.exists()) return emptyList()
        val text = try { f.readText() } catch (_: Exception) { return emptyList() }
        val trimmed = if (text.trimStart().startsWith("[[")) {            // 旧版 JSONArray 格式（整体解析，损坏即空表）
            try {
                val arr = JSONArray(text)
                (0 until arr.length()).mapNotNull { i ->
                    val row = arr.optJSONArray(i) ?: return@mapNotNull null
                    val path = row.optString(0)
                    val uri = row.optString(1)
                    if (path.isBlank() || uri.isBlank()) null else path.lowercase() to uri
                }
            } catch (_: Exception) {
                return emptyList()
            }
        } else {
            // JSONL：逐行解析，忽略损坏行/半行（崩溃残留）
            text.split('\n').mapNotNull { raw ->
                val line = raw.trim()
                if (line.isEmpty()) return@mapNotNull null
                try {
                    val row = JSONArray(line)
                    val path = row.optString(0)
                    val uri = row.optString(1)
                    if (path.isBlank() || uri.isBlank()) null else path.lowercase() to uri
                } catch (_: Exception) {
                    null
                }
            }
        }
        // 同一路径多次记录时保留最新（追加序 = 时间序）；截断到 CAP 条最新
        val map = LinkedHashMap<String, String>(trimmed.size)
        for ((path, uri) in trimmed) map[path] = uri
        val out = ArrayList<Pair<String, String>>(map.size)
        for ((k, v) in map) out.add(k to v)
        return out.takeLast(CAP)
    }

    /** 去重 + 截回 CAP 的全量整理（tmp+rename 原子替换） */
    private fun compact(context: Context) {
        val pairs = readPairs(context)
        val map = LinkedHashMap<String, String>(pairs.size)
        for ((path, uri) in pairs) map[path] = uri
        val deduped = ArrayList<Pair<String, String>>(map.size)
        for ((k, v) in map) deduped.add(k to v)
        if (deduped.size > CAP) deduped.subList(0, deduped.size - CAP).clear()
        val f = File(context.filesDir, FILE)
        val tmp = File(context.filesDir, "$FILE.tmp")
        tmp.writeText(toJson(deduped))
        if (!tmp.renameTo(f)) {
            f.writeText(toJson(deduped))
            tmp.delete()
        }
    }

    private fun countLines(f: File): Int =
        try { f.readText().split('\n').count { it.isNotBlank() } } catch (_: Exception) { 0 }

    private fun toJson(pairs: List<Pair<String, String>>): String {
        val sb = StringBuilder()
        for ((path, uri) in pairs) sb.append(JSONArray().put(path).put(uri).toString()).append('\n')
        return sb.toString()
    }
}
