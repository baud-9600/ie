package de.asdfghasdfgh.ie.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Top-bar glyphs in the stock line style: black, a 2.5 dp stroke, nothing filled. */
object BarIcons {
    val Back: DrawScope.() -> Unit = {
        val w = 2.5.dp.toPx()
        drawLine(Color.Black, Offset(size.width * 0.62f, size.height * 0.28f), Offset(size.width * 0.38f, size.height * 0.5f), w, StrokeCap.Round)
        drawLine(Color.Black, Offset(size.width * 0.38f, size.height * 0.5f), Offset(size.width * 0.62f, size.height * 0.72f), w, StrokeCap.Round)
    }

    val Plus: DrawScope.() -> Unit = {
        val w = 2.5.dp.toPx()
        drawLine(Color.Black, Offset(size.width * 0.5f, size.height * 0.25f), Offset(size.width * 0.5f, size.height * 0.75f), w, StrokeCap.Round)
        drawLine(Color.Black, Offset(size.width * 0.25f, size.height * 0.5f), Offset(size.width * 0.75f, size.height * 0.5f), w, StrokeCap.Round)
    }

    val More: DrawScope.() -> Unit = {
        val r = 2.dp.toPx()
        listOf(0.3f, 0.5f, 0.7f).forEach { y ->
            drawCircle(Color.Black, r, Offset(size.width * 0.5f, size.height * y))
        }
    }

    /** Still's settings glyph: three lines, each with a knob. */
    val Settings: DrawScope.() -> Unit = {
        val k = size.width / 24f
        val w = 2f * k
        listOf(6f to 15f, 12f to 7f, 18f to 13f).forEach { (y, knob) ->
            drawLine(Color.Black, Offset(3f * k, y * k), Offset((knob - 2f) * k, y * k), w, StrokeCap.Round)
            drawLine(Color.Black, Offset((knob + 2f) * k, y * k), Offset(21f * k, y * k), w, StrokeCap.Round)
            drawCircle(Color.Black, 2f * k, Offset(knob * k, y * k), style = Stroke(w))
        }
    }
}

/** A 48 dp target around a 24 dp glyph, as a top bar wants. */
@Composable
fun BarIcon(draw: DrawScope.() -> Unit, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(30.dp), onDraw = draw)
    }
}
