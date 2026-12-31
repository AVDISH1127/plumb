package com.example.domain

import kotlin.math.abs

/**
 * Pure-Kotlin offline QR Code encoder (Versions 1–6, Byte mode, Error Correction Level L),
 * ported directly from Plumb v3.0.0's india-parsers.js for zero-dependency UPI QR rendering.
 */
object QrCodeEncoder {

    private data class VersionSpec(
        val totalCodewords: Int,
        val dataCodewords: Int,
        val ecPerBlock: Int,
        val numBlocks: Int,
        val remainderBits: Int,
        val maxBytes: Int
    )

    private val SPECS = arrayOf(
        null,
        VersionSpec(26, 19, 7, 1, 0, 17),
        VersionSpec(44, 34, 10, 1, 7, 32),
        VersionSpec(70, 55, 15, 1, 7, 53),
        VersionSpec(100, 80, 20, 1, 7, 78),
        VersionSpec(134, 108, 26, 1, 7, 106),
        VersionSpec(172, 136, 18, 2, 7, 134)
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11d
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGenPoly(ecCount: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until ecCount) {
            val next = IntArray(poly.size + 1)
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], GF_EXP[i])
            }
            poly = next
        }
        return poly
    }

    private fun rsRemainder(data: IntArray, ecCount: Int): IntArray {
        val gen = rsGenPoly(ecCount)
        val rem = IntArray(ecCount)
        for (b in data) {
            val factor = b xor rem[0]
            for (j in 0 until ecCount - 1) rem[j] = rem[j + 1]
            rem[ecCount - 1] = 0
            if (factor != 0) {
                for (j in 0 until ecCount) {
                    rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
                }
            }
        }
        return rem
    }

    private fun pushBits(list: MutableList<Int>, value: Int, len: Int) {
        for (i in len - 1 downTo 0) {
            list.add((value ushr i) and 1)
        }
    }

    private fun qrFormatBits(mask: Int): Int {
        val data = (1 shl 3) or mask
        var rem = data shl 10
        for (i in 4 downTo 0) {
            if ((rem and (1 shl (i + 10))) != 0) rem = rem xor (0x537 shl i)
        }
        return ((data shl 10) or rem) xor 0x5412
    }

    private class Matrix(val size: Int) {
        val mod = Array(size) { IntArray(size) }
        val fn = Array(size) { BooleanArray(size) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                mod[r][c] = if (dark) 1 else 0
                fn[r][c] = true
            }
        }
    }

    private fun drawFinder(m: Matrix, top: Int, left: Int) {
        for (dr in -1..7) {
            for (dc in -1..7) {
                val r = top + dr
                val c = left + dc
                if (r !in 0 until m.size || c !in 0 until m.size) continue
                val dist = maxOf(abs(dr - 3), abs(dc - 3))
                m.setFunc(r, c, dist != 2 && dist != 4)
            }
        }
    }

    private fun drawAlignment(m: Matrix, cr: Int, cc: Int) {
        for (dr in -2..2) {
            for (dc in -2..2) {
                val dist = maxOf(abs(dr), abs(dc))
                m.setFunc(cr + dr, cc + dc, dist != 1)
            }
        }
    }

    private fun drawFormatInfo(m: Matrix, mask: Int) {
        val bits = qrFormatBits(mask)
        val s = m.size
        for (i in 0..5) m.setFunc(i, 8, ((bits ushr i) and 1) == 1)
        m.setFunc(7, 8, ((bits ushr 6) and 1) == 1)
        m.setFunc(8, 8, ((bits ushr 7) and 1) == 1)
        m.setFunc(8, 7, ((bits ushr 8) and 1) == 1)
        for (i in 9 until 15) m.setFunc(8, 14 - i, ((bits ushr i) and 1) == 1)
        for (i in 0 until 8) m.setFunc(8, s - 1 - i, ((bits ushr i) and 1) == 1)
        for (i in 8 until 15) m.setFunc(s - 15 + i, 8, ((bits ushr i) and 1) == 1)
    }

    private fun maskMatch(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> ((r + c) and 1) == 0
        1 -> (r and 1) == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> (((r ushr 1) + (c / 3)) and 1) == 0
        5 -> ((r * c) % 2) + ((r * c) % 3) == 0
        6 -> ((((r * c) % 2) + ((r * c) % 3)) and 1) == 0
        7 -> ((((r + c) % 2) + ((r * c) % 3)) and 1) == 0
        else -> false
    }

    private fun penaltyScore(mod: Array<IntArray>, size: Int): Int {
        var score = 0
        for (r in 0 until size) {
            var runColor = mod[r][0]
            var runLen = 1
            for (c in 1 until size) {
                if (mod[r][c] == runColor) runLen++ else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    runColor = mod[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        for (c in 0 until size) {
            var runColor = mod[0][c]
            var runLen = 1
            for (r in 1 until size) {
                if (mod[r][c] == runColor) runLen++ else {
                    if (runLen >= 5) score += 3 + (runLen - 5)
                    runColor = mod[r][c]
                    runLen = 1
                }
            }
            if (runLen >= 5) score += 3 + (runLen - 5)
        }
        for (r in 0 until size - 1) {
            for (c in 0 until size - 1) {
                val v = mod[r][c]
                if (v == mod[r][c + 1] && v == mod[r + 1][c] && v == mod[r + 1][c + 1]) score += 3
            }
        }
        var dark = 0
        for (r in 0 until size) for (c in 0 until size) if (mod[r][c] == 1) dark++
        val total = size * size
        val k = (abs(dark * 2 - total) * 10) / total
        score += k * 10
        return score
    }

    /** Returns an NxN boolean matrix (true = dark module) or null if payload exceeds V6-L (134 bytes). */
    fun encode(text: String): Array<BooleanArray>? {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        var ver = 0
        for (v in 1..6) {
            if (rawBytes.size <= SPECS[v]!!.maxBytes) {
                ver = v
                break
            }
        }
        if (ver == 0) return null
        val spec = SPECS[ver]!!
        val dataBitsCap = spec.dataCodewords * 8

        val bits = ArrayList<Int>(dataBitsCap)
        pushBits(bits, 0x4, 4)
        pushBits(bits, rawBytes.size, 8)
        for (b in rawBytes) pushBits(bits, b.toInt() and 0xFF, 8)

        val termLen = minOf(4, dataBitsCap - bits.size)
        repeat(termLen) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val dataBytes = ArrayList<Int>(spec.dataCodewords)
        var i = 0
        while (i < bits.size) {
            var v = 0
            for (j in 0 until 8) v = (v shl 1) or bits[i + j]
            dataBytes.add(v)
            i += 8
        }
        val pad = intArrayOf(0xEC, 0x11)
        var pIdx = 0
        while (dataBytes.size < spec.dataCodewords) {
            dataBytes.add(pad[pIdx and 1])
            pIdx++
        }

        val blockDataLen = spec.dataCodewords / spec.numBlocks
        val dataBlocks = Array(spec.numBlocks) { b ->
            IntArray(blockDataLen) { idx -> dataBytes[b * blockDataLen + idx] }
        }
        val ecBlocks = Array(spec.numBlocks) { b -> rsRemainder(dataBlocks[b], spec.ecPerBlock) }

        val finalBits = ArrayList<Int>()
        for (k in 0 until blockDataLen) {
            for (b in 0 until spec.numBlocks) pushBits(finalBits, dataBlocks[b][k], 8)
        }
        for (k in 0 until spec.ecPerBlock) {
            for (b in 0 until spec.numBlocks) pushBits(finalBits, ecBlocks[b][k], 8)
        }
        repeat(spec.remainderBits) { finalBits.add(0) }

        val size = ver * 4 + 17
        val base = Matrix(size)
        drawFinder(base, 0, 0)
        drawFinder(base, 0, size - 7)
        drawFinder(base, size - 7, 0)
        if (ver >= 2) drawAlignment(base, size - 7, size - 7)
        for (k in 8 until size - 8) {
            val dark = (k and 1) == 0
            base.setFunc(6, k, dark)
            base.setFunc(k, 6, dark)
        }
        base.setFunc(size - 8, 8, true)
        drawFormatInfo(base, 0)

        var bitIdx = 0
        var upward = true
        var col = size - 1
        while (col > 0) {
            if (col == 6) col--
            for (step in 0 until size) {
                val r = if (upward) size - 1 - step else step
                for (dc in 0 until 2) {
                    val c = col - dc
                    if (!base.fn[r][c]) {
                        base.mod[r][c] = if (bitIdx < finalBits.size) finalBits[bitIdx++] else 0
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        var bestScore = Int.MAX_VALUE
        var bestMod: Array<IntArray> = base.mod
        for (mask in 0 until 8) {
            val cand = Matrix(size)
            for (r in 0 until size) {
                for (c in 0 until size) {
                    cand.fn[r][c] = base.fn[r][c]
                    cand.mod[r][c] = if (base.fn[r][c]) base.mod[r][c] else (base.mod[r][c] xor (if (maskMatch(mask, r, c)) 1 else 0))
                }
            }
            drawFormatInfo(cand, mask)
            val sc = penaltyScore(cand.mod, size)
            if (sc < bestScore) {
                bestScore = sc
                bestMod = cand.mod
            }
        }

        return Array(size) { r -> BooleanArray(size) { c -> bestMod[r][c] == 1 } }
    }
}
