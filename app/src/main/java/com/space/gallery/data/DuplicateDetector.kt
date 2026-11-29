package com.space.gallery.data

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.roundToInt

object DuplicateDetector {

    fun computeDHash(source: Bitmap): Long {
        val scaled = Bitmap.createScaledBitmap(source, 9, 8, true)
        var hash = 0L
        var bitIndex = 0
        for (y in 0 until 8) {
            var prevLuma = luma(scaled.getPixel(0, y))
            for (x in 1 until 9) {
                val currLuma = luma(scaled.getPixel(x, y))
                if (currLuma > prevLuma) {
                    hash = hash or (1L shl bitIndex)
                }
                prevLuma = currLuma
                bitIndex++
            }
        }
        if (scaled != source) scaled.recycle()
        return hash
    }

    private fun luma(pixel: Int): Int {
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        return (r * 299 + g * 587 + b * 114) / 1000
    }

    fun hammingDistance(h1: Long, h2: Long): Int = java.lang.Long.bitCount(h1 xor h2)

    fun findDuplicateGroups(photos: List<PhotoItem>, maxDistance: Int = 5): List<DuplicateGroup> {
        val hashed = photos.filter { it.dHash != null }
        if (hashed.size < 2) return emptyList()

        val n = hashed.size
        val parent = IntArray(n) { it }

        fun find(x: Int): Int {
            var r = x
            while (parent[r] != r) {
                parent[r] = parent[parent[r]]
                r = parent[r]
            }
            return r
        }

        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        val exactBuckets = HashMap<Long, MutableList<Int>>()
        for (i in 0 until n) {
            exactBuckets.getOrPut(hashed[i].dHash!!) { mutableListOf() }.add(i)
        }
        for (indices in exactBuckets.values) {
            if (indices.size > 1) {
                val first = indices[0]
                for (k in 1 until indices.size) union(first, indices[k])
            }
        }

        val uniqueReps = exactBuckets.entries.map { it.key to it.value[0] }
        val limit = uniqueReps.size.coerceAtMost(2500)
        for (i in 0 until limit) {
            val (h1, idx1) = uniqueReps[i]
            for (j in i + 1 until limit) {
                val (h2, idx2) = uniqueReps[j]
                if (hammingDistance(h1, h2) <= maxDistance) union(idx1, idx2)
            }
        }

        val clusters = HashMap<Int, MutableList<PhotoItem>>()
        for (i in 0 until n) {
            clusters.getOrPut(find(i)) { mutableListOf() }.add(hashed[i])
        }

        var nextId = 1
        return clusters.values
            .filter { it.size >= 2 }
            .map { group ->
                val sorted = group.sortedWith(
                    compareByDescending<PhotoItem> { it.width.toLong() * it.height.toLong() }
                        .thenByDescending { it.sizeBytes }
                        .thenBy { it.effectiveTimestampMs }
                )
                val best = sorted.first()
                val avgDist = sorted.drop(1).map { hammingDistance(best.dHash!!, it.dHash!!) }.average()
                val sim = (((64.0 - avgDist) / 64.0) * 100.0).roundToInt().coerceIn(75, 100)
                DuplicateGroup(nextId++, sorted, best.id, sim)
            }
            .sortedByDescending { it.reclaimableBytes }
    }
}
