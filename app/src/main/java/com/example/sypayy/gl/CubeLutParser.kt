package com.example.sypayy.gl

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.SingleColorLut
import java.io.File
import kotlin.math.roundToInt

data class ParsedCubeLut(
    val title: String,
    val size: Int,
    val cubeRgb: Array<Array<IntArray>>
) {
    fun sampleRgb(rNorm: Float, gNorm: Float, bNorm: Float): FloatArray {
        val maxIdx = (size - 1).coerceAtLeast(1)
        val ri = (rNorm.coerceIn(0f, 1f) * maxIdx).roundToInt().coerceIn(0, maxIdx)
        val gi = (gNorm.coerceIn(0f, 1f) * maxIdx).roundToInt().coerceIn(0, maxIdx)
        val bi = (bNorm.coerceIn(0f, 1f) * maxIdx).roundToInt().coerceIn(0, maxIdx)
        val packed = cubeRgb[ri][gi][bi]
        return floatArrayOf(
            ((packed shr 16) and 0xFF) / 255f,
            ((packed shr 8) and 0xFF) / 255f,
            (packed and 0xFF) / 255f
        )
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedCubeLut) return false
        return title == other.title && size == other.size
    }

    override fun hashCode(): Int = 31 * title.hashCode() + size
}

object CubeLutParser {

    fun parseCubeText(rawText: String, fallbackTitle: String = "Custom LUT"): ParsedCubeLut? {
        var title = fallbackTitle
        var lutSize = 0
        var domainMin = floatArrayOf(0f, 0f, 0f)
        var domainMax = floatArrayOf(1f, 1f, 1f)
        val entries = ArrayList<FloatArray>(4096)

        rawText.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) return@forEach
            val tokens = line.split(Regex("\\s+"))
            when {
                tokens[0].equals("TITLE", ignoreCase = true) -> {
                    val parsedTitle = line.substringAfter("TITLE").trim().trim('"')
                    if (parsedTitle.isNotEmpty()) title = parsedTitle
                }
                tokens[0].equals("LUT_3D_SIZE", ignoreCase = true) && tokens.size >= 2 -> {
                    lutSize = tokens[1].toIntOrNull() ?: 0
                }
                tokens[0].equals("DOMAIN_MIN", ignoreCase = true) && tokens.size >= 4 -> {
                    domainMin = floatArrayOf(
                        tokens[1].toFloatOrNull() ?: 0f,
                        tokens[2].toFloatOrNull() ?: 0f,
                        tokens[3].toFloatOrNull() ?: 0f
                    )
                }
                tokens[0].equals("DOMAIN_MAX", ignoreCase = true) && tokens.size >= 4 -> {
                    domainMax = floatArrayOf(
                        tokens[1].toFloatOrNull() ?: 1f,
                        tokens[2].toFloatOrNull() ?: 1f,
                        tokens[3].toFloatOrNull() ?: 1f
                    )
                }
                tokens.size >= 3 -> {
                    val r = tokens[0].toFloatOrNull()
                    val g = tokens[1].toFloatOrNull()
                    val b = tokens[2].toFloatOrNull()
                    if (r != null && g != null && b != null) {
                        val spanR = (domainMax[0] - domainMin[0]).takeIf { it > 0.0001f } ?: 1f
                        val spanG = (domainMax[1] - domainMin[1]).takeIf { it > 0.0001f } ?: 1f
                        val spanB = (domainMax[2] - domainMin[2]).takeIf { it > 0.0001f } ?: 1f
                        entries.add(
                            floatArrayOf(
                                ((r - domainMin[0]) / spanR).coerceIn(0f, 1f),
                                ((g - domainMin[1]) / spanG).coerceIn(0f, 1f),
                                ((b - domainMin[2]) / spanB).coerceIn(0f, 1f)
                            )
                        )
                    }
                }
            }
        }

        if (lutSize < 2 || entries.size < lutSize * lutSize * lutSize) {
            return null
        }

        // Standard .cube order: Red varies fastest, then Green, then Blue
        val cube = Array(lutSize) { Array(lutSize) { IntArray(lutSize) } }
        var idx = 0
        for (b in 0 until lutSize) {
            for (g in 0 until lutSize) {
                for (r in 0 until lutSize) {
                    val rgb = entries[idx++]
                    val ri = (rgb[0] * 255f).roundToInt().coerceIn(0, 255)
                    val gi = (rgb[1] * 255f).roundToInt().coerceIn(0, 255)
                    val bi = (rgb[2] * 255f).roundToInt().coerceIn(0, 255)
                    cube[r][g][b] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
                }
            }
        }
        return ParsedCubeLut(title = title, size = lutSize, cubeRgb = cube)
    }

    fun loadFromPathOrUri(context: Context, pathOrUri: String): ParsedCubeLut? {
        return runCatching {
            val rawText = if (pathOrUri.startsWith("content://") || pathOrUri.startsWith("file://")) {
                val uri = Uri.parse(pathOrUri)
                if (uri.scheme == "file" && uri.path != null) {
                    File(uri.path!!).readText()
                } else {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: return null
                }
            } else {
                File(pathOrUri).takeIf { it.exists() }?.readText() ?: return null
            }
            parseCubeText(rawText)
        }.getOrNull()
    }

    fun importCubeToAppStorage(context: Context, sourceUri: Uri, displayName: String): String? {
        return runCatching {
            val dir = File(context.filesDir, "luts").apply { mkdirs() }
            val safeName = displayName.replace(Regex("[^A-Za-z0-9._\\-]"), "_").ifBlank { "custom.cube" }
            val outFile = File(dir, "${System.currentTimeMillis()}_$safeName")
            val text = context.contentResolver.openInputStream(sourceUri)?.bufferedReader()?.use { it.readText() }
                ?: return null
            if (parseCubeText(text) == null) return null
            outFile.writeText(text)
            outFile.absolutePath
        }.getOrNull()
    }

    @OptIn(UnstableApi::class)
    fun toMedia3SingleColorLut(context: Context, pathOrUri: String): SingleColorLut? {
        val parsed = loadFromPathOrUri(context, pathOrUri) ?: return null
        return runCatching { SingleColorLut.createFromCube(parsed.cubeRgb) }.getOrNull()
    }
}
