package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.KhalidArtBoldFontFamily
import com.example.ui.theme.UrduTypesettingFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Rich Emerald & Gold architectural palette matching reference ornaments
val EmeraldRichLight = Color(0xFF0E6857)
val EmeraldRichMid = Color(0xFF0A5446)
val EmeraldRichDeep = Color(0xFF053A30)
val EmeraldCountdownPill = Color(0xFF042D25)
val GoldOrnamentBright = Color(0xFFE1C06D)
val GoldOrnamentMid = Color(0xFFC89E44)
val GoldOrnamentDeep = Color(0xFFA87E29)
val MihrabIvorySurface = Color(0xFFFDFBF6)

/**
 * Subtle procedural Islamic 8-point geometric star lattice pattern for crisp vector backdrops.
 */
fun DrawScope.drawIslamicGeometricLattice(
    color: Color,
    cellSizePx: Float,
    strokeWidthPx: Float = 1.2f
) {
    if (cellSizePx <= 4f) return
    val stroke = Stroke(width = strokeWidthPx)
    val cols = (size.width / cellSizePx).toInt() + 2
    val rows = (size.height / cellSizePx).toInt() + 2
    val rOuter = cellSizePx * 0.42f
    val rInner = cellSizePx * 0.21f

    for (row in -1..rows) {
        for (col in -1..cols) {
            val cx = col * cellSizePx + if (row % 2 == 0) 0f else cellSizePx * 0.5f
            val cy = row * cellSizePx
            val starPath = Path()
            for (i in 0 until 16) {
                val angle = (i * PI / 8.0) - (PI / 2.0)
                val r = if (i % 2 == 0) rOuter else rInner
                val px = cx + (r * cos(angle)).toFloat()
                val py = cy + (r * sin(angle)).toFloat()
                if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
            }
            starPath.close()
            drawPath(path = starPath, color = color, style = stroke)

            // Subtle diamond connector
            drawCircle(
                color = color.copy(alpha = color.alpha * 0.7f),
                radius = cellSizePx * 0.09f,
                center = Offset(cx, cy),
                style = stroke
            )
        }
    }
}

/**
 * Full-screen emerald geometric backdrop for PrayerAlertActivity matching the reference image.
 */
@Composable
fun IslamicEmeraldGeometricBackdrop(
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF0C5F4F),
                    Color(0xFF084B3E),
                    Color(0xFF05382E)
                )
            )
        )
        // Top-right and bottom-left ornamental star lattices
        drawIslamicGeometricLattice(
            color = Color(0x1C9BE2CE),
            cellSizePx = 56.dp.toPx(),
            strokeWidthPx = 1.1.dp.toPx()
        )
        // Subtle radial glow behind center mihrab card
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x30299E86),
                    Color.Transparent
                ),
                center = Offset(size.width / 2f, size.height * 0.48f),
                radius = size.minDimension * 0.72f
            ),
            center = Offset(size.width / 2f, size.height * 0.48f),
            radius = size.minDimension * 0.72f
        )
    }
}

/**
 * Builds the exact scalloped Islamic mihrab / medallion frame path matching the reference alarm image:
 * pointed ogee peak at top-center & bottom-center, symmetrical arched shoulders, and inward corner notches.
 */
fun buildScallopedMihrabPath(width: Float, height: Float, inset: Float = 0f): Path {
    val l = inset
    val t = inset
    val r = width - inset
    val b = height - inset
    val w = (r - l).coerceAtLeast(1f)
    val h = (b - t).coerceAtLeast(1f)
    val cx = l + w * 0.5f

    val peakH = (h * 0.088f).coerceIn(22f, 54f)
    val shoulderY = t + peakH * 0.92f
    val notchY = t + peakH * 1.48f
    val notchInset = (w * 0.085f).coerceIn(18f, 36f)
    val cornerCurve = (w * 0.07f).coerceIn(14f, 28f)

    val botShoulderY = b - peakH * 0.92f
    val botNotchY = b - peakH * 1.48f

    return Path().apply {
        // Start at top pointed ogee peak
        moveTo(cx, t)

        // Top-right ogee slope to shoulder
        cubicTo(
            cx + w * 0.10f, t + peakH * 0.52f,
            r - notchInset - w * 0.14f, shoulderY,
            r - notchInset, shoulderY
        )
        // Concave scallop notch at top-right corner
        cubicTo(
            r - notchInset * 0.42f, shoulderY,
            r - notchInset * 0.20f, notchY - (notchY - shoulderY) * 0.35f,
            r - cornerCurve * 0.35f, notchY
        )
        // Outer top-right shoulder curve onto right vertical edge
        quadraticTo(
            r, notchY + cornerCurve * 0.18f,
            r, notchY + cornerCurve * 0.95f
        )

        // Right vertical edge
        lineTo(r, botNotchY - cornerCurve * 0.95f)

        // Outer bottom-right shoulder curve into bottom-right concave notch
        quadraticTo(
            r, botNotchY - cornerCurve * 0.18f,
            r - cornerCurve * 0.35f, botNotchY
        )
        cubicTo(
            r - notchInset * 0.20f, botNotchY + (botShoulderY - botNotchY) * 0.35f,
            r - notchInset * 0.42f, botShoulderY,
            r - notchInset, botShoulderY
        )

        // Bottom-right slope down to bottom ogee peak
        cubicTo(
            r - notchInset - w * 0.14f, botShoulderY,
            cx + w * 0.10f, b - peakH * 0.52f,
            cx, b
        )

        // Bottom-left slope up from bottom peak
        cubicTo(
            cx - w * 0.10f, b - peakH * 0.52f,
            l + notchInset + w * 0.14f, botShoulderY,
            l + notchInset, botShoulderY
        )
        // Bottom-left concave notch
        cubicTo(
            l + notchInset * 0.42f, botShoulderY,
            l + notchInset * 0.20f, botNotchY + (botShoulderY - botNotchY) * 0.35f,
            l + cornerCurve * 0.35f, botNotchY
        )
        // Outer bottom-left shoulder onto left vertical edge
        quadraticTo(
            l, botNotchY - cornerCurve * 0.18f,
            l, botNotchY - cornerCurve * 0.95f
        )

        // Left vertical edge
        lineTo(l, notchY + cornerCurve * 0.95f)

        // Outer top-left shoulder into top-left concave notch
        quadraticTo(
            l, notchY + cornerCurve * 0.18f,
            l + cornerCurve * 0.35f, notchY
        )
        cubicTo(
            l + notchInset * 0.20f, notchY - (notchY - shoulderY) * 0.35f,
            l + notchInset * 0.42f, shoulderY,
            l + notchInset, shoulderY
        )

        // Top-left ogee slope back to top peak
        cubicTo(
            l + notchInset + w * 0.14f, shoulderY,
            cx - w * 0.10f, t + peakH * 0.52f,
            cx, t
        )
        close()
    }
}

/**
 * Luxury white/ivory scalloped Islamic mihrab card with double golden border & ambient elevation shadow.
 */
@Composable
fun GoldenMihrabCard(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val outerPath = buildScallopedMihrabPath(size.width, size.height, inset = 2.dp.toPx())
            val innerPath = buildScallopedMihrabPath(size.width, size.height, inset = 9.dp.toPx())

            // Soft layered ambient shadow behind mihrab frame
            val shadowOffset = 4.dp.toPx()
            val shadowPath = buildScallopedMihrabPath(size.width, size.height, inset = 1.dp.toPx())
            drawContext.canvas.save()
            drawContext.canvas.translate(0f, shadowOffset)
            drawPath(path = shadowPath, color = Color(0x38001510))
            drawContext.canvas.restore()

            // Warm ivory fill
            drawPath(
                path = outerPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF),
                        MihrabIvorySurface,
                        Color(0xFFF9F6EE)
                    )
                )
            )

            // Outer golden metallic border
            drawPath(
                path = outerPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        GoldOrnamentBright,
                        GoldOrnamentMid,
                        GoldOrnamentBright,
                        GoldOrnamentDeep
                    )
                ),
                style = Stroke(
                    width = 2.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )

            // Inner delicate golden hairline border
            drawPath(
                path = innerPath,
                color = GoldOrnamentMid.copy(alpha = 0.72f),
                style = Stroke(
                    width = 1.15.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 48.dp),
            content = content
        )
    }
}

/**
 * Glowing golden ringing bell badge with animated acoustic arcs for PrayerAlertActivity.
 */
@Composable
fun GlowingGoldenBellBadge(
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "bellPulse")
    val waveAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bellWaveAlpha"
    )
    val bellTilt by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bellTilt"
    )

    Box(
        modifier = modifier.size(104.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            // Soft warm golden glow aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x55E9C46A),
                        Color(0x22E9C46A),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.50f
                ),
                center = center,
                radius = size.minDimension * 0.50f
            )

            // Symmetric acoustic ringing arcs on left and right
            val arcColorInner = GoldOrnamentMid.copy(alpha = waveAlpha)
            val arcColorOuter = GoldOrnamentMid.copy(alpha = waveAlpha * 0.65f)
            val strokeInner = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            val strokeOuter = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)

            val r1 = size.minDimension * 0.33f
            val r2 = size.minDimension * 0.43f

            // Right arcs
            drawArc(
                color = arcColorInner,
                startAngle = -38f,
                sweepAngle = 76f,
                useCenter = false,
                topLeft = Offset(center.x - r1, center.y - r1),
                size = Size(r1 * 2f, r1 * 2f),
                style = strokeInner
            )
            drawArc(
                color = arcColorOuter,
                startAngle = -34f,
                sweepAngle = 68f,
                useCenter = false,
                topLeft = Offset(center.x - r2, center.y - r2),
                size = Size(r2 * 2f, r2 * 2f),
                style = strokeOuter
            )

            // Left arcs
            drawArc(
                color = arcColorInner,
                startAngle = 142f,
                sweepAngle = 76f,
                useCenter = false,
                topLeft = Offset(center.x - r1, center.y - r1),
                size = Size(r1 * 2f, r1 * 2f),
                style = strokeInner
            )
            drawArc(
                color = arcColorOuter,
                startAngle = 146f,
                sweepAngle = 68f,
                useCenter = false,
                topLeft = Offset(center.x - r2, center.y - r2),
                size = Size(r2 * 2f, r2 * 2f),
                style = strokeOuter
            )
        }

        Icon(
            imageVector = Icons.Filled.NotificationsActive,
            contentDescription = contentDescription,
            tint = Color(0xFFD39D32),
            modifier = Modifier
                .size(54.dp)
                .graphicsLayer { rotationZ = bellTilt }
        )
    }
}

/**
 * Redesigned Next Prayer Hero Card faithfully matching the ornamental emerald-and-gold reference:
 * - Rounded emerald card with double golden scalloped Islamic arch sweeping symmetrically on left & right
 * - Subtle Islamic geometric lattice visible inside the outer corner spandrels
 * - Centered header "الصلاة القادمة: [اسم الصلاة]"
 * - Huge crisp pure-white prayer time ("04:54 ص")
 * - Centered dark-emerald countdown pill with clock icon ("باقي 03:51:36")
 */
@Composable
fun OrnamentalNextPrayerHeroCard(
    prayerName: String,
    entryTime: String,
    targetEpochMillis: Long,
    countdownFallback: String,
    isTomorrow: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = cardShape, clip = false)
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(EmeraldRichLight, EmeraldRichMid, EmeraldRichDeep)
                )
            )
            .clickable(onClick = onClick)
            .testTag("next_prayer_card")
    ) {
        // Ornamental scalloped arch frame & corner geometric filigree
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            // Build left & right symmetrical Islamic arch spandrel paths matching reference Image 4
            fun buildLeftCornerSpandrel(offsetPx: Float): Path = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.22f + offsetPx, 0f)
                // Sweep inward & down to upper scalloped shoulder
                cubicTo(
                    w * 0.14f + offsetPx, h * 0.12f,
                    w * 0.085f + offsetPx, h * 0.26f,
                    w * 0.115f + offsetPx, h * 0.42f
                )
                // Cusped point + gentle lower curve to left edge
                cubicTo(
                    w * 0.055f + offsetPx, h * 0.48f,
                    w * 0.02f + offsetPx, h * 0.56f,
                    0f, h * 0.67f
                )
                close()
            }

            fun buildRightCornerSpandrel(offsetPx: Float): Path = Path().apply {
                moveTo(w, 0f)
                lineTo(w * 0.78f - offsetPx, 0f)
                cubicTo(
                    w * 0.86f - offsetPx, h * 0.12f,
                    w * 0.915f - offsetPx, h * 0.26f,
                    w * 0.885f - offsetPx, h * 0.42f
                )
                cubicTo(
                    w * 0.945f - offsetPx, h * 0.48f,
                    w * 0.98f - offsetPx, h * 0.56f,
                    w, h * 0.67f
                )
                close()
            }

            fun buildLeftArchCurve(offsetPx: Float): Path = Path().apply {
                moveTo(w * 0.22f + offsetPx, -2f)
                cubicTo(
                    w * 0.14f + offsetPx, h * 0.12f,
                    w * 0.085f + offsetPx, h * 0.26f,
                    w * 0.115f + offsetPx, h * 0.42f
                )
                cubicTo(
                    w * 0.055f + offsetPx, h * 0.48f,
                    w * 0.02f + offsetPx, h * 0.56f,
                    -2f, h * 0.67f
                )
            }

            fun buildRightArchCurve(offsetPx: Float): Path = Path().apply {
                moveTo(w * 0.78f - offsetPx, -2f)
                cubicTo(
                    w * 0.86f - offsetPx, h * 0.12f,
                    w * 0.915f - offsetPx, h * 0.26f,
                    w * 0.885f - offsetPx, h * 0.42f
                )
                cubicTo(
                    w * 0.945f - offsetPx, h * 0.48f,
                    w * 0.98f - offsetPx, h * 0.56f,
                    w + 2f, h * 0.67f
                )
            }

            val leftSpandrel = buildLeftCornerSpandrel(0f)
            val rightSpandrel = buildRightCornerSpandrel(0f)

            // Subtle geometric pattern clipped strictly inside upper left & right spandrels
            clipPath(leftSpandrel) {
                drawRect(color = Color(0x22021C16))
                drawIslamicGeometricLattice(
                    color = GoldOrnamentBright.copy(alpha = 0.24f),
                    cellSizePx = 26.dp.toPx(),
                    strokeWidthPx = 0.9.dp.toPx()
                )
            }
            clipPath(rightSpandrel) {
                drawRect(color = Color(0x22021C16))
                drawIslamicGeometricLattice(
                    color = GoldOrnamentBright.copy(alpha = 0.24f),
                    cellSizePx = 26.dp.toPx(),
                    strokeWidthPx = 0.9.dp.toPx()
                )
            }

            // Soft radial emerald spotlight behind the large white time
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x2E35B89E), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.46f),
                    radius = w * 0.48f
                ),
                center = Offset(w * 0.5f, h * 0.46f),
                radius = w * 0.48f
            )

            // Double golden scalloped arch strokes (outer thick + inner hairline)
            val outerStroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val innerStroke = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val archBrush = Brush.verticalGradient(
                colors = listOf(GoldOrnamentBright, GoldOrnamentMid, GoldOrnamentBright.copy(alpha = 0.72f))
            )

            drawPath(buildLeftArchCurve(0f), brush = archBrush, style = outerStroke)
            drawPath(buildRightArchCurve(0f), brush = archBrush, style = outerStroke)
            drawPath(buildLeftArchCurve(6.dp.toPx()), color = GoldOrnamentBright.copy(alpha = 0.48f), style = innerStroke)
            drawPath(buildRightArchCurve(6.dp.toPx()), color = GoldOrnamentBright.copy(alpha = 0.48f), style = innerStroke)

            // Subtle outer gold hairline rim around entire card
            drawRoundRect(
                color = GoldOrnamentMid.copy(alpha = 0.55f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(22.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Centered header: "الصلاة القادمة: صلاة الفجر"
            val headerPrefix = if (isTomorrow) "الصلاة القادمة غداً:" else "الصلاة القادمة:"
            Text(
                text = "$headerPrefix $prayerName",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = KhalidArtBoldFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    lineHeight = 28.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = true)
                ),
                color = Color(0xFFF6EFE0),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("next_prayer_name")
            )

            // Massive centered pure white formatted prayer time
            Text(
                text = entryTime,
                style = TextStyle(
                    fontFamily = KhalidArtBoldFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 44.sp,
                    lineHeight = 56.sp,
                    letterSpacing = 0.5.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = true),
                    lineHeightStyle = LineHeightStyle(
                        alignment = LineHeightStyle.Alignment.Center,
                        trim = LineHeightStyle.Trim.None
                    )
                ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.testTag("next_prayer_entry_time")
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Centered dark emerald countdown pill with small clock icon
            Surface(
                shape = RoundedCornerShape(50),
                color = EmeraldCountdownPill.copy(alpha = 0.88f),
                border = androidx.compose.foundation.BorderStroke(
                    width = 0.9.dp,
                    color = GoldOrnamentMid.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = GoldOrnamentBright,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "باقي",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = Color(0xFFE9E2D0)
                    )
                    IsolatedCountdownTicker(
                        targetTimeMillis = targetEpochMillis,
                        fallbackText = countdownFallback,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = KhalidArtBoldFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = Color.White,
                        modifier = Modifier.testTag("next_prayer_countdown")
                    )
                }
            }
        }
    }
}

/**
 * Redesigned Emerald & Gold Home Welcome Banner per user's confirmed design choice:
 * Rich emerald gradient, subtle geometric corner filigree, double golden border,
 * and crisp high-contrast pure white user name greeting.
 */
@Composable
fun EmeraldWelcomeBannerCard(
    userName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 4.dp, shape = shape, clip = false)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        EmeraldRichLight,
                        EmeraldRichMid,
                        EmeraldRichDeep
                    )
                )
            )
            .clickable(onClick = onClick)
            .testTag("home_header_banner")
    ) {
        // Subtle Islamic geometric ornament & golden double hairline frame
        Canvas(modifier = Modifier.matchParentSize()) {
            drawIslamicGeometricLattice(
                color = GoldOrnamentBright.copy(alpha = 0.13f),
                cellSizePx = 38.dp.toPx(),
                strokeWidthPx = 0.9.dp.toPx()
            )
            // Soft warm highlight near start side behind user's name
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x283CC4A8), Color.Transparent),
                    center = Offset(size.width * 0.78f, size.height * 0.45f),
                    radius = size.width * 0.55f
                ),
                center = Offset(size.width * 0.78f, size.height * 0.45f),
                radius = size.width * 0.55f
            )
            // Outer golden border
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(GoldOrnamentBright, GoldOrnamentMid, GoldOrnamentBright)
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()),
                style = Stroke(width = 1.6.dp.toPx())
            )
            // Inner delicate golden hairline
            val inset = 5.dp.toPx()
            drawRoundRect(
                color = GoldOrnamentBright.copy(alpha = 0.34f),
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2, size.height - inset * 2),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                style = Stroke(width = 0.85.dp.toPx())
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val greetingText = if (userName.isNotBlank()) {
                    "مرحباً يا $userName"
                } else {
                    "مرحباً بك في رفيق الصلاة"
                }
                val adaptiveFontSize = when {
                    greetingText.length > 26 -> 24.sp
                    greetingText.length > 20 -> 27.sp
                    else -> 31.sp
                }
                val adaptiveLineHeight = when {
                    greetingText.length > 26 -> 38.sp
                    greetingText.length > 20 -> 42.sp
                    else -> 48.sp
                }

                EngravedCalligraphyText(
                    text = greetingText,
                    fontFamily = UrduTypesettingFontFamily,
                    fontSize = adaptiveFontSize,
                    lineHeight = adaptiveLineHeight,
                    slantDegrees = 0f,
                    useGoldenIvoryBrush = false,
                    solidColor = Color.White,
                    shadowColor = Color(0xB8021713),
                    maxLines = 2,
                    modifier = Modifier.testTag("home_user_greeting_text")
                )

                Text(
                    text = "حافظ على صلاتك وسننك الرواتب في وقتها",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = KhalidArtBoldFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp
                    ),
                    color = GoldOrnamentBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Golden ornamental mosque lantern medallion on end side
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0x29FFFFFF),
                border = androidx.compose.foundation.BorderStroke(1.dp, GoldOrnamentBright.copy(alpha = 0.72f)),
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = IslamicIcons.Lantern,
                        contentDescription = null,
                        tint = GoldOrnamentBright,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}
