package com.rhmvo.office.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

internal data class OfficeLightingPalette(
    val headerBg: Color,
    val headerTitle: Color,
    val headerSubtitle: Color,
    val headerBorder: Color,
    val chipBg: Color,
    val chipText: Color,
    val emptyCardBg: Color,
    val wallLeftTop: Color,
    val wallLeftBottom: Color,
    val wallRightTop: Color,
    val wallRightBottom: Color,
    val wallCornerAO: Color,
    val baseboardLeft: Color,
    val baseboardRight: Color,
    val baseboardHighlight: Color,
    val floorTileLight: Color,
    val floorTileDark: Color,
    val floorGrout: Color,
    val windowBeamColor: Color,
    val windowSkyTop: Color,
    val windowSkyBottom: Color,
    val boardSurface: Color,
    val clockFace: Color,
    val deskTop: Color,
    val deskLeft: Color,
    val deskRight: Color,
    val deskHighlight: Color,
    val drawerTop: Color,
    val drawerLeft: Color,
    val drawerRight: Color,
    val rugBase: Color,
    val rugInner: Color,
    val rugBorder: Color,
    val sofaTop: Color,
    val sofaLeft: Color,
    val sofaRight: Color,
    val sofaBackTop: Color,
    val coffeeTableTop: Color,
    val coffeeTableLeft: Color,
    val coffeeTableRight: Color,
    val softFloorShadow: Color,
    val characterShadow: Color,
    val nameplateBg: Color,
    val nameplateBorder: Color,
    val nameplateTitleColor: Color,
    val nameplateSubColor: Color,
    val nightFactor: Float,
    val duskGlowFactor: Float
)

internal object EgyptOfficeLighting {
    private val cairoTimeZone: TimeZone = TimeZone.getTimeZone("Africa/Cairo")

    private val dayPalette = OfficeLightingPalette(
        headerBg = Color(0xFFF8F1E2),
        headerTitle = Color(0xFF2D1F12),
        headerSubtitle = Color(0xFF6B5B45),
        headerBorder = Color(0xFFE3D5BC),
        chipBg = Color(0xFFEADFC8),
        chipText = Color(0xFF4A3826),
        emptyCardBg = Color(0xEBFFFDF7),
        wallLeftTop = Color(0xFFF3EAD7),
        wallLeftBottom = Color(0xFFE5D6BA),
        wallRightTop = Color(0xFFE4D3B7),
        wallRightBottom = Color(0xFFD2BE9D),
        wallCornerAO = Color(0x223B2A17),
        baseboardLeft = Color(0xFF8C6239),
        baseboardRight = Color(0xFF724D2B),
        baseboardHighlight = Color(0xFFA7794B),
        floorTileLight = Color(0xFFDFC39B),
        floorTileDark = Color(0xFFD5B68C),
        floorGrout = Color(0x329A7348),
        windowBeamColor = Color(0x22FFFDF0),
        windowSkyTop = Color(0xFFBAE6FD),
        windowSkyBottom = Color(0xFFE0F2FE),
        boardSurface = Color(0xFFFDFBF6),
        clockFace = Color(0xFFFFFCF4),
        deskTop = Color(0xFFC98F54),
        deskLeft = Color(0xFF9B6837),
        deskRight = Color(0xFF764C25),
        deskHighlight = Color(0xFFE5B582),
        drawerTop = Color(0xFF8D5D32),
        drawerLeft = Color(0xFF714825),
        drawerRight = Color(0xFF573619),
        rugBase = Color(0xFF1F6B56),
        rugInner = Color(0xFF267B63),
        rugBorder = Color(0xFF144C3D),
        sofaTop = Color(0xFF2E8269),
        sofaLeft = Color(0xFF1F634F),
        sofaRight = Color(0xFF164A3B),
        sofaBackTop = Color(0xFF348D72),
        coffeeTableTop = Color(0xFFBE844C),
        coffeeTableLeft = Color(0xFF8F5E32),
        coffeeTableRight = Color(0xFF6B4421),
        softFloorShadow = Color(0x2624170B),
        characterShadow = Color(0x301A1006),
        nameplateBg = Color(0xFFFFFCF4),
        nameplateBorder = Color(0xFFE3D5BC),
        nameplateTitleColor = Color(0xFF2D1F12),
        nameplateSubColor = Color(0xFF0F766E),
        nightFactor = 0f,
        duskGlowFactor = 0f
    )

    private val dawnPalette = OfficeLightingPalette(
        headerBg = Color(0xFF2A2940),
        headerTitle = Color(0xFFFDF4EA),
        headerSubtitle = Color(0xFFC8BECE),
        headerBorder = Color(0xFF423E5C),
        chipBg = Color(0xFF393652),
        chipText = Color(0xFFF3E8FF),
        emptyCardBg = Color(0xEB27253B),
        wallLeftTop = Color(0xFF7A6D84),
        wallLeftBottom = Color(0xFF675A72),
        wallRightTop = Color(0xFF6A5E75),
        wallRightBottom = Color(0xFF584C63),
        wallCornerAO = Color(0x34151024),
        baseboardLeft = Color(0xFF593E2B),
        baseboardRight = Color(0xFF473020),
        baseboardHighlight = Color(0xFF76543B),
        floorTileLight = Color(0xFF7F6F69),
        floorTileDark = Color(0xFF73635E),
        floorGrout = Color(0x383D2F2D),
        windowBeamColor = Color(0x2CFDBA74),
        windowSkyTop = Color(0xFF312E81),
        windowSkyBottom = Color(0xFFFDA4AF),
        boardSurface = Color(0xFFE6E1E8),
        clockFace = Color(0xFFEDE8EC),
        deskTop = Color(0xFFA77447),
        deskLeft = Color(0xFF7F532E),
        deskRight = Color(0xFF603C1E),
        deskHighlight = Color(0xFFC99564),
        drawerTop = Color(0xFF734B29),
        drawerLeft = Color(0xFF5B3A1E),
        drawerRight = Color(0xFF452A14),
        rugBase = Color(0xFF195849),
        rugInner = Color(0xFF206A59),
        rugBorder = Color(0xFF103E33),
        sofaTop = Color(0xFF256D59),
        sofaLeft = Color(0xFF1A5242),
        sofaRight = Color(0xFF123D31),
        sofaBackTop = Color(0xFF2A7761),
        coffeeTableTop = Color(0xFF9C693D),
        coffeeTableLeft = Color(0xFF754C29),
        coffeeTableRight = Color(0xFF56361B),
        softFloorShadow = Color(0x34120D18),
        characterShadow = Color(0x3C0E0A14),
        nameplateBg = Color(0xEE221F33),
        nameplateBorder = Color(0xFF4A4463),
        nameplateTitleColor = Color(0xFFF8FAFC),
        nameplateSubColor = Color(0xFF5EEAD4),
        nightFactor = 0.35f,
        duskGlowFactor = 0.75f
    )

    private val sunsetPalette = OfficeLightingPalette(
        headerBg = Color(0xFF3A2829),
        headerTitle = Color(0xFFFFF4E6),
        headerSubtitle = Color(0xFFD9BCA8),
        headerBorder = Color(0xFF593D38),
        chipBg = Color(0xFF4E3533),
        chipText = Color(0xFFFDE6D2),
        emptyCardBg = Color(0xEB322223),
        wallLeftTop = Color(0xFFB3866B),
        wallLeftBottom = Color(0xFF9A6F59),
        wallRightTop = Color(0xFF9B725D),
        wallRightBottom = Color(0xFF815D4D),
        wallCornerAO = Color(0x3424120E),
        baseboardLeft = Color(0xFF694328),
        baseboardRight = Color(0xFF52331C),
        baseboardHighlight = Color(0xFF8A5B39),
        floorTileLight = Color(0xFFA68162),
        floorTileDark = Color(0xFF967356),
        floorGrout = Color(0x38543725),
        windowBeamColor = Color(0x2EFB923C),
        windowSkyTop = Color(0xFF6D28D9),
        windowSkyBottom = Color(0xFFFB923C),
        boardSurface = Color(0xFFEDE2D8),
        clockFace = Color(0xFFF4EAE0),
        deskTop = Color(0xFFB47844),
        deskLeft = Color(0xFF88552B),
        deskRight = Color(0xFF663D1C),
        deskHighlight = Color(0xFFD89D65),
        drawerTop = Color(0xFF7B4D28),
        drawerLeft = Color(0xFF613B1D),
        drawerRight = Color(0xFF4A2B13),
        rugBase = Color(0xFF1B5B4A),
        rugInner = Color(0xFF216D58),
        rugBorder = Color(0xFF124134),
        sofaTop = Color(0xFF27705B),
        sofaLeft = Color(0xFF1C5544),
        sofaRight = Color(0xFF144033),
        sofaBackTop = Color(0xFF2D7B64),
        coffeeTableTop = Color(0xFFA76F3E),
        coffeeTableLeft = Color(0xFF7D5029),
        coffeeTableRight = Color(0xFF5D3A1C),
        softFloorShadow = Color(0x341B0E07),
        characterShadow = Color(0x3C140904),
        nameplateBg = Color(0xEE2B1E22),
        nameplateBorder = Color(0xFF614441),
        nameplateTitleColor = Color(0xFFFFF7ED),
        nameplateSubColor = Color(0xFFFCD34D),
        nightFactor = 0.25f,
        duskGlowFactor = 0.90f
    )

    private val nightPalette = OfficeLightingPalette(
        headerBg = Color(0xFF101828),
        headerTitle = Color(0xFFF1F5F9),
        headerSubtitle = Color(0xFF94A3B8),
        headerBorder = Color(0xFF233048),
        chipBg = Color(0xFF1E293B),
        chipText = Color(0xFFE2E8F0),
        emptyCardBg = Color(0xEB151E30),
        wallLeftTop = Color(0xFF1F2B43),
        wallLeftBottom = Color(0xFF182236),
        wallRightTop = Color(0xFF182237),
        wallRightBottom = Color(0xFF121A2B),
        wallCornerAO = Color(0x48050812),
        baseboardLeft = Color(0xFF442E20),
        baseboardRight = Color(0xFF342217),
        baseboardHighlight = Color(0xFF5D402C),
        floorTileLight = Color(0xFF253147),
        floorTileDark = Color(0xFF202B3F),
        floorGrout = Color(0x3C394A6B),
        windowBeamColor = Color(0x2260A5FA),
        windowSkyTop = Color(0xFF070D22),
        windowSkyBottom = Color(0xFF1B2E59),
        boardSurface = Color(0xFFD5DFEC),
        clockFace = Color(0xFFE2E8F0),
        deskTop = Color(0xFF8C5B34),
        deskLeft = Color(0xFF684122),
        deskRight = Color(0xFF4C2E17),
        deskHighlight = Color(0xFFAA7549),
        drawerTop = Color(0xFF613D20),
        drawerLeft = Color(0xFF4B2E16),
        drawerRight = Color(0xFF37200E),
        rugBase = Color(0xFF134439),
        rugInner = Color(0xFF195648),
        rugBorder = Color(0xFF0D3129),
        sofaTop = Color(0xFF1E5D4D),
        sofaLeft = Color(0xFF154539),
        sofaRight = Color(0xFF0E3229),
        sofaBackTop = Color(0xFF236857),
        coffeeTableTop = Color(0xFF84552F),
        coffeeTableLeft = Color(0xFF613C1F),
        coffeeTableRight = Color(0xFF472B15),
        softFloorShadow = Color(0x48040710),
        characterShadow = Color(0x5203050C),
        nameplateBg = Color(0xEE131C2E),
        nameplateBorder = Color(0xFF334155),
        nameplateTitleColor = Color(0xFFF1F5F9),
        nameplateSubColor = Color(0xFF5EEAD4),
        nightFactor = 1f,
        duskGlowFactor = 0.30f
    )

    fun currentCairoMinuteOfDay(nowMillis: Long = System.currentTimeMillis()): Float {
        val cal = Calendar.getInstance(cairoTimeZone).apply {
            timeInMillis = nowMillis
        }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        return hour * 60f + minute
    }

    fun paletteForCairoTime(nowMillis: Long = System.currentTimeMillis()): OfficeLightingPalette {
        return paletteForMinuteOfDay(currentCairoMinuteOfDay(nowMillis))
    }

    fun paletteForMinuteOfDay(minuteOfDay: Float): OfficeLightingPalette {
        val m = ((minuteOfDay % 1440f) + 1440f) % 1440f
        return when {
            m < 285f -> nightPalette // 00:00 - 04:45
            m < 375f -> lerpPalette(nightPalette, dawnPalette, (m - 285f) / 90f) // 04:45 - 06:15
            m < 450f -> lerpPalette(dawnPalette, dayPalette, (m - 375f) / 75f) // 06:15 - 07:30
            m < 975f -> dayPalette // 07:30 - 16:15
            m < 1050f -> lerpPalette(dayPalette, sunsetPalette, (m - 975f) / 75f) // 16:15 - 17:30
            m < 1125f -> lerpPalette(sunsetPalette, nightPalette, (m - 1050f) / 75f) // 17:30 - 18:45
            else -> nightPalette // 18:45 - 24:00
        }
    }

    private fun lerpPalette(
        a: OfficeLightingPalette,
        b: OfficeLightingPalette,
        rawT: Float
    ): OfficeLightingPalette {
        val t = rawT.coerceIn(0f, 1f)
        return OfficeLightingPalette(
            headerBg = lerp(a.headerBg, b.headerBg, t),
            headerTitle = lerp(a.headerTitle, b.headerTitle, t),
            headerSubtitle = lerp(a.headerSubtitle, b.headerSubtitle, t),
            headerBorder = lerp(a.headerBorder, b.headerBorder, t),
            chipBg = lerp(a.chipBg, b.chipBg, t),
            chipText = lerp(a.chipText, b.chipText, t),
            emptyCardBg = lerp(a.emptyCardBg, b.emptyCardBg, t),
            wallLeftTop = lerp(a.wallLeftTop, b.wallLeftTop, t),
            wallLeftBottom = lerp(a.wallLeftBottom, b.wallLeftBottom, t),
            wallRightTop = lerp(a.wallRightTop, b.wallRightTop, t),
            wallRightBottom = lerp(a.wallRightBottom, b.wallRightBottom, t),
            wallCornerAO = lerp(a.wallCornerAO, b.wallCornerAO, t),
            baseboardLeft = lerp(a.baseboardLeft, b.baseboardLeft, t),
            baseboardRight = lerp(a.baseboardRight, b.baseboardRight, t),
            baseboardHighlight = lerp(a.baseboardHighlight, b.baseboardHighlight, t),
            floorTileLight = lerp(a.floorTileLight, b.floorTileLight, t),
            floorTileDark = lerp(a.floorTileDark, b.floorTileDark, t),
            floorGrout = lerp(a.floorGrout, b.floorGrout, t),
            windowBeamColor = lerp(a.windowBeamColor, b.windowBeamColor, t),
            windowSkyTop = lerp(a.windowSkyTop, b.windowSkyTop, t),
            windowSkyBottom = lerp(a.windowSkyBottom, b.windowSkyBottom, t),
            boardSurface = lerp(a.boardSurface, b.boardSurface, t),
            clockFace = lerp(a.clockFace, b.clockFace, t),
            deskTop = lerp(a.deskTop, b.deskTop, t),
            deskLeft = lerp(a.deskLeft, b.deskLeft, t),
            deskRight = lerp(a.deskRight, b.deskRight, t),
            deskHighlight = lerp(a.deskHighlight, b.deskHighlight, t),
            drawerTop = lerp(a.drawerTop, b.drawerTop, t),
            drawerLeft = lerp(a.drawerLeft, b.drawerLeft, t),
            drawerRight = lerp(a.drawerRight, b.drawerRight, t),
            rugBase = lerp(a.rugBase, b.rugBase, t),
            rugInner = lerp(a.rugInner, b.rugInner, t),
            rugBorder = lerp(a.rugBorder, b.rugBorder, t),
            sofaTop = lerp(a.sofaTop, b.sofaTop, t),
            sofaLeft = lerp(a.sofaLeft, b.sofaLeft, t),
            sofaRight = lerp(a.sofaRight, b.sofaRight, t),
            sofaBackTop = lerp(a.sofaBackTop, b.sofaBackTop, t),
            coffeeTableTop = lerp(a.coffeeTableTop, b.coffeeTableTop, t),
            coffeeTableLeft = lerp(a.coffeeTableLeft, b.coffeeTableLeft, t),
            coffeeTableRight = lerp(a.coffeeTableRight, b.coffeeTableRight, t),
            softFloorShadow = lerp(a.softFloorShadow, b.softFloorShadow, t),
            characterShadow = lerp(a.characterShadow, b.characterShadow, t),
            nameplateBg = lerp(a.nameplateBg, b.nameplateBg, t),
            nameplateBorder = lerp(a.nameplateBorder, b.nameplateBorder, t),
            nameplateTitleColor = lerp(a.nameplateTitleColor, b.nameplateTitleColor, t),
            nameplateSubColor = lerp(a.nameplateSubColor, b.nameplateSubColor, t),
            nightFactor = a.nightFactor + (b.nightFactor - a.nightFactor) * t,
            duskGlowFactor = a.duskGlowFactor + (b.duskGlowFactor - a.duskGlowFactor) * t
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Shared constants and fixed (time-independent) colors
// ---------------------------------------------------------------------------------------------

private const val TWO_PI = 6.2831855f
private const val DEG_TO_RAD = 0.017453292f

private val WindowFrameDark = Color(0xFF334155)
private val BoardFrame = Color(0xFF475569)

private val DeskEdge = Color(0xFF5A3718)
private val DeskLegDark = Color(0xFF283444)

private val ChairSeatTop = Color(0xFF3B4A60)
private val ChairSeatLeft = Color(0xFF283548)
private val ChairSeatRight = Color(0xFF1A2331)
private val ChairBackTop = Color(0xFF475A74)
private val ChairBackLeft = Color(0xFF2E3C52)
private val ChairBackRight = Color(0xFF1B2433)

private val MonitorCasingTop = Color(0xFF3B4A60)
private val MonitorCasingSide = Color(0xFF1E293B)
private val MonitorGlowTint = Color(0xFF38BDF8)
private val DeskMatColor = Color(0xFF253140)
private val KeyboardColor = Color(0xFF1E293B)

private val PlantPotTop = Color(0xFFC2570C)
private val PlantPotLeft = Color(0xFF92400E)
private val PlantPotRight = Color(0xFF78350F)
private val PlantLeafLight = Color(0xFF2FA36B)
private val PlantLeafDark = Color(0xFF16653E)

private val SkinTone = Color(0xFFF3C39D)
private val SkinShade = Color(0xFFDDA57B)
private val ShoeDark = Color(0xFF0F172A)

private val EmployeeShirtPalette = com.rhmvo.office.model.EmployeePersonaPalette

private val EmployeeHairPalette = listOf(
    Color(0xFF1E293B),
    Color(0xFF3B2416),
    Color(0xFF111827),
    Color(0xFF4A2E1B)
)

private val EmployeePantsPalette = listOf(
    Color(0xFF1E293B),
    Color(0xFF2B2F3A),
    Color(0xFF30384A),
    Color(0xFF26323A)
)

private fun shirtColorFor(index: Int): Color {
    val n = EmployeeShirtPalette.size
    return EmployeeShirtPalette[((index % n) + n) % n]
}

private fun hairColorFor(index: Int): Color {
    val n = EmployeeHairPalette.size
    return EmployeeHairPalette[((index % n) + n) % n]
}

private fun pantsColorFor(index: Int): Color {
    val n = EmployeePantsPalette.size
    return EmployeePantsPalette[((index % n) + n) % n]
}

private fun hairStyleFor(index: Int): Int = ((index % 3) + 3) % 3

/** Desk and chair dimensions in meters, expressed in the desk's own (depth, width) axes. */
private object IsoDeskSpec {
    /** Desk size toward the wall the employee faces. */
    const val DEPTH = 0.80f

    /** Desk size along the wall. */
    const val WIDTH = 1.34f
    const val SLAB_BOTTOM_Z = 0.68f
    const val TOP_Z = 0.73f
    const val CHAIR_SEAT_Z = 0.46f
    const val CHAIR_DEPTH = 0.96f
    const val CHAIR_WIDTH = 0.66f
}

/**
 * 2:1 dimetric (isometric) projection where 1 floor unit ≈ 1 meter (tile edge = 1.118 * tileH),
 * and 1 vertical meter = 1.05 * tileH pixels so human, desk, monitor, and room scales match.
 */
private class IsoProjection(
    val origin: Offset,
    val tileW: Float,
    val tileH: Float
) {
    val zUnit: Float = tileH * 1.05f

    fun project(gx: Float, gy: Float, gzMeters: Float): Offset = Offset(
        x = origin.x + (gx - gy) * (tileW * 0.5f),
        y = origin.y + (gx + gy) * (tileH * 0.5f) - gzMeters * zUnit
    )
}

/**
 * Maps a desk's local axes (depth = from the monitor toward the chair, width = along the wall)
 * to world grid axes, for both desk orientations. Both orientations share one drawing routine.
 */
private class IsoDeskFrame(val gx: Float, val gy: Float, val left: Boolean) {
    fun wx(depth: Float, width: Float): Float = if (left) gx + depth else gx + width
    fun wy(depth: Float, width: Float): Float = if (left) gy + width else gy + depth
    fun sx(depthSize: Float, widthSize: Float): Float = if (left) depthSize else widthSize
    fun sy(depthSize: Float, widthSize: Float): Float = if (left) widthSize else depthSize
    fun pt(p: IsoProjection, depth: Float, width: Float, z: Float): Offset =
        p.project(wx(depth, width), wy(depth, width), z)
}

// ---------------------------------------------------------------------------------------------
// Small geometry helpers
// ---------------------------------------------------------------------------------------------

private fun hash01(a: Int, b: Int): Float {
    var h = a * 374761393 + b * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0xFFFF) / 65535f
}

private fun quadPath(a: Offset, b: Offset, c: Offset, d: Offset): Path = Path().apply {
    moveTo(a.x, a.y)
    lineTo(b.x, b.y)
    lineTo(c.x, c.y)
    lineTo(d.x, d.y)
    close()
}

private fun leftWallQuad(p: IsoProjection, gy0: Float, gy1: Float, z0: Float, z1: Float): Path =
    quadPath(
        p.project(0f, gy0, z0),
        p.project(0f, gy1, z0),
        p.project(0f, gy1, z1),
        p.project(0f, gy0, z1)
    )

private fun rightWallQuad(p: IsoProjection, gx0: Float, gx1: Float, z0: Float, z1: Float): Path =
    quadPath(
        p.project(gx0, 0f, z0),
        p.project(gx1, 0f, z0),
        p.project(gx1, 0f, z1),
        p.project(gx0, 0f, z1)
    )

/** Andrew's monotone chain convex hull. */
private fun convexHull(points: List<Offset>): List<Offset> {
    if (points.size < 3) return points
    val sorted = points.sortedWith(compareBy<Offset>({ it.x }, { it.y }))
    fun cross(o: Offset, a: Offset, b: Offset): Float =
        (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x)

    val lower = ArrayList<Offset>()
    for (p in sorted) {
        while (lower.size >= 2 && cross(lower[lower.size - 2], lower[lower.size - 1], p) <= 0f) {
            lower.removeAt(lower.size - 1)
        }
        lower.add(p)
    }
    val upper = ArrayList<Offset>()
    for (p in sorted.asReversed()) {
        while (upper.size >= 2 && cross(upper[upper.size - 2], upper[upper.size - 1], p) <= 0f) {
            upper.removeAt(upper.size - 1)
        }
        upper.add(p)
    }
    lower.removeAt(lower.size - 1)
    upper.removeAt(upper.size - 1)
    return lower + upper
}

private fun pointInConvexPolygon(p: Offset, poly: List<Offset>): Boolean {
    if (poly.size < 3) return false
    var positive = false
    var negative = false
    for (i in poly.indices) {
        val a = poly[i]
        val b = poly[(i + 1) % poly.size]
        val cr = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)
        if (cr > 0f) positive = true else if (cr < 0f) negative = true
        if (positive && negative) return false
    }
    return true
}

// ---------------------------------------------------------------------------------------------
// Nameplate layout (measured once per scene, reused for drawing and for hit-testing)
// ---------------------------------------------------------------------------------------------

private class IsoNameplate(
    val title: String,
    val subtitle: String,
    val titleSize: Float,
    val subSize: Float,
    val titlePaint: android.graphics.Paint,
    val subPaint: android.graphics.Paint,
    val rect: Rect,
    val hitRect: Rect,
    val tipX: Float,
    val cornerRadius: Float
)

private fun layoutNameplate(
    anchor: Offset,
    title: String,
    subtitle: String,
    scale: Float,
    canvasW: Float,
    canvasH: Float
): IsoNameplate {
    val titleSize = (scale * 0.135f).coerceIn(22f, 32f)
    val subSize = (scale * 0.108f).coerceIn(18f, 25f)
    val titlePaint = android.graphics.Paint().apply {
        isAntiAlias = true
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = titleSize
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val subPaint = android.graphics.Paint().apply {
        isAntiAlias = true
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = subSize
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val horizPad = (scale * 0.22f).coerceAtLeast(24f) + 8f
    val plateWidth = max(titlePaint.measureText(title), subPaint.measureText(subtitle)) + horizPad
    val plateHeight = (titleSize + subSize) * 1.54f

    val minCx = plateWidth * 0.5f + 8f
    val maxCx = max(minCx, canvasW - plateWidth * 0.5f - 8f)
    val cx = anchor.x.coerceIn(minCx, maxCx)
    val minBy = plateHeight + 8f
    val maxBy = max(minBy, canvasH - 8f)
    val by = anchor.y.coerceIn(minBy, maxBy)

    val rect = Rect(cx - plateWidth / 2f, by - plateHeight, cx + plateWidth / 2f, by)
    // Generous touch area: padding all around plus the little pointer under the plate.
    val hit = Rect(rect.left - 12f, rect.top - 12f, rect.right + 12f, rect.bottom + 18f)
    return IsoNameplate(
        title = title,
        subtitle = subtitle,
        titleSize = titleSize,
        subSize = subSize,
        titlePaint = titlePaint,
        subPaint = subPaint,
        rect = rect,
        hitRect = hit,
        tipX = anchor.x,
        cornerRadius = (scale * 0.08f).coerceIn(10f, 16f)
    )
}

private fun deskSubtitle(employee: VirtualOfficeEmployee): String = "${employee.openTasks.size} مهمة"

// ---------------------------------------------------------------------------------------------
// Scene model
// ---------------------------------------------------------------------------------------------

private class IsoTapTarget(
    val employee: VirtualOfficeEmployee,
    val depth: Float,
    /** Visual center of the employee's workstation; used to settle taps where two areas overlap. */
    val anchor: Offset,
    /** The visible workstation / person: desk, chair, body and head. Checked first. */
    val bodyPolygon: List<Offset>,
    /** Taller area up to the nameplate, so the gap between head and plate is tappable too. */
    val reachPolygon: List<Offset>,
    val plateHitRect: Rect
)

private class IsoPlateItem(
    val depth: Float,
    val plate: IsoNameplate,
    val accent: Color,
    val resting: Boolean
)

private class IsoDeskPlacement(
    val employee: VirtualOfficeEmployee,
    val gridX: Float,
    val gridY: Float,
    val facingLeftWall: Boolean,
    val depth: Float
)

private class IsoDeskNode(
    val employee: VirtualOfficeEmployee,
    val gridX: Float,
    val gridY: Float,
    val facingLeftWall: Boolean,
    val depth: Float,
    val plate: IsoNameplate
)

private class IsoLoungeEmployeeNode(
    val employee: VirtualOfficeEmployee,
    val seatGx: Float,
    val seatGy: Float,
    val onLeftSofa: Boolean,
    val depth: Float,
    val plate: IsoNameplate
)

private class IsoScene(
    val widthPx: Float,
    val heightPx: Float,
    val projection: IsoProjection,
    val desks: List<IsoDeskNode>,
    val idleNodes: List<IsoLoungeEmployeeNode>,
    val tapTargets: List<IsoTapTarget>,
    val plateItems: List<IsoPlateItem>,
    val loungeX: Float,
    val loungeY: Float,
    val maxGridSpan: Int
)

private fun distSq(a: Offset, b: Offset): Float {
    val dx = a.x - b.x
    val dy = a.y - b.y
    return dx * dx + dy * dy
}

/**
 * Tap hit-test. A tap opens an employee when it lands on:
 *  1. the employee's nameplate (the tasks box) — it floats above everything, so it is checked first;
 *  2. anywhere on the employee's workstation: desk, chair, body and head;
 *  3. the space between the head and the nameplate (only if nothing else was hit).
 * Where the areas of two neighbours overlap, the tap goes to the employee whose workstation
 * is visually closest to the touch point.
 */
private fun IsoScene.hitTest(p: Offset): VirtualOfficeEmployee? {
    var best = Float.POSITIVE_INFINITY
    var plateHit: VirtualOfficeEmployee? = null
    for (t in tapTargets) {
        if (t.plateHitRect.contains(p)) {
            val d = distSq(p, t.plateHitRect.center)
            if (d < best) {
                best = d
                plateHit = t.employee
            }
        }
    }
    if (plateHit != null) return plateHit

    best = Float.POSITIVE_INFINITY
    var bodyHit: VirtualOfficeEmployee? = null
    for (t in tapTargets) {
        if (pointInConvexPolygon(p, t.bodyPolygon)) {
            val d = distSq(p, t.anchor)
            if (d < best) {
                best = d
                bodyHit = t.employee
            }
        }
    }
    if (bodyHit != null) return bodyHit

    best = Float.POSITIVE_INFINITY
    var reachHit: VirtualOfficeEmployee? = null
    for (t in tapTargets) {
        if (pointInConvexPolygon(p, t.reachPolygon)) {
            val d = distSq(p, t.anchor)
            if (d < best) {
                best = d
                reachHit = t.employee
            }
        }
    }
    return reachHit
}

private fun deskHitPolygon(projection: IsoProjection, f: IsoDeskFrame, zTop: Float): List<Offset> {
    // Whole workstation footprint (desk + chair + a small margin), extruded up to zTop.
    val pts = ArrayList<Offset>(8)
    for (z in floatArrayOf(0f, zTop)) {
        pts.add(f.pt(projection, -0.08f, -0.08f, z))
        pts.add(f.pt(projection, 1.30f, -0.08f, z))
        pts.add(f.pt(projection, 1.30f, 1.44f, z))
        pts.add(f.pt(projection, -0.08f, 1.44f, z))
    }
    return convexHull(pts)
}

private fun loungeHitPolygon(
    projection: IsoProjection,
    sx: Float,
    sy: Float,
    half: Float,
    zTop: Float
): List<Offset> {
    val pts = ArrayList<Offset>(8)
    for (z in floatArrayOf(0f, zTop)) {
        pts.add(projection.project(sx - half, sy - half, z))
        pts.add(projection.project(sx + half, sy - half, z))
        pts.add(projection.project(sx + half, sy + half, z))
        pts.add(projection.project(sx - half, sy + half, z))
    }
    return convexHull(pts)
}

@Composable
internal fun OfficeRoom(
    employees: List<VirtualOfficeEmployee>,
    phase: Float,
    palette: OfficeLightingPalette,
    automationTrackIds: Set<String> = emptySet(),
    onEmployeeClick: (VirtualOfficeEmployee) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .clipToBounds()
            .testTag("virtual_office_room")
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val scene = remember(widthPx, heightPx, employees) {
            buildIsoScene(widthPx, heightPx, employees)
        }
        val currentOnClick by rememberUpdatedState(onEmployeeClick)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(scene) {
                    detectTapGestures { offset ->
                        val hit = scene.hitTest(offset)
                        if (hit != null) {
                            currentOnClick(hit)
                        }
                    }
                }
        ) {
            drawOfficeRoom(scene = scene, phase = phase, palette = palette, automationTrackIds = automationTrackIds)
        }
    }
}

private fun buildIsoScene(
    widthPx: Float,
    heightPx: Float,
    employees: List<VirtualOfficeEmployee>
): IsoScene {
    val working = employees.filter { !it.isIdle }
    val idle = employees.filter { it.isIdle }

    val cols = if (working.size > 6) 3 else 2
    val rows = if (working.isEmpty()) 0 else ((working.size - 1) / cols) + 1
    val aspect = (heightPx / widthPx).coerceIn(0.8f, 2.2f)
    // Slightly roomier than before (was 2.05 / 2.30) so neighbouring workstations breathe.
    val rowStep = if (rows in 1..2 && aspect > 1.25f) 2.62f else 2.36f

    val placements = mutableListOf<IsoDeskPlacement>()
    var lastRowHasCenterDesk = false

    for (row in 0 until rows) {
        val startIdx = row * cols
        val endIdx = min(startIdx + cols, working.size)
        val countInRow = endIdx - startIdx
        val baseG = 0.72f + row * rowStep
        if (row == rows - 1) {
            lastRowHasCenterDesk = (countInRow == 1) || (cols == 3 && countInRow == 3)
        }

        for (offsetInRow in 0 until countInRow) {
            val employee = working[startIdx + offsetInRow]
            val (gx, gy, facingLeftWall) = when {
                cols == 2 && countInRow == 1 -> {
                    Triple(baseG + 0.58f, baseG + 0.58f, true)
                }
                cols == 2 -> {
                    if (offsetInRow == 0) {
                        // Left wing workstation facing the left wall
                        Triple(baseG, baseG + 1.60f, true)
                    } else {
                        // Symmetric right wing workstation facing the right wall
                        Triple(baseG + 1.60f, baseG, false)
                    }
                }
                countInRow == 1 -> {
                    Triple(baseG + 0.90f, baseG + 0.90f, true)
                }
                countInRow == 2 -> {
                    if (offsetInRow == 0) {
                        Triple(baseG + 0.10f, baseG + 1.85f, true)
                    } else {
                        Triple(baseG + 1.85f, baseG + 0.10f, false)
                    }
                }
                else -> {
                    when (offsetInRow) {
                        0 -> Triple(baseG, baseG + 2.40f, true)
                        1 -> Triple(baseG + 0.85f, baseG + 0.85f, true)
                        else -> Triple(baseG + 2.40f, baseG, false)
                    }
                }
            }
            val centerX = gx + if (facingLeftWall) 0.56f else 0.66f
            val centerY = gy + if (facingLeftWall) 0.66f else 0.56f
            placements.add(
                IsoDeskPlacement(
                    employee = employee,
                    gridX = gx,
                    gridY = gy,
                    facingLeftWall = facingLeftWall,
                    depth = centerX + centerY
                )
            )
        }
    }

    val lastBaseG = if (rows == 0) 0f else 0.72f + (rows - 1) * rowStep
    val minLoungeBase = when {
        rows == 0 -> 1.75f
        lastRowHasCenterDesk -> lastBaseG + 2.45f
        else -> lastBaseG + 1.80f
    }

    // Compute exact horizontal U-extent (gx - gy) of all desks + lounge so nothing ever clips off edges
    var minU = -2.55f // include lounge rug left extent
    var maxU = 2.55f // include lounge rug right extent
    placements.forEach { desk ->
        val deskMinU: Float
        val deskMaxU: Float
        if (desk.facingLeftWall) {
            deskMinU = desk.gridX - (desk.gridY + 1.34f)
            deskMaxU = (desk.gridX + 1.24f) - desk.gridY
        } else {
            deskMinU = desk.gridX - (desk.gridY + 1.24f)
            deskMaxU = (desk.gridX + 1.34f) - desk.gridY
        }
        minU = min(minU, deskMinU)
        maxU = max(maxU, deskMaxU)
    }
    val uSpan = (maxU - minU) + 0.65f
    val uCenter = (minU + maxU) * 0.5f

    val rugSpanSum = 2.38f + 1.92f // rugW + rugD
    val baseMaxGPlusG = minLoungeBase * 2f + rugSpanSum
    // Wall fixtures need ~2.25m above origin (2.25 * 0.525 * tileW ≈ 1.18 * tileW); floor bottom is maxGPlusG * 0.25 * tileW
    val wallAllowanceUnits = 1.05f
    val baseVExtent = baseMaxGPlusG * 0.25f + wallAllowanceUnits + 0.22f

    val maxTile = widthPx * 0.34f
    val tileW = min(
        (widthPx * 0.92f) / uSpan,
        (heightPx * 0.90f) / baseVExtent
    ).coerceIn(min(58f, maxTile), maxTile)
    val tileH = tileW * 0.5f

    val usedFloorPixels = baseMaxGPlusG * (tileH * 0.5f)
    val usedWallPixels = wallAllowanceUnits * tileW
    val spareHeight = (heightPx - (usedFloorPixels + usedWallPixels)).coerceAtLeast(0f)

    // Balance extra vertical space between wall headroom and comfortable lounge distance
    val originY = (usedWallPixels + spareHeight * 0.26f)
        .coerceIn(heightPx * 0.16f, heightPx * 0.34f)
    val extraShiftG = ((spareHeight * 0.42f) / tileH).coerceIn(0f, 1.35f)

    val loungeX = minLoungeBase + extraShiftG
    val loungeY = minLoungeBase + extraShiftG

    val projection = IsoProjection(
        origin = Offset(widthPx * 0.5f - uCenter * (tileW * 0.5f), originY),
        tileW = tileW,
        tileH = tileH
    )

    val desks = placements.map { p ->
        val f = IsoDeskFrame(p.gridX, p.gridY, p.facingLeftWall)
        val anchor = projection.project(f.wx(0.56f, 0.66f), f.wy(0.56f, 0.66f), 1.66f)
        IsoDeskNode(
            employee = p.employee,
            gridX = p.gridX,
            gridY = p.gridY,
            facingLeftWall = p.facingLeftWall,
            depth = p.depth,
            plate = layoutNameplate(
                anchor = anchor,
                title = p.employee.track.name,
                subtitle = deskSubtitle(p.employee),
                scale = tileW,
                canvasW = widthPx,
                canvasH = heightPx
            )
        )
    }

    val idleNodes = idle.mapIndexed { index, employee ->
        val onLeftSofa = index % 2 == 0
        val slot = (index / 2).coerceAtMost(2)
        val extraRowOffset = if (index >= 4) 0.18f else 0f
        val (sx, sy) = if (onLeftSofa) {
            (loungeX + 0.50f + (slot % 2) * 0.54f + extraRowOffset) to (loungeY + 0.36f + extraRowOffset)
        } else {
            (loungeX + 1.94f - extraRowOffset) to (loungeY + 0.78f + (slot % 2) * 0.46f + extraRowOffset)
        }
        val anchor = projection.project(sx, sy, 1.50f)
        IsoLoungeEmployeeNode(
            employee = employee,
            seatGx = sx,
            seatGy = sy,
            onLeftSofa = onLeftSofa,
            depth = sx + sy + 0.15f,
            plate = layoutNameplate(
                anchor = anchor,
                title = employee.track.name,
                subtitle = "استراحة",
                scale = tileW * 0.90f,
                canvasW = widthPx,
                canvasH = heightPx
            )
        )
    }

    val tapTargets = ArrayList<IsoTapTarget>()
    val plateItems = ArrayList<IsoPlateItem>()

    desks.forEach { desk ->
        val f = IsoDeskFrame(desk.gridX, desk.gridY, desk.facingLeftWall)
        tapTargets.add(
            IsoTapTarget(
                employee = desk.employee,
                depth = desk.depth,
                anchor = f.pt(projection, 0.60f, 0.67f, 0.80f),
                bodyPolygon = deskHitPolygon(projection, f, 1.45f),
                reachPolygon = deskHitPolygon(projection, f, 1.95f),
                plateHitRect = desk.plate.hitRect
            )
        )
        plateItems.add(
            IsoPlateItem(
                depth = desk.depth,
                plate = desk.plate,
                accent = shirtColorFor(desk.employee.colorIndex),
                resting = false
            )
        )
    }
    idleNodes.forEach { node ->
        tapTargets.add(
            IsoTapTarget(
                employee = node.employee,
                depth = node.depth + 2f,
                anchor = projection.project(node.seatGx, node.seatGy, 0.70f),
                bodyPolygon = loungeHitPolygon(projection, node.seatGx, node.seatGy, 0.28f, 1.30f),
                reachPolygon = loungeHitPolygon(projection, node.seatGx, node.seatGy, 0.42f, 1.80f),
                plateHitRect = node.plate.hitRect
            )
        )
        plateItems.add(
            IsoPlateItem(
                depth = node.depth + 2f,
                plate = node.plate,
                accent = shirtColorFor(node.employee.colorIndex),
                resting = true
            )
        )
    }
    plateItems.sortBy { it.depth }

    val neededGx = ceil(((widthPx * 0.6f) / (tileW * 0.5f) + (heightPx - originY) / (tileH * 0.5f)) * 0.5f).toInt() + 2
    val neededGy = ceil(((heightPx - originY) / (tileH * 0.5f) + (widthPx * 0.6f) / (tileW * 0.5f)) * 0.5f).toInt() + 2
    val maxGridSpan = max(neededGx, neededGy).coerceAtLeast(9)

    return IsoScene(
        widthPx = widthPx,
        heightPx = heightPx,
        projection = projection,
        desks = desks.sortedBy { it.depth },
        idleNodes = idleNodes.sortedBy { it.depth },
        tapTargets = tapTargets,
        plateItems = plateItems,
        loungeX = loungeX,
        loungeY = loungeY,
        maxGridSpan = maxGridSpan
    )
}

// ---------------------------------------------------------------------------------------------
// Room drawing
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawOfficeRoom(
    scene: IsoScene,
    phase: Float,
    palette: OfficeLightingPalette,
    automationTrackIds: Set<String> = emptySet()
) {
    val projection = scene.projection
    val tileW = projection.tileW
    val tileH = projection.tileH
    val span = scene.maxGridSpan.toFloat()

    // Wall height in meters (~3.4m to comfortably reach above top of screen at edges)
    val wallEdgeDropMeters = (projection.origin.y + scene.widthPx * 0.28f + 40f) / projection.zUnit
    val wallHeightMeters = max(3.25f, wallEdgeDropMeters)
    val baseboardMeters = 0.16f

    // 1. Floor, window light and contact shadows along the walls
    drawFloor(scene, palette)
    drawRoomLighting(projection, tileW, palette)
    drawFloorWallShadows(projection, span, tileW, tileH, palette)

    // 2. Walls and everything hanging on them
    drawBackWalls(projection, span, wallHeightMeters, baseboardMeters, palette)
    drawWallFixtures(projection, tileW, tileH, phase, palette)

    // 3. Tall back-corner plant
    drawPottedPlant(
        projection = projection,
        gx = 0.20f,
        gy = 0.20f,
        tileW = tileW,
        tileH = tileH,
        palette = palette,
        scale = 1.45f
    )

    // 4. Workstations, back to front. The lounge is always in front of all desks.
    scene.desks.forEachIndexed { index, desk ->
        drawWorkstation(
            projection = projection,
            node = desk,
            phase = (phase + index * 0.21f) % 1f,
            tileW = tileW,
            tileH = tileH,
            palette = palette,
            automationTrackIds = automationTrackIds
        )
    }

    // 5. Lounge corner (rug, sofas, lamp, coffee table, resting employees)
    drawLoungeCorner(scene = scene, phase = phase, palette = palette)

    // 6. Night tint + vignette, then nameplates on top so they are always readable and tappable
    drawAtmosphere(palette)
    scene.plateItems.forEach { item ->
        drawNameplate(item, palette)
    }
}

private fun DrawScope.drawFloor(scene: IsoScene, palette: OfficeLightingPalette) {
    val projection = scene.projection
    val span = scene.maxGridSpan.toFloat()
    val w = scene.widthPx
    val h = scene.heightPx

    // Full-bleed isometric floor covering every pixel below the walls
    val fullFloor = quadPath(
        projection.project(0f, 0f, 0f),
        projection.project(span, 0f, 0f),
        projection.project(span, span, 0f),
        projection.project(0f, span, 0f)
    )
    drawPath(fullFloor, palette.floorTileLight)

    // 0.5m tiles: checker pattern + a few tiles with slightly different sheen so the floor feels real
    val tileStep = 0.5f
    val subSteps = scene.maxGridSpan * 2
    val tilePath = Path()
    for (ix in 0 until subSteps) {
        val gx = ix * tileStep
        for (iy in 0 until subSteps) {
            val gy = iy * tileStep
            val a = projection.project(gx, gy, 0f)
            val b = projection.project(gx + tileStep, gy, 0f)
            val c = projection.project(gx + tileStep, gy + tileStep, 0f)
            val d = projection.project(gx, gy + tileStep, 0f)
            val minY = min(min(a.y, b.y), min(c.y, d.y))
            val maxY = max(max(a.y, b.y), max(c.y, d.y))
            if (maxY < -16f || minY > h + 16f) continue
            val minX = min(min(a.x, b.x), min(c.x, d.x))
            val maxX = max(max(a.x, b.x), max(c.x, d.x))
            if (maxX < -16f || minX > w + 16f) continue

            tilePath.reset()
            tilePath.moveTo(a.x, a.y)
            tilePath.lineTo(b.x, b.y)
            tilePath.lineTo(c.x, c.y)
            tilePath.lineTo(d.x, d.y)
            tilePath.close()

            if ((ix + iy) % 2 == 0) {
                drawPath(tilePath, palette.floorTileDark)
            }
            val v = hash01(ix, iy)
            if (v > 0.80f) {
                drawPath(tilePath, Color.White.copy(alpha = 0.055f))
            } else if (v < 0.13f) {
                drawPath(tilePath, Color.Black.copy(alpha = 0.045f))
            }
        }
    }

    // Grout drawn as long lines (much cheaper than stroking every tile)
    for (i in 0..subSteps) {
        val g = i * tileStep
        val sw = if (i % 2 == 0) 1.3f else 0.8f
        drawLine(
            color = palette.floorGrout,
            start = projection.project(g, 0f, 0f),
            end = projection.project(g, span, 0f),
            strokeWidth = sw
        )
        drawLine(
            color = palette.floorGrout,
            start = projection.project(0f, g, 0f),
            end = projection.project(span, g, 0f),
            strokeWidth = sw
        )
    }
}

private fun DrawScope.drawRoomLighting(
    projection: IsoProjection,
    tileW: Float,
    palette: OfficeLightingPalette
) {
    // Window sunlight / sunset / moonlight falling across the floor as two panes split by the mullion
    val beamBase = palette.windowBeamColor
    val beamColor = beamBase.copy(alpha = (beamBase.alpha * 1.8f).coerceAtMost(0.45f))
    val beamClear = beamColor.copy(alpha = 0f)
    val gyA = 0.58f
    val gyB = 2.42f
    val mid = (gyA + gyB) * 0.5f
    val gap = 0.05f
    val reach = 2.9f
    val slide = 1.0f
    val beamBrush = Brush.linearGradient(
        colors = listOf(beamColor, beamClear),
        start = projection.project(0f, mid, 0f),
        end = projection.project(reach, mid + slide, 0f)
    )
    val panes = listOf(gyA to (mid - gap), (mid + gap) to gyB)
    panes.forEach { (y0, y1) ->
        val pane = quadPath(
            projection.project(0f, y0, 0f),
            projection.project(0f, y1, 0f),
            projection.project(reach, y1 + slide, 0f),
            projection.project(reach, y0 + slide, 0f)
        )
        drawPath(pane, brush = beamBrush)
    }

    val windowLightCenter = projection.project(1.35f, 1.85f, 0f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.windowBeamColor, palette.windowBeamColor.copy(alpha = 0f)),
            center = windowLightCenter,
            radius = tileW * 2.9f
        ),
        radius = tileW * 2.9f,
        center = windowLightCenter
    )

    // Warm indoor evening ambient glow around center of office when dusk/night settles
    val indoorWarmFactor = max(palette.nightFactor, palette.duskGlowFactor * 0.55f)
    if (indoorWarmFactor > 0.05f) {
        val centerRoom = projection.project(2.0f, 2.0f, 0f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFBBF24).copy(alpha = 0.10f * indoorWarmFactor),
                    Color(0xFFFBBF24).copy(alpha = 0f)
                ),
                center = centerRoom,
                radius = tileW * 3.8f
            ),
            radius = tileW * 3.8f,
            center = centerRoom
        )
    }
}

/** Soft ambient-occlusion strips where the floor meets the two walls. */
private fun DrawScope.drawFloorWallShadows(
    projection: IsoProjection,
    span: Float,
    tileW: Float,
    tileH: Float,
    palette: OfficeLightingPalette
) {
    val depth = 0.55f
    val strength = 0.20f + palette.nightFactor * 0.10f
    val shadow = Color.Black.copy(alpha = strength)
    val clear = shadow.copy(alpha = 0f)
    val norm = sqrt(tileW * tileW + tileH * tileH)
    val thickness = depth * tileW * tileH / norm

    // Left wall (gx = 0): inward normal points down-right on screen
    val la = projection.project(0f, 0f, 0f)
    val leftStrip = quadPath(
        la,
        projection.project(0f, span, 0f),
        projection.project(depth, span, 0f),
        projection.project(depth, 0f, 0f)
    )
    drawPath(
        leftStrip,
        brush = Brush.linearGradient(
            colors = listOf(shadow, clear),
            start = la,
            end = Offset(la.x + tileH / norm * thickness, la.y + tileW / norm * thickness)
        )
    )

    // Right wall (gy = 0): inward normal points down-left on screen
    val ra = projection.project(0f, 0f, 0f)
    val rightStrip = quadPath(
        ra,
        projection.project(span, 0f, 0f),
        projection.project(span, depth, 0f),
        projection.project(0f, depth, 0f)
    )
    drawPath(
        rightStrip,
        brush = Brush.linearGradient(
            colors = listOf(shadow, clear),
            start = ra,
            end = Offset(ra.x - tileH / norm * thickness, ra.y + tileW / norm * thickness)
        )
    )
}

/** Night tint and a gentle vignette that pulls the eye toward the middle of the room. */
private fun DrawScope.drawAtmosphere(palette: OfficeLightingPalette) {
    val nf = palette.nightFactor
    if (nf > 0.02f) {
        drawRect(color = Color(0xFF0A1226).copy(alpha = 0.10f * nf), size = size)
    }
    val dusk = (palette.duskGlowFactor * (1f - nf)).coerceIn(0f, 1f)
    if (dusk > 0.02f) {
        drawRect(color = Color(0xFFFF8A3D).copy(alpha = 0.05f * dusk), size = size)
    }
    val radius = max(size.width, size.height) * 0.78f
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.16f + 0.10f * nf)),
            center = Offset(size.width * 0.5f, size.height * 0.52f),
            radius = radius
        ),
        size = size
    )
}

private fun DrawScope.drawBackWalls(
    projection: IsoProjection,
    span: Float,
    wallHeightMeters: Float,
    baseboardMeters: Float,
    palette: OfficeLightingPalette
) {
    val corner0 = projection.project(0f, 0f, 0f)
    val cornerTop = projection.project(0f, 0f, wallHeightMeters)
    val leftFar0 = projection.project(0f, span, 0f)
    val leftFarTop = projection.project(0f, span, wallHeightMeters)
    val rightFar0 = projection.project(span, 0f, 0f)
    val rightFarTop = projection.project(span, 0f, wallHeightMeters)

    drawPath(
        quadPath(corner0, leftFar0, leftFarTop, cornerTop),
        brush = Brush.verticalGradient(
            colors = listOf(palette.wallLeftTop, palette.wallLeftBottom),
            startY = 0f,
            endY = leftFar0.y
        )
    )
    drawPath(
        quadPath(corner0, rightFar0, rightFarTop, cornerTop),
        brush = Brush.verticalGradient(
            colors = listOf(palette.wallRightTop, palette.wallRightBottom),
            startY = 0f,
            endY = rightFar0.y
        )
    )

    // Wainscot (lower wall panelling) with a chair rail and vertical grooves
    val dadoZ = 0.74f
    val dadoLeft = lerp(palette.wallLeftBottom, palette.baseboardLeft, 0.24f)
    val dadoRight = lerp(palette.wallRightBottom, palette.baseboardRight, 0.24f)
    drawPath(leftWallQuad(projection, 0f, span, baseboardMeters, dadoZ), dadoLeft)
    drawPath(rightWallQuad(projection, 0f, span, baseboardMeters, dadoZ), dadoRight)
    var g = 0.75f
    while (g < span) {
        drawLine(
            color = palette.wallCornerAO,
            start = projection.project(0f, g, baseboardMeters),
            end = projection.project(0f, g, dadoZ),
            strokeWidth = 1.2f
        )
        drawLine(
            color = palette.wallCornerAO,
            start = projection.project(g, 0f, baseboardMeters),
            end = projection.project(g, 0f, dadoZ),
            strokeWidth = 1.2f
        )
        g += 0.75f
    }
    drawLine(
        color = palette.baseboardHighlight,
        start = projection.project(0f, 0f, dadoZ),
        end = projection.project(0f, span, dadoZ),
        strokeWidth = 2.4f
    )
    drawLine(
        color = palette.baseboardHighlight.copy(alpha = 0.8f),
        start = projection.project(0f, 0f, dadoZ),
        end = projection.project(span, 0f, dadoZ),
        strokeWidth = 2.4f
    )

    // Pilasters: subtle vertical relief every 2m on both walls
    val pilasterColor = palette.wallCornerAO.copy(alpha = palette.wallCornerAO.alpha * 0.55f)
    var p = 2.0f
    while (p < span) {
        val la = projection.project(0f, p, dadoZ + 0.02f)
        val lb = projection.project(0f, p, wallHeightMeters)
        drawLine(pilasterColor, la, lb, strokeWidth = 2.4f)
        drawLine(Color.White.copy(alpha = 0.07f), Offset(la.x + 2.2f, la.y), Offset(lb.x + 2.2f, lb.y), strokeWidth = 1.4f)
        val ra = projection.project(p, 0f, dadoZ + 0.02f)
        val rb = projection.project(p, 0f, wallHeightMeters)
        drawLine(pilasterColor, ra, rb, strokeWidth = 2.4f)
        drawLine(Color.White.copy(alpha = 0.07f), Offset(ra.x + 2.2f, ra.y), Offset(rb.x + 2.2f, rb.y), strokeWidth = 1.4f)
        p += 2.0f
    }

    // Picture-rail molding along both walls (~2.35m high) for crisp room proportion
    val railZ = 2.38f
    val lr0 = projection.project(0f, 0f, railZ)
    val lr1 = projection.project(0f, span, railZ)
    val rr1 = projection.project(span, 0f, railZ)
    drawLine(palette.wallCornerAO, lr0, lr1, strokeWidth = 2.6f)
    drawLine(palette.wallCornerAO, lr0, rr1, strokeWidth = 2.6f)
    val railHi = palette.baseboardHighlight.copy(alpha = 0.40f)
    val lh0 = projection.project(0f, 0f, railZ + 0.04f)
    drawLine(railHi, lh0, projection.project(0f, span, railZ + 0.04f), strokeWidth = 1.2f)
    drawLine(railHi, lh0, projection.project(span, 0f, railZ + 0.04f), strokeWidth = 1.2f)

    // Left & right wall baseboard molding
    val lb2 = projection.project(0f, span, baseboardMeters)
    val lb3 = projection.project(0f, 0f, baseboardMeters)
    drawPath(leftWallQuad(projection, 0f, span, 0f, baseboardMeters), palette.baseboardLeft)
    drawLine(palette.baseboardHighlight, lb3, lb2, strokeWidth = 2f)
    val rb2 = projection.project(span, 0f, baseboardMeters)
    drawPath(rightWallQuad(projection, 0f, span, 0f, baseboardMeters), palette.baseboardRight)
    drawLine(palette.baseboardHighlight.copy(alpha = 0.7f), lb3, rb2, strokeWidth = 2f)

    // Corner crease shadow where the two walls meet, with a faint highlight beside it
    drawLine(
        color = palette.wallCornerAO,
        start = corner0,
        end = Offset(corner0.x, 0f),
        strokeWidth = 5f
    )
    drawLine(
        color = Color.White.copy(alpha = 0.06f),
        start = Offset(corner0.x + 3.5f, corner0.y),
        end = Offset(corner0.x + 3.5f, 0f),
        strokeWidth = 1.6f
    )
}

private fun DrawScope.drawWallFixtures(
    projection: IsoProjection,
    tileW: Float,
    tileH: Float,
    phase: Float,
    palette: OfficeLightingPalette
) {
    drawLeftWindow(projection, tileW, tileH, phase, palette)
    drawWindowCurtains(projection, palette)
    drawWhiteboard(projection, tileW, tileH, palette)
    drawWallClock(projection, palette)
    drawWallShelf(projection, tileW, tileH, palette)
    drawWallArt(projection, tileW, palette)
    drawSconces(projection, tileW, palette)
}

private const val WIN_START_GY = 0.58f
private const val WIN_END_GY = 2.42f
private const val WIN_Z_BOTTOM = 0.86f
private const val WIN_Z_TOP = 2.12f

private fun DrawScope.drawLeftWindow(
    projection: IsoProjection,
    tileW: Float,
    tileH: Float,
    phase: Float,
    palette: OfficeLightingPalette
) {
    if (projection.project(0f, WIN_START_GY, WIN_Z_BOTTOM).x <= 16f) return

    val w1 = projection.project(0f, WIN_END_GY, WIN_Z_BOTTOM)
    val w3 = projection.project(0f, WIN_START_GY, WIN_Z_TOP)
    val glass = leftWallQuad(projection, WIN_START_GY, WIN_END_GY, WIN_Z_BOTTOM, WIN_Z_TOP)
    drawPath(
        glass,
        brush = Brush.verticalGradient(
            colors = listOf(palette.windowSkyTop, palette.windowSkyBottom),
            startY = w3.y,
            endY = w1.y
        )
    )

    val nf = palette.nightFactor
    val duskGlow = palette.duskGlowFactor.coerceIn(0f, 1f)
    val dusk = (palette.duskGlowFactor * (1f - nf)).coerceIn(0f, 1f)
    val zH = WIN_Z_TOP - WIN_Z_BOTTOM

    clipPath(glass) {
        // Sun: high at noon, sinking into the skyline at dusk, gone at night
        val sunAlpha = (1f - nf * 1.25f).coerceIn(0f, 1f)
        if (sunAlpha > 0.02f) {
            val sunZ = WIN_Z_BOTTOM + zH * (0.80f - 0.50f * duskGlow)
            val sunPt = projection.project(0f, 1.95f, sunZ)
            val sunCol = lerp(Color(0xFFFFF3B0), Color(0xFFFF9A3D), duskGlow)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(sunCol.copy(alpha = 0.55f * sunAlpha), sunCol.copy(alpha = 0f)),
                    center = sunPt,
                    radius = tileW * 0.32f
                ),
                radius = tileW * 0.32f,
                center = sunPt
            )
            drawCircle(
                color = sunCol.copy(alpha = sunAlpha),
                radius = (tileH * 0.15f).coerceIn(5f, 12f),
                center = sunPt
            )
        }

        // Slow drifting clouds
        val cloudAlpha = (1f - nf * 1.6f).coerceIn(0f, 1f) * 0.55f
        if (cloudAlpha > 0.02f) {
            val drift = sin(phase * TWO_PI) * 0.05f
            val clouds = listOf(
                Triple(1.10f, 0.62f, 1.0f),
                Triple(1.62f, 0.48f, 0.75f),
                Triple(0.80f, 0.40f, 0.6f)
            )
            clouds.forEach { (cy, zf, sc) ->
                val c = projection.project(0f, cy + drift, WIN_Z_BOTTOM + zH * zf)
                val cw = tileW * 0.20f * sc
                val ch = tileH * 0.11f * sc
                val cc = lerp(Color.White, Color(0xFFFFD9B0), dusk).copy(alpha = cloudAlpha)
                drawOval(cc, Offset(c.x - cw / 2f, c.y - ch / 2f), Size(cw, ch))
                drawOval(cc, Offset(c.x - cw * 0.2f, c.y - ch * 0.85f), Size(cw * 0.6f, ch * 0.9f))
            }
        }

        // Stars and crescent moon at night
        if (nf > 0.20f) {
            val skyVisibility = ((nf - 0.20f) / 0.80f).coerceIn(0f, 1f)
            val starCoords = listOf(
                0.78f to 0.80f,
                1.06f to 0.62f,
                1.34f to 0.84f,
                1.68f to 0.72f,
                2.04f to 0.84f,
                2.24f to 0.56f
            )
            starCoords.forEachIndexed { idx, (gyCoord, zFrac) ->
                val starZ = WIN_Z_BOTTOM + zH * zFrac
                val pt = projection.project(0f, gyCoord, starZ)
                val twinkle = 0.45f + 0.55f * abs(sin((phase + idx * 0.19f) * TWO_PI))
                drawCircle(
                    color = Color(0xFFFEF3C7).copy(alpha = skyVisibility * twinkle),
                    radius = if (idx % 2 == 0) 2.2f else 1.5f,
                    center = pt
                )
            }
            val moonPt = projection.project(0f, 1.02f, WIN_Z_BOTTOM + zH * 0.72f)
            val moonR = (tileH * 0.13f).coerceIn(5.5f, 10.5f)
            drawCircle(
                color = Color(0xFFFEF3C7).copy(alpha = skyVisibility),
                radius = moonR,
                center = moonPt
            )
            drawCircle(
                color = palette.windowSkyTop.copy(alpha = skyVisibility),
                radius = moonR * 0.82f,
                center = Offset(moonPt.x + moonR * 0.38f, moonPt.y - moonR * 0.22f)
            )
        }

        // Cairo skyline: distant pyramids, then buildings and a minaret in front
        val zb = WIN_Z_BOTTOM
        val haze = lerp(lerp(Color(0xFFAFC4D8), Color(0xFFD9A38A), dusk), Color(0xFF16203F), nf)
        val cityBase = lerp(Color(0xFF7D95AB), Color(0xFF0B1226), nf)
        val city = lerp(cityBase, Color(0xFF4A2A48), (dusk * 0.7f).coerceIn(0f, 1f))

        val pyramids = Path()
        val pyramidDefs = listOf(
            Triple(0.62f, 1.18f, 0.34f),
            Triple(1.02f, 1.52f, 0.26f)
        )
        pyramidDefs.forEach { (g0, g1, h) ->
            val a = projection.project(0f, g0, zb)
            val b = projection.project(0f, g1, zb)
            val apex = projection.project(0f, (g0 + g1) * 0.5f, zb + h)
            pyramids.moveTo(a.x, a.y)
            pyramids.lineTo(apex.x, apex.y)
            pyramids.lineTo(b.x, b.y)
            pyramids.close()
        }
        drawPath(pyramids, haze)

        val skyline = Path()
        val buildings = listOf(
            Triple(0.56f, 0.80f, 0.22f),
            Triple(0.78f, 1.02f, 0.34f),
            Triple(1.00f, 1.20f, 0.18f),
            Triple(1.18f, 1.42f, 0.30f),
            Triple(1.40f, 1.58f, 0.14f),
            Triple(1.56f, 1.84f, 0.38f),
            Triple(1.82f, 2.02f, 0.20f),
            Triple(2.00f, 2.44f, 0.28f)
        )
        buildings.forEach { (g0, g1, h) ->
            val a = projection.project(0f, g0, zb)
            val b = projection.project(0f, g1, zb)
            val c = projection.project(0f, g1, zb + h)
            val d = projection.project(0f, g0, zb + h)
            skyline.moveTo(a.x, a.y)
            skyline.lineTo(b.x, b.y)
            skyline.lineTo(c.x, c.y)
            skyline.lineTo(d.x, d.y)
            skyline.close()
        }
        // Minaret shaft with a pointed cap
        val m0 = projection.project(0f, 1.27f, zb)
        val m1 = projection.project(0f, 1.34f, zb)
        val m2 = projection.project(0f, 1.34f, zb + 0.50f)
        val m3 = projection.project(0f, 1.27f, zb + 0.50f)
        val mTip = projection.project(0f, 1.305f, zb + 0.62f)
        skyline.moveTo(m0.x, m0.y)
        skyline.lineTo(m1.x, m1.y)
        skyline.lineTo(m2.x, m2.y)
        skyline.lineTo(mTip.x, mTip.y)
        skyline.lineTo(m3.x, m3.y)
        skyline.close()
        drawPath(skyline, city)

        // Lit windows in the buildings after dark
        if (nf > 0.25f) {
            val lit = Color(0xFFFDE68A).copy(alpha = ((nf - 0.25f) / 0.75f).coerceIn(0f, 1f) * 0.85f)
            buildings.forEachIndexed { i, (g0, g1, h) ->
                drawCircle(lit, 1.2f, projection.project(0f, g0 + (g1 - g0) * 0.30f, zb + h * 0.35f))
                if (i % 2 == 0) {
                    drawCircle(lit, 1.2f, projection.project(0f, g0 + (g1 - g0) * 0.70f, zb + h * 0.65f))
                }
            }
        }
    }

    // Diagonal glass shine
    val shineTop = projection.project(0f, WIN_START_GY + 0.32f, WIN_Z_TOP - 0.08f)
    val shineMid = projection.project(0f, WIN_START_GY + 0.68f, WIN_Z_TOP - 0.08f)
    val shineBot1 = projection.project(0f, WIN_START_GY + 0.14f, WIN_Z_BOTTOM + 0.08f)
    val shineBot2 = projection.project(0f, WIN_START_GY + 0.42f, WIN_Z_BOTTOM + 0.08f)
    drawPath(
        quadPath(shineTop, shineMid, shineBot2, shineBot1),
        Color.White.copy(alpha = (0.36f - nf * 0.22f).coerceAtLeast(0.05f))
    )

    // Mullions (vertical center + horizontal transom) and frame
    val midGy = (WIN_START_GY + WIN_END_GY) * 0.5f
    drawLine(
        WindowFrameDark,
        projection.project(0f, midGy, WIN_Z_BOTTOM),
        projection.project(0f, midGy, WIN_Z_TOP),
        strokeWidth = 3f
    )
    val mHorizZ = WIN_Z_BOTTOM + (WIN_Z_TOP - WIN_Z_BOTTOM) * 0.55f
    drawLine(
        WindowFrameDark,
        projection.project(0f, WIN_START_GY, mHorizZ),
        projection.project(0f, WIN_END_GY, mHorizZ),
        strokeWidth = 2.4f
    )
    drawPath(glass, WindowFrameDark, style = Stroke(width = 4.5f, join = StrokeJoin.Round))
    drawPath(glass, Color.White.copy(alpha = 0.14f), style = Stroke(width = 1.2f, join = StrokeJoin.Round))

    // Window sill ledge
    drawIsoBox(
        projection = projection,
        gx = 0f,
        gy = WIN_START_GY - 0.06f,
        w = 0.09f,
        d = (WIN_END_GY - WIN_START_GY) + 0.12f,
        zBottom = WIN_Z_BOTTOM - 0.06f,
        zTop = WIN_Z_BOTTOM + 0.02f,
        topColor = Color(0xFF94A3B8),
        leftColor = Color(0xFF64748B),
        rightColor = Color(0xFF475569),
        edgeColor = WindowFrameDark
    )
}

private fun DrawScope.drawWindowCurtains(
    projection: IsoProjection,
    palette: OfficeLightingPalette
) {
    if (projection.project(0f, WIN_START_GY, WIN_Z_BOTTOM).x <= 16f) return

    val zBottom = 0.40f
    val zTop = 2.44f
    val fabric = palette.sofaLeft
    val foldDark = palette.sofaRight.copy(alpha = 0.60f)
    val foldLight = palette.sofaBackTop.copy(alpha = 0.35f)

    val panels = listOf(
        (WIN_START_GY - 0.30f) to (WIN_START_GY + 0.02f),
        (WIN_END_GY - 0.02f) to (WIN_END_GY + 0.30f)
    )
    panels.forEach { (g0, g1) ->
        drawPath(leftWallQuad(projection, g0, g1, zBottom, zTop), fabric)
        for (k in 1..3) {
            val gy = g0 + (g1 - g0) * k / 4f
            drawLine(
                foldDark,
                projection.project(0f, gy, zBottom),
                projection.project(0f, gy, zTop),
                strokeWidth = 1.6f
            )
            drawLine(
                foldLight,
                projection.project(0f, gy + 0.012f, zBottom),
                projection.project(0f, gy + 0.012f, zTop),
                strokeWidth = 1.1f
            )
        }
        drawLine(
            palette.sofaRight,
            projection.project(0f, g0, zBottom),
            projection.project(0f, g1, zBottom),
            strokeWidth = 2.2f
        )
    }

    // Curtain rod with finials
    val rodA = projection.project(0f, WIN_START_GY - 0.36f, zTop + 0.03f)
    val rodB = projection.project(0f, WIN_END_GY + 0.36f, zTop + 0.03f)
    drawLine(Color(0xFF5A3718), rodA, rodB, strokeWidth = 3.2f, cap = StrokeCap.Round)
    drawCircle(Color(0xFFD4A24C), radius = 3.4f, center = rodA)
    drawCircle(Color(0xFFD4A24C), radius = 3.4f, center = rodB)
}

private fun DrawScope.drawWhiteboard(
    projection: IsoProjection,
    tileW: Float,
    tileH: Float,
    palette: OfficeLightingPalette
) {
    val x0 = 0.58f
    val x1 = 2.08f
    val zb = 0.96f
    val zt = 1.98f
    if (projection.project(x0, 0f, zb).x >= size.width - 12f) return

    fun bp(gx: Float, z: Float): Offset = projection.project(gx, 0f, z)

    val board = rightWallQuad(projection, x0, x1, zb, zt)
    drawPath(board, palette.boardSurface)

    clipPath(board) {
        val ink = Color(0xFF1D4ED8).copy(alpha = 0.85f)
        drawLine(ink, bp(0.74f, 1.86f), bp(1.52f, 1.86f), strokeWidth = 2.6f, cap = StrokeCap.Round)
        drawLine(ink.copy(alpha = 0.6f), bp(0.74f, 1.77f), bp(1.30f, 1.77f), strokeWidth = 1.8f, cap = StrokeCap.Round)
        drawLine(Color(0xFFDC2626).copy(alpha = 0.7f), bp(0.74f, 1.70f), bp(1.00f, 1.70f), strokeWidth = 2f, cap = StrokeCap.Round)

        // Sticky notes
        val noteColors = listOf(Color(0xFFFDE68A), Color(0xFFFBCFE8), Color(0xFFA7F3D0))
        noteColors.forEachIndexed { idx, col ->
            val nx0 = x0 + 0.18f + idx * 0.42f
            val nx1 = nx0 + 0.28f
            val nz0 = zb + 0.34f
            val nz1 = nz0 + 0.34f
            drawPath(quadPath(bp(nx0 + 0.015f, nz0 - 0.02f), bp(nx1 + 0.015f, nz0 - 0.02f), bp(nx1 + 0.015f, nz1 - 0.02f), bp(nx0 + 0.015f, nz1 - 0.02f)), Color.Black.copy(alpha = 0.10f))
            drawPath(quadPath(bp(nx0, nz0), bp(nx1, nz0), bp(nx1, nz1), bp(nx0, nz1)), col.copy(alpha = 0.92f))
            drawLine(Color(0xFF64748B).copy(alpha = 0.55f), bp(nx0 + 0.04f, nz1 - 0.12f), bp(nx1 - 0.05f, nz1 - 0.12f), strokeWidth = 1.2f)
            drawLine(Color(0xFF64748B).copy(alpha = 0.45f), bp(nx0 + 0.04f, nz1 - 0.19f), bp(nx1 - 0.10f, nz1 - 0.19f), strokeWidth = 1.2f)
            drawCircle(Color(0xFFDC2626), radius = 2.2f, center = bp((nx0 + nx1) * 0.5f, nz1 - 0.03f))
        }

        // Little bar chart (bottom left) and trend line (bottom right)
        val barCols = listOf(Color(0xFF0F766E), Color(0xFFF59E0B), Color(0xFF0F766E), Color(0xFF6366F1))
        val barHeights = listOf(0.10f, 0.16f, 0.13f, 0.20f)
        barCols.forEachIndexed { i, c ->
            val bx = 0.74f + i * 0.14f
            drawPath(
                quadPath(bp(bx, 1.03f), bp(bx + 0.09f, 1.03f), bp(bx + 0.09f, 1.03f + barHeights[i]), bp(bx, 1.03f + barHeights[i])),
                c.copy(alpha = 0.85f)
            )
        }
        val trend = listOf(1.45f to 1.06f, 1.62f to 1.16f, 1.78f to 1.10f, 1.96f to 1.24f)
        for (i in 0 until trend.size - 1) {
            drawLine(
                Color(0xFF16A34A).copy(alpha = 0.85f),
                bp(trend[i].first, trend[i].second),
                bp(trend[i + 1].first, trend[i + 1].second),
                strokeWidth = 2.2f,
                cap = StrokeCap.Round
            )
        }
        // Soft sheen across the board
        drawPath(
            quadPath(bp(x0, zt), bp(x0 + 0.55f, zt), bp(x0 + 0.20f, zb), bp(x0, zb)),
            Color.White.copy(alpha = 0.16f)
        )
    }
    // Dim the board at night, then frame it
    if (palette.nightFactor > 0.02f) {
        drawPath(board, Color(0xFF0B1226).copy(alpha = 0.28f * palette.nightFactor))
    }
    drawPath(board, BoardFrame, style = Stroke(width = 3.8f, join = StrokeJoin.Round))

    // Marker tray under board
    drawIsoBox(
        projection = projection,
        gx = x0 + 0.10f,
        gy = 0f,
        w = (x1 - x0) - 0.20f,
        d = 0.08f,
        zBottom = zb - 0.05f,
        zTop = zb,
        topColor = Color(0xFF94A3B8),
        leftColor = Color(0xFF64748B),
        rightColor = Color(0xFF475569),
        edgeColor = BoardFrame
    )
    // Markers resting in the tray
    val markerCols = listOf(Color(0xFF1D4ED8), Color(0xFFDC2626), Color(0xFF16A34A))
    markerCols.forEachIndexed { i, c ->
        drawLine(
            c,
            projection.project(x0 + 0.30f + i * 0.10f, 0.02f, zb + 0.005f),
            projection.project(x0 + 0.37f + i * 0.10f, 0.05f, zb + 0.005f),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }
}

/** Wall clock lying flush on the right wall. It shows the real Cairo time with a ticking second hand. */
private fun DrawScope.drawWallClock(
    projection: IsoProjection,
    palette: OfficeLightingPalette
) {
    val cx = 2.55f
    val cz = 1.66f
    val r = 0.23f
    val center = projection.project(cx, 0f, cz)
    if (center.x >= size.width - 12f) return

    fun ring(rad: Float): Path {
        val path = Path()
        for (i in 0 until 32) {
            val a = i * TWO_PI / 32f
            val p = projection.project(cx + rad * sin(a), 0f, cz + rad * cos(a))
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        path.close()
        return path
    }

    drawPath(ring(r + 0.035f), Color(0xFF334155))
    drawPath(ring(r), palette.clockFace)
    drawPath(ring(r + 0.035f), Color(0xFF1E293B), style = Stroke(width = 1.4f))

    for (i in 0 until 12) {
        val a = i * 30f * DEG_TO_RAD
        val major = i % 3 == 0
        val inner = if (major) 0.70f else 0.82f
        drawLine(
            color = Color(0xFF334155),
            start = projection.project(cx + r * inner * sin(a), 0f, cz + r * inner * cos(a)),
            end = projection.project(cx + r * 0.93f * sin(a), 0f, cz + r * 0.93f * cos(a)),
            strokeWidth = if (major) 2.2f else 1.2f
        )
    }

    val nowMs = System.currentTimeMillis()
    val minuteOfDay = EgyptOfficeLighting.currentCairoMinuteOfDay(nowMs)
    val seconds = (nowMs % 60000L) / 1000f
    fun hand(angleDeg: Float, length: Float): Offset {
        val a = angleDeg * DEG_TO_RAD
        return projection.project(cx + r * length * sin(a), 0f, cz + r * length * cos(a))
    }
    val hourAngle = (minuteOfDay % 720f) * 0.5f
    val minuteAngle = (minuteOfDay % 60f) * 6f + seconds * 0.1f
    drawLine(Color(0xFF1E293B), center, hand(hourAngle, 0.50f), strokeWidth = 3.2f, cap = StrokeCap.Round)
    drawLine(Color(0xFF1E293B), center, hand(minuteAngle, 0.78f), strokeWidth = 2.2f, cap = StrokeCap.Round)
    drawLine(Color(0xFFDC2626), center, hand(seconds * 6f, 0.84f), strokeWidth = 1.2f, cap = StrokeCap.Round)
    drawCircle(Color(0xFFDC2626), radius = 2.2f, center = center)
}

private fun DrawScope.drawWallShelf(
    projection: IsoProjection,
    tileW: Float,
    tileH: Float,
    palette: OfficeLightingPalette
) {
    val x0 = 3.05f
    val len = 1.30f
    val shelfZ = 1.32f
    if (projection.project(x0 + len, 0f, shelfZ).x >= size.width - 8f) return

    val plankTop = shelfZ + 0.045f
    drawIsoBox(
        projection, x0, 0f, len, 0.22f, shelfZ, plankTop,
        Color(0xFFB07A44), Color(0xFF8C5E31), Color(0xFF6B4423), DeskEdge
    )
    // Brackets
    drawIsoBox(
        projection, x0 + 0.12f, 0f, 0.05f, 0.16f, shelfZ - 0.12f, shelfZ,
        Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A)
    )
    drawIsoBox(
        projection, x0 + len - 0.17f, 0f, 0.05f, 0.16f, shelfZ - 0.12f, shelfZ,
        Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A)
    )

    // Row of books
    val bookColors = listOf(
        Color(0xFFB45309),
        Color(0xFF1D4ED8),
        Color(0xFF047857),
        Color(0xFF9333EA),
        Color(0xFFBE123C)
    )
    val bookHeights = listOf(0.26f, 0.22f, 0.30f, 0.24f, 0.28f)
    var bx = x0 + 0.08f
    bookColors.forEachIndexed { i, c ->
        val bw = 0.075f
        drawIsoBox(
            projection, bx, 0.03f, bw, 0.15f, plankTop, plankTop + bookHeights[i],
            lerp(c, Color.White, 0.25f), c, lerp(c, Color.Black, 0.35f), lerp(c, Color.Black, 0.6f)
        )
        bx += bw + 0.012f
    }
    // A leaning book and a small plant on the right of the shelf
    drawIsoBox(
        projection, bx + 0.04f, 0.03f, 0.20f, 0.15f, plankTop, plankTop + 0.045f,
        Color(0xFFFDE68A), Color(0xFFD9B66A), Color(0xFFA6823C), Color(0xFF6B4423)
    )
    drawPottedPlant(
        projection = projection,
        gx = x0 + len - 0.40f,
        gy = 0.04f,
        tileW = tileW,
        tileH = tileH,
        palette = palette,
        scale = 0.55f,
        baseZ = plankTop
    )
}

private fun DrawScope.drawWallArt(
    projection: IsoProjection,
    tileW: Float,
    palette: OfficeLightingPalette
) {
    val g0 = 3.15f
    val g1 = 3.95f
    val z0 = 1.22f
    val z1 = 2.02f
    if (projection.project(0f, g0, z0).x <= 16f) return

    fun ap(gy: Float, z: Float): Offset = projection.project(0f, gy, z)

    drawPath(leftWallQuad(projection, g0 - 0.06f, g1 + 0.06f, z0 - 0.06f, z1 + 0.06f), Color(0xFF6B4423))
    val art = leftWallQuad(projection, g0, g1, z0, z1)
    drawPath(
        art,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFF8DDA8), Color(0xFFE9A15B)),
            startY = ap(g0, z1).y,
            endY = ap(g1, z0).y
        )
    )
    clipPath(art) {
        // Setting sun over two pyramids and dunes
        drawCircle(
            color = Color(0xFFFFF1C2),
            radius = tileW * 0.05f,
            center = ap(g0 + 0.58f, z0 + 0.52f)
        )
        val pyr = Path()
        val tris = listOf(
            Triple(g0 + 0.04f, g0 + 0.50f, 0.36f),
            Triple(g0 + 0.36f, g0 + 0.70f, 0.24f)
        )
        tris.forEach { (a0, a1, h) ->
            val pa = ap(a0, z0 + 0.12f)
            val pb = ap(a1, z0 + 0.12f)
            val pc = ap((a0 + a1) * 0.5f, z0 + 0.12f + h)
            pyr.moveTo(pa.x, pa.y)
            pyr.lineTo(pc.x, pc.y)
            pyr.lineTo(pb.x, pb.y)
            pyr.close()
        }
        drawPath(pyr, Color(0xFFB8793F))
        // Shaded face of the first pyramid
        val s0 = ap((g0 + 0.04f + g0 + 0.50f) * 0.5f, z0 + 0.12f)
        val s1 = ap(g0 + 0.50f, z0 + 0.12f)
        val s2 = ap((g0 + 0.04f + g0 + 0.50f) * 0.5f, z0 + 0.12f + 0.36f)
        drawPath(quadPath(s0, s1, s2, s2), Color(0xFF8E5A2E))
        drawPath(
            quadPath(ap(g0, z0), ap(g1, z0), ap(g1, z0 + 0.16f), ap(g0, z0 + 0.16f)),
            Color(0xFFD9A860)
        )
    }
    if (palette.nightFactor > 0.02f) {
        drawPath(art, Color(0xFF0B1226).copy(alpha = 0.30f * palette.nightFactor))
    }
    drawPath(art, Color(0xFF3F2A14), style = Stroke(width = 1.6f, join = StrokeJoin.Round))
}

private fun DrawScope.drawSconces(
    projection: IsoProjection,
    tileW: Float,
    palette: OfficeLightingPalette
) {
    val lit = max(palette.nightFactor, palette.duskGlowFactor * 0.45f)
    val glowColor = Color(0xFFFDE68A)

    val leftPt = projection.project(0f, 2.75f, 1.90f)
    if (leftPt.x > 16f) {
        drawIsoBox(
            projection, 0f, 2.69f, 0.10f, 0.12f, 1.84f, 1.98f,
            Color(0xFFE5C07B), Color(0xFFB8913F), Color(0xFF8A6A2C), Color(0xFF5A3718)
        )
        if (lit > 0.05f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.30f * lit), glowColor.copy(alpha = 0f)),
                    center = leftPt,
                    radius = tileW * 0.80f
                ),
                radius = tileW * 0.80f,
                center = leftPt
            )
        }
    }

    val rightPt = projection.project(3.05f, 0f, 1.95f)
    if (rightPt.x < size.width - 16f) {
        drawIsoBox(
            projection, 2.99f, 0f, 0.12f, 0.10f, 1.88f, 2.02f,
            Color(0xFFE5C07B), Color(0xFFB8913F), Color(0xFF8A6A2C), Color(0xFF5A3718)
        )
        if (lit > 0.05f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor.copy(alpha = 0.30f * lit), glowColor.copy(alpha = 0f)),
                    center = rightPt,
                    radius = tileW * 0.80f
                ),
                radius = tileW * 0.80f,
                center = rightPt
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Workstations
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawWorkstation(
    projection: IsoProjection,
    node: IsoDeskNode,
    phase: Float,
    tileW: Float,
    tileH: Float,
    palette: OfficeLightingPalette,
    automationTrackIds: Set<String> = emptySet()
) {
    val f = IsoDeskFrame(node.gridX, node.gridY, node.facingLeftWall)
    val idx = node.employee.colorIndex
    val shirtColor = shirtColorFor(idx)
    val hairColor = hairColorFor(idx)
    val hairStyle = hairStyleFor(idx)
    val pantsColor = pantsColorFor(idx)
    val typingWave = sin(phase * TWO_PI * 6f)
    val topZ = IsoDeskSpec.TOP_Z
    val slabZ = IsoDeskSpec.SLAB_BOTTOM_Z
    val lampLit = max(palette.nightFactor, palette.duskGlowFactor * 0.55f)

    fun pt(d: Float, w: Float, z: Float): Offset = f.pt(projection, d, w, z)
    fun box(
        d0: Float, w0: Float, dS: Float, wS: Float, z0: Float, z1: Float,
        top: Color, l: Color, r: Color, edge: Color
    ) {
        drawFrameBox(projection, f, d0, w0, dS, wS, z0, z1, top, l, r, edge)
    }

    // 1. Soft floor shadow of the desk (light comes in through the window on the left wall)
    drawIsoShadow(
        projection,
        f.wx(0f, 0f) + 0.14f, f.wy(0f, 0f) + 0.05f,
        f.sx(0.90f, 1.44f), f.sy(0.90f, 1.44f),
        palette.softFloorShadow.copy(alpha = palette.softFloorShadow.alpha * 0.55f)
    )
    drawIsoShadow(
        projection,
        f.wx(0f, 0f) + 0.06f, f.wy(0f, 0f) + 0.02f,
        f.sx(0.82f, 1.36f), f.sy(0.82f, 1.36f),
        palette.softFloorShadow
    )

    // 2. Desk legs
    val legSize = 0.05f
    for (dd in floatArrayOf(0.03f, 0.72f)) {
        for (ww in floatArrayOf(0.03f, 1.26f)) {
            box(
                dd, ww, legSize, legSize, 0f, slabZ,
                Color(0xFF475569), DeskLegDark, Color(0xFF1A2330), Color(0xFF0F172A)
            )
        }
    }

    // 3. Under-desk drawer cabinet with three drawer fronts and handles
    box(
        0.09f, 0.08f, 0.52f, 0.36f, 0.04f, slabZ,
        palette.drawerTop, palette.drawerLeft, palette.drawerRight, DeskEdge
    )
    val drawerH = (slabZ - 0.04f) / 3f
    for (k in 0 until 3) {
        val zLow = 0.04f + k * drawerH
        val zMid = zLow + drawerH * 0.5f
        if (k > 0) {
            drawLine(
                DeskEdge.copy(alpha = 0.85f),
                pt(0.612f, 0.09f, zLow),
                pt(0.612f, 0.43f, zLow),
                strokeWidth = 1.2f
            )
        }
        drawLine(
            Color(0xFFE2C48F),
            pt(0.614f, 0.21f, zMid),
            pt(0.614f, 0.31f, zMid),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
    }

    // 4. Chair base, wheels and seat, then the employee's legs, BEFORE the desktop so knees tuck under it
    drawEmployeeChairBase(projection, f, tileW, tileH, palette)
    drawSeatedLegs(projection, f, pantsColor, tileW)

    // 5. Desktop slab with lit top and shaded sides
    box(
        0f, 0f, IsoDeskSpec.DEPTH, IsoDeskSpec.WIDTH, slabZ, topZ,
        palette.deskTop, palette.deskLeft, palette.deskRight, DeskEdge
    )
    // Wood grain
    val grainLight = palette.deskHighlight.copy(alpha = 0.22f)
    val grainDark = palette.deskLeft.copy(alpha = 0.20f)
    for (k in 1..4) {
        val dd = 0.14f * k + 0.04f
        drawLine(
            if (k % 2 == 0) grainLight else grainDark,
            pt(dd, 0.05f, topZ + 0.001f),
            pt(dd, 1.29f, topZ + 0.001f),
            strokeWidth = 1.1f
        )
    }
    // Bevel highlights on the two near edges of the top
    drawLine(
        palette.deskHighlight,
        pt(IsoDeskSpec.DEPTH, 0f, topZ),
        pt(IsoDeskSpec.DEPTH, IsoDeskSpec.WIDTH, topZ),
        strokeWidth = 1.8f
    )
    drawLine(
        palette.deskHighlight,
        pt(0f, IsoDeskSpec.WIDTH, topZ),
        pt(IsoDeskSpec.DEPTH, IsoDeskSpec.WIDTH, topZ),
        strokeWidth = 1.8f
    )

    // 6. Desk mat
    val mat = quadPath(
        pt(0.28f, 0.34f, topZ + 0.004f),
        pt(0.64f, 0.34f, topZ + 0.004f),
        pt(0.64f, 1.06f, topZ + 0.004f),
        pt(0.28f, 1.06f, topZ + 0.004f)
    )
    drawPath(mat, DeskMatColor)
    drawPath(mat, Color.White.copy(alpha = 0.08f), style = Stroke(width = 1f))

    // Monitor glow spilling onto the desk (breathes with typing)
    val glowCenter = pt(0.42f, 0.66f, topZ + 0.01f)
    val baseGlow = 0.16f + palette.nightFactor * 0.20f
    val glowAlpha = baseGlow + 0.06f * (0.5f + 0.5f * typingWave)
    val glowRadius = tileW * (0.26f + palette.nightFactor * 0.09f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(MonitorGlowTint.copy(alpha = glowAlpha), MonitorGlowTint.copy(alpha = 0f)),
            center = glowCenter,
            radius = glowRadius
        ),
        radius = glowRadius,
        center = glowCenter
    )

    // 7. Keyboard (with key rows), mouse
    box(
        0.35f, 0.44f, 0.14f, 0.42f, topZ, topZ + 0.03f,
        Color(0xFF334155), KeyboardColor, Color(0xFF0F172A), Color(0xFF0F172A)
    )
    for (row in 0 until 2) {
        val dd = 0.395f + row * 0.05f
        drawLine(
            Color(0xFF64748B).copy(alpha = 0.55f),
            pt(dd, 0.47f, topZ + 0.031f),
            pt(dd, 0.83f, topZ + 0.031f),
            strokeWidth = 1f
        )
    }
    box(
        0.39f, 0.92f, 0.10f, 0.08f, topZ, topZ + 0.03f,
        Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A)
    )

    // 8. Coffee mug with steam
    box(
        0.42f, 0.15f, 0.08f, 0.08f, topZ, topZ + 0.09f,
        Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8)
    )
    val mugTop = pt(0.46f, 0.19f, topZ + 0.09f)
    drawOval(
        color = Color(0xFF4B2E1A),
        topLeft = Offset(mugTop.x - tileW * 0.030f, mugTop.y - tileW * 0.013f),
        size = Size(tileW * 0.060f, tileW * 0.026f)
    )
    drawSteam(mugTop, tileW, phase, 0.10f * idx, 1f)

    // 9. Notebook with a pen, stack of papers, small desk plant
    box(
        0.54f, 0.08f, 0.20f, 0.16f, topZ, topZ + 0.022f,
        Color(0xFFFDF4DC), Color(0xFFE7D8B4), Color(0xFFD4C294), Color(0xFF8B7B58)
    )
    drawLine(
        Color(0xFF1D4ED8),
        pt(0.57f, 0.13f, topZ + 0.024f),
        pt(0.69f, 0.19f, topZ + 0.024f),
        strokeWidth = 1.6f,
        cap = StrokeCap.Round
    )
    box(
        0.50f, 1.12f, 0.22f, 0.17f, topZ, topZ + 0.026f,
        Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8)
    )
    box(
        0.52f, 1.14f, 0.16f, 0.13f, topZ + 0.026f, topZ + 0.040f,
        Color(0xFFFEF9C3), Color(0xFFFDE68A), Color(0xFFE7C65A), Color(0xFF94A3B8)
    )
    box(
        0.09f, 0.13f, 0.10f, 0.10f, topZ, topZ + 0.07f,
        Color(0xFFC2570C), PlantPotLeft, PlantPotRight, Color(0xFF451A03)
    )
    val deskPlantBase = pt(0.14f, 0.18f, topZ + 0.07f)
    drawLeaf(deskPlantBase, Offset(deskPlantBase.x - tileW * 0.045f, deskPlantBase.y - tileW * 0.070f), tileW * 0.020f, PlantLeafDark)
    drawLeaf(deskPlantBase, Offset(deskPlantBase.x + tileW * 0.045f, deskPlantBase.y - tileW * 0.066f), tileW * 0.020f, PlantLeafDark)
    drawLeaf(deskPlantBase, Offset(deskPlantBase.x, deskPlantBase.y - tileW * 0.085f), tileW * 0.022f, PlantLeafLight)

    // 10. Desk lamp (glows warmly in the evening)
    box(
        0.08f, 1.20f, 0.12f, 0.12f, topZ, topZ + 0.02f,
        Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A)
    )
    val lampBase = pt(0.14f, 1.26f, topZ + 0.02f)
    val lampElbow = pt(0.20f, 1.22f, topZ + 0.26f)
    val lampHead = pt(0.34f, 1.14f, topZ + 0.34f)
    val lampStroke = (tileW * 0.016f).coerceAtLeast(1.8f)
    drawLine(Color(0xFF94A3B8), lampBase, lampElbow, strokeWidth = lampStroke, cap = StrokeCap.Round)
    drawLine(Color(0xFF94A3B8), lampElbow, lampHead, strokeWidth = lampStroke, cap = StrokeCap.Round)
    drawCircle(Color(0xFFE2E8F0), radius = lampStroke * 1.8f, center = lampHead)
    drawCircle(
        Color(0xFFFDE68A).copy(alpha = 0.55f + 0.45f * lampLit),
        radius = lampStroke * 1.0f,
        center = lampHead
    )
    if (lampLit > 0.05f) {
        val pool = pt(0.40f, 1.06f, topZ)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFBBF24).copy(alpha = 0.28f * lampLit),
                    Color(0xFFFBBF24).copy(alpha = 0f)
                ),
                center = pool,
                radius = tileW * 0.42f
            ),
            radius = tileW * 0.42f,
            center = pool
        )
    }

    // 11. Monitor (24-inch widescreen: bottom bezel at +0.11m, top at +0.44m, clearly below the seated head)
    val monBottom = topZ + 0.11f
    val monTop = topZ + 0.44f
    box(
        0.08f, 0.52f, 0.16f, 0.28f, topZ, topZ + 0.035f,
        Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A)
    )
    box(
        0.11f, 0.63f, 0.06f, 0.07f, topZ + 0.035f, monBottom + 0.03f,
        Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A)
    )
    box(
        0.12f, 0.38f, 0.06f, 0.56f, monBottom, monTop,
        MonitorCasingTop, MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0B1120)
    )
    val sBottom = monBottom + 0.035f
    val sTop = monTop - 0.03f
    val s0 = pt(0.182f, 0.41f, sBottom)
    val s1 = pt(0.182f, 0.91f, sBottom)
    val s2 = pt(0.182f, 0.91f, sTop)
    val s3 = pt(0.182f, 0.41f, sTop)
    drawPath(
        quadPath(s0, s1, s2, s3),
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF1A4272), Color(0xFF0B1B33)),
            start = s3,
            end = s1
        )
    )
    // Title bar, animated code lines and a blinking cursor
    drawLine(
        Color.White.copy(alpha = 0.14f),
        pt(0.184f, 0.41f, sTop - 0.022f),
        pt(0.184f, 0.91f, sTop - 0.022f),
        strokeWidth = 1.2f
    )
    val codeColors = listOf(
        Color(0xFF67E8F9), Color(0xFF86EFAC), Color(0xFFFCD34D), Color(0xFFC4B5FD), Color(0xFFF9A8D4)
    )
    val codeLen = floatArrayOf(0.30f, 0.38f, 0.22f, 0.34f, 0.16f)
    val codeIndent = floatArrayOf(0f, 0.04f, 0.08f, 0.04f, 0f)
    var lastLineEnd = pt(0.184f, 0.45f, sTop - 0.045f)
    for (i in 0 until 5) {
        val z = sTop - 0.045f - i * 0.045f
        val len = codeLen[i] * (1f + 0.10f * sin(phase * TWO_PI * 2f + i * 1.3f))
        val startW = 0.45f + codeIndent[i]
        val endW = min(startW + len, 0.88f)
        drawLine(
            codeColors[i].copy(alpha = 0.92f),
            pt(0.184f, startW, z),
            pt(0.184f, endW, z),
            strokeWidth = 1.5f,
            cap = StrokeCap.Round
        )
        lastLineEnd = pt(0.184f, min(endW + 0.025f, 0.89f), z)
    }
    if (sin(phase * TWO_PI * 3f) > 0f) {
        drawLine(
            Color.White.copy(alpha = 0.9f),
            Offset(lastLineEnd.x, lastLineEnd.y - 2.2f),
            Offset(lastLineEnd.x, lastLineEnd.y + 2.2f),
            strokeWidth = 1.4f
        )
    }
    // Screen glare
    drawPath(
        quadPath(
            pt(0.184f, 0.41f, sTop),
            pt(0.184f, 0.62f, sTop),
            pt(0.184f, 0.50f, sBottom),
            pt(0.184f, 0.41f, sBottom)
        ),
        Color.White.copy(alpha = 0.06f)
    )

    // 11b. Desk load: paperwork on the desk grows with the number of open tasks
    val deskLoad = node.employee.openTasks.size.coerceAtMost(9)
    if (deskLoad > 0) {
        val baseZ = topZ + 0.004f
        for (i in 0 until deskLoad) {
            val pile = i / 5
            val layer = i % 5
            box(
                0.56f + pile * 0.22f + layer * 0.006f, 0.94f + layer * 0.009f, 0.20f, 0.22f,
                baseZ + layer * 0.009f, baseZ + layer * 0.009f + 0.010f,
                Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8)
            )
        }
    }

    // 11c. Automation marker: a small console on the desk of the track that owns an automation task
    if (automationTrackIds.contains(node.employee.track.id)) {
        val markerBase = topZ + 0.004f
        box(
            0.30f, 0.96f, 0.14f, 0.16f,
            markerBase, markerBase + 0.030f,
            Color(0xFF00A884), Color(0xFF007A63), Color(0xFF00A884), Color(0xFF00574A)
        )
        box(
            0.315f, 0.975f, 0.11f, 0.13f,
            markerBase + 0.030f, markerBase + 0.036f,
            Color(0xFFE7FFFB), Color(0xFFB9F5EA), Color(0xFFE7FFFB), Color(0xFF8FE7D8)
        )
    }

    // 12. Employee upper body (arms on keyboard, head) and chair backrest
    drawEmployeeUpperBodyAndChairBack(
        projection = projection,
        f = f,
        shirtColor = shirtColor,
        hairColor = hairColor,
        hairStyle = hairStyle,
        typingWave = typingWave,
        tileW = tileW,
        palette = palette
    )
}

private fun DrawScope.drawEmployeeChairBase(
    projection: IsoProjection,
    f: IsoDeskFrame,
    tileW: Float,
    tileH: Float,
    palette: OfficeLightingPalette
) {
    val chairGx = f.wx(IsoDeskSpec.CHAIR_DEPTH, IsoDeskSpec.CHAIR_WIDTH)
    val chairGy = f.wy(IsoDeskSpec.CHAIR_DEPTH, IsoDeskSpec.CHAIR_WIDTH)
    val seatZ = IsoDeskSpec.CHAIR_SEAT_Z

    // Soft two-layer shadow under the chair
    val shadowCenter = projection.project(chairGx + 0.05f, chairGy + 0.05f, 0f)
    drawOval(
        color = palette.characterShadow.copy(alpha = palette.characterShadow.alpha * 0.55f),
        topLeft = Offset(shadowCenter.x - tileW * 0.30f, shadowCenter.y - tileH * 0.30f),
        size = Size(tileW * 0.60f, tileH * 0.60f)
    )
    drawOval(
        color = palette.characterShadow,
        topLeft = Offset(shadowCenter.x - tileW * 0.22f, shadowCenter.y - tileH * 0.22f),
        size = Size(tileW * 0.44f, tileH * 0.44f)
    )

    // Five-star base with castors
    val baseCenter = projection.project(chairGx, chairGy, 0.03f)
    val legOffsets = listOf(
        -0.17f to -0.11f,
        0.17f to -0.11f,
        -0.15f to 0.14f,
        0.15f to 0.14f,
        0f to 0.19f
    )
    legOffsets.forEach { (ox, oy) ->
        val wheelPt = projection.project(chairGx + ox, chairGy + oy, 0f)
        drawLine(
            Color(0xFF1E293B), baseCenter, wheelPt,
            strokeWidth = (tileW * 0.02f).coerceAtLeast(2f), cap = StrokeCap.Round
        )
        drawCircle(Color(0xFF0F172A), radius = (tileW * 0.016f).coerceAtLeast(1.8f), center = wheelPt)
    }
    val stemTop = projection.project(chairGx, chairGy, seatZ - 0.04f)
    drawLine(Color(0xFF475569), baseCenter, stemTop, strokeWidth = (tileW * 0.03f).coerceAtLeast(2.8f))

    drawIsoBox(
        projection = projection,
        gx = chairGx - 0.20f,
        gy = chairGy - 0.20f,
        w = 0.40f,
        d = 0.40f,
        zBottom = seatZ - 0.06f,
        zTop = seatZ,
        topColor = ChairSeatTop,
        leftColor = ChairSeatLeft,
        rightColor = ChairSeatRight,
        edgeColor = Color(0xFF0F172A)
    )
}

/** Legs extend forward toward the desk (drawn before the desktop so the knees tuck under it). */
private fun DrawScope.drawSeatedLegs(
    projection: IsoProjection,
    f: IsoDeskFrame,
    pantsColor: Color,
    tileW: Float
) {
    val cd = IsoDeskSpec.CHAIR_DEPTH
    val cw = IsoDeskSpec.CHAIR_WIDTH
    val seatZ = IsoDeskSpec.CHAIR_SEAT_Z
    val legStroke = (tileW * 0.056f).coerceAtLeast(4f)
    val legOutline = lerp(pantsColor, Color.Black, 0.45f)
    for (side in floatArrayOf(-1f, 1f)) {
        val hip = f.pt(projection, cd - 0.06f, cw + 0.10f * side, seatZ + 0.04f)
        val knee = f.pt(projection, cd - 0.30f, cw + 0.09f * side, seatZ + 0.02f)
        val foot = f.pt(projection, cd - 0.32f, cw + 0.09f * side, 0.04f)
        drawLine(legOutline, hip, knee, strokeWidth = legStroke + 1.6f, cap = StrokeCap.Round)
        drawLine(legOutline, knee, foot, strokeWidth = legStroke * 0.9f + 1.6f, cap = StrokeCap.Round)
        drawLine(pantsColor, hip, knee, strokeWidth = legStroke, cap = StrokeCap.Round)
        drawLine(pantsColor, knee, foot, strokeWidth = legStroke * 0.9f, cap = StrokeCap.Round)
        drawCircle(ShoeDark, radius = legStroke * 0.55f, center = foot)
        drawCircle(
            Color.White.copy(alpha = 0.22f),
            radius = legStroke * 0.16f,
            center = Offset(foot.x - legStroke * 0.14f, foot.y - legStroke * 0.16f)
        )
    }
}

private fun DrawScope.drawEmployeeUpperBodyAndChairBack(
    projection: IsoProjection,
    f: IsoDeskFrame,
    shirtColor: Color,
    hairColor: Color,
    hairStyle: Int,
    typingWave: Float,
    tileW: Float,
    palette: OfficeLightingPalette
) {
    val cd = IsoDeskSpec.CHAIR_DEPTH
    val cw = IsoDeskSpec.CHAIR_WIDTH
    val seatZ = IsoDeskSpec.CHAIR_SEAT_Z
    val topZ = IsoDeskSpec.TOP_Z

    // Chair-relative point: dOff along the depth axis, wOff along the width axis
    fun cp(dOff: Float, wOff: Float, z: Float): Offset = f.pt(projection, cd + dOff, cw + wOff, z)

    val shoulderZ = seatZ + 0.58f
    val pelvisZ = seatZ + 0.04f
    val armStroke = (tileW * 0.046f).coerceAtLeast(3.5f)
    val armDark = lerp(shirtColor, Color.Black, 0.30f)
    val handBobFar = 0.02f * typingWave
    val handBobNear = -0.02f * typingWave

    val shoulderCenter = cp(-0.03f, 0f, shoulderZ)
    val pelvisCenter = cp(0.01f, 0.01f, pelvisZ)

    val shFar = cp(-0.04f, -0.15f, shoulderZ - 0.03f)
    val elbowFar = cp(-0.19f, -0.19f, seatZ + 0.30f)
    val handFar = f.pt(projection, 0.44f, 0.52f, topZ + 0.04f + handBobFar)
    val shNear = cp(-0.01f, 0.15f, shoulderZ - 0.03f)
    val elbowNear = cp(-0.17f, 0.19f, seatZ + 0.30f)
    val handNear = f.pt(projection, 0.44f, 0.78f, topZ + 0.04f + handBobNear)

    fun arm(a: Offset, b: Offset, c: Offset) {
        drawLine(armDark, a, b, strokeWidth = armStroke + 2f, cap = StrokeCap.Round)
        drawLine(armDark, b, c, strokeWidth = armStroke * 0.9f + 2f, cap = StrokeCap.Round)
        drawLine(shirtColor, a, b, strokeWidth = armStroke, cap = StrokeCap.Round)
        drawLine(shirtColor, b, c, strokeWidth = armStroke * 0.9f, cap = StrokeCap.Round)
        drawCircle(SkinTone, radius = armStroke * 0.52f, center = c)
    }

    // Far arm is drawn behind the torso
    arm(shFar, elbowFar, handFar)

    // Sculpted torso (tall enough above the desk, slim shoulder-to-hip profile)
    val torsoW = tileW * 0.145f
    val torsoTopY = shoulderCenter.y - tileW * 0.02f
    val torsoBotY = pelvisCenter.y + tileW * 0.02f
    val torsoPath = Path().apply {
        moveTo(shoulderCenter.x - torsoW * 0.52f, torsoTopY + torsoW * 0.25f)
        quadraticTo(
            shoulderCenter.x, torsoTopY - torsoW * 0.18f,
            shoulderCenter.x + torsoW * 0.52f, torsoTopY + torsoW * 0.25f
        )
        lineTo(pelvisCenter.x + torsoW * 0.40f, torsoBotY)
        quadraticTo(
            pelvisCenter.x, torsoBotY + torsoW * 0.16f,
            pelvisCenter.x - torsoW * 0.40f, torsoBotY
        )
        close()
    }
    drawPath(torsoPath, shirtColor)
    val shadePath = Path().apply {
        moveTo(shoulderCenter.x + torsoW * 0.04f, torsoTopY)
        lineTo(shoulderCenter.x + torsoW * 0.50f, torsoTopY + torsoW * 0.25f)
        lineTo(pelvisCenter.x + torsoW * 0.38f, torsoBotY)
        lineTo(pelvisCenter.x + torsoW * 0.04f, torsoBotY + torsoW * 0.05f)
        close()
    }
    drawPath(shadePath, Color.Black.copy(alpha = 0.14f))
    drawPath(torsoPath, armDark.copy(alpha = 0.65f), style = Stroke(width = 1.3f, join = StrokeJoin.Round))
    // Collar band and shoulder highlight
    drawOval(
        color = lerp(shirtColor, Color.White, 0.30f),
        topLeft = Offset(shoulderCenter.x - torsoW * 0.20f, torsoTopY + torsoW * 0.02f),
        size = Size(torsoW * 0.40f, torsoW * 0.20f)
    )
    drawLine(
        color = Color.White.copy(alpha = 0.16f),
        start = Offset(shoulderCenter.x - torsoW * 0.44f, torsoTopY + torsoW * 0.27f),
        end = Offset(shoulderCenter.x - torsoW * 0.10f, torsoTopY + torsoW * 0.10f),
        strokeWidth = 1.6f,
        cap = StrokeCap.Round
    )

    // Near arm reaching neatly to the keyboard
    arm(shNear, elbowNear, handNear)

    // Neck & head (head top ~1.40m, clearly taller than the monitor at 1.17m)
    val headCenter = cp(-0.06f, 0f, seatZ + 0.80f)
    val headRadius = tileW * 0.068f
    drawLine(
        color = SkinShade,
        start = Offset(shoulderCenter.x, shoulderCenter.y),
        end = Offset(headCenter.x, headCenter.y + headRadius * 0.55f),
        strokeWidth = headRadius * 0.62f,
        cap = StrokeCap.Round
    )
    drawHead(
        center = headCenter,
        r = headRadius,
        faceDirX = if (f.left) -1f else 1f,
        hairColor = hairColor,
        hairStyle = hairStyle,
        glowAlpha = 0.12f + palette.nightFactor * 0.10f
    )

    // Chair backrest: stays behind the upper shoulders, with mesh lines and a lit top edge
    drawFrameBox(
        projection, f,
        cd + 0.14f, cw - 0.16f, 0.07f, 0.32f,
        seatZ + 0.04f, seatZ + 0.46f,
        ChairBackTop, ChairBackLeft, ChairBackRight, Color(0xFF0F172A)
    )
    for (k in 1..3) {
        val z = seatZ + 0.04f + 0.10f * k
        drawLine(
            Color(0xFF0F172A).copy(alpha = 0.35f),
            f.pt(projection, cd + 0.211f, cw - 0.13f, z),
            f.pt(projection, cd + 0.211f, cw + 0.13f, z),
            strokeWidth = 1f
        )
    }
    drawLine(
        Color.White.copy(alpha = 0.18f),
        f.pt(projection, cd + 0.14f, cw - 0.16f, seatZ + 0.46f),
        f.pt(projection, cd + 0.21f, cw - 0.16f, seatZ + 0.46f),
        strokeWidth = 1.2f
    )
}

/**
 * Head with hair. faceDirX is the screen direction the face points to: -1 = left, +1 = right,
 * 0 = toward the viewer. The hair covers the back of the head, with a few distinct hair styles.
 */
private fun DrawScope.drawHead(
    center: Offset,
    r: Float,
    faceDirX: Float,
    hairColor: Color,
    hairStyle: Int,
    glowAlpha: Float
) {
    val hairBias = -faceDirX
    drawCircle(
        color = hairColor,
        radius = r * 1.07f,
        center = Offset(center.x + hairBias * r * 0.16f, center.y - r * 0.16f)
    )
    drawCircle(color = SkinTone, radius = r, center = center)
    if (glowAlpha > 0f) {
        drawCircle(
            color = MonitorGlowTint.copy(alpha = glowAlpha),
            radius = r * 0.65f,
            center = Offset(center.x + faceDirX * r * 0.26f, center.y + r * 0.04f)
        )
    }
    if (faceDirX != 0f) {
        // Hair over the back half of the head, plus an ear on the boundary
        drawCircle(
            color = hairColor,
            radius = r * 0.62f,
            center = Offset(center.x + hairBias * r * 0.62f, center.y - r * 0.10f)
        )
        if (abs(faceDirX) >= 0.6f) {
            drawCircle(
                color = SkinShade,
                radius = r * 0.15f,
                center = Offset(center.x + hairBias * r * 0.05f, center.y + r * 0.14f)
            )
        }
    }
    // Hair cap on top
    drawOval(
        color = hairColor,
        topLeft = Offset(center.x - r * 0.94f, center.y - r * 1.12f),
        size = Size(r * 1.88f, r * 0.84f)
    )
    when (hairStyle) {
        1 -> drawCircle(
            color = hairColor,
            radius = r * 0.62f,
            center = Offset(center.x + hairBias * r * 0.10f, center.y - r * 0.80f)
        )
        2 -> drawCircle(
            color = hairColor,
            radius = r * 0.34f,
            center = Offset(center.x + hairBias * r * 1.00f, center.y - r * 0.50f)
        )
        else -> Unit
    }
    // Eyes
    val eyeR = (r * 0.11f).coerceAtLeast(1.4f)
    val eyeColor = Color(0xFF1E293B)
    if (abs(faceDirX) >= 0.6f) {
        drawCircle(
            color = eyeColor,
            radius = eyeR,
            center = Offset(center.x + faceDirX * r * 0.42f, center.y - r * 0.04f)
        )
    } else {
        drawCircle(
            color = eyeColor,
            radius = eyeR,
            center = Offset(center.x + faceDirX * r * 0.22f - r * 0.26f, center.y)
        )
        drawCircle(
            color = eyeColor,
            radius = eyeR,
            center = Offset(center.x + faceDirX * r * 0.22f + r * 0.26f, center.y)
        )
    }
}

/** Three wisps of steam rising from a cup; loops seamlessly with the phase. */
private fun DrawScope.drawSteam(
    base: Offset,
    tileW: Float,
    phase: Float,
    seed: Float,
    intensity: Float
) {
    for (k in 0 until 3) {
        val t = (phase * 2f + seed + k / 3f) % 1f
        val x = base.x + sin((t + k * 0.3f) * TWO_PI) * tileW * 0.012f
        val y = base.y - t * tileW * 0.10f
        drawCircle(
            color = Color.White.copy(alpha = (0.30f * (1f - t) * intensity).coerceIn(0f, 1f)),
            radius = tileW * (0.008f + 0.010f * t),
            center = Offset(x, y)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Lounge corner
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawLoungeCorner(
    scene: IsoScene,
    phase: Float,
    palette: OfficeLightingPalette
) {
    val projection = scene.projection
    val tileW = projection.tileW
    val tileH = projection.tileH
    val lx = scene.loungeX
    val ly = scene.loungeY
    val rugW = 2.38f
    val rugD = 1.92f
    val lampLit = max(palette.nightFactor, palette.duskGlowFactor * 0.55f)

    // 1. Isometric area rug with woven trim, accent border, medallion and fringe
    val rugOuter = quadPath(
        projection.project(lx - 0.14f, ly - 0.14f, 0f),
        projection.project(lx + rugW, ly - 0.14f, 0f),
        projection.project(lx + rugW, ly + rugD, 0f),
        projection.project(lx - 0.14f, ly + rugD, 0f)
    )
    drawPath(rugOuter, palette.rugBase)
    drawPath(rugOuter, palette.rugBorder, style = Stroke(width = 2.8f, join = StrokeJoin.Round))

    val rugInner = quadPath(
        projection.project(lx - 0.02f, ly - 0.02f, 0f),
        projection.project(lx + rugW - 0.12f, ly - 0.02f, 0f),
        projection.project(lx + rugW - 0.12f, ly + rugD - 0.12f, 0f),
        projection.project(lx - 0.02f, ly + rugD - 0.12f, 0f)
    )
    drawPath(rugInner, palette.rugInner)

    val gold = Color(0xFFE9C46A)
    val rugAccent = quadPath(
        projection.project(lx + 0.12f, ly + 0.12f, 0f),
        projection.project(lx + rugW - 0.24f, ly + 0.12f, 0f),
        projection.project(lx + rugW - 0.24f, ly + rugD - 0.24f, 0f),
        projection.project(lx + 0.12f, ly + rugD - 0.24f, 0f)
    )
    drawPath(rugAccent, gold.copy(alpha = 0.50f), style = Stroke(width = 1.6f, join = StrokeJoin.Round))

    // Concentric diamond medallion in the middle of the rug
    val mcx = lx + (rugW - 0.12f) * 0.5f
    val mcy = ly + (rugD - 0.12f) * 0.5f
    val medallionHalf = floatArrayOf(0.52f, 0.36f, 0.20f)
    medallionHalf.forEachIndexed { i, s ->
        val diamond = quadPath(
            projection.project(mcx - s, mcy - s, 0f),
            projection.project(mcx + s, mcy - s, 0f),
            projection.project(mcx + s, mcy + s, 0f),
            projection.project(mcx - s, mcy + s, 0f)
        )
        drawPath(diamond, if (i % 2 == 0) palette.rugBorder.copy(alpha = 0.55f) else palette.rugInner)
        drawPath(diamond, gold.copy(alpha = 0.55f), style = Stroke(width = 1.3f, join = StrokeJoin.Round))
    }

    // Fringe on the two near edges
    val fringe = Color(0xFFE8D8B0).copy(alpha = 0.80f)
    var fr = -0.10f
    while (fr < rugD) {
        drawLine(
            fringe,
            projection.project(lx + rugW, ly + fr, 0f),
            projection.project(lx + rugW + 0.07f, ly + fr, 0f),
            strokeWidth = 1.3f
        )
        fr += 0.10f
    }
    var fx = -0.10f
    while (fx < rugW) {
        drawLine(
            fringe,
            projection.project(lx + fx, ly + rugD, 0f),
            projection.project(lx + fx, ly + rugD + 0.07f, 0f),
            strokeWidth = 1.3f
        )
        fx += 0.10f
    }

    // 2. Decorative potted plant at corner of rug
    drawPottedPlant(
        projection = projection,
        gx = lx - 0.16f,
        gy = ly + 0.06f,
        tileW = tileW,
        tileH = tileH,
        palette = palette,
        scale = 1.0f
    )

    // 3. Floor lamp in the gap between the two sofas
    drawFloorLamp(projection, lx + 1.60f, ly + 0.10f, tileW, lampLit)

    // 4. Back sofa along gy = ly
    drawIsoShadow(projection, lx + 0.14f, ly - 0.02f, 1.44f, 0.68f, palette.softFloorShadow)
    drawIsoSofa(
        projection = projection,
        gx = lx + 0.16f,
        gy = ly,
        w = 1.40f,
        d = 0.64f,
        backOnGy = true,
        palette = palette
    )

    // 5. Side sofa along gx = lx + 1.66
    drawIsoShadow(projection, lx + 1.63f, ly + 0.40f, 0.68f, 1.26f, palette.softFloorShadow)
    drawIsoSofa(
        projection = projection,
        gx = lx + 1.66f,
        gy = ly + 0.44f,
        w = 0.64f,
        d = 1.22f,
        backOnGy = false,
        palette = palette
    )

    // 6. Idle employees seated comfortably in the lounge (sorted back-to-front)
    scene.idleNodes.forEachIndexed { idx, node ->
        val sign = if (idx % 2 == 0) 1f else -1f
        // Slow idle cycle: doze off, sit up with the phone, then look around
        val idleCycle = (phase * 0.06f + idx * 0.41f) % 1f
        val dozing = idleCycle < 0.42f
        val breathRate = if (dozing) 0.55f else 1f
        val breath = sin(phase * TWO_PI * breathRate) * (if (dozing) 0.020f else 0.012f) * sign
        val ci = node.employee.colorIndex
        drawRestingEmployee(
            projection = projection,
            gx = node.seatGx,
            gy = node.seatGy,
            facingFrontLeft = node.onLeftSofa,
            shirtColor = shirtColorFor(ci),
            hairColor = hairColorFor(ci),
            hairStyle = hairStyleFor(ci),
            pantsColor = pantsColorFor(ci),
            swayMeters = breath,
            holdPhone = !dozing && idleCycle > 0.70f,
            phase = phase,
            tileW = tileW
        )
    }

    // 6c. Idle employees stretching their legs on the rug: standing and wandering
    for (s in 0 until 2) {
        val wanderPhase = phase * TWO_PI * 0.08f + s * 2.1f
        val sGx = lx + 1.16f + s * 0.30f + sin(wanderPhase) * 0.10f
        val sGy = ly + 1.34f + s * 0.14f + cos(wanderPhase * 0.8f) * 0.08f
        val ci = 3 + s * 2
        val shirt = shirtColorFor(ci)
        val pants = pantsColorFor(ci)
        val hair = hairColorFor(ci)
        val head = projection.project(sGx, sGy, 1.05f)
        val shoulder = projection.project(sGx, sGy, 0.92f)
        val hip = projection.project(sGx, sGy, 0.55f)
        val footL = projection.project(sGx - 0.05f, sGy + 0.05f, 0f)
        val footR = projection.project(sGx + 0.05f, sGy - 0.05f, 0f)
        val legStroke = (tileW * 0.045f).coerceAtLeast(3.5f)
        drawLine(lerp(pants, Color.Black, 0.45f), hip, footL, strokeWidth = legStroke + 1.6f, cap = StrokeCap.Round)
        drawLine(lerp(pants, Color.Black, 0.45f), hip, footR, strokeWidth = legStroke + 1.6f, cap = StrokeCap.Round)
        drawLine(pants, hip, footL, strokeWidth = legStroke, cap = StrokeCap.Round)
        drawLine(pants, hip, footR, strokeWidth = legStroke, cap = StrokeCap.Round)
        drawLine(shirt, hip, shoulder, strokeWidth = (tileW * 0.11f).coerceAtLeast(7f), cap = StrokeCap.Round)
        drawCircle(hair, radius = tileW * 0.052f, center = head)
    }

    // 7. Coffee table in foreground center of rug
    val ctGx = lx + 0.50f
    val ctGy = ly + 0.92f
    drawIsoShadow(projection, ctGx, ctGy, 0.78f, 0.56f, palette.softFloorShadow)
    drawIsoBox(
        projection = projection,
        gx = ctGx + 0.08f,
        gy = ctGy + 0.08f,
        w = 0.62f,
        d = 0.40f,
        zBottom = 0f,
        zTop = 0.30f,
        topColor = palette.coffeeTableRight,
        leftColor = palette.coffeeTableRight,
        rightColor = Color(0xFF4A2E14),
        edgeColor = DeskEdge
    )
    drawIsoBox(
        projection = projection,
        gx = ctGx,
        gy = ctGy,
        w = 0.78f,
        d = 0.54f,
        zBottom = 0.28f,
        zTop = 0.37f,
        topColor = palette.coffeeTableTop,
        leftColor = palette.coffeeTableLeft,
        rightColor = palette.coffeeTableRight,
        edgeColor = DeskEdge
    )
    // Highlight on the near top edges
    drawLine(
        palette.deskHighlight.copy(alpha = 0.8f),
        projection.project(ctGx + 0.78f, ctGy, 0.37f),
        projection.project(ctGx + 0.78f, ctGy + 0.54f, 0.37f),
        strokeWidth = 1.5f
    )
    drawLine(
        palette.deskHighlight.copy(alpha = 0.8f),
        projection.project(ctGx, ctGy + 0.54f, 0.37f),
        projection.project(ctGx + 0.78f, ctGy + 0.54f, 0.37f),
        strokeWidth = 1.5f
    )
    // Stack of two books
    drawIsoBox(
        projection, ctGx + 0.08f, ctGy + 0.30f, 0.22f, 0.16f, 0.37f, 0.40f,
        Color(0xFF14B8A6), Color(0xFF0F766E), Color(0xFF115E59), Color(0xFF134E4A)
    )
    drawIsoBox(
        projection, ctGx + 0.10f, ctGy + 0.31f, 0.18f, 0.13f, 0.40f, 0.43f,
        Color(0xFFE11D48), Color(0xFFBE123C), Color(0xFF9F1239), Color(0xFF4C0519)
    )
    // White mug and amber cup
    drawIsoBox(
        projection = projection,
        gx = ctGx + 0.20f,
        gy = ctGy + 0.16f,
        w = 0.09f,
        d = 0.09f,
        zBottom = 0.37f,
        zTop = 0.46f,
        topColor = Color(0xFFF8FAFC),
        leftColor = Color(0xFFE2E8F0),
        rightColor = Color(0xFFCBD5E1),
        edgeColor = Color(0xFF94A3B8)
    )
    drawIsoBox(
        projection = projection,
        gx = ctGx + 0.46f,
        gy = ctGy + 0.28f,
        w = 0.09f,
        d = 0.09f,
        zBottom = 0.37f,
        zTop = 0.46f,
        topColor = Color(0xFFFEF3C7),
        leftColor = Color(0xFFFDE68A),
        rightColor = Color(0xFFF59E0B),
        edgeColor = Color(0xFFB45309)
    )
    drawSteam(projection.project(ctGx + 0.245f, ctGy + 0.205f, 0.46f), tileW, phase, 0.35f, 1f)
    drawSteam(projection.project(ctGx + 0.505f, ctGy + 0.325f, 0.46f), tileW, phase, 0.70f, 0.9f)
}

private fun DrawScope.drawFloorLamp(
    projection: IsoProjection,
    gx: Float,
    gy: Float,
    tileW: Float,
    lit: Float
) {
    drawIsoBox(
        projection, gx - 0.07f, gy - 0.07f, 0.14f, 0.14f, 0f, 0.035f,
        Color(0xFF64748B), Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B)
    )
    val pole0 = projection.project(gx, gy, 0.03f)
    val pole1 = projection.project(gx, gy, 1.38f)
    drawLine(Color(0xFF64748B), pole0, pole1, strokeWidth = (tileW * 0.02f).coerceAtLeast(2f), cap = StrokeCap.Round)
    // Warm light behind the shade, then the shade itself
    val shadeCenter = projection.project(gx, gy, 1.50f)
    if (lit > 0.05f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFDE68A).copy(alpha = 0.34f * lit),
                    Color(0xFFFDE68A).copy(alpha = 0f)
                ),
                center = shadeCenter,
                radius = tileW * 0.95f
            ),
            radius = tileW * 0.95f,
            center = shadeCenter
        )
    }
    val shadeLit = lerp(Color(0xFFF1E3C0), Color(0xFFFFF1B8), lit)
    drawIsoBox(
        projection, gx - 0.13f, gy - 0.13f, 0.26f, 0.26f, 1.36f, 1.60f,
        lerp(shadeLit, Color.White, 0.25f), shadeLit, lerp(shadeLit, Color(0xFFB08A4A), 0.45f), Color(0xFF8A6A2C)
    )
}

private fun DrawScope.drawIsoSofa(
    projection: IsoProjection,
    gx: Float,
    gy: Float,
    w: Float,
    d: Float,
    backOnGy: Boolean,
    palette: OfficeLightingPalette
) {
    val seatZ = 0.42f
    val backZ = 0.88f
    val armZ = 0.60f
    val edge = Color(0xFF0E352A)
    val seam = palette.sofaRight.copy(alpha = 0.60f)
    val pillowTop = Color(0xFFF5C26B)
    val pillowLeft = Color(0xFFE0A140)
    val pillowRight = Color(0xFFB9791F)
    val pillowEdge = Color(0xFF7A4A0F)

    if (backOnGy) {
        drawIsoBox(
            projection, gx, gy, w, 0.18f, seatZ * 0.45f, backZ,
            palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge
        )
        drawIsoBox(
            projection, gx + 0.10f, gy + 0.16f, w - 0.20f, d - 0.16f, 0.04f, seatZ,
            palette.sofaTop, palette.sofaLeft, palette.sofaRight, edge
        )
        drawIsoBox(projection, gx, gy + 0.12f, 0.14f, d - 0.12f, 0.04f, armZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
        drawIsoBox(projection, gx + w - 0.14f, gy + 0.12f, 0.14f, d - 0.12f, 0.04f, armZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
        // Cushion seams on the seat and on the backrest
        val midX = gx + w * 0.5f
        drawLine(seam, projection.project(midX, gy + 0.16f, seatZ), projection.project(midX, gy + d, seatZ), strokeWidth = 1.4f)
        drawLine(seam, projection.project(midX, gy + 0.18f, seatZ), projection.project(midX, gy + 0.18f, backZ - 0.02f), strokeWidth = 1.4f)
        // Throw pillow leaning on the back
        drawIsoBox(projection, gx + 0.20f, gy + 0.19f, 0.20f, 0.10f, seatZ, seatZ + 0.22f, pillowTop, pillowLeft, pillowRight, pillowEdge)
    } else {
        drawIsoBox(
            projection, gx + w - 0.18f, gy, 0.18f, d, seatZ * 0.45f, backZ,
            palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge
        )
        drawIsoBox(
            projection, gx, gy + 0.10f, w - 0.16f, d - 0.20f, 0.04f, seatZ,
            palette.sofaTop, palette.sofaLeft, palette.sofaRight, edge
        )
        drawIsoBox(projection, gx, gy, w - 0.12f, 0.14f, 0.04f, armZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
        drawIsoBox(projection, gx, gy + d - 0.14f, w - 0.12f, 0.14f, 0.04f, armZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
        val midY = gy + d * 0.5f
        drawLine(seam, projection.project(gx, midY, seatZ), projection.project(gx + w - 0.16f, midY, seatZ), strokeWidth = 1.4f)
        drawIsoBox(projection, gx + w - 0.30f, gy + 0.16f, 0.10f, 0.20f, seatZ, seatZ + 0.22f, pillowTop, pillowLeft, pillowRight, pillowEdge)
    }
}

private fun DrawScope.drawRestingEmployee(
    projection: IsoProjection,
    gx: Float,
    gy: Float,
    facingFrontLeft: Boolean,
    shirtColor: Color,
    hairColor: Color,
    hairStyle: Int,
    pantsColor: Color,
    swayMeters: Float,
    holdPhone: Boolean,
    phase: Float,
    tileW: Float
) {
    val seatZ = 0.42f
    val pelvis = projection.project(gx, gy, seatZ + 0.03f)
    val shoulder = projection.project(gx, gy, seatZ + 0.52f + swayMeters)
    val torsoW = tileW * 0.138f
    val armDark = lerp(shirtColor, Color.Black, 0.30f)

    // Knees & legs reaching down nicely onto the rug
    val kneeOffset = if (facingFrontLeft) 0.04f to 0.28f else -0.28f to 0.04f
    val kneePt = projection.project(gx + kneeOffset.first, gy + kneeOffset.second, seatZ + 0.02f)
    val footPt = projection.project(gx + kneeOffset.first * 1.15f, gy + kneeOffset.second * 1.15f, 0.04f)
    val legStroke = (tileW * 0.054f).coerceAtLeast(3.8f)
    val legOutline = lerp(pantsColor, Color.Black, 0.45f)
    drawLine(legOutline, pelvis, kneePt, strokeWidth = legStroke + 1.6f, cap = StrokeCap.Round)
    drawLine(legOutline, kneePt, footPt, strokeWidth = legStroke * 0.9f + 1.6f, cap = StrokeCap.Round)
    drawLine(pantsColor, pelvis, kneePt, strokeWidth = legStroke, cap = StrokeCap.Round)
    drawLine(pantsColor, kneePt, footPt, strokeWidth = legStroke * 0.9f, cap = StrokeCap.Round)
    drawCircle(ShoeDark, radius = legStroke * 0.52f, center = footPt)

    val torsoTopY = shoulder.y - tileW * 0.02f
    val torsoBotY = pelvis.y + tileW * 0.02f
    val torsoPath = Path().apply {
        moveTo(shoulder.x - torsoW * 0.50f, torsoTopY + torsoW * 0.22f)
        quadraticTo(shoulder.x, torsoTopY - torsoW * 0.18f, shoulder.x + torsoW * 0.50f, torsoTopY + torsoW * 0.22f)
        lineTo(pelvis.x + torsoW * 0.38f, torsoBotY)
        quadraticTo(pelvis.x, torsoBotY + torsoW * 0.14f, pelvis.x - torsoW * 0.38f, torsoBotY)
        close()
    }
    drawPath(torsoPath, shirtColor)
    drawPath(torsoPath, armDark.copy(alpha = 0.65f), style = Stroke(width = 1.3f, join = StrokeJoin.Round))
    drawOval(
        color = lerp(shirtColor, Color.White, 0.30f),
        topLeft = Offset(shoulder.x - torsoW * 0.18f, torsoTopY + torsoW * 0.02f),
        size = Size(torsoW * 0.36f, torsoW * 0.18f)
    )

    // Arms meeting in front, holding a phone or a cup
    val armStroke = (tileW * 0.042f).coerceAtLeast(3f)
    val shL = Offset(shoulder.x - torsoW * 0.45f, shoulder.y + tileW * 0.03f)
    val shR = Offset(shoulder.x + torsoW * 0.45f, shoulder.y + tileW * 0.03f)
    val handMid = Offset(pelvis.x, pelvis.y - tileW * 0.05f)
    drawLine(armDark, shL, handMid, strokeWidth = armStroke + 2f, cap = StrokeCap.Round)
    drawLine(armDark, shR, handMid, strokeWidth = armStroke + 2f, cap = StrokeCap.Round)
    drawLine(shirtColor, shL, handMid, strokeWidth = armStroke, cap = StrokeCap.Round)
    drawLine(shirtColor, shR, handMid, strokeWidth = armStroke, cap = StrokeCap.Round)
    if (holdPhone) {
        val pw = tileW * 0.032f
        val ph = tileW * 0.056f
        drawRoundRect(
            color = Color(0xFF111827),
            topLeft = Offset(handMid.x - pw / 2f, handMid.y - ph * 0.85f),
            size = Size(pw, ph),
            cornerRadius = CornerRadius(2f, 2f)
        )
        val screenAlpha = 0.65f + 0.25f * sin(phase * TWO_PI * 2f)
        drawRoundRect(
            color = Color(0xFF7DD3FC).copy(alpha = screenAlpha),
            topLeft = Offset(handMid.x - pw / 2f + 1.2f, handMid.y - ph * 0.85f + 1.2f),
            size = Size(pw - 2.4f, ph - 2.4f),
            cornerRadius = CornerRadius(1.5f, 1.5f)
        )
    } else {
        val cw = tileW * 0.030f
        val ch = tileW * 0.038f
        drawRoundRect(
            color = Color(0xFFF8FAFC),
            topLeft = Offset(handMid.x - cw / 2f, handMid.y - ch * 0.9f),
            size = Size(cw, ch),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawSteam(Offset(handMid.x, handMid.y - ch * 0.9f), tileW, phase, gx * 0.37f, 0.9f)
    }
    drawCircle(SkinTone, radius = armStroke * 0.52f, center = handMid)

    val headCenter = projection.project(gx, gy, seatZ + 0.72f + swayMeters)
    val headR = tileW * 0.064f
    drawLine(
        color = SkinShade,
        start = shoulder,
        end = Offset(headCenter.x, headCenter.y + headR * 0.55f),
        strokeWidth = headR * 0.60f,
        cap = StrokeCap.Round
    )
    drawHead(
        center = headCenter,
        r = headR,
        faceDirX = if (facingFrontLeft) -0.45f else -1f,
        hairColor = hairColor,
        hairStyle = hairStyle,
        glowAlpha = 0f
    )
}

// ---------------------------------------------------------------------------------------------
// Plants, shadows and box primitives
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawLeaf(base: Offset, tip: Offset, halfWidth: Float, color: Color) {
    val dx = tip.x - base.x
    val dy = tip.y - base.y
    val len = sqrt(dx * dx + dy * dy)
    if (len < 0.5f) return
    val px = -dy / len * halfWidth
    val py = dx / len * halfWidth
    val mx = base.x + dx * 0.5f
    val my = base.y + dy * 0.5f
    val path = Path().apply {
        moveTo(base.x, base.y)
        quadraticTo(mx + px, my + py, tip.x, tip.y)
        quadraticTo(mx - px, my - py, base.x, base.y)
        close()
    }
    drawPath(path, color)
    drawLine(lerp(color, Color.Black, 0.25f), base, tip, strokeWidth = 1f)
}

private fun DrawScope.drawPottedPlant(
    projection: IsoProjection,
    gx: Float,
    gy: Float,
    tileW: Float,
    tileH: Float,
    palette: OfficeLightingPalette,
    scale: Float = 1f,
    baseZ: Float = 0f
) {
    val pw = 0.26f * scale
    if (baseZ == 0f) {
        drawIsoShadow(projection, gx - 0.03f, gy - 0.03f, pw + 0.10f, pw + 0.10f, palette.softFloorShadow)
    }
    drawIsoBox(
        projection = projection,
        gx = gx,
        gy = gy,
        w = pw,
        d = pw,
        zBottom = baseZ,
        zTop = baseZ + 0.32f * scale,
        topColor = Color(0xFF452712),
        leftColor = PlantPotLeft,
        rightColor = PlantPotRight,
        edgeColor = Color(0xFF451A03)
    )
    val rimH = baseZ + 0.35f * scale
    drawIsoBox(
        projection = projection,
        gx = gx - 0.015f * scale,
        gy = gy - 0.015f * scale,
        w = pw + 0.03f * scale,
        d = pw + 0.03f * scale,
        zBottom = baseZ + 0.29f * scale,
        zTop = rimH,
        topColor = PlantPotTop,
        leftColor = PlantPotLeft,
        rightColor = PlantPotRight,
        edgeColor = Color(0xFF451A03)
    )

    val potTopCenter = projection.project(gx + pw * 0.5f, gy + pw * 0.5f, rimH)
    val leafScale = tileH * 0.24f * scale
    val leaves = listOf(
        Triple(-0.95f, -1.25f, PlantLeafDark),
        Triple(0.95f, -1.15f, PlantLeafDark),
        Triple(-1.30f, -0.70f, PlantLeafDark),
        Triple(1.30f, -0.75f, PlantLeafDark),
        Triple(-0.55f, -1.95f, PlantLeafLight),
        Triple(0.55f, -1.85f, PlantLeafLight),
        Triple(-0.25f, -2.55f, PlantLeafLight),
        Triple(0f, -2.35f, PlantLeafLight)
    )
    leaves.forEach { (dx, dy, col) ->
        val tip = Offset(potTopCenter.x + dx * leafScale, potTopCenter.y + dy * leafScale)
        drawLeaf(potTopCenter, tip, leafScale * 0.42f, col)
    }
}

private fun DrawScope.drawIsoShadow(
    projection: IsoProjection,
    gx: Float,
    gy: Float,
    w: Float,
    d: Float,
    shadowColor: Color
) {
    drawPath(
        quadPath(
            projection.project(gx, gy, 0f),
            projection.project(gx + w, gy, 0f),
            projection.project(gx + w, gy + d, 0f),
            projection.project(gx, gy + d, 0f)
        ),
        shadowColor
    )
}

private fun DrawScope.drawIsoBox(
    projection: IsoProjection,
    gx: Float,
    gy: Float,
    w: Float,
    d: Float,
    zBottom: Float,
    zTop: Float,
    topColor: Color,
    leftColor: Color,
    rightColor: Color,
    edgeColor: Color
) {
    val t00 = projection.project(gx, gy, zTop)
    val t10 = projection.project(gx + w, gy, zTop)
    val t11 = projection.project(gx + w, gy + d, zTop)
    val t01 = projection.project(gx, gy + d, zTop)

    val b10 = projection.project(gx + w, gy, zBottom)
    val b11 = projection.project(gx + w, gy + d, zBottom)
    val b01 = projection.project(gx, gy + d, zBottom)

    val topFace = quadPath(t00, t10, t11, t01)
    val frontLeftFace = quadPath(t01, t11, b11, b01)
    val frontRightFace = quadPath(t11, t10, b10, b11)

    drawPath(frontLeftFace, leftColor)
    drawPath(frontRightFace, rightColor)
    drawPath(topFace, topColor)

    val edgeStroke = Stroke(width = 1.2f, join = StrokeJoin.Round)
    drawPath(frontLeftFace, edgeColor, style = edgeStroke)
    drawPath(frontRightFace, edgeColor, style = edgeStroke)
    drawPath(topFace, edgeColor, style = edgeStroke)
}

/** Box placed in a desk's local (depth, width) axes, so one routine serves both desk orientations. */
private fun DrawScope.drawFrameBox(
    projection: IsoProjection,
    f: IsoDeskFrame,
    d0: Float,
    w0: Float,
    dSize: Float,
    wSize: Float,
    zBottom: Float,
    zTop: Float,
    topColor: Color,
    leftColor: Color,
    rightColor: Color,
    edgeColor: Color
) {
    drawIsoBox(
        projection = projection,
        gx = f.wx(d0, w0),
        gy = f.wy(d0, w0),
        w = f.sx(dSize, wSize),
        d = f.sy(dSize, wSize),
        zBottom = zBottom,
        zTop = zTop,
        topColor = topColor,
        leftColor = leftColor,
        rightColor = rightColor,
        edgeColor = edgeColor
    )
}

// ---------------------------------------------------------------------------------------------
// Nameplate (the tappable tasks box) — drawn last so it is never hidden behind furniture
// ---------------------------------------------------------------------------------------------

private fun DrawScope.drawNameplate(item: IsoPlateItem, palette: OfficeLightingPalette) {
    val plate = item.plate
    val r = plate.rect
    val radius = plate.cornerRadius
    val corner = CornerRadius(radius, radius)

    // Soft drop shadow
    drawRoundRect(
        color = Color(0x161B1208),
        topLeft = Offset(r.left, r.top + 5.5f),
        size = Size(r.width, r.height),
        cornerRadius = corner
    )
    drawRoundRect(
        color = Color(0x281B1208),
        topLeft = Offset(r.left, r.top + 3.0f),
        size = Size(r.width, r.height),
        cornerRadius = corner
    )

    // Pointer toward the employee (drawn before the plate so the plate covers its top edge)
    val tipX = plate.tipX.coerceIn(r.left + radius + 8f, r.right - radius - 8f)
    val pointer = Path().apply {
        moveTo(tipX - 7f, r.bottom - 2f)
        lineTo(tipX + 7f, r.bottom - 2f)
        lineTo(tipX, r.bottom + 9f)
        close()
    }
    drawPath(pointer, palette.nameplateBg)
    drawPath(pointer, palette.nameplateBorder, style = Stroke(width = 1.4f, join = StrokeJoin.Round))

    drawRoundRect(
        color = palette.nameplateBg,
        topLeft = Offset(r.left, r.top),
        size = Size(r.width, r.height),
        cornerRadius = corner
    )
    drawRoundRect(
        color = palette.nameplateBorder,
        topLeft = Offset(r.left, r.top),
        size = Size(r.width, r.height),
        cornerRadius = corner,
        style = Stroke(width = 1.6f)
    )
    // Accent bar in the employee's color
    drawRoundRect(
        color = item.accent,
        topLeft = Offset(r.left + r.width * 0.16f, r.top + 3f),
        size = Size(r.width * 0.68f, 4f),
        cornerRadius = CornerRadius(2f, 2f)
    )
    // Status dot: green while working, amber while on a break
    val dotColor = if (item.resting) Color(0xFFF59E0B) else Color(0xFF22C55E)
    drawCircle(
        color = dotColor.copy(alpha = 0.30f),
        radius = 6f,
        center = Offset(r.left + radius + 5f, r.top + 15f)
    )
    drawCircle(
        color = dotColor,
        radius = 3.6f,
        center = Offset(r.left + radius + 5f, r.top + 15f)
    )

    plate.titlePaint.color = palette.nameplateTitleColor.toArgb()
    plate.subPaint.color = palette.nameplateSubColor.toArgb()
    val canvas = drawContext.canvas.nativeCanvas
    canvas.drawText(plate.title, r.center.x, r.bottom - plate.subSize * 1.32f, plate.titlePaint)
    canvas.drawText(plate.subtitle, r.center.x, r.bottom - plate.subSize * 0.28f, plate.subPaint)
}
