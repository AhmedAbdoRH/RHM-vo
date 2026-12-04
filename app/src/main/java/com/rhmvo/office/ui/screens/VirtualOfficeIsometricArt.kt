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
    Color(0xFF1E293B),
    Color(0xFF3B2416),
    Color(0xFF111827),
    Color(0xFF4A2E1B)
)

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

private data class IsoTapTarget(
    val employee: VirtualOfficeEmployee,
    val depth: Float,
    val hitRect: Rect
)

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

@Composable
internal fun OfficeRoom(
    employees: List<VirtualOfficeEmployee>,
    phase: Float,
    palette: OfficeLightingPalette,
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
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(scene) {
                    detectTapGestures { offset ->
                        val hit = scene.tapTargets
                            .filter { it.hitRect.contains(offset) }
                            .maxByOrNull { it.depth }
                        if (hit != null) {
                            onEmployeeClick(hit.employee)
                        }
                    }
                }
        ) {
            drawOfficeRoom(scene = scene, phase = phase, palette = palette)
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
    val rowStep = if (rows in 1..2 && aspect > 1.25f) 2.30f else 2.05f

    val placedDesks = mutableListOf<IsoDeskNode>()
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
                        Triple(baseG, baseG + 1.38f, true)
                    } else {
                        // Symmetric right wing workstation facing the right wall
                        Triple(baseG + 1.38f, baseG, false)
                    }
                }
                countInRow == 1 -> {
                    Triple(baseG + 0.85f, baseG + 0.85f, true)
                }
                countInRow == 2 -> {
                    if (offsetInRow == 0) {
                        Triple(baseG + 0.15f, baseG + 1.65f, true)
                    } else {
                        Triple(baseG + 1.65f, baseG + 0.15f, false)
                    }
                }
                else -> {
                    when (offsetInRow) {
                        0 -> Triple(baseG, baseG + 2.15f, true)
                        1 -> Triple(baseG + 0.75f, baseG + 0.75f, true)
                        else -> Triple(baseG + 2.15f, baseG, false)
                    }
                }
            }
            val centerX = gx + if (facingLeftWall) 0.56f else 0.66f
            val centerY = gy + if (facingLeftWall) 0.66f else 0.56f
            placedDesks.add(
                IsoDeskNode(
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
        rows == 0 -> 1.65f
        lastRowHasCenterDesk -> lastBaseG + 2.25f
        else -> lastBaseG + 1.68f
    }

    // Compute exact horizontal U-extent (gx - gy) of all desks + lounge so nothing ever clips off edges
    var minU = -2.55f // include lounge rug left extent
    var maxU = 2.55f  // include lounge rug right extent
    placedDesks.forEach { desk ->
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

    val tileW = min(
        (widthPx * 0.92f) / uSpan,
        (heightPx * 0.90f) / baseVExtent
    ).coerceIn(58f, widthPx * 0.34f)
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

    val idleNodes = idle.mapIndexed { index, employee ->
        val onLeftSofa = index % 2 == 0
        val slot = (index / 2).coerceAtMost(2)
        val extraRowOffset = if (index >= 4) 0.18f else 0f
        val (sx, sy) = if (onLeftSofa) {
            (loungeX + 0.50f + (slot % 2) * 0.54f + extraRowOffset) to (loungeY + 0.36f + extraRowOffset)
        } else {
            (loungeX + 1.94f - extraRowOffset) to (loungeY + 0.78f + (slot % 2) * 0.46f + extraRowOffset)
        }
        IsoLoungeEmployeeNode(
            employee = employee,
            seatGx = sx,
            seatGy = sy,
            onLeftSofa = onLeftSofa,
            depth = sx + sy + 0.15f
        )
    }

    val tapTargets = mutableListOf<IsoTapTarget>()
    placedDesks.forEach { desk ->
        val cx = desk.gridX + if (desk.facingLeftWall) 0.55f else 0.66f
        val cy = desk.gridY + if (desk.facingLeftWall) 0.66f else 0.55f
        val center = projection.project(cx, cy, 0.35f)
        tapTargets.add(
            IsoTapTarget(
                employee = desk.employee,
                depth = desk.depth,
                hitRect = Rect(
                    left = center.x - tileW * 0.66f,
                    top = center.y - tileH * 1.45f,
                    right = center.x + tileW * 0.66f,
                    bottom = center.y + tileH * 0.85f
                )
            )
        )
    }
    idleNodes.forEach { node ->
        val base = projection.project(node.seatGx, node.seatGy, 0.35f)
        tapTargets.add(
            IsoTapTarget(
                employee = node.employee,
                depth = node.depth + 2f,
                hitRect = Rect(
                    left = base.x - tileW * 0.38f,
                    top = base.y - tileH * 1.25f,
                    right = base.x + tileW * 0.38f,
                    bottom = base.y + tileH * 0.55f
                )
            )
        )
    }

    val neededGx = ceil(((widthPx * 0.6f) / (tileW * 0.5f) + (heightPx - originY) / (tileH * 0.5f)) * 0.5f).toInt() + 2
    val neededGy = ceil(((heightPx - originY) / (tileH * 0.5f) + (widthPx * 0.6f) / (tileW * 0.5f)) * 0.5f).toInt() + 2
    val maxGridSpan = max(neededGx, neededGy).coerceAtLeast(9)

    return IsoScene(
        widthPx = widthPx,
        heightPx = heightPx,
        projection = projection,
        desks = placedDesks.sortedBy { it.depth },
        idleNodes = idleNodes.sortedBy { it.depth },
        tapTargets = tapTargets,
        loungeX = loungeX,
        loungeY = loungeY,
        maxGridSpan = maxGridSpan
    )
}

private fun DrawScope.drawOfficeRoom(
    scene: IsoScene,
    phase: Float,
    palette: OfficeLightingPalette
) {
    val projection = scene.projection
    val tileW = projection.tileW
    val tileH = projection.tileH
    val span = scene.maxGridSpan.toFloat()

    // Wall height in meters (~3.4m to comfortably reach above top of screen at edges)
    val wallEdgeDropMeters = (projection.origin.y + scene.widthPx * 0.28f + 40f) / projection.zUnit
    val wallHeightMeters = max(3.25f, wallEdgeDropMeters)
    val baseboardMeters = 0.16f

    // 1. Full-bleed isometric floor covering every pixel below the walls (0.5m crisp tiles)
    val fullFloor = Path().apply {
        val p0 = projection.project(0f, 0f, 0f)
        val p1 = projection.project(span, 0f, 0f)
        val p2 = projection.project(span, span, 0f)
        val p3 = projection.project(0f, span, 0f)
        moveTo(p0.x, p0.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        lineTo(p3.x, p3.y)
        close()
    }
    drawPath(fullFloor, palette.floorTileLight)

    val tileStep = 0.5f
    val subSteps = (scene.maxGridSpan * 2)
    for (ix in 0 until subSteps) {
        val gx = ix * tileStep
        for (iy in 0 until subSteps) {
            val gy = iy * tileStep
            val a = projection.project(gx, gy, 0f)
            val b = projection.project(gx + tileStep, gy, 0f)
            val c = projection.project(gx + tileStep, gy + tileStep, 0f)
            val d = projection.project(gx, gy + tileStep, 0f)
            if (max(max(a.y, b.y), max(c.y, d.y)) < -16f || min(min(a.y, b.y), min(c.y, d.y)) > scene.heightPx + 16f) {
                continue
            }
            if (max(max(a.x, b.x), max(c.x, d.x)) < -16f || min(min(a.x, b.x), min(c.x, d.x)) > scene.widthPx + 16f) {
                continue
            }
            val tilePath = Path().apply {
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
            }
            if ((ix + iy) % 2 == 0) {
                drawPath(tilePath, palette.floorTileDark)
            }
            drawPath(tilePath, palette.floorGrout, style = Stroke(width = 0.9f))
        }
    }

    // Window sunlight / sunset / moonlight wash across the center-left floor
    val windowLightCenter = projection.project(1.35f, 1.85f, 0f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.windowBeamColor, Color.Transparent),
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
                colors = listOf(Color(0xFFFBBF24).copy(alpha = 0.09f * indoorWarmFactor), Color.Transparent),
                center = centerRoom,
                radius = tileW * 3.8f
            ),
            radius = tileW * 3.8f,
            center = centerRoom
        )
    }

    // 2. Full-bleed Left and Right Isometric Walls
    drawBackWallsAndFixtures(
        projection = projection,
        span = span,
        wallHeightMeters = wallHeightMeters,
        baseboardMeters = baseboardMeters,
        tileW = tileW,
        tileH = tileH,
        phase = phase,
        palette = palette
    )

    // 3. Back-corner indoor plant near (0.20, 0.20)
    drawPottedPlant(
        projection = projection,
        gx = 0.20f,
        gy = 0.20f,
        tileW = tileW,
        tileH = tileH,
        palette = palette
    )

    // 4. Collect desks & lounge into unified back-to-front draw order where needed:
    // Lounge sits behind foreground desks? No, lounge is always in front of all desks!
    scene.desks.forEachIndexed { index, desk ->
        drawWorkstation(
            projection = projection,
            node = desk,
            phase = (phase + index * 0.21f) % 1f,
            tileW = tileW,
            tileH = tileH,
            palette = palette
        )
    }

    // 5. Lounge corner (rug, sofas, coffee table, plant, resting employees)
    drawLoungeCorner(
        scene = scene,
        phase = phase,
        palette = palette
    )
}

private fun DrawScope.drawBackWallsAndFixtures(
    projection: IsoProjection,
    span: Float,
    wallHeightMeters: Float,
    baseboardMeters: Float,
    tileW: Float,
    tileH: Float,
    phase: Float,
    palette: OfficeLightingPalette
) {
    val leftWallTop = projection.project(0f, span, wallHeightMeters)
    val leftWallCornerTop = projection.project(0f, 0f, wallHeightMeters)
    val leftWallFloorCorner = projection.project(0f, 0f, 0f)
    val leftWallFloorFar = projection.project(0f, span, 0f)

    val leftWallPath = Path().apply {
        moveTo(leftWallFloorCorner.x, leftWallFloorCorner.y)
        lineTo(leftWallFloorFar.x, leftWallFloorFar.y)
        lineTo(leftWallTop.x, leftWallTop.y)
        lineTo(leftWallCornerTop.x, leftWallCornerTop.y)
        close()
    }
    drawPath(
        leftWallPath,
        brush = Brush.verticalGradient(
            colors = listOf(palette.wallLeftTop, palette.wallLeftBottom),
            startY = 0f,
            endY = leftWallFloorFar.y
        )
    )

    val rightWallFloorFar = projection.project(span, 0f, 0f)
    val rightWallTopFar = projection.project(span, 0f, wallHeightMeters)

    val rightWallPath = Path().apply {
        moveTo(leftWallFloorCorner.x, leftWallFloorCorner.y)
        lineTo(rightWallFloorFar.x, rightWallFloorFar.y)
        lineTo(rightWallTopFar.x, rightWallTopFar.y)
        lineTo(leftWallCornerTop.x, leftWallCornerTop.y)
        close()
    }
    drawPath(
        rightWallPath,
        brush = Brush.verticalGradient(
            colors = listOf(palette.wallRightTop, palette.wallRightBottom),
            startY = 0f,
            endY = rightWallFloorFar.y
        )
    )

    // Subtle upper picture-rail molding along both walls (~2.35m high) for crisp room proportion
    val railZ = 2.38f
    val lr0 = projection.project(0f, 0f, railZ)
    val lr1 = projection.project(0f, span, railZ)
    val rr1 = projection.project(span, 0f, railZ)
    drawLine(palette.wallCornerAO, lr0, lr1, strokeWidth = 2.2f)
    drawLine(palette.wallCornerAO, lr0, rr1, strokeWidth = 2.2f)

    // Left & Right wall baseboard molding
    val lb0 = projection.project(0f, 0f, 0f)
    val lb1 = projection.project(0f, span, 0f)
    val lb2 = projection.project(0f, span, baseboardMeters)
    val lb3 = projection.project(0f, 0f, baseboardMeters)
    val leftBaseboard = Path().apply {
        moveTo(lb0.x, lb0.y); lineTo(lb1.x, lb1.y); lineTo(lb2.x, lb2.y); lineTo(lb3.x, lb3.y); close()
    }
    drawPath(leftBaseboard, palette.baseboardLeft)
    drawLine(palette.baseboardHighlight, lb3, lb2, strokeWidth = 2f)

    val rb1 = projection.project(span, 0f, 0f)
    val rb2 = projection.project(span, 0f, baseboardMeters)
    val rightBaseboard = Path().apply {
        moveTo(lb0.x, lb0.y); lineTo(rb1.x, rb1.y); lineTo(rb2.x, rb2.y); lineTo(lb3.x, lb3.y); close()
    }
    drawPath(rightBaseboard, palette.baseboardRight)
    drawLine(palette.baseboardHighlight.copy(alpha = 0.7f), lb3, rb2, strokeWidth = 2f)

    // Corner crease shadow where the two walls meet
    drawLine(
        color = palette.wallCornerAO,
        start = leftWallFloorCorner,
        end = Offset(leftWallFloorCorner.x, 0f),
        strokeWidth = 5f
    )

    // Warm wall sconce glow along right & left walls in dusk/nighttime
    val sconceAlpha = max(palette.nightFactor, palette.duskGlowFactor * 0.45f)
    if (sconceAlpha > 0.05f) {
        val leftSconce = projection.project(0f, 2.75f, 1.90f)
        val rightSconce = projection.project(1.40f, 0f, 1.95f)
        listOf(leftSconce, rightSconce).forEach { center ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFDE68A).copy(alpha = 0.24f * sconceAlpha), Color.Transparent),
                    center = center,
                    radius = tileW * 0.78f
                ),
                radius = tileW * 0.78f,
                center = center
            )
        }
    }

    // Panoramic window on Left Wall (gx = 0)
    val winStartGy = 0.58f
    val winEndGy = 2.42f
    val winZBottom = 0.86f
    val winZTop = 2.12f

    if (projection.project(0f, winStartGy, winZBottom).x > 16f) {
        val w0 = projection.project(0f, winStartGy, winZBottom)
        val w1 = projection.project(0f, winEndGy, winZBottom)
        val w2 = projection.project(0f, winEndGy, winZTop)
        val w3 = projection.project(0f, winStartGy, winZTop)

        val windowGlass = Path().apply {
            moveTo(w0.x, w0.y); lineTo(w1.x, w1.y); lineTo(w2.x, w2.y); lineTo(w3.x, w3.y); close()
        }
        drawPath(
            windowGlass,
            brush = Brush.verticalGradient(
                colors = listOf(palette.windowSkyTop, palette.windowSkyBottom),
                startY = w3.y,
                endY = w1.y
            )
        )

        // Stars & Crescent moon inside window during Cairo night/dawn
        if (palette.nightFactor > 0.20f) {
            val skyVisibility = ((palette.nightFactor - 0.20f) / 0.80f).coerceIn(0f, 1f)
            val starCoords = listOf(
                0.78f to 0.80f,
                1.06f to 0.62f,
                1.34f to 0.84f,
                1.68f to 0.72f,
                2.04f to 0.84f,
                2.24f to 0.56f
            )
            starCoords.forEachIndexed { idx, (gyCoord, zFrac) ->
                val starZ = winZBottom + (winZTop - winZBottom) * zFrac
                val pt = projection.project(0f, gyCoord, starZ)
                val twinkle = 0.45f + 0.55f * abs(sin((phase + idx * 0.19f) * Math.PI.toFloat() * 2f))
                drawCircle(
                    color = Color(0xFFFEF3C7).copy(alpha = skyVisibility * twinkle),
                    radius = if (idx % 2 == 0) 2.2f else 1.5f,
                    center = pt
                )
            }
            val moonPt = projection.project(0f, 1.02f, winZBottom + (winZTop - winZBottom) * 0.72f)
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

        // Diagonal glass shine
        val shineTop = projection.project(0f, winStartGy + 0.32f, winZTop - 0.08f)
        val shineMid = projection.project(0f, winStartGy + 0.68f, winZTop - 0.08f)
        val shineBot1 = projection.project(0f, winStartGy + 0.14f, winZBottom + 0.08f)
        val shineBot2 = projection.project(0f, winStartGy + 0.42f, winZBottom + 0.08f)
        val shinePath = Path().apply {
            moveTo(shineTop.x, shineTop.y)
            lineTo(shineMid.x, shineMid.y)
            lineTo(shineBot2.x, shineBot2.y)
            lineTo(shineBot1.x, shineBot1.y)
            close()
        }
        drawPath(shinePath, Color.White.copy(alpha = 0.36f - palette.nightFactor * 0.22f))

        // Mullions (vertical center + horizontal transom)
        val mMidBot = projection.project(0f, (winStartGy + winEndGy) * 0.5f, winZBottom)
        val mMidTop = projection.project(0f, (winStartGy + winEndGy) * 0.5f, winZTop)
        drawLine(WindowFrameDark, mMidBot, mMidTop, strokeWidth = 3f)
        val mHorizZ = winZBottom + (winZTop - winZBottom) * 0.55f
        val mh0 = projection.project(0f, winStartGy, mHorizZ)
        val mh1 = projection.project(0f, winEndGy, mHorizZ)
        drawLine(WindowFrameDark, mh0, mh1, strokeWidth = 2.4f)
        drawPath(windowGlass, WindowFrameDark, style = Stroke(width = 4.5f, join = StrokeJoin.Round))

        // Window sill ledge
        drawIsoBox(
            projection = projection,
            gx = 0f,
            gy = winStartGy - 0.06f,
            w = 0.09f,
            d = (winEndGy - winStartGy) + 0.12f,
            zBottom = winZBottom - 0.06f,
            zTop = winZBottom + 0.02f,
            topColor = Color(0xFF94A3B8),
            leftColor = Color(0xFF64748B),
            rightColor = Color(0xFF475569),
            edgeColor = WindowFrameDark
        )
    }

    // Framed office whiteboard on Right Wall (gy = 0)
    val brdStartGx = 0.58f
    val brdEndGx = 2.08f
    val brdZBottom = 0.96f
    val brdZTop = 1.98f
    if (projection.project(brdStartGx, 0f, brdZBottom).x < size.width - 28f) {
        val b0 = projection.project(brdStartGx, 0f, brdZBottom)
        val b1 = projection.project(brdEndGx, 0f, brdZBottom)
        val b2 = projection.project(brdEndGx, 0f, brdZTop)
        val b3 = projection.project(brdStartGx, 0f, brdZTop)

        val boardPath = Path().apply {
            moveTo(b0.x, b0.y); lineTo(b1.x, b1.y); lineTo(b2.x, b2.y); lineTo(b3.x, b3.y); close()
        }
        drawPath(boardPath, palette.boardSurface)

        val noteColors = listOf(Color(0xFF0F766E), Color(0xFFF59E0B), Color(0xFF0284C7))
        noteColors.forEachIndexed { idx, col ->
            val nx0 = brdStartGx + 0.18f + idx * 0.42f
            val nx1 = nx0 + 0.28f
            val nz0 = brdZBottom + 0.34f
            val nz1 = nz0 + 0.34f
            val n0 = projection.project(nx0, 0f, nz0)
            val n1 = projection.project(nx1, 0f, nz0)
            val n2 = projection.project(nx1, 0f, nz1)
            val n3 = projection.project(nx0, 0f, nz1)
            val note = Path().apply {
                moveTo(n0.x, n0.y); lineTo(n1.x, n1.y); lineTo(n2.x, n2.y); lineTo(n3.x, n3.y); close()
            }
            drawPath(note, col.copy(alpha = 0.85f))
        }

        drawPath(boardPath, BoardFrame, style = Stroke(width = 3.8f, join = StrokeJoin.Round))

        // Marker tray under board
        drawIsoBox(
            projection = projection,
            gx = brdStartGx + 0.10f,
            gy = 0f,
            w = (brdEndGx - brdStartGx) - 0.20f,
            d = 0.08f,
            zBottom = brdZBottom - 0.05f,
            zTop = brdZBottom,
            topColor = Color(0xFF94A3B8),
            leftColor = Color(0xFF64748B),
            rightColor = Color(0xFF475569),
            edgeColor = BoardFrame
        )
    }

    // Perspective-aligned Wall Clock lying flush on Right Wall (gy = 0)
    val clockCenterGx = 2.55f
    val clockCenterGz = 1.66f
    val clockRadius = 0.23f
    val clockCenterScreen = projection.project(clockCenterGx, 0f, clockCenterGz)
    if (clockCenterScreen.x < size.width - 24f) {
        val segments = 20
        val outerRing = Path().apply {
            for (i in 0 until segments) {
                val angle = (i.toFloat() / segments) * (Math.PI.toFloat() * 2f)
                val pt = projection.project(
                    clockCenterGx + cos(angle) * clockRadius,
                    0f,
                    clockCenterGz + sin(angle) * clockRadius
                )
                if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
            close()
        }
        val innerFace = Path().apply {
            for (i in 0 until segments) {
                val angle = (i.toFloat() / segments) * (Math.PI.toFloat() * 2f)
                val pt = projection.project(
                    clockCenterGx + cos(angle) * (clockRadius * 0.82f),
                    0f,
                    clockCenterGz + sin(angle) * (clockRadius * 0.82f)
                )
                if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
            close()
        }
        drawPath(outerRing, Color(0xFF334155))
        drawPath(innerFace, palette.clockFace)

        val hourTip = projection.project(clockCenterGx, 0f, clockCenterGz + clockRadius * 0.46f)
        val minTip = projection.project(clockCenterGx + clockRadius * 0.56f, 0f, clockCenterGz + clockRadius * 0.14f)
        drawLine(Color(0xFF1E293B), clockCenterScreen, hourTip, strokeWidth = 2f, cap = StrokeCap.Round)
        drawLine(Color(0xFF0F766E), clockCenterScreen, minTip, strokeWidth = 1.8f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawWorkstation(
    projection: IsoProjection,
    node: IsoDeskNode,
    phase: Float,
    tileW: Float,
    tileH: Float,
    palette: OfficeLightingPalette
) {
    val gx = node.gridX
    val gy = node.gridY
    val deskDepth = 0.72f
    val deskLength = 1.32f
    val deskW = if (node.facingLeftWall) deskDepth else deskLength
    val deskD = if (node.facingLeftWall) deskLength else deskDepth

    val deskLegTopZ = 0.67f
    val deskTopZ = 0.73f
    val chairSeatZ = 0.45f
    val typingWave = sin(phase * Math.PI.toFloat() * 2f)

    val shirtColor = EmployeeShirtPalette[node.employee.colorIndex % EmployeeShirtPalette.size]
    val hairColor = EmployeeHairPalette[node.employee.colorIndex % EmployeeHairPalette.size]

    val shadowW = if (node.facingLeftWall) 1.30f else 1.38f
    val shadowD = if (node.facingLeftWall) 1.38f else 1.30f

    // 1. Soft ambient shadow under desk & chair footprint
    drawIsoShadow(
        projection = projection,
        gx = gx - 0.04f,
        gy = gy - 0.04f,
        w = shadowW,
        d = shadowD,
        shadowColor = palette.softFloorShadow
    )

    // 2. Desk legs anchored on z = 0
    val legW = 0.06f
    val legCoords = listOf(
        gx + 0.05f to gy + 0.05f,
        gx + 0.05f to gy + deskD - 0.11f,
        gx + deskW - 0.11f to gy + 0.05f,
        gx + deskW - 0.11f to gy + deskD - 0.11f
    )
    legCoords.forEach { (lx, ly) ->
        drawIsoBox(
            projection = projection,
            gx = lx,
            gy = ly,
            w = legW,
            d = legW,
            zBottom = 0f,
            zTop = deskLegTopZ,
            topColor = DeskLegDark,
            leftColor = DeskLegDark,
            rightColor = Color(0xFF1A2330),
            edgeColor = Color(0xFF0F172A)
        )
    }

    // Under-desk drawer cabinet at far corner of desk
    val drawerGx = if (node.facingLeftWall) gx + 0.09f else gx + 0.08f
    val drawerGy = if (node.facingLeftWall) gy + 0.08f else gy + 0.09f
    val drawerW = if (node.facingLeftWall) 0.52f else 0.36f
    val drawerD = if (node.facingLeftWall) 0.36f else 0.52f
    drawIsoBox(
        projection = projection,
        gx = drawerGx,
        gy = drawerGy,
        w = drawerW,
        d = drawerD,
        zBottom = 0.04f,
        zTop = deskLegTopZ,
        topColor = palette.drawerTop,
        leftColor = palette.drawerLeft,
        rightColor = palette.drawerRight,
        edgeColor = DeskEdge
    )

    // 3. Employee lower body + chair base/seat BEFORE desk tabletop so knees tuck cleanly under the desk!
    val chairGx = if (node.facingLeftWall) gx + 0.96f else gx + 0.66f
    val chairGy = if (node.facingLeftWall) gy + 0.66f else gy + 0.96f
    drawEmployeeChairBaseAndLegs(
        projection = projection,
        chairGx = chairGx,
        chairGy = chairGy,
        facingLeftWall = node.facingLeftWall,
        chairSeatZ = chairSeatZ,
        tileW = tileW,
        tileH = tileH,
        palette = palette
    )

    // 4. Elevated 3D Desk Tabletop with lit top and shaded sides
    drawIsoBox(
        projection = projection,
        gx = gx,
        gy = gy,
        w = deskW,
        d = deskD,
        zBottom = deskLegTopZ,
        zTop = deskTopZ,
        topColor = palette.deskTop,
        leftColor = palette.deskLeft,
        rightColor = palette.deskRight,
        edgeColor = DeskEdge
    )
    val t00 = projection.project(gx, gy, deskTopZ)
    val t10 = projection.project(gx + deskW, gy, deskTopZ)
    val t01 = projection.project(gx, gy + deskD, deskTopZ)
    drawLine(palette.deskHighlight, t00, t10, strokeWidth = 1.6f)
    drawLine(palette.deskHighlight, t00, t01, strokeWidth = 1.6f)

    // 5. Desk Mat, Keyboard, Mouse, Coffee Mug & Monitor
    val matPath = Path().apply {
        val m0: Offset
        val m1: Offset
        val m2: Offset
        val m3: Offset
        if (node.facingLeftWall) {
            m0 = projection.project(gx + 0.28f, gy + 0.34f, deskTopZ + 0.004f)
            m1 = projection.project(gx + 0.64f, gy + 0.34f, deskTopZ + 0.004f)
            m2 = projection.project(gx + 0.64f, gy + 1.06f, deskTopZ + 0.004f)
            m3 = projection.project(gx + 0.28f, gy + 1.06f, deskTopZ + 0.004f)
        } else {
            m0 = projection.project(gx + 0.34f, gy + 0.28f, deskTopZ + 0.004f)
            m1 = projection.project(gx + 1.06f, gy + 0.28f, deskTopZ + 0.004f)
            m2 = projection.project(gx + 1.06f, gy + 0.64f, deskTopZ + 0.004f)
            m3 = projection.project(gx + 0.34f, gy + 0.64f, deskTopZ + 0.004f)
        }
        moveTo(m0.x, m0.y); lineTo(m1.x, m1.y); lineTo(m2.x, m2.y); lineTo(m3.x, m3.y); close()
    }
    drawPath(matPath, DeskMatColor)

    val glowCenter = if (node.facingLeftWall) {
        projection.project(gx + 0.42f, gy + 0.66f, deskTopZ + 0.01f)
    } else {
        projection.project(gx + 0.66f, gy + 0.42f, deskTopZ + 0.01f)
    }
    val baseGlow = 0.16f + palette.nightFactor * 0.20f
    val glowAlpha = baseGlow + 0.06f * (0.5f + 0.5f * typingWave)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(MonitorGlowTint.copy(alpha = glowAlpha), Color.Transparent),
            center = glowCenter,
            radius = tileW * (0.26f + palette.nightFactor * 0.09f)
        ),
        radius = tileW * (0.26f + palette.nightFactor * 0.09f),
        center = glowCenter
    )

    val kbGx: Float
    val kbGy: Float
    if (node.facingLeftWall) {
        kbGx = gx + 0.35f
        kbGy = gy + 0.44f
        drawIsoBox(
            projection, kbGx, kbGy, 0.14f, 0.42f, deskTopZ, deskTopZ + 0.03f,
            Color(0xFF334155), KeyboardColor, Color(0xFF0F172A), Color(0xFF0F172A)
        )
        drawIsoBox(
            projection, gx + 0.39f, gy + 0.92f, 0.10f, 0.08f, deskTopZ, deskTopZ + 0.03f,
            Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A)
        )
        drawIsoBox(
            projection, gx + 0.42f, gy + 0.15f, 0.08f, 0.08f, deskTopZ, deskTopZ + 0.09f,
            Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8)
        )
    } else {
        kbGx = gx + 0.44f
        kbGy = gy + 0.35f
        drawIsoBox(
            projection, kbGx, kbGy, 0.42f, 0.14f, deskTopZ, deskTopZ + 0.03f,
            Color(0xFF334155), KeyboardColor, Color(0xFF0F172A), Color(0xFF0F172A)
        )
        drawIsoBox(
            projection, gx + 0.92f, gy + 0.39f, 0.08f, 0.10f, deskTopZ, deskTopZ + 0.03f,
            Color(0xFF475569), Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A)
        )
        drawIsoBox(
            projection, gx + 0.15f, gy + 0.42f, 0.08f, 0.08f, deskTopZ, deskTopZ + 0.09f,
            Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8)
        )
    }

    // Monitor (realistic 24-inch widescreen height: deskTopZ + 0.11m to +0.44m, clearly below seated head)
    val monBaseZ = deskTopZ
    val monBottom = monBaseZ + 0.11f
    val monTop = monBaseZ + 0.44f
    if (node.facingLeftWall) {
        drawIsoBox(
            projection, gx + 0.08f, gy + 0.52f, 0.16f, 0.28f, monBaseZ, monBaseZ + 0.035f,
            Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A)
        )
        drawIsoBox(
            projection, gx + 0.11f, gy + 0.63f, 0.06f, 0.07f, monBaseZ + 0.035f, monBottom + 0.03f,
            Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A)
        )
        drawIsoBox(
            projection, gx + 0.12f, gy + 0.38f, 0.06f, 0.56f, monBottom, monTop,
            MonitorCasingTop, MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0B1120)
        )
        val s0 = projection.project(gx + 0.182f, gy + 0.41f, monBottom + 0.035f)
        val s1 = projection.project(gx + 0.182f, gy + 0.91f, monBottom + 0.035f)
        val s2 = projection.project(gx + 0.182f, gy + 0.91f, monTop - 0.03f)
        val s3 = projection.project(gx + 0.182f, gy + 0.41f, monTop - 0.03f)
        val screenPath = Path().apply {
            moveTo(s0.x, s0.y); lineTo(s1.x, s1.y); lineTo(s2.x, s2.y); lineTo(s3.x, s3.y); close()
        }
        drawPath(
            screenPath,
            brush = Brush.linearGradient(listOf(MonitorScreenBright, MonitorScreenDark), start = s3, end = s1)
        )
        for (lineIdx in 0..2) {
            val lz = monTop - (0.09f + lineIdx * 0.07f)
            val lp0 = projection.project(gx + 0.184f, gy + 0.45f, lz)
            val lp1 = projection.project(gx + 0.184f, gy + (0.76f - lineIdx * 0.07f), lz)
            drawLine(Color.White.copy(alpha = 0.72f), lp0, lp1, strokeWidth = 1.4f, cap = StrokeCap.Round)
        }
    } else {
        drawIsoBox(
            projection, gx + 0.52f, gy + 0.08f, 0.28f, 0.16f, monBaseZ, monBaseZ + 0.035f,
            Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A)
        )
        drawIsoBox(
            projection, gx + 0.63f, gy + 0.11f, 0.07f, 0.06f, monBaseZ + 0.035f, monBottom + 0.03f,
            Color(0xFF475569), MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0F172A)
        )
        drawIsoBox(
            projection, gx + 0.38f, gy + 0.12f, 0.56f, 0.06f, monBottom, monTop,
            MonitorCasingTop, MonitorCasingSide, Color(0xFF0F172A), Color(0xFF0B1120)
        )
        val s0 = projection.project(gx + 0.41f, gy + 0.182f, monBottom + 0.035f)
        val s1 = projection.project(gx + 0.91f, gy + 0.182f, monBottom + 0.035f)
        val s2 = projection.project(gx + 0.91f, gy + 0.182f, monTop - 0.03f)
        val s3 = projection.project(gx + 0.41f, gy + 0.182f, monTop - 0.03f)
        val screenPath = Path().apply {
            moveTo(s0.x, s0.y); lineTo(s1.x, s1.y); lineTo(s2.x, s2.y); lineTo(s3.x, s3.y); close()
        }
        drawPath(
            screenPath,
            brush = Brush.linearGradient(listOf(MonitorScreenBright, MonitorScreenDark), start = s3, end = s1)
        )
        for (lineIdx in 0..2) {
            val lz = monTop - (0.09f + lineIdx * 0.07f)
            val lp0 = projection.project(gx + 0.45f, gy + 0.184f, lz)
            val lp1 = projection.project(gx + (0.76f - lineIdx * 0.07f), gy + 0.184f, lz)
            drawLine(Color.White.copy(alpha = 0.72f), lp0, lp1, strokeWidth = 1.4f, cap = StrokeCap.Round)
        }
    }

    // 6. Employee upper torso, arms to keyboard, head, and chair backrest
    val keyboardCenterGx = if (node.facingLeftWall) gx + 0.42f else gx + 0.65f
    val keyboardCenterGy = if (node.facingLeftWall) gy + 0.65f else gy + 0.42f
    drawEmployeeUpperBodyAndChairBack(
        projection = projection,
        chairGx = chairGx,
        chairGy = chairGy,
        facingLeftWall = node.facingLeftWall,
        keyboardGx = keyboardCenterGx,
        keyboardGy = keyboardCenterGy,
        chairSeatZ = chairSeatZ,
        deskTopZ = deskTopZ,
        shirtColor = shirtColor,
        hairColor = hairColor,
        typingWave = typingWave,
        tileW = tileW,
        palette = palette
    )

    // 7. Floating Nameplate neatly above the employee & workstation
    val plateGx = if (node.facingLeftWall) gx + 0.56f else gx + 0.66f
    val plateGy = if (node.facingLeftWall) gy + 0.66f else gy + 0.56f
    drawNameplate(
        projection = projection,
        gx = plateGx,
        gy = plateGy,
        gzMeters = 1.66f,
        title = node.employee.track.name,
        subtitle = "${node.employee.openTasks.size} مهمة",
        accentColor = shirtColor,
        scale = tileW,
        palette = palette
    )
}

private fun DrawScope.drawEmployeeChairBaseAndLegs(
    projection: IsoProjection,
    chairGx: Float,
    chairGy: Float,
    facingLeftWall: Boolean,
    chairSeatZ: Float,
    tileW: Float,
    tileH: Float,
    palette: OfficeLightingPalette
) {
    val shadowCenter = projection.project(chairGx + 0.03f, chairGy + 0.03f, 0f)
    drawOval(
        color = palette.characterShadow,
        topLeft = Offset(shadowCenter.x - tileW * 0.22f, shadowCenter.y - tileH * 0.22f),
        size = Size(tileW * 0.44f, tileH * 0.44f)
    )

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
        drawLine(Color(0xFF1E293B), baseCenter, wheelPt, strokeWidth = (tileW * 0.02f).coerceAtLeast(2f), cap = StrokeCap.Round)
        drawCircle(Color(0xFF0F172A), radius = (tileW * 0.016f).coerceAtLeast(1.8f), center = wheelPt)
    }
    val stemTop = projection.project(chairGx, chairGy, chairSeatZ - 0.04f)
    drawLine(Color(0xFF334155), baseCenter, stemTop, strokeWidth = (tileW * 0.03f).coerceAtLeast(2.8f))

    drawIsoBox(
        projection = projection,
        gx = chairGx - 0.20f,
        gy = chairGy - 0.20f,
        w = 0.40f,
        d = 0.40f,
        zBottom = chairSeatZ - 0.06f,
        zTop = chairSeatZ,
        topColor = ChairSeatTop,
        leftColor = ChairSeatLeft,
        rightColor = ChairSeatRight,
        edgeColor = Color(0xFF0F172A)
    )

    // Legs extending forward toward desk (drawn BEFORE desk top so knees tuck realistically under desk)
    val legStroke = (tileW * 0.056f).coerceAtLeast(4f)
    if (facingLeftWall) {
        val hipL = projection.project(chairGx - 0.06f, chairGy - 0.10f, chairSeatZ + 0.04f)
        val kneeL = projection.project(chairGx - 0.30f, chairGy - 0.11f, chairSeatZ + 0.02f)
        val footL = projection.project(chairGx - 0.32f, chairGy - 0.11f, 0.04f)
        val hipR = projection.project(chairGx - 0.06f, chairGy + 0.10f, chairSeatZ + 0.04f)
        val kneeR = projection.project(chairGx - 0.30f, chairGy + 0.09f, chairSeatZ + 0.02f)
        val footR = projection.project(chairGx - 0.32f, chairGy + 0.09f, 0.04f)
        drawLine(PantsDark, hipL, kneeL, strokeWidth = legStroke, cap = StrokeCap.Round)
        drawLine(PantsDark, kneeL, footL, strokeWidth = legStroke * 0.9f, cap = StrokeCap.Round)
        drawCircle(ShoeDark, radius = legStroke * 0.52f, center = footL)
        drawLine(PantsDark, hipR, kneeR, strokeWidth = legStroke, cap = StrokeCap.Round)
        drawLine(PantsDark, kneeR, footR, strokeWidth = legStroke * 0.9f, cap = StrokeCap.Round)
        drawCircle(ShoeDark, radius = legStroke * 0.52f, center = footR)
    } else {
        val hipL = projection.project(chairGx - 0.10f, chairGy - 0.06f, chairSeatZ + 0.04f)
        val kneeL = projection.project(chairGx - 0.11f, chairGy - 0.30f, chairSeatZ + 0.02f)
        val footL = projection.project(chairGx - 0.11f, chairGy - 0.32f, 0.04f)
        val hipR = projection.project(chairGx + 0.10f, chairGy - 0.06f, chairSeatZ + 0.04f)
        val kneeR = projection.project(chairGx + 0.09f, chairGy - 0.30f, chairSeatZ + 0.02f)
        val footR = projection.project(chairGx + 0.09f, chairGy - 0.32f, 0.04f)
        drawLine(PantsDark, hipL, kneeL, strokeWidth = legStroke, cap = StrokeCap.Round)
        drawLine(PantsDark, kneeL, footL, strokeWidth = legStroke * 0.9f, cap = StrokeCap.Round)
        drawCircle(ShoeDark, radius = legStroke * 0.52f, center = footL)
        drawLine(PantsDark, hipR, kneeR, strokeWidth = legStroke, cap = StrokeCap.Round)
        drawLine(PantsDark, kneeR, footR, strokeWidth = legStroke * 0.9f, cap = StrokeCap.Round)
        drawCircle(ShoeDark, radius = legStroke * 0.52f, center = footR)
    }
}

private fun DrawScope.drawEmployeeUpperBodyAndChairBack(
    projection: IsoProjection,
    chairGx: Float,
    chairGy: Float,
    facingLeftWall: Boolean,
    keyboardGx: Float,
    keyboardGy: Float,
    chairSeatZ: Float,
    deskTopZ: Float,
    shirtColor: Color,
    hairColor: Color,
    typingWave: Float,
    tileW: Float,
    palette: OfficeLightingPalette
) {
    // 1. Torso rendered as a solid sculpted 3D isometric trapezoid (natural human proportions: 0.58m tall)
    val shoulderZ = chairSeatZ + 0.58f
    val pelvisZ = chairSeatZ + 0.04f
    val armStroke = (tileW * 0.046f).coerceAtLeast(3.5f)
    val handBobL = 0.02f * typingWave
    val handBobR = -0.02f * typingWave

    val shoulderCenter = if (facingLeftWall) {
        projection.project(chairGx - 0.03f, chairGy, shoulderZ)
    } else {
        projection.project(chairGx, chairGy - 0.03f, shoulderZ)
    }
    val pelvisCenter = projection.project(chairGx + 0.01f, chairGy + 0.01f, pelvisZ)

    val shFar: Offset
    val shNear: Offset
    val elbowFar: Offset
    val handFar: Offset
    val elbowNear: Offset
    val handNear: Offset
    if (facingLeftWall) {
        shFar = projection.project(chairGx - 0.04f, chairGy - 0.15f, shoulderZ - 0.03f)
        elbowFar = projection.project(chairGx - 0.19f, chairGy - 0.19f, chairSeatZ + 0.30f)
        handFar = projection.project(keyboardGx + 0.02f, keyboardGy - 0.13f, deskTopZ + 0.04f + handBobL)

        shNear = projection.project(chairGx - 0.01f, chairGy + 0.15f, shoulderZ - 0.03f)
        elbowNear = projection.project(chairGx - 0.17f, chairGy + 0.19f, chairSeatZ + 0.30f)
        handNear = projection.project(keyboardGx + 0.02f, keyboardGy + 0.13f, deskTopZ + 0.04f + handBobR)
    } else {
        shFar = projection.project(chairGx - 0.15f, chairGy - 0.04f, shoulderZ - 0.03f)
        elbowFar = projection.project(chairGx - 0.19f, chairGy - 0.19f, chairSeatZ + 0.30f)
        handFar = projection.project(keyboardGx - 0.13f, keyboardGy + 0.02f, deskTopZ + 0.04f + handBobL)

        shNear = projection.project(chairGx + 0.15f, chairGy - 0.01f, shoulderZ - 0.03f)
        elbowNear = projection.project(chairGx + 0.19f, chairGy - 0.17f, chairSeatZ + 0.30f)
        handNear = projection.project(keyboardGx + 0.13f, keyboardGy + 0.02f, deskTopZ + 0.04f + handBobR)
    }

    // Far arm drawn behind torso
    drawLine(shirtColor, shFar, elbowFar, strokeWidth = armStroke, cap = StrokeCap.Round)
    drawLine(shirtColor, elbowFar, handFar, strokeWidth = armStroke * 0.9f, cap = StrokeCap.Round)
    drawCircle(SkinTone, radius = armStroke * 0.52f, center = handFar)

    // Sculpted torso capsule (tall enough above desk, slim shoulder-to-hip profile)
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
    val shadePath = Path().apply {
        moveTo(shoulderCenter.x + torsoW * 0.04f, torsoTopY)
        lineTo(shoulderCenter.x + torsoW * 0.50f, torsoTopY + torsoW * 0.25f)
        lineTo(pelvisCenter.x + torsoW * 0.38f, torsoBotY)
        lineTo(pelvisCenter.x + torsoW * 0.04f, torsoBotY + torsoW * 0.05f)
        close()
    }
    drawPath(shadePath, Color.Black.copy(alpha = 0.14f))

    // Near arm reaching neatly to keyboard
    drawLine(shirtColor, shNear, elbowNear, strokeWidth = armStroke, cap = StrokeCap.Round)
    drawLine(shirtColor, elbowNear, handNear, strokeWidth = armStroke * 0.9f, cap = StrokeCap.Round)
    drawCircle(SkinTone, radius = armStroke * 0.52f, center = handNear)

    // 2. Neck & Head (~1.28m height, top of head ~1.40m -> clearly taller than monitor at 1.17m)
    val headCenter = if (facingLeftWall) {
        projection.project(chairGx - 0.06f, chairGy, chairSeatZ + 0.80f)
    } else {
        projection.project(chairGx, chairGy - 0.06f, chairSeatZ + 0.80f)
    }
    val headRadius = tileW * 0.068f
    drawLine(
        color = SkinShade,
        start = Offset(shoulderCenter.x, shoulderCenter.y),
        end = Offset(headCenter.x, headCenter.y + headRadius * 0.55f),
        strokeWidth = headRadius * 0.62f,
        cap = StrokeCap.Round
    )
    val backBiasX = if (facingLeftWall) headRadius * 0.14f else -headRadius * 0.14f
    drawCircle(
        color = hairColor,
        radius = headRadius * 1.07f,
        center = Offset(headCenter.x + backBiasX, headCenter.y - headRadius * 0.16f)
    )
    drawCircle(
        color = SkinTone,
        radius = headRadius,
        center = headCenter
    )
    val glowOffsetX = if (facingLeftWall) -headRadius * 0.26f else headRadius * 0.26f
    drawCircle(
        color = MonitorGlowTint.copy(alpha = 0.12f + palette.nightFactor * 0.10f),
        radius = headRadius * 0.65f,
        center = Offset(headCenter.x + glowOffsetX, headCenter.y + headRadius * 0.04f)
    )
    drawOval(
        color = hairColor,
        topLeft = Offset(headCenter.x - headRadius * 0.94f, headCenter.y - headRadius * 1.12f),
        size = Size(headRadius * 1.88f, headRadius * 0.84f)
    )
    val eyeOffsetX = if (facingLeftWall) -headRadius * 0.42f else headRadius * 0.42f
    drawCircle(
        color = Color(0xFF1E293B),
        radius = (headRadius * 0.11f).coerceAtLeast(1.4f),
        center = Offset(headCenter.x + eyeOffsetX, headCenter.y - headRadius * 0.04f)
    )

    // 3. Chair backrest (height ~1.03m, stays behind upper shoulders & head nicely)
    if (facingLeftWall) {
        drawIsoBox(
            projection = projection,
            gx = chairGx + 0.14f,
            gy = chairGy - 0.17f,
            w = 0.07f,
            d = 0.34f,
            zBottom = chairSeatZ + 0.04f,
            zTop = chairSeatZ + 0.54f,
            topColor = ChairBackTop,
            leftColor = ChairBackLeft,
            rightColor = ChairBackRight,
            edgeColor = Color(0xFF0F172A)
        )
    } else {
        drawIsoBox(
            projection = projection,
            gx = chairGx - 0.17f,
            gy = chairGy + 0.14f,
            w = 0.34f,
            d = 0.07f,
            zBottom = chairSeatZ + 0.04f,
            zTop = chairSeatZ + 0.54f,
            topColor = ChairBackTop,
            leftColor = ChairBackLeft,
            rightColor = ChairBackRight,
            edgeColor = Color(0xFF0F172A)
        )
    }
}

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

    // 1. Isometric area rug with woven trim
    val r0 = projection.project(lx - 0.14f, ly - 0.14f, 0f)
    val r1 = projection.project(lx + rugW, ly - 0.14f, 0f)
    val r2 = projection.project(lx + rugW, ly + rugD, 0f)
    val r3 = projection.project(lx - 0.14f, ly + rugD, 0f)
    val rugOuter = Path().apply {
        moveTo(r0.x, r0.y); lineTo(r1.x, r1.y); lineTo(r2.x, r2.y); lineTo(r3.x, r3.y); close()
    }
    drawPath(rugOuter, palette.rugBase)
    drawPath(rugOuter, palette.rugBorder, style = Stroke(width = 2.8f, join = StrokeJoin.Round))

    val ri0 = projection.project(lx - 0.02f, ly - 0.02f, 0f)
    val ri1 = projection.project(lx + rugW - 0.12f, ly - 0.02f, 0f)
    val ri2 = projection.project(lx + rugW - 0.12f, ly + rugD - 0.12f, 0f)
    val ri3 = projection.project(lx - 0.02f, ly + rugD - 0.12f, 0f)
    val rugInner = Path().apply {
        moveTo(ri0.x, ri0.y); lineTo(ri1.x, ri1.y); lineTo(ri2.x, ri2.y); lineTo(ri3.x, ri3.y); close()
    }
    drawPath(rugInner, palette.rugInner)

    // 2. Decorative potted plant at corner of rug
    drawPottedPlant(
        projection = projection,
        gx = lx - 0.16f,
        gy = ly + 0.06f,
        tileW = tileW,
        tileH = tileH,
        palette = palette
    )

    // 3. Back sofa along gy = ly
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

    // 4. Side sofa along gx = lx + 1.66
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

    // 5. Idle employees seated comfortably in the lounge (sorted back-to-front)
    scene.idleNodes.forEachIndexed { idx, node ->
        val sway = (phase - 0.5f) * 0.03f * if (idx % 2 == 0) 1f else -1f
        val shirt = EmployeeShirtPalette[node.employee.colorIndex % EmployeeShirtPalette.size]
        val hair = EmployeeHairPalette[node.employee.colorIndex % EmployeeHairPalette.size]
        drawRestingEmployee(
            projection = projection,
            gx = node.seatGx,
            gy = node.seatGy,
            facingFrontLeft = node.onLeftSofa,
            shirtColor = shirt,
            hairColor = hair,
            swayMeters = sway,
            tileW = tileW
        )
        drawNameplate(
            projection = projection,
            gx = node.seatGx,
            gy = node.seatGy,
            gzMeters = 1.50f,
            title = node.employee.track.name,
            subtitle = "استراحة",
            accentColor = shirt,
            scale = tileW * 0.90f,
            palette = palette
        )
    }

    // 6. Coffee table in foreground center of rug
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
    }
}

private fun DrawScope.drawRestingEmployee(
    projection: IsoProjection,
    gx: Float,
    gy: Float,
    facingFrontLeft: Boolean,
    shirtColor: Color,
    hairColor: Color,
    swayMeters: Float,
    tileW: Float
) {
    val seatZ = 0.42f
    val pelvis = projection.project(gx, gy, seatZ + 0.03f)
    val shoulder = projection.project(gx, gy, seatZ + 0.52f + swayMeters)
    val torsoW = tileW * 0.138f

    // Knees & legs reaching down nicely onto the rug
    val kneeOffset = if (facingFrontLeft) 0.04f to 0.28f else -0.28f to 0.04f
    val kneePt = projection.project(gx + kneeOffset.first, gy + kneeOffset.second, seatZ + 0.02f)
    val footPt = projection.project(gx + kneeOffset.first * 1.15f, gy + kneeOffset.second * 1.15f, 0.04f)
    val legStroke = (tileW * 0.054f).coerceAtLeast(3.8f)
    drawLine(PantsDark, pelvis, kneePt, strokeWidth = legStroke, cap = StrokeCap.Round)
    drawLine(PantsDark, kneePt, footPt, strokeWidth = legStroke * 0.9f, cap = StrokeCap.Round)
    drawCircle(ShoeDark, radius = legStroke * 0.5f, center = footPt)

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

    val armStroke = (tileW * 0.042f).coerceAtLeast(3f)
    val shL = Offset(shoulder.x - torsoW * 0.45f, shoulder.y + tileW * 0.03f)
    val shR = Offset(shoulder.x + torsoW * 0.45f, shoulder.y + tileW * 0.03f)
    val handMid = Offset(pelvis.x, pelvis.y - tileW * 0.03f)
    drawLine(shirtColor, shL, handMid, strokeWidth = armStroke, cap = StrokeCap.Round)
    drawLine(shirtColor, shR, handMid, strokeWidth = armStroke, cap = StrokeCap.Round)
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
    drawCircle(hairColor, radius = headR * 1.07f, center = Offset(headCenter.x, headCenter.y - headR * 0.16f))
    drawCircle(SkinTone, radius = headR, center = headCenter)
    drawOval(
        color = hairColor,
        topLeft = Offset(headCenter.x - headR * 0.9f, headCenter.y - headR * 1.1f),
        size = Size(headR * 1.8f, headR * 0.8f)
    )
}

private fun DrawScope.drawPottedPlant(
    projection: IsoProjection,
    gx: Float,
    gy: Float,
    tileW: Float,
    tileH: Float,
    palette: OfficeLightingPalette
) {
    drawIsoShadow(projection, gx - 0.03f, gy - 0.03f, 0.34f, 0.34f, palette.softFloorShadow)
    drawIsoBox(
        projection = projection,
        gx = gx,
        gy = gy,
        w = 0.26f,
        d = 0.26f,
        zBottom = 0f,
        zTop = 0.32f,
        topColor = Color(0xFF452712),
        leftColor = PlantPotLeft,
        rightColor = PlantPotRight,
        edgeColor = Color(0xFF451A03)
    )
    val rimH = 0.35f
    drawIsoBox(
        projection = projection,
        gx = gx - 0.015f,
        gy = gy - 0.015f,
        w = 0.29f,
        d = 0.29f,
        zBottom = 0.29f,
        zTop = rimH,
        topColor = PlantPotTop,
        leftColor = PlantPotLeft,
        rightColor = PlantPotRight,
        edgeColor = Color(0xFF451A03)
    )

    val potTopCenter = projection.project(gx + 0.13f, gy + 0.13f, rimH)
    val leafScale = tileH * 0.24f
    val stems = listOf(
        Triple(-0.95f, -1.25f, PlantLeafDark),
        Triple(0.95f, -1.15f, PlantLeafDark),
        Triple(-0.55f, -1.95f, PlantLeafLight),
        Triple(0.55f, -1.85f, PlantLeafLight),
        Triple(0f, -2.35f, PlantLeafLight)
    )
    stems.forEach { (dx, dy, col) ->
        val tip = Offset(potTopCenter.x + dx * leafScale, potTopCenter.y + dy * leafScale)
        drawLine(Color(0xFF14532D), potTopCenter, tip, strokeWidth = (tileW * 0.016f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
        drawOval(
            color = col,
            topLeft = Offset(tip.x - leafScale * 0.58f, tip.y - leafScale * 0.38f),
            size = Size(leafScale * 1.16f, leafScale * 0.76f)
        )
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
    val s0 = projection.project(gx, gy, 0f)
    val s1 = projection.project(gx + w, gy, 0f)
    val s2 = projection.project(gx + w, gy + d, 0f)
    val s3 = projection.project(gx, gy + d, 0f)
    val shadowPath = Path().apply {
        moveTo(s0.x, s0.y); lineTo(s1.x, s1.y); lineTo(s2.x, s2.y); lineTo(s3.x, s3.y); close()
    }
    drawPath(shadowPath, shadowColor)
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

    val topFace = Path().apply {
        moveTo(t00.x, t00.y); lineTo(t10.x, t10.y); lineTo(t11.x, t11.y); lineTo(t01.x, t01.y); close()
    }
    val frontLeftFace = Path().apply {
        moveTo(t01.x, t01.y); lineTo(t11.x, t11.y); lineTo(b11.x, b11.y); lineTo(b01.x, b01.y); close()
    }
    val frontRightFace = Path().apply {
        moveTo(t11.x, t11.y); lineTo(t10.x, t10.y); lineTo(b10.x, b10.y); lineTo(b11.x, b11.y); close()
    }

    drawPath(frontLeftFace, leftColor)
    drawPath(frontRightFace, rightColor)
    drawPath(topFace, topColor)

    val edgeStroke = Stroke(width = 1.2f, join = StrokeJoin.Round)
    drawPath(frontLeftFace, edgeColor, style = edgeStroke)
    drawPath(frontRightFace, edgeColor, style = edgeStroke)
    drawPath(topFace, edgeColor, style = edgeStroke)
}

private fun DrawScope.drawNameplate(
    projection: IsoProjection,
    gx: Float,
    gy: Float,
    gzMeters: Float,
    title: String,
    subtitle: String,
    accentColor: Color,
    scale: Float,
    palette: OfficeLightingPalette
) {
    val anchor = projection.project(gx, gy, gzMeters)
    val textPaint = android.graphics.Paint().apply {
        isAntiAlias = true
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = (scale * 0.135f).coerceIn(22f, 32f)
        color = palette.nameplateTitleColor.toArgb()
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val subPaint = android.graphics.Paint().apply {
        isAntiAlias = true
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = (scale * 0.108f).coerceIn(18f, 25f)
        color = palette.nameplateSubColor.toArgb()
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    val titleWidth = textPaint.measureText(title)
    val subWidth = subPaint.measureText(subtitle)
    val horizPad = (scale * 0.22f).coerceAtLeast(24f)
    val plateWidth = max(titleWidth, subWidth) + horizPad
    val plateHeight = (textPaint.textSize + subPaint.textSize) * 1.54f
    val clampedCenterX = anchor.x.coerceIn(plateWidth * 0.5f + 8f, size.width - plateWidth * 0.5f - 8f)
    val clampedBottomY = anchor.y.coerceIn(plateHeight + 8f, size.height - 8f)
    val topLeft = Offset(clampedCenterX - plateWidth / 2f, clampedBottomY - plateHeight)
    val radius = (scale * 0.08f).coerceIn(10f, 16f)

    drawRoundRect(
        color = Color(0x281B1208),
        topLeft = Offset(topLeft.x, topLeft.y + 3.5f),
        size = Size(plateWidth, plateHeight),
        cornerRadius = CornerRadius(radius, radius)
    )
    drawRoundRect(
        color = palette.nameplateBg,
        topLeft = topLeft,
        size = Size(plateWidth, plateHeight),
        cornerRadius = CornerRadius(radius, radius)
    )
    drawRoundRect(
        color = palette.nameplateBorder,
        topLeft = topLeft,
        size = Size(plateWidth, plateHeight),
        cornerRadius = CornerRadius(radius, radius),
        style = Stroke(width = 1.6f)
    )
    drawRoundRect(
        color = accentColor,
        topLeft = Offset(topLeft.x + plateWidth * 0.16f, topLeft.y + 3f),
        size = Size(plateWidth * 0.68f, 4f),
        cornerRadius = CornerRadius(2f, 2f)
    )

    val canvas = drawContext.canvas.nativeCanvas
    canvas.drawText(title, clampedCenterX, clampedBottomY - subPaint.textSize * 1.32f, textPaint)
    canvas.drawText(subtitle, clampedCenterX, clampedBottomY - subPaint.textSize * 0.28f, subPaint)
}
