package com.rhmvo.office.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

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
        headerBg = Color(0xFFF8F1E2), headerTitle = Color(0xFF2D1F12), headerSubtitle = Color(0xFF6B5B45),
        headerBorder = Color(0xFFE3D5BC), chipBg = Color(0xFFEADFC8), chipText = Color(0xFF4A3826),
        emptyCardBg = Color(0xEBFFFDF7),
        wallLeftTop = Color(0xFFF3EAD7), wallLeftBottom = Color(0xFFE5D6BA),
        wallRightTop = Color(0xFFE4D3B7), wallRightBottom = Color(0xFFD2BE9D),
        wallCornerAO = Color(0x223B2A17),
        baseboardLeft = Color(0xFF8C6239), baseboardRight = Color(0xFF724D2B), baseboardHighlight = Color(0xFFA7794B),
        floorTileLight = Color(0xFFDFC39B), floorTileDark = Color(0xFFD5B68C), floorGrout = Color(0x329A7348),
        windowBeamColor = Color(0x22FFFDF0), windowSkyTop = Color(0xFFBAE6FD), windowSkyBottom = Color(0xFFE0F2FE),
        boardSurface = Color(0xFFFDFBF6), clockFace = Color(0xFFFFFCF4),
        deskTop = Color(0xFFC98F54), deskLeft = Color(0xFF9B6837), deskRight = Color(0xFF764C25), deskHighlight = Color(0xFFE5B582),
        drawerTop = Color(0xFF8D5D32), drawerLeft = Color(0xFF714825), drawerRight = Color(0xFF573619),
        rugBase = Color(0xFF1F6B56), rugInner = Color(0xFF267B63), rugBorder = Color(0xFF144C3D),
        sofaTop = Color(0xFF2E8269), sofaLeft = Color(0xFF1F634F), sofaRight = Color(0xFF164A3B), sofaBackTop = Color(0xFF348D72),
        coffeeTableTop = Color(0xFFBE844C), coffeeTableLeft = Color(0xFF8F5E32), coffeeTableRight = Color(0xFF6B4421),
        softFloorShadow = Color(0x2624170B), characterShadow = Color(0x301A1006),
        nameplateBg = Color(0xFFFFFCF4), nameplateBorder = Color(0xFFE3D5BC),
        nameplateTitleColor = Color(0xFF2D1F12), nameplateSubColor = Color(0xFF0F766E),
        nightFactor = 0f, duskGlowFactor = 0f
    )

    private val dawnPalette = OfficeLightingPalette(
        headerBg = Color(0xFF2A2940), headerTitle = Color(0xFFFDF4EA), headerSubtitle = Color(0xFFC8BECE),
        headerBorder = Color(0xFF423E5C), chipBg = Color(0xFF393652), chipText = Color(0xFFF3E8FF),
        emptyCardBg = Color(0xEB27253B),
        wallLeftTop = Color(0xFF7A6D84), wallLeftBottom = Color(0xFF675A72),
        wallRightTop = Color(0xFF6A5E75), wallRightBottom = Color(0xFF584C63),
        wallCornerAO = Color(0x34151024),
        baseboardLeft = Color(0xFF593E2B), baseboardRight = Color(0xFF473020), baseboardHighlight = Color(0xFF76543B),
        floorTileLight = Color(0xFF7F6F69), floorTileDark = Color(0xFF73635E), floorGrout = Color(0x383D2F2D),
        windowBeamColor = Color(0x2CFDBA74), windowSkyTop = Color(0xFF312E81), windowSkyBottom = Color(0xFFFDA4AF),
        boardSurface = Color(0xFFE6E1E8), clockFace = Color(0xFFEDE8EC),
        deskTop = Color(0xFFA77447), deskLeft = Color(0xFF7F532E), deskRight = Color(0xFF603C1E), deskHighlight = Color(0xFFC99564),
        drawerTop = Color(0xFF734B29), drawerLeft = Color(0xFF5B3A1E), drawerRight = Color(0xFF452A14),
        rugBase = Color(0xFF195849), rugInner = Color(0xFF206A59), rugBorder = Color(0xFF103E33),
        sofaTop = Color(0xFF256D59), sofaLeft = Color(0xFF1A5242), sofaRight = Color(0xFF123D31), sofaBackTop = Color(0xFF2A7761),
        coffeeTableTop = Color(0xFF9C693D), coffeeTableLeft = Color(0xFF754C29), coffeeTableRight = Color(0xFF56361B),
        softFloorShadow = Color(0x34120D18), characterShadow = Color(0x3C0E0A14),
        nameplateBg = Color(0xEE221F33), nameplateBorder = Color(0xFF4A4463),
        nameplateTitleColor = Color(0xFFF8FAFC), nameplateSubColor = Color(0xFF5EEAD4),
        nightFactor = 0.35f, duskGlowFactor = 0.75f
    )

    private val sunsetPalette = OfficeLightingPalette(
        headerBg = Color(0xFF3A2829), headerTitle = Color(0xFFFFF4E6), headerSubtitle = Color(0xFFD9BCA8),
        headerBorder = Color(0xFF593D38), chipBg = Color(0xFF4E3533), chipText = Color(0xFFFDE6D2),
        emptyCardBg = Color(0xEB322223),
        wallLeftTop = Color(0xFFB3866B), wallLeftBottom = Color(0xFF9A6F59),
        wallRightTop = Color(0xFF9B725D), wallRightBottom = Color(0xFF815D4D),
        wallCornerAO = Color(0x3424120E),
        baseboardLeft = Color(0xFF694328), baseboardRight = Color(0xFF52331C), baseboardHighlight = Color(0xFF8A5B39),
        floorTileLight = Color(0xFFA68162), floorTileDark = Color(0xFF967356), floorGrout = Color(0x38543725),
        windowBeamColor = Color(0x2EFB923C), windowSkyTop = Color(0xFF6D28D9), windowSkyBottom = Color(0xFFFB923C),
        boardSurface = Color(0xFFEDE2D8), clockFace = Color(0xFFF4EAE0),
        deskTop = Color(0xFFB47844), deskLeft = Color(0xFF88552B), deskRight = Color(0xFF663D1C), deskHighlight = Color(0xFFD89D65),
        drawerTop = Color(0xFF7B4D28), drawerLeft = Color(0xFF613B1D), drawerRight = Color(0xFF4A2B13),
        rugBase = Color(0xFF1B5B4A), rugInner = Color(0xFF216D58), rugBorder = Color(0xFF124134),
        sofaTop = Color(0xFF27705B), sofaLeft = Color(0xFF1C5544), sofaRight = Color(0xFF144033), sofaBackTop = Color(0xFF2D7B64),
        coffeeTableTop = Color(0xFFA76F3E), coffeeTableLeft = Color(0xFF7D5029), coffeeTableRight = Color(0xFF5D3A1C),
        softFloorShadow = Color(0x341B0E07), characterShadow = Color(0x3C140904),
        nameplateBg = Color(0xEE2B1E22), nameplateBorder = Color(0xFF614441),
        nameplateTitleColor = Color(0xFFFFF7ED), nameplateSubColor = Color(0xFFFCD34D),
        nightFactor = 0.25f, duskGlowFactor = 0.90f
    )

    private val nightPalette = OfficeLightingPalette(
        headerBg = Color(0xFF101828), headerTitle = Color(0xFFF1F5F9), headerSubtitle = Color(0xFF94A3B8),
        headerBorder = Color(0xFF233048), chipBg = Color(0xFF1E293B), chipText = Color(0xFFE2E8F0),
        emptyCardBg = Color(0xEB151E30),
        wallLeftTop = Color(0xFF1F2B43), wallLeftBottom = Color(0xFF182236),
        wallRightTop = Color(0xFF182237), wallRightBottom = Color(0xFF121A2B),
        wallCornerAO = Color(0x48050812),
        baseboardLeft = Color(0xFF442E20), baseboardRight = Color(0xFF342217), baseboardHighlight = Color(0xFF5D402C),
        floorTileLight = Color(0xFF253147), floorTileDark = Color(0xFF202B3F), floorGrout = Color(0x3C394A6B),
        windowBeamColor = Color(0x2260A5FA), windowSkyTop = Color(0xFF070D22), windowSkyBottom = Color(0xFF1B2E59),
        boardSurface = Color(0xFFD5DFEC), clockFace = Color(0xFFE2E8F0),
        deskTop = Color(0xFF8C5B34), deskLeft = Color(0xFF684122), deskRight = Color(0xFF4C2E17), deskHighlight = Color(0xFFAA7549),
        drawerTop = Color(0xFF613D20), drawerLeft = Color(0xFF4B2E16), drawerRight = Color(0xFF37200E),
        rugBase = Color(0xFF134439), rugInner = Color(0xFF195648), rugBorder = Color(0xFF0D3129),
        sofaTop = Color(0xFF1E5D4D), sofaLeft = Color(0xFF154539), sofaRight = Color(0xFF0E3229), sofaBackTop = Color(0xFF236857),
        coffeeTableTop = Color(0xFF84552F), coffeeTableLeft = Color(0xFF613C1F), coffeeTableRight = Color(0xFF472B15),
        softFloorShadow = Color(0x48040710), characterShadow = Color(0x5203050C),
        nameplateBg = Color(0xEE131C2E), nameplateBorder = Color(0xFF334155),
        nameplateTitleColor = Color(0xFFF1F5F9), nameplateSubColor = Color(0xFF5EEAD4),
        nightFactor = 1f, duskGlowFactor = 0.30f
    )

    fun currentCairoMinuteOfDay(nowMillis: Long = System.currentTimeMillis()): Float {
        val cal = Calendar.getInstance(cairoTimeZone).apply { timeInMillis = nowMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60f + cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f
    }

    fun paletteForCairoTime(nowMillis: Long = System.currentTimeMillis()): OfficeLightingPalette =
        paletteForMinuteOfDay(currentCairoMinuteOfDay(nowMillis))

    fun paletteForMinuteOfDay(minuteOfDay: Float): OfficeLightingPalette {
        val m = ((minuteOfDay % 1440f) + 1440f) % 1440f
        return when {
            m < 285f -> nightPalette                                                  // 00:00 - 04:45
            m < 375f -> lerpPalette(nightPalette, dawnPalette, (m - 285f) / 90f)      // 04:45 - 06:15
            m < 450f -> lerpPalette(dawnPalette, dayPalette, (m - 375f) / 75f)        // 06:15 - 07:30
            m < 975f -> dayPalette                                                    // 07:30 - 16:15
            m < 1050f -> lerpPalette(dayPalette, sunsetPalette, (m - 975f) / 75f)     // 16:15 - 17:30
            m < 1125f -> lerpPalette(sunsetPalette, nightPalette, (m - 1050f) / 75f)  // 17:30 - 18:45
            else -> nightPalette                                                      // 18:45 - 24:00
        }
    }

    private fun lerpPalette(a: OfficeLightingPalette, b: OfficeLightingPalette, rawT: Float): OfficeLightingPalette {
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

private val WindowFrameDark = Color(0xFF334155)
private val BoardFrame = Color(0xFF475569)

private val DeskEdge = Color(0xFF5A3718)
private val DeskLegDark = Color(0xFF283444)

private val ChairSeatTop = Color(0xFF334155)
private val ChairSeatLeft = Color(0xFF243040)
private val ChairSeatRight = Color(0xFF17202C)
private val ChairBackTop = Color(0xFF3E4E63)
private val ChairBackLeft = Color(0xFF293547)
private val ChairBackRight = Color(0xFF1A2331)

private val MonitorCasingTop = Color(0xFF334155)
private val MonitorCasingSide = Color(0xFF1E293B)
private val MonitorScreenDark = Color(0xFF0369A1)
private val MonitorScreenBright = Color(0xFF38BDF8)
private val MonitorGlowTint = Color(0xFF38BDF8)
private val DeskMatColor = Color(0xFF253140)
private val KeyboardColor = Color(0xFF1E293B)

private val PlantPotTop = Color(0xFFB45309)
private val PlantPotLeft = Color(0xFF92400E)
private val PlantPotRight = Color(0xFF78350F)
private val PlantLeafLight = Color(0xFF228B5B)
private val PlantLeafDark = Color(0xFF16653E)

private val SkinTone = Color(0xFFF3C39D)
private val SkinShade = Color(0xFFDDA57B)
private val PantsDark = Color(0xFF1E293B)
private val ShoeDark = Color(0xFF0F172A)

private val EmployeeShirtPalette = com.rhmvo.office.model.EmployeePersonaPalette

private val EmployeeHairPalette = listOf(
    Color(0xFF1E293B), Color(0xFF3B2416), Color(0xFF111827), Color(0xFF4A2E1B)
)

// ---- Layout constants (spacing between employees increased) ----
private const val DESK_LONG = 1.40f      // desk length along the wall-facing axis
private const val DESK_SHORT = 0.72f     // desk depth
private const val DESK_FOOT_LONG = 1.40f // footprint incl. desk
private const val DESK_FOOT_SHORT = 1.26f // footprint incl. chair behind desk
private const val ROW_STEP = 2.55f       // was 2.05
private const val ROW_STEP_TALL = 2.80f  // was 2.30
private const val WING_OFFSET = 1.85f    // was 1.38
private const val TAP_PADDING_PX = 8f

/**
 * 2:1 dimetric projection: 1 floor unit ≈ 1 m, 1 vertical meter = 1.05 * tileH px.
 */
private class IsoProjection(val origin: Offset, val tileW: Float, val tileH: Float) {
    val zUnit: Float = tileH * 1.05f
    fun project(gx: Float, gy: Float, gzMeters: Float): Offset = Offset(
        x = origin.x + (gx - gy) * (tileW * 0.5f),
        y = origin.y + (gx + gy) * (tileH * 0.5f) - gzMeters * zUnit
    )
}

/** A single employee may own several hit rectangles (body+desk, nameplate). */
private data class IsoTapTarget(
    val employee: VirtualOfficeEmployee,
    val depth: Float,
    val hitRects: List<Rect>
) {
    fun contains(p: Offset): Boolean = hitRects.any { it.contains(p) }
}

private data class IsoDeskNode(
    val employee: VirtualOfficeEmployee,
    val gridX: Float,
    val gridY: Float,
    val facingLeftWall: Boolean,
    val depth: Float
)

private data class IsoLoungeEmployeeNode(
    val employee: VirtualOfficeEmployee,
    val seatGx: Float,
    val seatGy: Float,
    val onLeftSofa: Boolean,
    val depth: Float
)

private data class IsoScene(
    val widthPx: Float,
    val heightPx: Float,
    val projection: IsoProjection,
    val desks: List<IsoDeskNode>,
    val idleNodes: List<IsoLoungeEmployeeNode>,
    val tapTargets: List<IsoTapTarget>,
    val loungeX: Float,
    val loungeY: Float,
    val maxGridSpan: Int
)

private data class NameplateLayout(
    val rect: Rect,
    val titlePaint: android.graphics.Paint,
    val subPaint: android.graphics.Paint,
    val centerX: Float,
    val bottomY: Float,
    val radius: Float
)

@Composable
internal fun OfficeRoom(
    employees: List<VirtualOfficeEmployee>,
    phase: Float,
    palette: OfficeLightingPalette,
    onEmployeeClick: (VirtualOfficeEmployee) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.clipToBounds().testTag("virtual_office_room")) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val scene = remember(widthPx, heightPx, employees) { buildIsoScene(widthPx, heightPx, employees) }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(scene) {
                    detectTapGestures { offset ->
                        scene.tapTargets
                            .filter { it.contains(offset) }
                            .maxByOrNull { it.depth }
                            ?.let { onEmployeeClick(it.employee) }
                    }
                }
        ) {
            drawOfficeRoom(scene = scene, phase = phase, palette = palette)
        }
    }
}

// ---------------- Scene building ----------------

private fun deskFootprint(desk: IsoDeskNode): Rect =
    if (desk.facingLeftWall) Rect(desk.gridX, desk.gridY, desk.gridX + DESK_FOOT_SHORT, desk.gridY + DESK_FOOT_LONG)
    else Rect(desk.gridX, desk.gridY, desk.gridX + DESK_FOOT_LONG, desk.gridY + DESK_FOOT_SHORT)

private fun projectedBounds(p: IsoProjection, x0: Float, y0: Float, x1: Float, y1: Float, z0: Float, z1: Float): Rect {
    var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
    for (x in floatArrayOf(x0, x1)) for (y in floatArrayOf(y0, y1)) for (z in floatArrayOf(z0, z1)) {
        val o = p.project(x, y, z)
        l = min(l, o.x); t = min(t, o.y); r = max(r, o.x); b = max(b, o.y)
    }
    return Rect(l, t, r, b)
}

private fun Rect.padded(px: Float) = Rect(left - px, top - px, right + px, bottom + px)

private fun nameplateLayout(
    anchor: Offset, title: String, subtitle: String, scale: Float,
    canvasW: Float, canvasH: Float, palette: OfficeLightingPalette?
): NameplateLayout {
    val titlePaint = android.graphics.Paint().apply {
        isAntiAlias = true
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = (scale * 0.135f).coerceIn(22f, 32f)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        palette?.let { color = it.nameplateTitleColor.toArgb() }
    }
    val subPaint = android.graphics.Paint().apply {
        isAntiAlias = true
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = (scale * 0.108f).coerceIn(18f, 25f)
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        palette?.let { color = it.nameplateSubColor.toArgb() }
    }
    val horizPad = (scale * 0.22f).coerceAtLeast(24f)
    val w = max(titlePaint.measureText(title), subPaint.measureText(subtitle)) + horizPad
    val h = (titlePaint.textSize + subPaint.textSize) * 1.54f
    val minX = w * 0.5f + 8f
    val maxX = max(minX, canvasW - w * 0.5f - 8f)
    val cx = anchor.x.coerceIn(minX, maxX)
    val by = anchor.y.coerceIn(h + 8f, max(h + 8f, canvasH - 8f))
    return NameplateLayout(
        rect = Rect(cx - w / 2f, by - h, cx + w / 2f, by),
        titlePaint = titlePaint, subPaint = subPaint,
        centerX = cx, bottomY = by,
        radius = (scale * 0.08f).coerceIn(10f, 16f)
    )
}

private fun deskTitle(e: VirtualOfficeEmployee) = e.track.name
private fun deskSubtitle(e: VirtualOfficeEmployee) = "${e.openTasks.size} مهمة"

private fun buildIsoScene(widthPx: Float, heightPx: Float, employees: List<VirtualOfficeEmployee>): IsoScene {
    val working = employees.filter { !it.isIdle }
    val idle = employees.filter { it.isIdle }

    val cols = if (working.size > 6) 3 else 2
    val rows = if (working.isEmpty()) 0 else ((working.size - 1) / cols) + 1
    val aspect = (heightPx / widthPx).coerceIn(0.8f, 2.2f)
    val rowStep = if (rows in 1..2 && aspect > 1.25f) ROW_STEP_TALL else ROW_STEP

    val placedDesks = mutableListOf<IsoDeskNode>()
    var lastRowHasCenterDesk = false

    for (row in 0 until rows) {
        val startIdx = row * cols
        val endIdx = min(startIdx + cols, working.size)
        val countInRow = endIdx - startIdx
        val baseG = 0.80f + row * rowStep
        if (row == rows - 1) {
            lastRowHasCenterDesk = (countInRow == 1) || (cols == 3 && countInRow == 3)
        }
        for (offsetInRow in 0 until countInRow) {
            val employee = working[startIdx + offsetInRow]
            val (gx, gy, facingLeftWall) = when {
                cols == 2 && countInRow == 1 -> Triple(baseG + 0.80f, baseG + 0.80f, true)
                cols == 2 -> if (offsetInRow == 0) Triple(baseG, baseG + WING_OFFSET, true)
                             else Triple(baseG + WING_OFFSET, baseG, false)
                countInRow == 1 -> Triple(baseG + 1.10f, baseG + 1.10f, true)
                countInRow == 2 -> if (offsetInRow == 0) Triple(baseG + 0.20f, baseG + 2.10f, true)
                                   else Triple(baseG + 2.10f, baseG + 0.20f, false)
                else -> when (offsetInRow) {
                    0 -> Triple(baseG, baseG + 2.75f, true)
                    1 -> Triple(baseG + 1.05f, baseG + 1.05f, true)
                    else -> Triple(baseG + 2.75f, baseG, false)
                }
            }
            val cx = gx + if (facingLeftWall) 0.60f else 0.70f
            val cy = gy + if (facingLeftWall) 0.70f else 0.60f
            placedDesks.add(IsoDeskNode(employee, gx, gy, facingLeftWall, cx + cy))
        }
    }

    val lastBaseG = if (rows == 0) 0f else 0.80f + (rows - 1) * rowStep
    val minLoungeBase = when {
        rows == 0 -> 1.65f
        lastRowHasCenterDesk -> lastBaseG + 2.75f
        else -> lastBaseG + 2.05f
    }

    var minU = -2.55f
    var maxU = 2.55f
    placedDesks.forEach { d ->
        val f = deskFootprint(d)
        minU = min(minU, f.left - f.bottom)
        maxU = max(maxU, f.right - f.top)
    }
    val uSpan = (maxU - minU) + 0.65f
    val uCenter = (minU + maxU) * 0.5f

    val rugSpanSum = 2.38f + 1.92f
    val baseMaxGPlusG = minLoungeBase * 2f + rugSpanSum
    val wallAllowanceUnits = 1.05f
    val baseVExtent = baseMaxGPlusG * 0.25f + wallAllowanceUnits + 0.22f

    val tileW = min((widthPx * 0.92f) / uSpan, (heightPx * 0.90f) / baseVExtent)
        .coerceIn(58f, max(58f, widthPx * 0.34f))
    val tileH = tileW * 0.5f

    val usedFloorPixels = baseMaxGPlusG * (tileH * 0.5f)
    val usedWallPixels = wallAllowanceUnits * tileW
    val spareHeight = (heightPx - (usedFloorPixels + usedWallPixels)).coerceAtLeast(0f)

    val originY = (usedWallPixels + spareHeight * 0.26f).coerceIn(heightPx * 0.16f, heightPx * 0.34f)
    val extraShiftG = ((spareHeight * 0.42f) / tileH).coerceIn(0f, 1.35f)
    val loungeX = minLoungeBase + extraShiftG
    val loungeY = minLoungeBase + extraShiftG

    val projection = IsoProjection(
        origin = Offset(widthPx * 0.5f - uCenter * (tileW * 0.5f), originY),
        tileW = tileW, tileH = tileH
    )

    val idleNodes = idle.mapIndexed { index, employee ->
        val onLeftSofa = index % 2 == 0
        val slot = (index / 2).coerceAtMost(2)
        val extra = if (index >= 4) 0.18f else 0f
        val (sx, sy) = if (onLeftSofa) {
            (loungeX + 0.50f + (slot % 2) * 0.58f + extra) to (loungeY + 0.36f + extra)
        } else {
            (loungeX + 1.94f - extra) to (loungeY + 0.78f + (slot % 2) * 0.50f + extra)
        }
        IsoLoungeEmployeeNode(employee, sx, sy, onLeftSofa, sx + sy + 0.15f)
    }

    // ---- Expanded tap areas: whole workstation (desk + chair + body) + nameplate ----
    val tapTargets = mutableListOf<IsoTapTarget>()
    placedDesks.forEach { desk ->
        val f = deskFootprint(desk)
        val body = projectedBounds(projection, f.left - 0.05f, f.top - 0.05f, f.right + 0.05f, f.bottom + 0.05f, 0f, 1.50f)
        val plateGx = desk.gridX + if (desk.facingLeftWall) 0.60f else 0.70f
        val plateGy = desk.gridY + if (desk.facingLeftWall) 0.70f else 0.60f
        val plate = nameplateLayout(
            projection.project(plateGx, plateGy, 1.66f),
            deskTitle(desk.employee), deskSubtitle(desk.employee), tileW, widthPx, heightPx, null
        ).rect
        tapTargets.add(
            IsoTapTarget(desk.employee, desk.depth, listOf(body.padded(TAP_PADDING_PX), plate.padded(TAP_PADDING_PX)))
        )
    }
    idleNodes.forEach { node ->
        val body = projectedBounds(
            projection, node.seatGx - 0.32f, node.seatGy - 0.32f, node.seatGx + 0.32f, node.seatGy + 0.38f, 0f, 1.25f
        )
        val plate = nameplateLayout(
            projection.project(node.seatGx, node.seatGy, 1.50f),
            node.employee.track.name, "استراحة", tileW * 0.90f, widthPx, heightPx, null
        ).rect
        tapTargets.add(
            IsoTapTarget(node.employee, node.depth + 100f, listOf(body.padded(TAP_PADDING_PX), plate.padded(TAP_PADDING_PX)))
        )
    }

    val neededGx = ceil(((widthPx * 0.6f) / (tileW * 0.5f) + (heightPx - originY) / (tileH * 0.5f)) * 0.5f).toInt() + 2
    val maxGridSpan = neededGx.coerceAtLeast(9)

    return IsoScene(
        widthPx = widthPx, heightPx = heightPx, projection = projection,
        desks = placedDesks.sortedBy { it.depth },
        idleNodes = idleNodes.sortedBy { it.depth },
        tapTargets = tapTargets,
        loungeX = loungeX, loungeY = loungeY, maxGridSpan = maxGridSpan
    )
}

// ---------------- Drawing ----------------

private fun quad(a: Offset, b: Offset, c: Offset, d: Offset) = Path().apply {
    moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
}

private fun DrawScope.drawOfficeRoom(scene: IsoScene, phase: Float, palette: OfficeLightingPalette) {
    val projection = scene.projection
    val tileW = projection.tileW
    val tileH = projection.tileH
    val span = scene.maxGridSpan.toFloat()

    val wallEdgeDropMeters = (projection.origin.y + scene.widthPx * 0.28f + 40f) / projection.zUnit
    val wallHeightMeters = max(3.25f, wallEdgeDropMeters)
    val baseboardMeters = 0.16f

    // 1. Floor
    drawPath(
        quad(
            projection.project(0f, 0f, 0f), projection.project(span, 0f, 0f),
            projection.project(span, span, 0f), projection.project(0f, span, 0f)
        ),
        palette.floorTileLight
    )
    val tileStep = 0.5f
    val subSteps = scene.maxGridSpan * 2
    val groutStroke = Stroke(width = 0.9f)
    for (ix in 0 until subSteps) {
        val gx = ix * tileStep
        for (iy in 0 until subSteps) {
            val gy = iy * tileStep
            val a = projection.project(gx, gy, 0f)
            val b = projection.project(gx + tileStep, gy, 0f)
            val c = projection.project(gx + tileStep, gy + tileStep, 0f)
            val d = projection.project(gx, gy + tileStep, 0f)
            if (max(max(a.y, b.y), max(c.y, d.y)) < -16f || min(min(a.y, b.y), min(c.y, d.y)) > scene.heightPx + 16f) continue
            if (max(max(a.x, b.x), max(c.x, d.x)) < -16f || min(min(a.x, b.x), min(c.x, d.x)) > scene.widthPx + 16f) continue
            val tilePath = quad(a, b, c, d)
            if ((ix + iy) % 2 == 0) drawPath(tilePath, palette.floorTileDark)
            drawPath(tilePath, palette.floorGrout, style = groutStroke)
        }
    }

    // Floor ambient occlusion along both walls
    val aoDepth = 0.55f
    drawPath(
        quad(projection.project(0f, 0f, 0f), projection.project(0f, span, 0f),
            projection.project(aoDepth, span, 0f), projection.project(aoDepth, 0f, 0f)),
        brush = Brush.linearGradient(
            listOf(palette.wallCornerAO, Color.Transparent),
            start = projection.project(0f, 1f, 0f), end = projection.project(aoDepth, 1f, 0f)
        )
    )
    drawPath(
        quad(projection.project(0f, 0f, 0f), projection.project(span, 0f, 0f),
            projection.project(span, aoDepth, 0f), projection.project(0f, aoDepth, 0f)),
        brush = Brush.linearGradient(
            listOf(palette.wallCornerAO, Color.Transparent),
            start = projection.project(1f, 0f, 0f), end = projection.project(1f, aoDepth, 0f)
        )
    )

    // Window light wash
    val windowLightCenter = projection.project(1.35f, 1.85f, 0f)
    drawCircle(
        brush = Brush.radialGradient(listOf(palette.windowBeamColor, Color.Transparent), windowLightCenter, tileW * 2.9f),
        radius = tileW * 2.9f, center = windowLightCenter
    )

    val indoorWarmFactor = max(palette.nightFactor, palette.duskGlowFactor * 0.55f)
    if (indoorWarmFactor > 0.05f) {
        val centerRoom = projection.project(2.4f, 2.4f, 0f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFBBF24).copy(alpha = 0.10f * indoorWarmFactor), Color.Transparent),
                centerRoom, tileW * 4.2f
            ),
            radius = tileW * 4.2f, center = centerRoom
        )
    }

    // 2. Walls & fixtures
    drawBackWallsAndFixtures(projection, span, wallHeightMeters, baseboardMeters, tileW, tileH, phase, palette)

    // 3. Corner plant
    drawPottedPlant(projection, 0.20f, 0.20f, tileW, tileH, palette)

    // 4. Desks back-to-front
    scene.desks.forEachIndexed { index, desk ->
        drawWorkstation(projection, desk, (phase + index * 0.21f) % 1f, tileW, tileH, palette)
    }

    // 5. Lounge
    drawLoungeCorner(scene, phase, palette)

    // 6. Soft vignette for depth
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.10f + palette.nightFactor * 0.12f)),
            center = Offset(size.width * 0.5f, size.height * 0.45f),
            radius = max(size.width, size.height) * 0.80f
        )
    )
}

private fun DrawScope.drawBackWallsAndFixtures(
    projection: IsoProjection, span: Float, wallHeightMeters: Float, baseboardMeters: Float,
    tileW: Float, tileH: Float, phase: Float, palette: OfficeLightingPalette
) {
    val cornerTop = projection.project(0f, 0f, wallHeightMeters)
    val cornerFloor = projection.project(0f, 0f, 0f)
    val leftFar = projection.project(0f, span, 0f)
    val leftFarTop = projection.project(0f, span, wallHeightMeters)
    drawPath(
        quad(cornerFloor, leftFar, leftFarTop, cornerTop),
        brush = Brush.verticalGradient(listOf(palette.wallLeftTop, palette.wallLeftBottom), 0f, leftFar.y)
    )
    val rightFar = projection.project(span, 0f, 0f)
    val rightFarTop = projection.project(span, 0f, wallHeightMeters)
    drawPath(
        quad(cornerFloor, rightFar, rightFarTop, cornerTop),
        brush = Brush.verticalGradient(listOf(palette.wallRightTop, palette.wallRightBottom), 0f, rightFar.y)
    )

    // Lower wainscot tone (0 - 0.9m) for richer walls
    val wainZ = 0.90f
    drawPath(
        quad(cornerFloor, leftFar, projection.project(0f, span, wainZ), projection.project(0f, 0f, wainZ)),
        Color.Black.copy(alpha = 0.05f)
    )
    drawPath(
        quad(cornerFloor, rightFar, projection.project(span, 0f, wainZ), projection.project(0f, 0f, wainZ)),
        Color.Black.copy(alpha = 0.08f)
    )
    drawLine(palette.baseboardHighlight.copy(alpha = 0.55f), projection.project(0f, 0f, wainZ), projection.project(0f, span, wainZ), 1.8f)
    drawLine(palette.baseboardHighlight.copy(alpha = 0.45f), projection.project(0f, 0f, wainZ), projection.project(span, 0f, wainZ), 1.8f)

    // Picture rail
    val railZ = 2.38f
    val lr0 = projection.project(0f, 0f, railZ)
    drawLine(palette.wallCornerAO, lr0, projection.project(0f, span, railZ), strokeWidth = 2.2f)
    drawLine(palette.wallCornerAO, lr0, projection.project(span, 0f, railZ), strokeWidth = 2.2f)

    // Baseboards
    val lb3 = projection.project(0f, 0f, baseboardMeters)
    val lb2 = projection.project(0f, span, baseboardMeters)
    drawPath(quad(cornerFloor, leftFar, lb2, lb3), palette.baseboardLeft)
    drawLine(palette.baseboardHighlight, lb3, lb2, strokeWidth = 2f)
    val rb2 = projection.project(span, 0f, baseboardMeters)
    drawPath(quad(cornerFloor, rightFar, rb2, lb3), palette.baseboardRight)
    drawLine(palette.baseboardHighlight.copy(alpha = 0.7f), lb3, rb2, strokeWidth = 2f)

    // Corner crease
    drawLine(
        brush = Brush.verticalGradient(listOf(Color.Transparent, palette.wallCornerAO), 0f, cornerFloor.y),
        start = cornerFloor, end = Offset(cornerFloor.x, 0f), strokeWidth = 6f
    )

    // Sconces
    val sconceAlpha = max(palette.nightFactor, palette.duskGlowFactor * 0.45f)
    listOf(projection.project(0f, 2.95f, 1.90f), projection.project(3.05f, 0f, 1.95f)).forEach { c ->
        drawIsoBox(projection, 0f, 0f, 0f, 0f, 0f, 0f, Color.Transparent, Color.Transparent, Color.Transparent, Color.Transparent)
        drawRoundRect(
            color = Color(0xFF8C6239),
            topLeft = Offset(c.x - tileW * 0.035f, c.y - tileW * 0.02f),
            size = Size(tileW * 0.07f, tileW * 0.09f),
            cornerRadius = CornerRadius(4f, 4f)
        )
        if (sconceAlpha > 0.05f) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFFDE68A).copy(alpha = 0.30f * sconceAlpha), Color.Transparent), c, tileW * 0.9f
                ),
                radius = tileW * 0.9f, center = c
            )
            drawCircle(Color(0xFFFEF3C7).copy(alpha = 0.9f * sconceAlpha), radius = tileW * 0.022f, center = c)
        }
    }

    // ---- Window on left wall ----
    val winStartGy = 0.58f
    val winEndGy = 2.42f
    val winZBottom = 0.86f
    val winZTop = 2.12f
    if (projection.project(0f, winStartGy, winZBottom).x > 16f) {
        val w0 = projection.project(0f, winStartGy, winZBottom)
        val w1 = projection.project(0f, winEndGy, winZBottom)
        val w2 = projection.project(0f, winEndGy, winZTop)
        val w3 = projection.project(0f, winStartGy, winZTop)
        val glass = quad(w0, w1, w2, w3)
        // Deep reveal frame
        drawPath(
            quad(
                projection.project(0f, winStartGy - 0.07f, winZBottom - 0.07f),
                projection.project(0f, winEndGy + 0.07f, winZBottom - 0.07f),
                projection.project(0f, winEndGy + 0.07f, winZTop + 0.07f),
                projection.project(0f, winStartGy - 0.07f, winZTop + 0.07f)
            ),
            Color(0xFFE2E8F0).copy(alpha = 0.85f - palette.nightFactor * 0.45f)
        )
        drawPath(glass, brush = Brush.verticalGradient(listOf(palette.windowSkyTop, palette.windowSkyBottom), w3.y, w1.y))

        // Distant Cairo skyline silhouette
        val skyline = Path().apply {
            val heights = floatArrayOf(0.18f, 0.30f, 0.22f, 0.40f, 0.26f, 0.34f, 0.20f, 0.28f, 0.16f)
            val step = (winEndGy - winStartGy) / heights.size
            moveTo(w0.x, w0.y)
            heights.forEachIndexed { i, h ->
                val z = winZBottom + (winZTop - winZBottom) * h * 0.55f
                val a = projection.project(0f, winStartGy + i * step, z)
                val b = projection.project(0f, winStartGy + (i + 1) * step, z)
                lineTo(a.x, a.y); lineTo(b.x, b.y)
            }
            lineTo(w1.x, w1.y); close()
        }
        drawPath(skyline, lerp(Color(0xFF94A3B8), Color(0xFF0B1224), palette.nightFactor).copy(alpha = 0.55f))
        if (palette.nightFactor > 0.4f) {
            for (i in 0 until 7) {
                val p = projection.project(0f, winStartGy + 0.18f + i * 0.24f, winZBottom + 0.10f + (i % 3) * 0.06f)
                drawCircle(Color(0xFFFDE68A).copy(alpha = palette.nightFactor * 0.8f), radius = 1.6f, center = p)
            }
        }

        if (palette.nightFactor > 0.20f) {
            val skyVis = ((palette.nightFactor - 0.20f) / 0.80f).coerceIn(0f, 1f)
            listOf(0.78f to 0.80f, 1.06f to 0.62f, 1.34f to 0.84f, 1.68f to 0.72f, 2.04f to 0.84f, 2.24f to 0.56f)
                .forEachIndexed { idx, (gyC, zF) ->
                    val pt = projection.project(0f, gyC, winZBottom + (winZTop - winZBottom) * zF)
                    val tw = 0.45f + 0.55f * abs(sin((phase + idx * 0.19f) * PI.toFloat() * 2f))
                    drawCircle(Color(0xFFFEF3C7).copy(alpha = skyVis * tw), if (idx % 2 == 0) 2.2f else 1.5f, pt)
                }
            val moonPt = projection.project(0f, 1.02f, winZBottom + (winZTop - winZBottom) * 0.72f)
            val moonR = (tileH * 0.13f).coerceIn(5.5f, 10.5f)
            drawCircle(Color(0xFFFEF3C7).copy(alpha = skyVis * 0.25f), moonR * 2f, moonPt)
            drawCircle(Color(0xFFFEF3C7).copy(alpha = skyVis), moonR, moonPt)
            drawCircle(palette.windowSkyTop.copy(alpha = skyVis), moonR * 0.82f, Offset(moonPt.x + moonR * 0.38f, moonPt.y - moonR * 0.22f))
        }

        drawPath(
            quad(
                projection.project(0f, winStartGy + 0.32f, winZTop - 0.08f),
                projection.project(0f, winStartGy + 0.68f, winZTop - 0.08f),
                projection.project(0f, winStartGy + 0.42f, winZBottom + 0.08f),
                projection.project(0f, winStartGy + 0.14f, winZBottom + 0.08f)
            ),
            Color.White.copy(alpha = (0.36f - palette.nightFactor * 0.22f).coerceAtLeast(0f))
        )

        val midGy = (winStartGy + winEndGy) * 0.5f
        drawLine(WindowFrameDark, projection.project(0f, midGy, winZBottom), projection.project(0f, midGy, winZTop), 3f)
        val mHz = winZBottom + (winZTop - winZBottom) * 0.55f
        drawLine(WindowFrameDark, projection.project(0f, winStartGy, mHz), projection.project(0f, winEndGy, mHz), 2.4f)
        drawPath(glass, WindowFrameDark, style = Stroke(width = 4.5f, join = StrokeJoin.Round))

        drawIsoBox(
            projection, 0f, winStartGy - 0.06f, 0.09f, (winEndGy - winStartGy) + 0.12f,
            winZBottom - 0.06f, winZBottom + 0.02f,
            Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF475569), WindowFrameDark
        )
    }

    // ---- Framed art on left wall ----
    val artGy0 = 3.05f; val artGy1 = 3.75f; val artZ0 = 1.25f; val artZ1 = 1.85f
    if (projection.project(0f, artGy1, artZ0).x > 16f) {
        val a0 = projection.project(0f, artGy0, artZ0); val a1 = projection.project(0f, artGy1, artZ0)
        val a2 = projection.project(0f, artGy1, artZ1); val a3 = projection.project(0f, artGy0, artZ1)
        drawPath(quad(a0, a1, a2, a3), brush = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFF0F766E)), a3, a1))
        // pyramid motif
        val pb0 = projection.project(0f, artGy0 + 0.12f, artZ0 + 0.06f)
        val pb1 = projection.project(0f, artGy1 - 0.12f, artZ0 + 0.06f)
        val pt = projection.project(0f, (artGy0 + artGy1) / 2f, artZ1 - 0.14f)
        drawPath(Path().apply { moveTo(pb0.x, pb0.y); lineTo(pt.x, pt.y); lineTo(pb1.x, pb1.y); close() }, Color(0xFFFDE68A).copy(alpha = 0.9f))
        drawPath(quad(a0, a1, a2, a3), Color(0xFF3B2416), style = Stroke(width = 4f, join = StrokeJoin.Round))
    }

    // ---- Whiteboard on right wall ----
    val brdStartGx = 0.58f; val brdEndGx = 2.08f; val brdZBottom = 0.96f; val brdZTop = 1.98f
    if (projection.project(brdStartGx, 0f, brdZBottom).x < size.width - 16f) {
        val b0 = projection.project(brdStartGx, 0f, brdZBottom)
        val b1 = projection.project(brdEndGx, 0f, brdZBottom)
        val b2 = projection.project(brdEndGx, 0f, brdZTop)
        val b3 = projection.project(brdStartGx, 0f, brdZTop)
        val boardPath = quad(b0, b1, b2, b3)
        drawPath(boardPath, palette.boardSurface)
        // Chart lines
        val c0 = projection.project(brdStartGx + 0.15f, 0f, brdZTop - 0.14f)
        val c1 = projection.project(brdEndGx - 0.15f, 0f, brdZTop - 0.14f)
        drawLine(Color(0xFF0F766E).copy(alpha = 0.6f), c0, c1, 2f, cap = StrokeCap.Round)
        val notes = listOf(Color(0xFFFDE68A), Color(0xFFA7F3D0), Color(0xFFFBCFE8))
        notes.forEachIndexed { idx, col ->
            val nx0 = brdStartGx + 0.18f + idx * 0.42f
            val nx1 = nx0 + 0.28f
            val nz0 = brdZBottom + 0.34f
            val nz1 = nz0 + 0.34f
            drawPath(
                quad(projection.project(nx0, 0f, nz0), projection.project(nx1, 0f, nz0),
                    projection.project(nx1, 0f, nz1), projection.project(nx0, 0f, nz1)),
                col.copy(alpha = 0.88f)
            )
        }
        drawPath(boardPath, BoardFrame, style = Stroke(width = 3.8f, join = StrokeJoin.Round))
        drawIsoBox(
            projection, brdStartGx + 0.10f, 0f, (brdEndGx - brdStartGx) - 0.20f, 0.08f,
            brdZBottom - 0.05f, brdZBottom,
            Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF475569), BoardFrame
        )
    }

    // ---- Wall clock (Cairo time) ----
    val clockCx = 2.55f; val clockCz = 1.66f; val clockR = 0.23f
    val clockCenter = projection.project(clockCx, 0f, clockCz)
    if (clockCenter.x < size.width - 16f) {
        fun clockPt(angle: Float, r: Float) =
            projection.project(clockCx + r * sin(angle), 0f, clockCz + r * cos(angle))
        val face = Path().apply {
            for (i in 0..36) {
                val p = clockPt(i / 36f * 2f * PI.toFloat(), clockR)
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
        drawPath(face, palette.clockFace)
        drawPath(face, Color(0xFF334155), style = Stroke(width = 3.2f))
        for (i in 0 until 12) {
            val a = i / 12f * 2f * PI.toFloat()
            drawLine(Color(0xFF475569), clockPt(a, clockR * 0.80f), clockPt(a, clockR * 0.92f), if (i % 3 == 0) 2.2f else 1.2f)
        }
        val minuteOfDay = EgyptOfficeLighting.currentCairoMinuteOfDay()
        val hourA = ((minuteOfDay / 60f) % 12f) / 12f * 2f * PI.toFloat()
        val minA = (minuteOfDay % 60f) / 60f * 2f * PI.toFloat()
        drawLine(Color(0xFF1E293B), clockCenter, clockPt(hourA, clockR * 0.50f), 3f, cap = StrokeCap.Round)
        drawLine(Color(0xFF1E293B), clockCenter, clockPt(minA, clockR * 0.75f), 2f, cap = StrokeCap.Round)
        drawCircle(Color(0xFFB91C1C), radius = 2.6f, center = clockCenter)
    }

    // ---- Bookshelf against right wall ----
    val shGx = 3.35f
    if (projection.project(shGx, 0f, 0f).x < size.width - 10f) {
        val shW = 0.95f; val shD = 0.32f; val shH = 1.70f
        drawIsoShadow(projection, shGx - 0.03f, 0.02f, shW + 0.06f, shD + 0.06f, palette.softFloorShadow)
        drawIsoBox(projection, shGx, 0.02f, shW, shD, 0f, shH, palette.deskTop, palette.deskLeft, palette.deskRight, DeskEdge)
        val bookColors = listOf(Color(0xFF0F766E), Color(0xFFB45309), Color(0xFF1D4ED8), Color(0xFFBE123C), Color(0xFF65A30D))
        for (shelf in 0 until 3) {
            val z0 = 0.18f + shelf * 0.52f
            drawIsoBox(projection, shGx + 0.03f, shD + 0.015f, shW - 0.06f, 0.012f, z0 - 0.03f, z0,
                palette.deskHighlight, palette.deskLeft, palette.deskRight, DeskEdge)
            var x = shGx + 0.06f
            var i = shelf
            while (x < shGx + shW - 0.12f) {
                val bw = 0.06f + (i % 3) * 0.015f
                val bh = 0.28f + (i % 4) * 0.04f
                val col = bookColors[i % bookColors.size]
                drawIsoBox(projection, x, shD - 0.04f, bw, 0.05f, z0, z0 + bh, col, col, col.copy(alpha = 0.8f), Color(0x55000000))
                x += bw + 0.012f
                i++
            }
        }
    }
}

private fun DrawScope.drawWorkstation(
    projection: IsoProjection, node: IsoDeskNode, phase: Float,
    tileW: Float, tileH: Float, palette: OfficeLightingPalette
) {
    val gx = node.gridX
    val gy = node.gridY
    val deskW = if (node.facingLeftWall) DESK_SHORT else DESK_LONG
    val deskD = if (node.facingLeftWall) DESK_LONG else DESK_SHORT
    val deskTopZ = 0.76f
    val deskLegTopZ = 0.72f
    val chairSeatZ = 0.48f
    val typingWave = sin(phase * 2f * PI.toFloat() * 4f)
    val shirtColor = EmployeeShirtPalette[node.employee.colorIndex % EmployeeShirtPalette.size]
    val hairColor = EmployeeHairPalette[node.employee.colorIndex % EmployeeHairPalette.size]

    // 1. Soft floor shadow under the workstation
    drawIsoShadow(projection, gx - 0.06f, gy - 0.06f, deskW + 0.14f, deskD + 0.14f, palette.softFloorShadow)

    // 2. Legs
    val legW = 0.05f
    listOf(
        gx + 0.03f to gy + 0.03f,
        gx + deskW - legW - 0.03f to gy + 0.03f,
        gx + 0.03f to gy + deskD - legW - 0.03f,
        gx + deskW - legW - 0.03f to gy + deskD - legW - 0.03f
    ).forEach { (lx, ly) ->
        drawIsoBox(projection, lx, ly, legW, legW, 0f, deskLegTopZ,
            DeskLegDark, DeskLegDark, Color(0xFF1A2330), Color(0xFF0F172A))
    }

    // Drawer cabinet
    val drawerGx = if (node.facingLeftWall) gx + 0.09f else gx + 0.08f
    val drawerGy = if (node.facingLeftWall) gy + 0.08f else gy + 0.09f
    val drawerW = if (node.facingLeftWall) 0.52f else 0.36f
    val drawerD = if (node.facingLeftWall) 0.36f else 0.52f
    drawIsoBox(projection, drawerGx, drawerGy, drawerW, drawerD, 0.04f, deskLegTopZ,
        palette.drawerTop, palette.drawerLeft, palette.drawerRight, DeskEdge)

    // 3. Chair base + legs
    val chairGx = if (node.facingLeftWall) gx + 0.96f else gx + 0.66f
    val chairGy = if (node.facingLeftWall) gy + 0.66f else gy + 0.96f
    drawEmployeeChairBaseAndLegs(projection, chairGx, chairGy, node.facingLeftWall, chairSeatZ, tileW, tileH, palette)

    // 4. Tabletop
    drawIsoBox(projection, gx, gy, deskW, deskD, deskLegTopZ, deskTopZ,
        palette.deskTop, palette.deskLeft, palette.deskRight, DeskEdge)
    val t00 = projection.project(gx, gy, deskTopZ)
    drawLine(palette.deskHighlight, t00, projection.project(gx + deskW, gy, deskTopZ), 1.6f)
    drawLine(palette.deskHighlight, t00, projection.project(gx, gy + deskD, deskTopZ), 1.6f)

    // 5. Desk mat
    val mz = deskTopZ + 0.004f
    val matPath = if (node.facingLeftWall) quad(
        projection.project(gx + 0.28f, gy + 0.34f, mz), projection.project(gx + 0.64f, gy + 0.34f, mz),
        projection.project(gx + 0.64f, gy + 1.06f, mz), projection.project(gx + 0.28f, gy + 1.06f, mz)
    ) else quad(
        projection.project(gx + 0.34f, gy + 0.28f, mz), projection.project(gx + 1.06f, gy + 0.28f, mz),
        projection.project(gx + 1.06f, gy + 0.64f, mz), projection.project(gx + 0.34f, gy + 0.64f, mz)
    )
    drawPath(matPath, DeskMatColor)

    val glowCenter = if (node.facingLeftWall) projection.project(gx + 0.42f, gy + 0.66f, deskTopZ + 0.01f)
                     else projection.project(gx + 0.66f, gy + 0.42f, deskTopZ + 0.01f)
    val glowAlpha = 0.16f + palette.nightFactor * 0.20f + 0.06f * (0.5f + 0.5f * typingWave)
    val glowR = tileW * (0.26f + palette.nightFactor * 0.09f)
    drawCircle(
        brush = Brush.radialGradient(listOf(MonitorGlowTint.copy(alpha = glowAlpha), Color.Transparent), glowCenter, glowR),
        radius = glowR, center = glowCenter
    )

    // Keyboard, mouse, mug, desk lamp
    val lampGx: Float
    val lampGy: Float
    if (node.facingLeftWall) {
        drawIsoBox(projection, gx + 0.35f, gy + 0.44f, 0.14f, 0.42f, deskTopZ, deskTopZ + 0.03f,
            Color(0xFF334155), KeyboardColor, Color(0xFF0F172A), Color(0xFF0F172A))
        drawIsoBox(projection, gx + 0.39f, gy + 0.92f, 0.10f, 0.08f, deskTopZ, deskTopZ + 0.03f,
            Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))
        drawIsoBox(projection, gx + 0.42f, gy + 0.15f, 0.08f, 0.08f, deskTopZ, deskTopZ + 0.09f,
            Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8))
        lampGx = gx + 0.14f; lampGy = gy + 1.18f
    } else {
        drawIsoBox(projection, gx + 0.44f, gy + 0.35f, 0.42f, 0.14f, deskTopZ, deskTopZ + 0.03f,
            Color(0xFF334155), KeyboardColor, Color(0xFF0F172A), Color(0xFF0F172A))
        drawIsoBox(projection, gx + 0.92f, gy + 0.39f, 0.08f, 0.10f, deskTopZ, deskTopZ + 0.03f,
            Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))
        drawIsoBox(projection, gx + 0.15f, gy + 0.42f, 0.08f, 0.08f, deskTopZ, deskTopZ + 0.09f,
            Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8))
        lampGx = gx + 1.18f; lampGy = gy + 0.14f
    }
    // Desk lamp
    drawIsoBox(projection, lampGx, lampGy, 0.10f, 0.10f, deskTopZ, deskTopZ + 0.02f,
        Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))
    val lampBase = projection.project(lampGx + 0.05f, lampGy + 0.05f, deskTopZ + 0.02f)
    val lampHead = projection.project(lampGx + 0.05f, lampGy + 0.05f, deskTopZ + 0.36f)
    drawLine(Color(0xFF334155), lampBase, lampHead, (tileW * 0.014f).coerceAtLeast(1.6f))
    drawCircle(Color(0xFF0F766E), radius = tileW * 0.032f, center = lampHead)
    val lampOn = max(palette.nightFactor, palette.duskGlowFactor * 0.5f)
    if (lampOn > 0.05f) {
        val pool = projection.project(lampGx + 0.05f, lampGy + 0.05f, deskTopZ)
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFFFDE68A).copy(alpha = 0.32f * lampOn), Color.Transparent), pool, tileW * 0.32f),
            radius = tileW * 0.32f, center = pool
        )
        drawCircle(Color(0xFFFEF3C7).copy(alpha = lampOn), radius = tileW * 0.014f, center = Offset(lampHead.x, lampHead.y + tileW * 0.02f))
    }

    // Monitor
    val monBaseZ = deskTopZ
    val monBottom = monBaseZ + 0.11f
    val monTop = monBaseZ + 0.44f
    val cursorOn = (phase * 4f % 1f) < 0.5f
    if (node.facingLeftWall) {
        drawIsoBox(projection, gx + 0.08f, gy + 0.52f, 0.16f, 0.28f, monBaseZ, monBaseZ + 0.035f,
            Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A))
        drawIsoBox(projection, gx + 0.11f, gy + 0.63f, 0.06f, 0.07f, monBaseZ + 0.035f, monBottom + 0.03f,
            Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A))
        drawIsoBox(projection, gx + 0.12f, gy + 0.38f, 0.06f, 0.56f, monBottom, monTop,
            MonitorCasingTop, MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0B1120))
        val s1 = projection.project(gx + 0.182f, gy + 0.91f, monBottom + 0.035f)
        val s3 = projection.project(gx + 0.182f, gy + 0.41f, monTop - 0.03f)
        drawPath(
            quad(projection.project(gx + 0.182f, gy + 0.41f, monBottom + 0.035f), s1,
                projection.project(gx + 0.182f, gy + 0.91f, monTop - 0.03f), s3),
            brush = Brush.linearGradient(listOf(MonitorScreenBright, MonitorScreenDark), start = s3, end = s1)
        )
        for (i in 0..2) {
            val lz = monTop - (0.09f + i * 0.07f)
            val endGy = gy + (0.76f - i * 0.07f)
            drawLine(Color.White.copy(alpha = 0.72f), projection.project(gx + 0.184f, gy + 0.45f, lz),
                projection.project(gx + 0.184f, endGy, lz), 1.4f, cap = StrokeCap.Round)
            if (i == 2 && cursorOn) {
                drawLine(Color.White, projection.project(gx + 0.184f, endGy + 0.03f, lz - 0.02f),
                    projection.project(gx + 0.184f, endGy + 0.03f, lz + 0.02f), 1.6f)
            }
        }
    } else {
        drawIsoBox(projection, gx + 0.52f, gy + 0.08f, 0.28f, 0.16f, monBaseZ, monBaseZ + 0.035f,
            Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A))
        drawIsoBox(projection, gx + 0.63f, gy + 0.11f, 0.07f, 0.06f, monBaseZ + 0.035f, monBottom + 0.03f,
            Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A))
        drawIsoBox(projection, gx + 0.38f, gy + 0.12f, 0.56f, 0.06f, monBottom, monTop,
            MonitorCasingTop, MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0B1120))
        val s1 = projection.project(gx + 0.91f, gy + 0.182f, monBottom + 0.035f)
        val s3 = projection.project(gx + 0.41f, gy + 0.182f, monTop - 0.03f)
        drawPath(
            quad(projection.project(gx + 0.41f, gy + 0.182f, monBottom + 0.035f), s1,
                projection.project(gx + 0.91f, gy + 0.182f, monTop - 0.03f), s3),
            brush = Brush.linearGradient(listOf(MonitorScreenBright, MonitorScreenDark), start = s3, end = s1)
        )
        for (i in 0..2) {
            val lz = monTop - (0.09f + i * 0.07f)
            val endGx = gx + (0.76f - i * 0.07f)
            drawLine(Color.White.copy(alpha = 0.72f), projection.project(gx + 0.45f, gy + 0.184f, lz),
                projection.project(endGx, gy + 0.184f, lz), 1.4f, cap = StrokeCap.Round)
            if (i == 2 && cursorOn) {
                drawLine(Color.White, projection.project(endGx + 0.03f, gy + 0.184f, lz - 0.02f),
                    projection.project(endGx + 0.03f, gy + 0.184f, lz + 0.02f), 1.6f)
            }
        }
    }

    // 6. Upper body + chair back
    val kbGx = if (node.facingLeftWall) gx + 0.42f else gx + 0.65f
    val kbGy = if (node.facingLeftWall) gy + 0.65f else gy + 0.42f
    drawEmployeeUpperBodyAndChairBack(
        projection, chairGx, chairGy, node.facingLeftWall, kbGx, kbGy,
        chairSeatZ, deskTopZ, shirtColor, hairColor, typingWave, tileW, palette
    )

    // 7. Nameplate (same anchor used for its tap area)
    val plateGx = gx + if (node.facingLeftWall) 0.60f else 0.70f
    val plateGy = gy + if (node.facingLeftWall) 0.70f else 0.60f
    drawNameplate(projection, plateGx, plateGy, 1.66f, deskTitle(node.employee), deskSubtitle(node.employee), shirtColor, tileW, palette)
}

private fun DrawScope.drawEmployeeChairBaseAndLegs(
    projection: IsoProjection, chairGx: Float, chairGy: Float, facingLeftWall: Boolean,
    chairSeatZ: Float, tileW: Float, tileH: Float, palette: OfficeLightingPalette
) {
    val sc = projection.project(chairGx + 0.03f, chairGy + 0.03f, 0f)
    drawOval(palette.characterShadow, Offset(sc.x - tileW * 0.22f, sc.y - tileH * 0.22f), Size(tileW * 0.44f, tileH * 0.44f))

    val baseCenter = projection.project(chairGx, chairGy, 0.03f)
    listOf(-0.17f to -0.11f, 0.17f to -0.11f, -0.15f to 0.14f, 0.15f to 0.14f, 0f to 0.19f).forEach { (ox, oy) ->
        val w = projection.project(chairGx + ox, chairGy + oy, 0f)
        drawLine(Color(0xFF1E293B), baseCenter, w, (tileW * 0.02f).coerceAtLeast(2f), cap = StrokeCap.Round)
        drawCircle(Color(0xFF0F172A), (tileW * 0.016f).coerceAtLeast(1.8f), w)
    }
    drawLine(Color(0xFF334155), baseCenter, projection.project(chairGx, chairGy, chairSeatZ - 0.04f), (tileW * 0.03f).coerceAtLeast(2.8f))

    drawIsoBox(projection, chairGx - 0.20f, chairGy - 0.20f, 0.40f, 0.40f, chairSeatZ - 0.06f, chairSeatZ,
        ChairSeatTop, ChairSeatLeft, ChairSeatRight, Color(0xFF0F172A))

    val legStroke = (tileW * 0.056f).coerceAtLeast(4f)
    fun leg(hip: Offset, knee: Offset, foot: Offset) {
        drawLine(PantsDark, hip, knee, legStroke, cap = StrokeCap.Round)
        drawLine(PantsDark, knee, foot, legStroke * 0.9f, cap = StrokeCap.Round)
        drawOval(ShoeDark, Offset(foot.x - legStroke * 0.6f, foot.y - legStroke * 0.4f), Size(legStroke * 1.2f, legStroke * 0.8f))
    }
    if (facingLeftWall) {
        leg(projection.project(chairGx - 0.06f, chairGy - 0.10f, chairSeatZ + 0.04f),
            projection.project(chairGx - 0.30f, chairGy - 0.11f, chairSeatZ + 0.02f),
            projection.project(chairGx - 0.32f, chairGy - 0.11f, 0.04f))
        leg(projection.project(chairGx - 0.06f, chairGy + 0.10f, chairSeatZ + 0.04f),
            projection.project(chairGx - 0.30f, chairGy + 0.09f, chairSeatZ + 0.02f),
            projection.project(chairGx - 0.32f, chairGy + 0.09f, 0.04f))
    } else {
        leg(projection.project(chairGx - 0.10f, chairGy - 0.06f, chairSeatZ + 0.04f),
            projection.project(chairGx - 0.11f, chairGy - 0.30f, chairSeatZ + 0.02f),
            projection.project(chairGx - 0.11f, chairGy - 0.32f, 0.04f))
        leg(projection.project(chairGx + 0.10f, chairGy - 0.06f, chairSeatZ + 0.04f),
            projection.project(chairGx + 0.09f, chairGy - 0.30f, chairSeatZ + 0.02f),
            projection.project(chairGx + 0.09f, chairGy - 0.32f, 0.04f))
    }
}

private fun DrawScope.drawEmployeeUpperBodyAndChairBack(
    projection: IsoProjection, chairGx: Float, chairGy: Float, facingLeftWall: Boolean,
    keyboardGx: Float, keyboardGy: Float, chairSeatZ: Float, deskTopZ: Float,
    shirtColor: Color, hairColor: Color, typingWave: Float, tileW: Float, palette: OfficeLightingPalette
) {
    val shoulderZ = chairSeatZ + 0.58f
    val pelvisZ = chairSeatZ + 0.04f
    val armStroke = (tileW * 0.046f).coerceAtLeast(3.5f)
    val bobL = 0.02f * typingWave
    val bobR = -0.02f * typingWave

    val shoulderCenter = if (facingLeftWall) projection.project(chairGx - 0.03f, chairGy, shoulderZ)
                         else projection.project(chairGx, chairGy - 0.03f, shoulderZ)
    val pelvisCenter = projection.project(chairGx + 0.01f, chairGy + 0.01f, pelvisZ)

    val shFar: Offset; val shNear: Offset; val elbowFar: Offset; val handFar: Offset; val elbowNear: Offset; val handNear: Offset
    if (facingLeftWall) {
        shFar = projection.project(chairGx - 0.04f, chairGy - 0.15f, shoulderZ - 0.03f)
        elbowFar = projection.project(chairGx - 0.19f, chairGy - 0.19f, chairSeatZ + 0.30f)
        handFar = projection.project(keyboardGx + 0.02f, keyboardGy - 0.13f, deskTopZ + 0.04f + bobL)
        shNear = projection.project(chairGx - 0.01f, chairGy + 0.15f, shoulderZ - 0.03f)
        elbowNear = projection.project(chairGx - 0.17f, chairGy + 0.19f, chairSeatZ + 0.30f)
        handNear = projection.project(keyboardGx + 0.02f, keyboardGy + 0.13f, deskTopZ + 0.04f + bobR)
    } else {
        shFar = projection.project(chairGx - 0.15f, chairGy - 0.04f, shoulderZ - 0.03f)
        elbowFar = projection.project(chairGx - 0.19f, chairGy - 0.19f, chairSeatZ + 0.30f)
        handFar = projection.project(keyboardGx - 0.13f, keyboardGy + 0.02f, deskTopZ + 0.04f + bobL)
        shNear = projection.project(chairGx + 0.15f, chairGy - 0.01f, shoulderZ - 0.03f)
        elbowNear = projection.project(chairGx + 0.19f, chairGy - 0.17f, chairSeatZ + 0.30f)
        handNear = projection.project(keyboardGx + 0.13f, keyboardGy + 0.02f, deskTopZ + 0.04f + bobR)
    }
    val sleeveShade = lerp(shirtColor, Color.Black, 0.18f)

    drawLine(sleeveShade, shFar, elbowFar, armStroke, cap = StrokeCap.Round)
    drawLine(sleeveShade, elbowFar, handFar, armStroke * 0.9f, cap = StrokeCap.Round)
    drawCircle(SkinShade, armStroke * 0.52f, handFar)

    val torsoW = tileW * 0.145f
    val torsoTopY = shoulderCenter.y - tileW * 0.02f
    val torsoBotY = pelvisCenter.y + tileW * 0.02f
    val torsoPath = Path().apply {
        moveTo(shoulderCenter.x - torsoW * 0.52f, torsoTopY + torsoW * 0.25f)
        quadraticTo(shoulderCenter.x, torsoTopY - torsoW * 0.18f, shoulderCenter.x + torsoW * 0.52f, torsoTopY + torsoW * 0.25f)
        lineTo(pelvisCenter.x + torsoW * 0.40f, torsoBotY)
        quadraticTo(pelvisCenter.x, torsoBotY + torsoW * 0.16f, pelvisCenter.x - torsoW * 0.40f, torsoBotY)
        close()
    }
    drawPath(torsoPath, shirtColor)
    drawPath(
        Path().apply {
            moveTo(shoulderCenter.x + torsoW * 0.04f, torsoTopY)
            lineTo(shoulderCenter.x + torsoW * 0.50f, torsoTopY + torsoW * 0.25f)
            lineTo(pelvisCenter.x + torsoW * 0.38f, torsoBotY)
            lineTo(pelvisCenter.x + torsoW * 0.04f, torsoBotY + torsoW * 0.05f)
            close()
        },
        Color.Black.copy(alpha = 0.14f)
    )
    // Collar
    drawPath(
        Path().apply {
            moveTo(shoulderCenter.x - torsoW * 0.18f, torsoTopY + torsoW * 0.05f)
            lineTo(shoulderCenter.x, torsoTopY + torsoW * 0.32f)
            lineTo(shoulderCenter.x + torsoW * 0.18f, torsoTopY + torsoW * 0.05f)
            close()
        },
        Color.White.copy(alpha = 0.55f)
    )

    drawLine(shirtColor, shNear, elbowNear, armStroke, cap = StrokeCap.Round)
    drawLine(shirtColor, elbowNear, handNear, armStroke * 0.9f, cap = StrokeCap.Round)
    drawCircle(SkinTone, armStroke * 0.52f, handNear)

    val headCenter = if (facingLeftWall) projection.project(chairGx - 0.06f, chairGy, chairSeatZ + 0.80f)
                     else projection.project(chairGx, chairGy - 0.06f, chairSeatZ + 0.80f)
    val headR = tileW * 0.068f
    drawLine(SkinShade, shoulderCenter, Offset(headCenter.x, headCenter.y + headR * 0.55f), headR * 0.62f, cap = StrokeCap.Round)
    val backBiasX = if (facingLeftWall) headR * 0.14f else -headR * 0.14f
    drawCircle(hairColor, headR * 1.07f, Offset(headCenter.x + backBiasX, headCenter.y - headR * 0.16f))
    drawCircle(SkinTone, headR, headCenter)
    val glowX = if (facingLeftWall) -headR * 0.26f else headR * 0.26f
    drawCircle(MonitorGlowTint.copy(alpha = 0.12f + palette.nightFactor * 0.10f), headR * 0.65f, Offset(headCenter.x + glowX, headCenter.y + headR * 0.04f))
    drawOval(hairColor, Offset(headCenter.x - headR * 0.94f, headCenter.y - headR * 1.12f), Size(headR * 1.88f, headR * 0.84f))
    val eyeX = if (facingLeftWall) -headR * 0.42f else headR * 0.42f
    drawCircle(Color(0xFF1E293B), (headR * 0.11f).coerceAtLeast(1.4f), Offset(headCenter.x + eyeX, headCenter.y - headR * 0.04f))
    val earX = if (facingLeftWall) headR * 0.55f else -headR * 0.55f
    drawCircle(SkinShade, headR * 0.22f, Offset(headCenter.x + earX, headCenter.y + headR * 0.05f))

    if (facingLeftWall) {
        drawIsoBox(projection, chairGx + 0.14f, chairGy - 0.17f, 0.07f, 0.34f, chairSeatZ + 0.04f, chairSeatZ + 0.54f,
            ChairBackTop, ChairBackLeft, ChairBackRight, Color(0xFF0F172A))
    } else {
        drawIsoBox(projection, chairGx - 0.17f, chairGy + 0.14f, 0.34f, 0.07f, chairSeatZ + 0.04f, chairSeatZ + 0.54f,
            ChairBackTop, ChairBackLeft, ChairBackRight, Color(0xFF0F172A))
    }
}

private fun DrawScope.drawLoungeCorner(scene: IsoScene, phase: Float, palette: OfficeLightingPalette) {
    val projection = scene.projection
    val tileW = projection.tileW
    val tileH = projection.tileH
    val lx = scene.loungeX
    val ly = scene.loungeY
    val rugW = 2.38f
    val rugD = 1.92f

    val rugOuter = quad(
        projection.project(lx - 0.14f, ly - 0.14f, 0f), projection.project(lx + rugW, ly - 0.14f, 0f),
        projection.project(lx + rugW, ly + rugD, 0f), projection.project(lx - 0.14f, ly + rugD, 0f)
    )
    drawPath(rugOuter, palette.rugBase)
    drawPath(rugOuter, palette.rugBorder, style = Stroke(width = 2.8f, join = StrokeJoin.Round))
    drawPath(
        quad(
            projection.project(lx - 0.02f, ly - 0.02f, 0f), projection.project(lx + rugW - 0.12f, ly - 0.02f, 0f),
            projection.project(lx + rugW - 0.12f, ly + rugD - 0.12f, 0f), projection.project(lx - 0.02f, ly + rugD - 0.12f, 0f)
        ),
        palette.rugInner
    )
    // Rug pattern diamond
    val rc = projection.project(lx + rugW * 0.45f, ly + rugD * 0.45f, 0f)
    val dW = tileW * 0.45f; val dH = tileH * 0.45f
    drawPath(
        Path().apply { moveTo(rc.x, rc.y - dH); lineTo(rc.x + dW, rc.y); lineTo(rc.x, rc.y + dH); lineTo(rc.x - dW, rc.y); close() },
        palette.rugBorder.copy(alpha = 0.55f), style = Stroke(width = 2f)
    )

    drawPottedPlant(projection, lx - 0.16f, ly + 0.06f, tileW, tileH, palette)

    drawIsoShadow(projection, lx + 0.14f, ly - 0.02f, 1.44f, 0.68f, palette.softFloorShadow)
    drawIsoSofa(projection, lx + 0.16f, ly, 1.40f, 0.64f, true, palette)
    drawIsoShadow(projection, lx + 1.63f, ly + 0.40f, 0.68f, 1.26f, palette.softFloorShadow)
    drawIsoSofa(projection, lx + 1.66f, ly + 0.44f, 0.64f, 1.22f, false, palette)

    scene.idleNodes.forEachIndexed { idx, node ->
        val sway = (phase - 0.5f) * 0.03f * if (idx % 2 == 0) 1f else -1f
        val shirt = EmployeeShirtPalette[node.employee.colorIndex % EmployeeShirtPalette.size]
        val hair = EmployeeHairPalette[node.employee.colorIndex % EmployeeHairPalette.size]
        drawRestingEmployee(projection, node.seatGx, node.seatGy, node.onLeftSofa, shirt, hair, sway, tileW)
        drawNameplate(projection, node.seatGx, node.seatGy, 1.50f, node.employee.track.name, "استراحة", shirt, tileW * 0.90f, palette)
    }

    val ctGx = lx + 0.50f
    val ctGy = ly + 0.92f
    drawIsoShadow(projection, ctGx, ctGy, 0.78f, 0.56f, palette.softFloorShadow)
    drawIsoBox(projection, ctGx + 0.08f, ctGy + 0.08f, 0.62f, 0.40f, 0f, 0.30f,
        palette.coffeeTableRight, palette.coffeeTableRight, Color(0xFF4A2E14), DeskEdge)
    drawIsoBox(projection, ctGx, ctGy, 0.78f, 0.54f, 0.28f, 0.37f,
        palette.coffeeTableTop, palette.coffeeTableLeft, palette.coffeeTableRight, DeskEdge)
    drawIsoBox(projection, ctGx + 0.20f, ctGy + 0.16f, 0.09f, 0.09f, 0.37f, 0.46f,
        Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8))
    drawIsoBox(projection, ctGx + 0.46f, ctGy + 0.28f, 0.09f, 0.09f, 0.37f, 0.46f,
        Color(0xFFFEF3C7), Color(0xFFFDE68A), Color(0xFFF59E0B), Color(0xFFB45309))
    // Steam from mug
    val steamBase = projection.project(ctGx + 0.245f, ctGy + 0.205f, 0.48f)
    for (i in 0..1) {
        val t = (phase + i * 0.5f) % 1f
        drawCircle(
            Color.White.copy(alpha = 0.35f * (1f - t)),
            radius = tileW * (0.015f + 0.02f * t),
            center = Offset(steamBase.x + sin(t * 6f) * tileW * 0.02f, steamBase.y - t * tileW * 0.18f)
        )
    }
}

private fun DrawScope.drawIsoSofa(
    projection: IsoProjection, gx: Float, gy: Float, w: Float, d: Float, backOnGy: Boolean, palette: OfficeLightingPalette
) {
    val seatZ = 0.42f; val backZ = 0.88f; val armZ = 0.60f
    val edge = Color(0xFF0E352A)
    if (backOnGy) {
        drawIsoBox(projection, gx, gy, w, 0.18f, seatZ * 0.45f, backZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
        drawIsoBox(projection, gx + 0.10f, gy + 0.16f, w - 0.20f, d - 0.16f, 0.04f, seatZ, palette.sofaTop, palette.sofaLeft, palette.sofaRight, edge)
        // Cushion seam
        drawLine(edge.copy(alpha = 0.5f), projection.project(gx + w / 2f, gy + 0.16f, seatZ), projection.project(gx + w / 2f, gy + d, seatZ), 1.4f)
        drawIsoBox(projection, gx, gy + 0.12f, 0.14f, d - 0.12f, 0.04f, armZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
        drawIsoBox(projection, gx + w - 0.14f, gy + 0.12f, 0.14f, d - 0.12f, 0.04f, armZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
    } else {
        drawIsoBox(projection, gx + w - 0.18f, gy, 0.18f, d, seatZ * 0.45f, backZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
        drawIsoBox(projection, gx, gy + 0.10f, w - 0.16f, d - 0.20f, 0.04f, seatZ, palette.sofaTop, palette.sofaLeft, palette.sofaRight, edge)
        drawLine(edge.copy(alpha = 0.5f), projection.project(gx, gy + d / 2f, seatZ), projection.project(gx + w - 0.16f, gy + d / 2f, seatZ), 1.4f)
        drawIsoBox(projection, gx, gy, w - 0.12f, 0.14f, 0.04f, armZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
        drawIsoBox(projection, gx, gy + d - 0.14f, w - 0.12f, 0.14f, 0.04f, armZ, palette.sofaBackTop, palette.sofaLeft, palette.sofaRight, edge)
    }
}

private fun DrawScope.drawRestingEmployee(
    projection: IsoProjection, gx: Float, gy: Float, facingFrontLeft: Boolean,
    shirtColor: Color, hairColor: Color, swayMeters: Float, tileW: Float
) {
    val seatZ = 0.42f
    val pelvis = projection.project(gx, gy, seatZ + 0.03f)
    val shoulder = projection.project(gx, gy, seatZ + 0.52f + swayMeters)
    val torsoW = tileW * 0.138f

    val kneeOffset = if (facingFrontLeft) 0.04f to 0.28f else -0.28f to 0.04f
    val legStroke = (tileW * 0.054f).coerceAtLeast(3.8f)
    listOf(-0.07f, 0.07f).forEach { side ->
        val sx = if (facingFrontLeft) side else 0f
        val sy = if (facingFrontLeft) 0f else side
        val p = projection.project(gx + sx, gy + sy, seatZ + 0.03f)
        val knee = projection.project(gx + sx + kneeOffset.first, gy + sy + kneeOffset.second, seatZ + 0.02f)
        val foot = projection.project(gx + sx + kneeOffset.first * 1.15f, gy + sy + kneeOffset.second * 1.15f, 0.04f)
        drawLine(PantsDark, p, knee, legStroke, cap = StrokeCap.Round)
        drawLine(PantsDark, knee, foot, legStroke * 0.9f, cap = StrokeCap.Round)
        drawCircle(ShoeDark, legStroke * 0.5f, foot)
    }

    val torsoTopY = shoulder.y - tileW * 0.02f
    val torsoBotY = pelvis.y + tileW * 0.02f
    drawPath(
        Path().apply {
            moveTo(shoulder.x - torsoW * 0.50f, torsoTopY + torsoW * 0.22f)
            quadraticTo(shoulder.x, torsoTopY - torsoW * 0.18f, shoulder.x + torsoW * 0.50f, torsoTopY + torsoW * 0.22f)
            lineTo(pelvis.x + torsoW * 0.38f, torsoBotY)
            quadraticTo(pelvis.x, torsoBotY + torsoW * 0.14f, pelvis.x - torsoW * 0.38f, torsoBotY)
            close()
        },
        shirtColor
    )

    val armStroke = (tileW * 0.042f).coerceAtLeast(3f)
    val handMid = Offset(pelvis.x, pelvis.y - tileW * 0.03f)
    drawLine(shirtColor, Offset(shoulder.x - torsoW * 0.45f, shoulder.y + tileW * 0.03f), handMid, armStroke, cap = StrokeCap.Round)
    drawLine(shirtColor, Offset(shoulder.x + torsoW * 0.45f, shoulder.y + tileW * 0.03f), handMid, armStroke, cap = StrokeCap.Round)
    drawCircle(SkinTone, armStroke * 0.52f, handMid)

    val headCenter = projection.project(gx, gy, seatZ + 0.72f + swayMeters)
    val headR = tileW * 0.064f
    drawLine(SkinShade, shoulder, Offset(headCenter.x, headCenter.y + headR * 0.55f), headR * 0.60f, cap = StrokeCap.Round)
    drawCircle(hairColor, headR * 1.07f, Offset(headCenter.x, headCenter.y - headR * 0.16f))
    drawCircle(SkinTone, headR, headCenter)
    drawOval(hairColor, Offset(headCenter.x - headR * 0.9f, headCenter.y - headR * 1.1f), Size(headR * 1.8f, headR * 0.8f))
}

private fun DrawScope.drawPottedPlant(
    projection: IsoProjection, gx: Float, gy: Float, tileW: Float, tileH: Float, palette: OfficeLightingPalette
) {
    drawIsoShadow(projection, gx - 0.03f, gy - 0.03f, 0.34f, 0.34f, palette.softFloorShadow)
    drawIsoBox(projection, gx, gy, 0.26f, 0.26f, 0f, 0.32f, Color(0xFF452712), PlantPotLeft, PlantPotRight, Color(0xFF451A03))
    val rimH = 0.35f
    drawIsoBox(projection, gx - 0.015f, gy - 0.015f, 0.29f, 0.29f, 0.29f, rimH, PlantPotTop, PlantPotLeft, PlantPotRight, Color(0xFF451A03))

    val potTop = projection.project(gx + 0.13f, gy + 0.13f, rimH)
    val leaf = tileH * 0.24f
    listOf(
        Triple(-0.95f, -1.25f, PlantLeafDark), Triple(0.95f, -1.15f, PlantLeafDark),
        Triple(-1.25f, -0.70f, PlantLeafDark), Triple(1.20f, -0.65f, PlantLeafDark),
        Triple(-0.55f, -1.95f, PlantLeafLight), Triple(0.55f, -1.85f, PlantLeafLight),
        Triple(0f, -2.35f, PlantLeafLight)
    ).forEach { (dx, dy, col) ->
        val tip = Offset(potTop.x + dx * leaf, potTop.y + dy * leaf)
        drawLine(Color(0xFF14532D), potTop, tip, (tileW * 0.016f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
        drawOval(col, Offset(tip.x - leaf * 0.58f, tip.y - leaf * 0.38f), Size(leaf * 1.16f, leaf * 0.76f))
        drawOval(Color.White.copy(alpha = 0.12f), Offset(tip.x - leaf * 0.40f, tip.y - leaf * 0.32f), Size(leaf * 0.5f, leaf * 0.3f))
    }
}

private fun DrawScope.drawIsoShadow(projection: IsoProjection, gx: Float, gy: Float, w: Float, d: Float, shadowColor: Color) {
    drawPath(
        quad(projection.project(gx, gy, 0f), projection.project(gx + w, gy, 0f),
            projection.project(gx + w, gy + d, 0f), projection.project(gx, gy + d, 0f)),
        shadowColor
    )
}

private fun DrawScope.drawIsoBox(
    projection: IsoProjection, gx: Float, gy: Float, w: Float, d: Float, zBottom: Float, zTop: Float,
    topColor: Color, leftColor: Color, rightColor: Color, edgeColor: Color
) {
    if (w <= 0f || d <= 0f) return
    val t00 = projection.project(gx, gy, zTop)
    val t10 = projection.project(gx + w, gy, zTop)
    val t11 = projection.project(gx + w, gy + d, zTop)
    val t01 = projection.project(gx, gy + d, zTop)
    val b10 = projection.project(gx + w, gy, zBottom)
    val b11 = projection.project(gx + w, gy + d, zBottom)
    val b01 = projection.project(gx, gy + d, zBottom)

    val topFace = quad(t00, t10, t11, t01)
    val frontLeft = quad(t01, t11, b11, b01)
    val frontRight = quad(t11, t10, b10, b11)
    drawPath(frontLeft, leftColor)
    drawPath(frontRight, rightColor)
    drawPath(topFace, topColor)

    val edgeStroke = Stroke(width = 1.2f, join = StrokeJoin.Round)
    drawPath(frontLeft, edgeColor, style = edgeStroke)
    drawPath(frontRight, edgeColor, style = edgeStroke)
    drawPath(topFace, edgeColor, style = edgeStroke)
}

private fun DrawScope.drawNameplate(
    projection: IsoProjection, gx: Float, gy: Float, gzMeters: Float,
    title: String, subtitle: String, accentColor: Color, scale: Float, palette: OfficeLightingPalette
) {
    val layout = nameplateLayout(projection.project(gx, gy, gzMeters), title, subtitle, scale, size.width, size.height, palette)
    val r = layout.rect
    val cr = CornerRadius(layout.radius, layout.radius)
    drawRoundRect(Color(0x281B1208), Offset(r.left, r.top + 3.5f), r.size, cr)
    drawRoundRect(palette.nameplateBg, r.topLeft, r.size, cr)
    drawRoundRect(palette.nameplateBorder, r.topLeft, r.size, cr, style = Stroke(width = 1.6f))
    drawRoundRect(accentColor, Offset(r.left + r.width * 0.16f, r.top + 3f), Size(r.width * 0.68f, 4f), CornerRadius(2f, 2f))
    // Small pointer toward the employee
    val px = layout.centerX
    drawPath(
        Path().apply { moveTo(px - 6f, r.bottom - 0.5f); lineTo(px + 6f, r.bottom - 0.5f); lineTo(px, r.bottom + 6f); close() },
        palette.nameplateBg
    )
    val canvas = drawContext.canvas.nativeCanvas
    canvas.drawText(title, layout.centerX, layout.bottomY - layout.subPaint.textSize * 1.32f, layout.titlePaint)
    canvas.drawText(subtitle, layout.centerX, layout.bottomY - layout.subPaint.textSize * 0.28f, layout.subPaint)
}
