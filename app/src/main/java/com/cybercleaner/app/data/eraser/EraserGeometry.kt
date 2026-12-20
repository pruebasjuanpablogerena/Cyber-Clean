package com.cybercleaner.app.data.eraser

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Geometría pura (sin Android) del borrador: dilatación, suavizado, agrupación de zonas y recortes. Máscaras: 1 = borrar. */
object EraserGeometry {

    data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) { // right/bottom exclusivos
        val width get() = right - left
        val height get() = bottom - top

        fun expand(margin: Int, maxW: Int, maxH: Int) =
            Box(max(0, left - margin), max(0, top - margin), min(maxW, right + margin), min(maxH, bottom + margin))
    }

    /** Dilata la máscara `radius` píxeles (distancia chamfer 3-4, O(n)). */
    fun dilate(mask: ByteArray, w: Int, h: Int, radius: Int): ByteArray {
        if (radius <= 0) return mask.copyOf()
        val inf = Int.MAX_VALUE / 4
        val d = IntArray(w * h) { if (mask[it].toInt() != 0) 0 else inf }
        for (y in 0 until h) {
            for (x in 0 until w) {
                val i = y * w + x
                var v = d[i]
                if (v == 0) continue
                if (x > 0) v = min(v, d[i - 1] + 3)
                if (y > 0) {
                    v = min(v, d[i - w] + 3)
                    if (x > 0) v = min(v, d[i - w - 1] + 4)
                    if (x < w - 1) v = min(v, d[i - w + 1] + 4)
                }
                d[i] = v
            }
        }
        for (y in h - 1 downTo 0) {
            for (x in w - 1 downTo 0) {
                val i = y * w + x
                var v = d[i]
                if (v == 0) continue
                if (x < w - 1) v = min(v, d[i + 1] + 3)
                if (y < h - 1) {
                    v = min(v, d[i + w] + 3)
                    if (x < w - 1) v = min(v, d[i + w + 1] + 4)
                    if (x > 0) v = min(v, d[i + w - 1] + 4)
                }
                d[i] = v
            }
        }
        val limit = radius * 3
        return ByteArray(w * h) { if (d[it] <= limit) 1 else 0 }
    }

    /** Suaviza una máscara binaria (0/1) → alfa 0..255 con desenfoque de caja separable de radio `r`. */
    fun feather(mask: ByteArray, w: Int, h: Int, r: Int): IntArray {
        val src = IntArray(w * h) { if (mask[it].toInt() != 0) 255 else 0 }
        if (r <= 0) return src
        val tmp = IntArray(w * h)
        val div = 2 * r + 1
        for (y in 0 until h) {
            val row = y * w
            var sum = 0
            for (i in -r..r) sum += src[row + i.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[row + x] = sum / div
                sum += src[row + min(x + r + 1, w - 1)] - src[row + max(x - r, 0)]
            }
        }
        val out = IntArray(w * h)
        for (x in 0 until w) {
            var sum = 0
            for (i in -r..r) sum += tmp[i.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = sum / div
                sum += tmp[min(y + r + 1, h - 1) * w + x] - tmp[max(y - r, 0) * w + x]
            }
        }
        return out
    }

    /** Reduce la máscara conservando los trazos finos: una celda es 1 si CUALQUIER píxel de origen lo es. */
    fun downscaleMax(mask: ByteArray, w: Int, h: Int, nw: Int, nh: Int): ByteArray {
        val out = ByteArray(nw * nh)
        for (y in 0 until h) {
            val ty = min(nh - 1, (y.toLong() * nh / h).toInt())
            for (x in 0 until w) {
                if (mask[y * w + x].toInt() != 0) out[ty * nw + min(nw - 1, (x.toLong() * nw / w).toInt())] = 1
            }
        }
        return out
    }

    /** Copia la parte de la máscara que cae dentro de `region`, como una máscara del tamaño del recorte `crop`. */
    fun extract(mask: ByteArray, w: Int, crop: Box, region: Box): ByteArray {
        val cw = crop.width
        val out = ByteArray(cw * crop.height)
        val l = max(crop.left, region.left)
        val r = min(crop.right, region.right)
        val t = max(crop.top, region.top)
        val b = min(crop.bottom, region.bottom)
        for (y in t until b) for (x in l until r) {
            if (mask[y * w + x].toInt() != 0) out[(y - crop.top) * cw + (x - crop.left)] = 1
        }
        return out
    }

    fun clear(mask: ByteArray, w: Int, region: Box) {
        for (y in region.top until region.bottom) for (x in region.left until region.right) mask[y * w + x] = 0
    }

    fun count(mask: ByteArray): Int = mask.count { it.toInt() != 0 }

    /**
     * Agrupa las zonas marcadas en bloques conexos. Trabaja en una rejilla gruesa (`cell` px) y une zonas separadas
     * por menos de `mergeGap` px, para procesar objetos cercanos juntos y objetos lejanos por separado.
     */
    fun clusters(mask: ByteArray, w: Int, h: Int, cell: Int, mergeGap: Int): List<Box> {
        val gw = (w + cell - 1) / cell
        val gh = (h + cell - 1) / cell
        val grid = BooleanArray(gw * gh)
        for (y in 0 until h) for (x in 0 until w) if (mask[y * w + x].toInt() != 0) grid[(y / cell) * gw + x / cell] = true
        val gap = max(1, (mergeGap + cell - 1) / cell)

        val seen = BooleanArray(gw * gh)
        val boxes = ArrayList<Box>()
        val stack = IntArray(gw * gh)
        for (start in grid.indices) {
            if (!grid[start] || seen[start]) continue
            var sp = 0
            stack[sp++] = start
            seen[start] = true
            var minX = gw; var minY = gh; var maxX = -1; var maxY = -1
            while (sp > 0) {
                val cur = stack[--sp]
                val cx = cur % gw
                val cy = cur / gw
                minX = min(minX, cx); maxX = max(maxX, cx); minY = min(minY, cy); maxY = max(maxY, cy)
                for (ny in max(0, cy - gap)..min(gh - 1, cy + gap)) {
                    for (nx in max(0, cx - gap)..min(gw - 1, cx + gap)) {
                        val ni = ny * gw + nx
                        if (grid[ni] && !seen[ni]) { seen[ni] = true; stack[sp++] = ni }
                    }
                }
            }
            boxes += Box(minX * cell, minY * cell, min(w, (maxX + 1) * cell), min(h, (maxY + 1) * cell))
        }
        return boxes
    }

    /** Recorte de contexto alrededor de una zona: margen proporcional a su tamaño (mínimo `minMargin`). */
    fun contextCrop(box: Box, w: Int, h: Int, minMargin: Int, ratio: Float): Box {
        val margin = max(minMargin, (max(box.width, box.height) * ratio).roundToInt())
        return box.expand(margin, w, h)
    }

    /** Etiqueta componentes conexos (4 vecinos) de una rejilla binaria. Devuelve etiquetas (0 = fondo) y cuántas hay. */
    fun label(binary: BooleanArray, w: Int, h: Int, minArea: Int): Pair<IntArray, Int> {
        val labels = IntArray(w * h)
        val stack = IntArray(w * h)
        var next = 0
        for (start in binary.indices) {
            if (!binary[start] || labels[start] != 0) continue
            var sp = 0
            val members = ArrayList<Int>()
            stack[sp++] = start
            labels[start] = -1
            while (sp > 0) {
                val cur = stack[--sp]
                members += cur
                val x = cur % w
                val y = cur / w
                if (x > 0) { val n = cur - 1; if (binary[n] && labels[n] == 0) { labels[n] = -1; stack[sp++] = n } }
                if (x < w - 1) { val n = cur + 1; if (binary[n] && labels[n] == 0) { labels[n] = -1; stack[sp++] = n } }
                if (y > 0) { val n = cur - w; if (binary[n] && labels[n] == 0) { labels[n] = -1; stack[sp++] = n } }
                if (y < h - 1) { val n = cur + w; if (binary[n] && labels[n] == 0) { labels[n] = -1; stack[sp++] = n } }
            }
            if (members.size >= minArea) {
                next++
                members.forEach { labels[it] = next }
            } else {
                members.forEach { labels[it] = 0 }
            }
        }
        return labels to next
    }
}
