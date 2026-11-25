package com.whoosh.play

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whoosh.ui.Tokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun TitleScreen() {
    val persian = LocalConfiguration.current.locales[0].language == "fa"
    val face =
        FontFamily(Font(if (persian) com.whoosh.ui.R.font.lalezar else com.whoosh.ui.R.font.bangers))
    Box(
        Modifier.fillMaxSize().background(Color(Tokens.PAPER)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            halftone(Color(Tokens.LEFT))
            burst(Color(Tokens.RIGHT), Color(Tokens.INK))
        }
        Text(
            stringResource(R.string.title),
            Modifier.rotate(-6f),
            color = Color(Tokens.PAPER),
            fontFamily = face,
            fontSize = 112.sp,
        )
    }
}

/** Dots that grow towards the picture's edge, the way printed comics shade. */
private fun DrawScope.halftone(color: Color) {
    val step = 18.dp.toPx()
    val reach = hypot(size.width, size.height) / 2
    var row = 0
    while (row * step < size.height + step) {
        var x = if (row % 2 == 0) 0f else step / 2
        while (x < size.width + step) {
            val at = Offset(x, row * step)
            val far = hypot(at.x - center.x, at.y - center.y) / reach
            drawCircle(color, step * 0.55f * ((far - 0.35f) / 0.65f).coerceIn(0f, 1f), at)
            x += step
        }
        row++
    }
}

private fun DrawScope.burst(fill: Color, line: Color) {
    val points = 18
    val path = Path()
    repeat(points * 2) { i ->
        val angle = i * PI / points - PI / 2
        val radius = if (i % 2 == 0) 1f else 0.78f
        val at =
            Offset(
                center.x + (cos(angle) * size.width * 0.36f * radius).toFloat(),
                center.y + (sin(angle) * size.height * 0.46f * radius).toFloat(),
            )
        if (i == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
    }
    path.close()
    drawPath(path, fill)
    drawPath(path, line, style = Stroke(6.dp.toPx(), join = StrokeJoin.Round))
}
