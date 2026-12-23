package com.example.pettranslator.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp

/** Long, low cheeks leave a broad, gently curved baseline under the caption. */
internal fun scenePath(size: Size) = Path().apply {
    val w = size.width
    val h = size.height
    moveTo(.25f*w, .235f*h)
    cubicTo(.35f*w, -.075f*h, .63f*w, -.075f*h, .76f*w, .225f*h)
    cubicTo(.85f*w, .22f*h, .91f*w, .30f*h, .925f*w, .42f*h)
    cubicTo(1.09f*w, .65f*h, .96f*w, .95f*h, .78f*w, .93f*h)
    cubicTo(.68f*w, 1.015f*h, .59f*w, .995f*h, .51f*w, .97f*h)
    cubicTo(.41f*w, 1.02f*h, .29f*w, 1.0f*h, .22f*w, .93f*h)
    cubicTo(.02f*w, .95f*h, -.075f*w, .64f*h, .08f*w, .43f*h)
    cubicTo(.095f*w, .31f*h, .16f*w, .225f*h, .25f*w, .235f*h)
    close()
}

internal val SceneCloudShape = GenericShape { size, _ -> addPath(scenePath(size)) }

// Soft outlined shadows also work on Android versions without concave elevation shadows.
private fun DrawScope.cloudShadow(path: Path, shade: Color, radius: Float, drop: Float) {
    translate(top = drop) {
        drawPath(path, shade, alpha = .05f)
        for (step in 1..6) {
            drawPath(path, shade, alpha = .07f - step * .01f,
                style = Stroke(radius * step / 3f, join = StrokeJoin.Round))
        }
    }
}

internal fun Modifier.sceneCloud(selected: Boolean, tint: Color) = drawWithCache {
    val path = scenePath(size)
    val fill = Brush.verticalGradient(0f to Color.White, .48f to Color(0xFFFFFCFF), 1f to tint)
    val edge = if (selected) Color(0xFFFF7EB5) else Color.White.copy(alpha = .8f)
    val shade = if (selected) Color(0xFFDC69A7) else Color(0xFF9571CE)
    val border = Stroke(if (selected) 1.55.dp.toPx() else .65.dp.toPx(), join = StrokeJoin.Round)
    onDrawBehind {
        cloudShadow(path, shade, 6.dp.toPx(), 2.5.dp.toPx())
        drawPath(path, fill)
        drawPath(path, edge, style = border)
    }
}

@Composable
internal fun SceneCheck(modifier: Modifier) {
    Canvas(modifier.padding(top = 3.dp, end = 9.dp).size(21.dp)) {
        val r = size.minDimension / 2
        drawCircle(Color.White, r)
        drawCircle(Color(0xFFFF478F), r * .88f)
        val tick = Path().apply {
            moveTo(.55f*r, .99f*r)
            lineTo(.88f*r, 1.31f*r)
            lineTo(1.48f*r, .71f*r)
        }
        drawPath(tick, Color.White, style = Stroke(.21f*r, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun SceneSparkle() {
    Canvas(Modifier.size(12.dp)) {
        val r = size.width / 2
        val star = Path().apply {
            moveTo(r, 0f)
            quadraticTo(r, r, r * 2, r)
            quadraticTo(r, r, r, r * 2)
            quadraticTo(r, r, 0f, r)
            quadraticTo(r, r, r, 0f)
            close()
        }
        drawPath(star, Color(0xFFFF81B5))
    }
}

/** A single quiet backdrop, so the wider choices never cover baked-in hearts or paw prints. */
@Composable
internal fun CloudBackdrop(modifier: Modifier) {
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(.22f*w, .098f*h)
            cubicTo(.26f*w, .02f*h, .34f*w, .005f*h, .415f*w, .035f*h)
            cubicTo(.495f*w, -.025f*h, .61f*w, -.005f*h, .675f*w, .065f*h)
            cubicTo(.745f*w, .04f*h, .815f*w, .105f*h, .83f*w, .19f*h)
            cubicTo(.96f*w, .185f*h, 1.047f*w, .365f*h, .935f*w, .476f*h)
            cubicTo(1.015f*w, .515f*h, 1.02f*w, .645f*h, .965f*w, .70f*h)
            cubicTo(1.02f*w, .87f*h, .845f*w, 1.025f*h, .675f*w, .935f*h)
            cubicTo(.59f*w, 1.021f*h, .39f*w, 1.021f*h, .295f*w, .933f*h)
            cubicTo(.125f*w, 1.01f*h, -.045f*w, .865f*h, .037f*w, .70f*h)
            cubicTo(-.023f*w, .635f*h, -.002f*w, .51f*h, .055f*w, .475f*h)
            cubicTo(-.036f*w, .385f*h, .004f*w, .25f*h, .115f*w, .225f*h)
            cubicTo(.128f*w, .156f*h, .165f*w, .10f*h, .22f*w, .098f*h)
            close()
        }
        val fill = Brush.verticalGradient(listOf(Color(0xFFFFFBFF), Color(0xFFF5F1FF),
            Color(0xFFFFF7FC), Color(0xFFFFEBFB)))
        val rim = Brush.linearGradient(listOf(Color(0xFFFFDAF2), Color.White, Color(0xFFD6EBFF),
            Color(0xFFFFDCFA), Color(0xFFCDE7FF)))
        val blue = Color(0xFFCADAFF)
        val coolEdge = Brush.radialGradient(listOf(blue, Color.Transparent), Offset(.82f*w, .98f*h), w * .275f)
        val leftEdge = Brush.radialGradient(listOf(blue, Color.Transparent), Offset(.12f*w, .98f*h), w * .24f)
        onDrawBehind {
            cloudShadow(path, Color(0xFFBE95D6), 12.dp.toPx(), 3.dp.toPx())
            drawPath(path, fill)
            drawPath(path, coolEdge)
            drawPath(path, leftEdge)
            clipPath(path) {
                drawPath(path, Color.White, alpha = .6f, style = Stroke(8.dp.toPx()))
                drawPath(path, rim, style = Stroke(5.dp.toPx()))
            }
        }
    })
}
