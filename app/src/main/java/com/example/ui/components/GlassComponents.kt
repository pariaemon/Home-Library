package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.navigation.LibraryDestination
import com.example.ui.theme.LocalGlassPalette
import kotlin.math.cos
import kotlin.math.sin

object GlassMotion {
    val PressSpring = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMedium
    )
    val StandardSpring = spring<Float>(
        dampingRatio = 0.84f,
        stiffness = Spring.StiffnessMediumLow
    )
    val SoftDpSpring = spring<Dp>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * Animated ambient aurora background designed to refract cleanly behind frosted glass panels.
 * Runs smoothly on all API levels (24–37+) with zero heavy blur passes.
 */
@Composable
fun GlassAmbientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalGlassPalette.current
    val bgTop by animateColorAsState(glass.bgTop, tween(420), label = "bgTop")
    val bgMid by animateColorAsState(glass.bgMid, tween(420), label = "bgMid")
    val bgBottom by animateColorAsState(glass.bgBottom, tween(420), label = "bgBottom")
    val orb1 by animateColorAsState(glass.orbPrimary, tween(420), label = "orb1")
    val orb2 by animateColorAsState(glass.orbSecondary, tween(420), label = "orb2")
    val orb3 by animateColorAsState(glass.orbTertiary, tween(420), label = "orb3")
    val orb4 by animateColorAsState(glass.orbAccent, tween(420), label = "orb4")

    val infiniteTransition = rememberInfiniteTransition(label = "glass_aurora")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_phase"
    )

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(bgTop, bgMid, bgBottom)
                )
            )

            val w = size.width
            val h = size.height
            val baseRadius = maxOf(w, h) * 0.52f

            // Top-left warm champagne orb
            val c1 = Offset(
                x = w * (0.14f + 0.08f * cos(drift)),
                y = h * (0.12f + 0.06f * sin(drift))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb1, Color.Transparent),
                    center = c1,
                    radius = baseRadius * 0.85f
                ),
                center = c1,
                radius = baseRadius * 0.85f
            )

            // Mid-right misty teal orb
            val c2 = Offset(
                x = w * (0.88f + 0.07f * sin(drift * 0.8f)),
                y = h * (0.34f + 0.09f * cos(drift * 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb2, Color.Transparent),
                    center = c2,
                    radius = baseRadius * 0.90f
                ),
                center = c2,
                radius = baseRadius * 0.90f
            )

            // Lower-left cool slate orb
            val c3 = Offset(
                x = w * (0.18f + 0.10f * sin(drift * 0.65f + 1.2f)),
                y = h * (0.78f + 0.06f * cos(drift * 0.65f + 1.2f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb3, Color.Transparent),
                    center = c3,
                    radius = baseRadius * 0.82f
                ),
                center = c3,
                radius = baseRadius * 0.82f
            )

            // Subtle lower-right accent orb
            val c4 = Offset(
                x = w * (0.78f + 0.06f * cos(drift + 2.4f)),
                y = h * (0.88f + 0.05f * sin(drift + 2.4f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(orb4, Color.Transparent),
                    center = c4,
                    radius = baseRadius * 0.72f
                ),
                center = c4,
                radius = baseRadius * 0.72f
            )
        }
        content()
    }
}

/**
 * Applies a layered frosted glass surface: translucent diagonal gradient fill,
 * subtle top-edge sheen, and specular directional border.
 */
@Composable
fun Modifier.glassPanel(
    shape: Shape = MaterialTheme.shapes.large,
    strong: Boolean = false,
    elevation: Dp = 0.dp,
    borderWidth: Dp = 1.dp,
    cornerRadius: Dp = 20.dp
): Modifier {
    val glass = LocalGlassPalette.current
    val fillColors = if (strong) {
        listOf(glass.surfaceStrongTop, glass.surfaceStrongBottom)
    } else {
        listOf(glass.surfaceTop, glass.surfaceBottom)
    }
    val borderColors = listOf(
        glass.borderHighlight,
        glass.borderMid,
        glass.borderShadow
    )

    val withShadow = if (elevation > 0.dp) {
        this.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = if (glass.isDark) Color.Black.copy(alpha = 0.55f) else Color(0xFF394A5E).copy(alpha = 0.14f),
            spotColor = if (glass.isDark) Color.Black.copy(alpha = 0.65f) else Color(0xFF394A5E).copy(alpha = 0.18f)
        )
    } else {
        this
    }

    return withShadow
        .clip(shape)
        .background(
            brush = Brush.linearGradient(colors = fillColors)
        )
        .drawWithContent {
            drawContent()
            val strokePx = borderWidth.toPx()
            val rPx = cornerRadius.toPx()
            // Specular directional rim border
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = borderColors,
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                ),
                cornerRadius = CornerRadius(rPx, rPx),
                style = Stroke(width = strokePx)
            )
            // Soft top inner sheen highlight
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        glass.innerSheen,
                        Color.Transparent
                    )
                ),
                start = Offset(rPx * 0.6f, strokePx),
                end = Offset(size.width - rPx * 0.6f, strokePx),
                strokeWidth = strokePx
            )
        }
}

/**
 * Interactive glass card with tactile spring press scaling and crisp Material ripple.
 */
@Composable
fun GlassCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    cornerRadius: Dp = 20.dp,
    strong: Boolean = false,
    elevation: Dp = 6.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.97f else 1f,
        animationSpec = GlassMotion.PressSpring,
        label = "glass_card_scale"
    )

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .glassPanel(
                shape = shape,
                strong = strong,
                elevation = elevation,
                cornerRadius = cornerRadius
            )
            .then(clickModifier),
        content = content
    )
}

/**
 * Floating translucent glass bottom navigation dock with animated spring-sliding active pill.
 * Properly respects WindowInsets.navigationBars so icons and labels never clip behind gesture pills.
 */
@Composable
fun GlassFloatingBottomNav(
    currentDestination: LibraryDestination,
    onSelect: (LibraryDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val destinations = LibraryDestination.entries
    val selectedIndex = destinations.indexOf(currentDestination).coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .height(68.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = RoundedCornerShape(34.dp),
                    ambientColor = if (glass.isDark) Color.Black.copy(alpha = 0.7f) else Color(0xFF283A4E).copy(alpha = 0.2f),
                    spotColor = if (glass.isDark) Color.Black.copy(alpha = 0.75f) else Color(0xFF283A4E).copy(alpha = 0.22f)
                )
                .clip(RoundedCornerShape(34.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(glass.navDockTop, glass.navDockBottom)
                    )
                )
                .drawBehind {
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                glass.borderHighlight,
                                glass.borderMid,
                                glass.borderShadow
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        ),
                        cornerRadius = CornerRadius(34.dp.toPx(), 34.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val itemWidth = maxWidth / destinations.size
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = GlassMotion.SoftDpSpring,
                label = "nav_pill_offset"
            )

            // Sliding frosted indicator capsule
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .padding(horizontal = 2.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                glass.pillSelectedFill,
                                glass.pillSelectedFill.copy(alpha = glass.pillSelectedFill.alpha * 0.65f)
                            )
                        )
                    )
                    .drawBehind {
                        drawRoundRect(
                            color = glass.borderHighlight.copy(alpha = if (glass.isDark) 0.3f else 0.75f),
                            cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                            style = Stroke(width = 0.75.dp.toPx())
                        )
                    }
            )

            Row(modifier = Modifier.fillMaxSize()) {
                destinations.forEach { dest ->
                    val selected = currentDestination == dest
                    val tint by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(220),
                        label = "nav_tint_${dest.route}"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 0.96f,
                        animationSpec = GlassMotion.PressSpring,
                        label = "nav_scale_${dest.route}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(28.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                onClick = { onSelect(dest) }
                            )
                            .testTag("nav_${dest.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.label,
                            tint = tint,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
