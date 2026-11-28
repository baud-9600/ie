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

    val Settings: DrawScope.() -> Unit = {
        val w = 2.dp.toPx()
        listOf(0.3f to 0.6f, 0.5f to 0.35f, 0.7f to 0.65f).forEach { (y, knob) ->
            drawLine(Color.Black, Offset(size.width * 0.12f, size.height * y), Offset(size.width * 0.88f, size.height * y), w, StrokeCap.Round)
            drawCircle(Color.White, 3.5.dp.toPx(), Offset(size.width * knob, size.height * y))
            drawCircle(Color.Black, 3.5.dp.toPx(), Offset(size.width * knob, size.height * y), style = Stroke(w))
        }
    }
}

/** A 48 dp target around a 24 dp glyph, as a top bar wants. */
@Composable
fun BarIcon(draw: DrawScope.() -> Unit, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(24.dp), onDraw = draw)
    }
}
