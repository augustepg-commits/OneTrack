package com.example.data.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Zero-dependency ISO/IEC 18004 QR Code encoder (Byte mode, EC Level L, Versions 1..10).
 * Keeps APK size tiny while producing standard, scannable QR codes up to 271 UTF-8 bytes.
 */
object QrCodeGenerator {

    private data class VersionSpec(
        val version: Int,
        val totalDataCodewords: Int,
        val ecPerBlock: Int,
        val g1Blocks: Int,
        val g1Data: Int,
        val g2Blocks: Int = 0,
        val g2Data: Int = 0,
        val alignments: IntArray
    ) {
        val size: Int get() = 17 + 4 * version
        val charCountBits: Int get() = if (version <= 9) 8 else 16
        val maxByteCapacity: Int get() = (totalDataCodewords * 8 - 4 - charCountBits) / 8
    }

    private val VERSION_SPECS = arrayOf(
        VersionSpec(1, 19, 7, 1, 19, alignments = intArrayOf()),
        VersionSpec(2, 34, 10, 1, 34, alignments = intArrayOf(6, 18)),
        VersionSpec(3, 55, 15, 1, 55, alignments = intArrayOf(6, 22)),
        VersionSpec(4, 80, 20, 1, 80, alignments = intArrayOf(6, 26)),
        VersionSpec(5, 108, 26, 1, 108, alignments = intArrayOf(6, 30)),
        VersionSpec(6, 136, 18, 2, 68, alignments = intArrayOf(6, 34)),
        VersionSpec(7, 156, 20, 2, 78, alignments = intArrayOf(6, 22, 38)),
        VersionSpec(8, 194, 24, 2, 97, alignments = intArrayOf(6, 24, 42)),
        VersionSpec(9, 232, 30, 2, 116, alignments = intArrayOf(6, 26, 46)),
        VersionSpec(10, 274, 18, 2, 68, 2, 69, alignments = intArrayOf(6, 28, 50))
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            val root = GF_EXP[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], root)
            }
            poly = next
        }
        return poly
    }

    private fun rsComputeEc(data: IntArray, ecLen: Int): IntArray {
        val gen = rsGeneratorPoly(ecLen)
        val rem = IntArray(ecLen)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecLen - 1)
            rem[ecLen - 1] = 0
            if (factor != 0) {
                for (i in 0 until ecLen) {
                    rem[i] = rem[i] xor gfMul(gen[i + 1], factor)
                }
            }
        }
        return rem
    }

    /**
     * Encodes [text] as a square boolean matrix (true = dark module, false = light module).
     * Returns null if [text] is blank or exceeds 271 UTF-8 bytes.
     */
    fun encodeMatrix(text: String): Array<BooleanArray>? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val bytes = trimmed.toByteArray(Charsets.UTF_8)
        val spec = VERSION_SPECS.firstOrNull { bytes.size <= it.maxByteCapacity } ?: return null

        // Build data bit stream (Byte mode: 0100 + count + data + terminator + pad)
        val bitList = ArrayList<Int>(spec.totalDataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bitList.add((value ushr i) and 1)
            }
        }

        appendBits(0b0100, 4)
        appendBits(bytes.size, spec.charCountBits)
        for (byte in bytes) {
            appendBits(byte.toInt() and 0xFF, 8)
        }
        val totalDataBits = spec.totalDataCodewords * 8
        val terminator = minOf(4, totalDataBits - bitList.size)
        appendBits(0, terminator)
        while (bitList.size % 8 != 0) bitList.add(0)

        val dataCodewords = IntArray(spec.totalDataCodewords)
        var cwIdx = 0
        var i = 0
        while (i < bitList.size && cwIdx < dataCodewords.size) {
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or bitList[i + b]
            }
            dataCodewords[cwIdx++] = v
            i += 8
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (cwIdx < dataCodewords.size) {
            dataCodewords[cwIdx++] = padBytes[padIdx % 2]
            padIdx++
        }

        // Split into blocks and compute Reed-Solomon EC codewords
        val dataBlocks = ArrayList<IntArray>()
        val ecBlocks = ArrayList<IntArray>()
        var offset = 0
        repeat(spec.g1Blocks) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.g1Data)
            dataBlocks.add(block)
            ecBlocks.add(rsComputeEc(block, spec.ecPerBlock))
            offset += spec.g1Data
        }
        repeat(spec.g2Blocks) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.g2Data)
            dataBlocks.add(block)
            ecBlocks.add(rsComputeEc(block, spec.ecPerBlock))
            offset += spec.g2Data
        }

        // Interleave data and EC codewords
        val interleaved = ArrayList<Int>(spec.totalDataCodewords + ecBlocks.size * spec.ecPerBlock)
        val maxDataLen = dataBlocks.maxOf { it.size }
        for (col in 0 until maxDataLen) {
            for (blk in dataBlocks) {
                if (col < blk.size) interleaved.add(blk[col])
            }
        }
        for (col in 0 until spec.ecPerBlock) {
            for (blk in ecBlocks) {
                interleaved.add(blk[col])
            }
        }

        val size = spec.size
        val base = Array(size) { BooleanArray(size) }
        val isFunc = Array(size) { BooleanArray(size) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            base[r][c] = dark
            isFunc[r][c] = true
        }

        fun drawFinder(row: Int, col: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = row + dr
                    val c = col + dc
                    if (r in 0 until size && c in 0 until size) {
                        val inOuter = dr in 0..6 && dc in 0..6
                        val isDark = inOuter && (
                            dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                                (dr in 2..4 && dc in 2..4)
                            )
                        setFunc(r, c, isDark)
                    }
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        // Timing patterns
        for (pos in 8 until size - 8) {
            setFunc(6, pos, pos % 2 == 0)
            setFunc(pos, 6, pos % 2 == 0)
        }

        // Alignment patterns
        val align = spec.alignments
        for (ar in align) {
            for (ac in align) {
                val overlapsFinder =
                    (ar == 6 && ac == 6) ||
                        (ar == 6 && ac == size - 7) ||
                        (ar == size - 7 && ac == 6)
                if (overlapsFinder) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val isDark = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                        setFunc(ar + dr, ac + dc, isDark)
                    }
                }
            }
        }

        // Dark module
        setFunc(size - 8, 8, true)

        // Reserve format info cells
        for (k in 0..8) {
            if (!isFunc[8][k]) isFunc[8][k] = true
            if (!isFunc[k][8]) isFunc[k][8] = true
        }
        for (k in 0..7) {
            isFunc[size - 1 - k][8] = true
            isFunc[8][size - 1 - k] = true
        }

        // Version info (v7+)
        if (spec.version >= 7) {
            var vBits = spec.version shl 12
            var rem = vBits
            for (k in 17 downTo 12) {
                if ((rem ushr k) and 1 != 0) {
                    rem = rem xor (0x1F25 shl (k - 12))
                }
            }
            vBits = vBits or rem
            for (k in 0 until 18) {
                val dark = ((vBits ushr k) and 1) != 0
                val r = k / 3
                val c = size - 11 + (k % 3)
                setFunc(r, c, dark)
                setFunc(c, r, dark)
            }
        }

        // Place data + EC bits in zigzag columns
        var bitIndex = 0
        val totalBits = interleaved.size * 8
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            for (step in 0 until size) {
                val r = if (upward) size - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunc[r][c]) {
                        val dark = if (bitIndex < totalBits) {
                            val cw = interleaved[bitIndex ushr 3]
                            val shift = 7 - (bitIndex and 7)
                            ((cw ushr shift) and 1) != 0
                        } else {
                            false
                        }
                        base[r][c] = dark
                        bitIndex++
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // Choose mask with lowest penalty score
        var bestMask = 0
        var bestPenalty = Int.MAX_VALUE
        var bestMatrix = base

        for (mask in 0 until 8) {
            val candidate = Array(size) { r -> base[r].clone() }
            for (r in 0 until size) {
                for (c in 0 until size) {
                    if (!isFunc[r][c] && shouldInvert(mask, r, c)) {
                        candidate[r][c] = !candidate[r][c]
                    }
                }
            }
            applyFormatBits(candidate, mask)
            val penalty = computePenalty(candidate)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMask = mask
                bestMatrix = candidate
            }
        }
        return bestMatrix
    }

    private fun shouldInvert(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> ((r / 2) + (c / 3)) % 2 == 0
        5 -> ((r * c) % 2 + (r * c) % 3) == 0
        6 -> (((r * c) % 2 + (r * c) % 3) % 2) == 0
        else -> (((r + c) % 2 + (r * c) % 3) % 2) == 0
    }

    private fun applyFormatBits(matrix: Array<BooleanArray>, mask: Int) {
        val size = matrix.size
        // EC Level L = 01
        val data = (0b01 shl 3) or mask
        var rem = data shl 10
        for (k in 14 downTo 10) {
            if ((rem ushr k) and 1 != 0) {
                rem = rem xor (0x537 shl (k - 10))
            }
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        // Bit 0..14 around top-left finder
        val topLeftCoords = arrayOf(
            8 to 0, 8 to 1, 8 to 2, 8 to 3, 8 to 4, 8 to 5, 8 to 7, 8 to 8,
            7 to 8, 5 to 8, 4 to 8, 3 to 8, 2 to 8, 1 to 8, 0 to 8
        )
        for (k in 0..14) {
            val dark = ((bits ushr (14 - k)) and 1) != 0
            val (r, c) = topLeftCoords[k]
            matrix[r][c] = dark
        }

        // Duplicate around bottom-left and top-right finders
        for (k in 0..6) {
            matrix[size - 1 - k][8] = ((bits ushr (14 - k)) and 1) != 0
        }
        for (k in 7..14) {
            matrix[8][size - 15 + k] = ((bits ushr (14 - k)) and 1) != 0
        }
    }

    private fun computePenalty(m: Array<BooleanArray>): Int {
        val n = m.size
        var penalty = 0
        // Horizontal and vertical runs
        for (r in 0 until n) {
            var run = 1
            for (c in 1 until n) {
                if (m[r][c] == m[r][c - 1]) run++ else {
                    if (run >= 5) penalty += 3 + (run - 5)
                    run = 1
                }
            }
            if (run >= 5) penalty += 3 + (run - 5)
        }
        for (c in 0 until n) {
            var run = 1
            for (r in 1 until n) {
                if (m[r][c] == m[r - 1][c]) run++ else {
                    if (run >= 5) penalty += 3 + (run - 5)
                    run = 1
                }
            }
            if (run >= 5) penalty += 3 + (run - 5)
        }
        // 2x2 blocks
        for (r in 0 until n - 1) {
            for (c in 0 until n - 1) {
                val v = m[r][c]
                if (m[r][c + 1] == v && m[r + 1][c] == v && m[r + 1][c + 1] == v) penalty += 3
            }
        }
        // Balance penalty
        var darkCount = 0
        for (r in 0 until n) for (c in 0 until n) if (m[r][c]) darkCount++
        val pct = (darkCount * 100) / (n * n)
        penalty += (kotlin.math.abs(pct - 50) / 5) * 10
        return penalty
    }

    fun renderBitmap(
        url: String,
        sizePx: Int = 720,
        quietZoneModules: Int = 4,
        darkColor: Int = Color.rgb(16, 23, 38),
        lightColor: Int = Color.WHITE
    ): Bitmap? {
        val matrix = encodeMatrix(url) ?: return null
        val n = matrix.size
        val totalModules = n + quietZoneModules * 2
        val modulePx = (sizePx / totalModules).coerceAtLeast(2)
        val finalSize = modulePx * totalModules
        val bitmap = Bitmap.createBitmap(finalSize, finalSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(lightColor)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkColor
            style = Paint.Style.FILL
        }
        for (r in 0 until n) {
            for (c in 0 until n) {
                if (matrix[r][c]) {
                    val x = (c + quietZoneModules) * modulePx.toFloat()
                    val y = (r + quietZoneModules) * modulePx.toFloat()
                    canvas.drawRect(x, y, x + modulePx, y + modulePx, paint)
                }
            }
        }
        return bitmap
    }

    suspend fun shareQrCard(
        context: Context,
        storeName: String,
        url: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val qrBitmap = renderBitmap(url, sizePx = 760, quietZoneModules = 4)
                ?: error("El enlace es demasiado largo para generar el código QR.")

            val cardWidth = 960
            val cardHeight = 1180
            val card = Bitmap.createBitmap(cardWidth, cardHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(card)
            canvas.drawColor(Color.WHITE)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(220, 228, 240)
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
            canvas.drawRoundRect(RectF(24f, 24f, cardWidth - 24f, cardHeight - 24f), 40f, 40f, borderPaint)

            val qrRegularTypeface = runCatching {
                ResourcesCompat.getFont(context, R.font.instrument_sans)
            }.getOrNull() ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            val qrBoldTypeface = runCatching {
                ResourcesCompat.getFont(context, R.font.instrument_sans_bold)
            }.getOrNull() ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(18, 25, 38)
                textSize = 54f
                textAlign = Paint.Align.CENTER
                typeface = qrBoldTypeface
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(0, 91, 191)
                textSize = 30f
                textAlign = Paint.Align.CENTER
                typeface = qrBoldTypeface
            }
            val urlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(90, 102, 127)
                textSize = 24f
                textAlign = Paint.Align.CENTER
                typeface = qrRegularTypeface
            }

            val cleanTitle = storeName.trim().ifBlank { "Catálogo en vivo" }.take(28)
            canvas.drawText(cleanTitle, cardWidth / 2f, 118f, titlePaint)
            canvas.drawText("Escanea para ver el catálogo y pedir", cardWidth / 2f, 166f, subPaint)

            val qrLeft = (cardWidth - qrBitmap.width) / 2f
            canvas.drawBitmap(qrBitmap, qrLeft, 210f, null)

            val urlLabel = if (url.length > 52) url.take(49) + "..." else url
            canvas.drawText(urlLabel, cardWidth / 2f, 210f + qrBitmap.height + 76f, urlPaint)

            val dir = File(context.cacheDir, "shared_listings").apply { mkdirs() }
            val outFile = File(dir, "onestock_qr_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                card.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            qrBitmap.recycle()
            card.recycle()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Escanea este QR para ver el catálogo en vivo de $cleanTitle:\n$url"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(intent, "Compartir código QR"))
            }
        }
    }
}
