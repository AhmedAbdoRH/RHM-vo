package com.rhmvo.office.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

object PixelArtAvatars {
    const val GRID_SIZE = 16

    data class PixelSprite(
        val rows: List<String>,
        val palette: Map<Char, Int>
    ) {
        fun toArgbPixels(): IntArray {
            val pixels = IntArray(GRID_SIZE * GRID_SIZE)
            for (y in 0 until GRID_SIZE) {
                val row = rows[y]
                for (x in 0 until GRID_SIZE) {
                    val ch = row[x]
                    pixels[y * GRID_SIZE + x] = palette[ch] ?: palette['.'] ?: 0xFF000000.toInt()
                }
            }
            return pixels
        }
    }

    private val ahmedSprite = PixelSprite(
        rows = listOf(
            "................",
            ".....kkkkkk.....",
            "....kkkkkkkk....",
            "...kkkkkkkkkk...",
            "...kksssssskk...",
            "...kssessessk...",
            "...kssssssssk...",
            "...ksssmmsssk...",
            "....ssssssss....",
            ".....sswwss.....",
            "...bbwwggwwbb...",
            "..bbbwwggwwbbb..",
            "..bbbbwggwbbbb..",
            "..bbbbbbbbbbbb..",
            "..bbbbbbbbbbbb..",
            "................"
        ),
        palette = mapOf(
            '.' to 0xFFC7E6EC.toInt(),
            'k' to 0xFF1E293B.toInt(),
            's' to 0xFFF2C29B.toInt(),
            'e' to 0xFF0F172A.toInt(),
            'm' to 0xFFB5695B.toInt(),
            'w' to 0xFFFFFFFF.toInt(),
            'b' to 0xFF0E4D5C.toInt(),
            'g' to 0xFFF5B700.toInt()
        )
    )

    private val abol3zmSprite = PixelSprite(
        rows = listOf(
            "................",
            "....hhhhhhhh....",
            "...hhhhhhhhhh...",
            "..hhhsssssshhh..",
            "..hhsssssssshh..",
            "..hggksssskggh..",
            "..hglkssssklgh..",
            "..hssssssssssh..",
            "...hhsmmmmshh...",
            "....hhhhhhhh....",
            "...dddddddddd...",
            "..dddddddddddd..",
            "..ddddlllllddd..",
            "..dddddddddddd..",
            "..dddddddddddd..",
            "................"
        ),
        palette = mapOf(
            '.' to 0xFFC9EAD7.toInt(),
            'h' to 0xFF2B1D16.toInt(),
            's' to 0xFFE2AE80.toInt(),
            'g' to 0xFF1B263B.toInt(),
            'k' to 0xFF0F172A.toInt(),
            'l' to 0xFF93C5FD.toInt(),
            'm' to 0xFFA65C4E.toInt(),
            'd' to 0xFF1B4332.toInt()
        )
    )

    private val assistantSprite = PixelSprite(
        rows = listOf(
            ".......yy.......",
            ".......aa.......",
            "....oooooooo....",
            "...ommmmmmmmo...",
            "...omvvvvvvmo...",
            "...omvcvvcvmo...",
            "...omvvvvvvmo...",
            "...omvbbbbvmo...",
            "...oooooooooo...",
            "......mmmm......",
            "...ooppppppoo...",
            "..oopppccpppoo..",
            "..oopppccpppoo..",
            "..ooppppppppoo..",
            "................",
            "................"
        ),
        palette = mapOf(
            '.' to 0xFFE9D8F7.toInt(),
            'y' to 0xFFFACC15.toInt(),
            'a' to 0xFF64748B.toInt(),
            'o' to 0xFF334155.toInt(),
            'm' to 0xFFCBD5E1.toInt(),
            'v' to 0xFF0F172A.toInt(),
            'c' to 0xFF22D3EE.toInt(),
            'b' to 0xFF38BDF8.toInt(),
            'p' to 0xFF7B4B94.toInt()
        )
    )

    val spritesByUsername: Map<String, PixelSprite> = mapOf(
        "ahmed" to ahmedSprite,
        "abol3zm" to abol3zmSprite,
        "assistant" to assistantSprite
    )

    private val imageBitmapCache = ConcurrentHashMap<String, ImageBitmap>()

    fun hasAvatar(username: String?): Boolean {
        val key = username?.trim()?.lowercase().orEmpty()
        return spritesByUsername.containsKey(key)
    }

    fun getSprite(username: String?): PixelSprite? {
        val key = username?.trim()?.lowercase().orEmpty()
        return spritesByUsername[key]
    }

    fun getImageBitmap(username: String?): ImageBitmap? {
        val key = username?.trim()?.lowercase().orEmpty()
        val sprite = spritesByUsername[key] ?: return null
        imageBitmapCache[key]?.let { return it }
        val bmp = Bitmap.createBitmap(
            sprite.toArgbPixels(),
            GRID_SIZE,
            GRID_SIZE,
            Bitmap.Config.ARGB_8888
        )
        return bmp.asImageBitmap().also { img ->
            imageBitmapCache[key] = img
        }
    }

    private val hairColorsArgb = listOf(
        0xFF1E293B.toInt(),
        0xFF3B2416.toInt(),
        0xFF111827.toInt(),
        0xFF4A2E1B.toInt()
    )

    private val employeeBitmapCache = ConcurrentHashMap<Long, ImageBitmap>()

    fun getEmployeeSprite(shirtColorArgb: Int, hairIndex: Int = 0): PixelSprite {
        val safeHairIndex = ((hairIndex % hairColorsArgb.size) + hairColorsArgb.size) % hairColorsArgb.size
        val hairArgb = hairColorsArgb[safeHairIndex]
        val r = (shirtColorArgb ushr 16) and 0xFF
        val g = (shirtColorArgb ushr 8) and 0xFF
        val b = shirtColorArgb and 0xFF
        // Soft pastel background derived from shirt color + bright white
        val bgR = ((r + 255 * 3) / 4).coerceIn(0, 255)
        val bgG = ((g + 255 * 3) / 4).coerceIn(0, 255)
        val bgB = ((b + 255 * 3) / 4).coerceIn(0, 255)
        val bgArgb = (0xFF shl 24) or (bgR shl 16) or (bgG shl 8) or bgB
        val collarArgb = (0xFF shl 24) or
            (((r * 3) / 4).coerceIn(0, 255) shl 16) or
            (((g * 3) / 4).coerceIn(0, 255) shl 8) or
            ((b * 3) / 4).coerceIn(0, 255)

        return PixelSprite(
            rows = listOf(
                "................",
                ".....hhhhhh.....",
                "....hhhhhhhh....",
                "...hhhhhhhhhh...",
                "...hhsssssshh...",
                "...hsseessesh...",
                "...hsssssssssh..",
                "....sssmmmsss...",
                ".....ssssss.....",
                "....ccwwwwcc....",
                "...tttwwwwttt...",
                "..tttttyyttttt..",
                "..tttttyyttttt..",
                "..tttttttttttt..",
                "..tttttttttttt..",
                "................"
            ).map { row -> row.take(GRID_SIZE).padEnd(GRID_SIZE, '.') },
            palette = mapOf(
                '.' to bgArgb,
                'h' to hairArgb,
                's' to 0xFFF2C29B.toInt(),
                'e' to 0xFF0F172A.toInt(),
                'm' to 0xFFB5695B.toInt(),
                'w' to 0xFFFFFFFF.toInt(),
                'c' to collarArgb,
                't' to shirtColorArgb,
                'y' to 0xFFFACC15.toInt()
            )
        )
    }

    fun getEmployeeImageBitmap(shirtColorArgb: Int, hairIndex: Int = 0): ImageBitmap {
        val safeHairIndex = ((hairIndex % hairColorsArgb.size) + hairColorsArgb.size) % hairColorsArgb.size
        val cacheKey = (shirtColorArgb.toLong() shl 4) or safeHairIndex.toLong()
        employeeBitmapCache[cacheKey]?.let { return it }

        val sprite = getEmployeeSprite(shirtColorArgb, safeHairIndex)
        val bmp = Bitmap.createBitmap(
            sprite.toArgbPixels(),
            GRID_SIZE,
            GRID_SIZE,
            Bitmap.Config.ARGB_8888
        )
        return bmp.asImageBitmap().also { img ->
            employeeBitmapCache[cacheKey] = img
        }
    }

    fun createAndroidBitmap(username: String?, sizePx: Int): Bitmap? {
        val sprite = getSprite(username) ?: return null
        val small = Bitmap.createBitmap(
            sprite.toArgbPixels(),
            GRID_SIZE,
            GRID_SIZE,
            Bitmap.Config.ARGB_8888
        )
        val scaled = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scaled)
        val nearestPaint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
        }
        canvas.drawBitmap(
            small,
            null,
            android.graphics.Rect(0, 0, sizePx, sizePx),
            nearestPaint
        )
        small.recycle()
        return scaled
    }
}
