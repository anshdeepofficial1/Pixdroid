package com.pixdroid.app.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

/**
 * Pixdroid's signature: Material 3 Expressive shapes that morph in response to touch.
 * Each creation mode owns one shape so the same mode looks the same everywhere.
 */
object PixShapes {
    val Single: RoundedPolygon get() = MaterialShapes.Cookie9Sided
    val Batch: RoundedPolygon get() = MaterialShapes.Clover4Leaf
    val Reference: RoundedPolygon get() = MaterialShapes.Arch
    val Enhance: RoundedPolygon get() = MaterialShapes.Sunny
    val Neutral: RoundedPolygon get() = MaterialShapes.Cookie6Sided
    val Calm: RoundedPolygon get() = MaterialShapes.Circle
    val Key: RoundedPolygon get() = MaterialShapes.Gem
    val Burst: RoundedPolygon get() = MaterialShapes.SoftBurst
}

/**
 * A Compose [Shape] drawn from a [Morph] at [progress]. The outline is fitted to the layout
 * bounds so any RoundedPolygon works regardless of its own coordinate space.
 */
class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: androidx.compose.ui.unit.Density): Outline {
        val cubics = morph.asCubics(progress)
        if (cubics.isEmpty()) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        cubics.forEach { c ->
            for ((x, y) in listOf(c.anchor0X to c.anchor0Y, c.control0X to c.control0Y, c.control1X to c.control1Y, c.anchor1X to c.anchor1Y)) {
                if (x < minX) minX = x; if (x > maxX) maxX = x
                if (y < minY) minY = y; if (y > maxY) maxY = y
            }
        }
        val w = (maxX - minX).takeIf { it > 0f } ?: 1f
        val h = (maxY - minY).takeIf { it > 0f } ?: 1f
        val sx = size.width / w
        val sy = size.height / h
        fun px(x: Float) = (x - minX) * sx
        fun py(y: Float) = (y - minY) * sy
        val path = Path()
        path.moveTo(px(cubics[0].anchor0X), py(cubics[0].anchor0Y))
        cubics.forEach { c ->
            path.cubicTo(px(c.control0X), py(c.control0Y), px(c.control1X), py(c.control1Y), px(c.anchor1X), py(c.anchor1Y))
        }
        path.close()
        return Outline.Generic(path)
    }
}

@Composable
fun rememberMorph(from: RoundedPolygon, to: RoundedPolygon): Morph = remember(from, to) { Morph(from, to) }

/** A static expressive shape. */
@Composable
fun polygonShape(polygon: RoundedPolygon): Shape {
    val morph = rememberMorph(polygon, polygon)
    return remember(morph) { MorphShape(morph, 0f) }
}

/**
 * A tinted expressive badge. When [interaction] reports a press it springs from [shape] into
 * [pressedShape] and rotates slightly: the shape answers the touch instead of decorating.
 */
@Composable
fun ShapeBadge(
    shape: RoundedPolygon,
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    pressedShape: RoundedPolygon = PixShapes.Calm,
    interaction: MutableInteractionSource? = null,
    selected: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val pressed = interaction?.collectIsPressedAsState()?.value ?: false
    val motion = LocalPixMotion.current.scale
    val target = if (pressed || selected) 1f else 0f
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = if (motion == 0f) spring(stiffness = 100_000f) else spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "badgeMorph",
    )
    val morph = rememberMorph(shape, pressedShape)
    Box(
        modifier
            .size(size)
            .graphicsLayer { rotationZ = progress * 30f * motion }
            .clip(MorphShape(morph, progress))
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.graphicsLayer { rotationZ = -progress * 30f * motion }, contentAlignment = Alignment.Center, content = content)
    }
}
