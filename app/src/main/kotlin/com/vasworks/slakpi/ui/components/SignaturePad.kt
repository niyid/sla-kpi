package com.vasworks.slakpi.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AColor
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Holds the strokes of a signature. Replaces the legacy jSignature canvas. */
@Stable
class SignatureState {
    internal val strokes = mutableListOf<MutableList<Offset>>()
    internal var size by mutableStateOf(IntSize.Zero)
    var version by mutableIntStateOf(0); internal set

    val strokePointCounts: List<Int> get() = strokes.map { it.size }
    val isEmpty: Boolean get() = strokes.isEmpty()

    fun clear() { strokes.clear(); version++ }

    /** White-background PNG-ready bitmap, or null when nothing was drawn. */
    fun toBitmap(width: Int = 600): Bitmap? {
        if (strokes.isEmpty() || size.width == 0) return null
        val scale = width.toFloat() / size.width
        val bmp = Bitmap.createBitmap(width, (size.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp); c.drawColor(AColor.WHITE)
        val p = Paint().apply { color = AColor.BLACK; style = Paint.Style.STROKE; strokeWidth = 3f * scale * 1.5f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; isAntiAlias = true }
        for (s in strokes) {
            val path = android.graphics.Path()
            s.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x * scale, o.y * scale) else path.lineTo(o.x * scale, o.y * scale) }
            if (s.size == 1) c.drawPoint(s[0].x * scale, s[0].y * scale, p) else c.drawPath(path, p)
        }
        return bmp
    }
}

@Composable
fun SignaturePad(state: SignatureState, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    Canvas(
        modifier.fillMaxWidth().height(150.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
            .onSizeChanged { state.size = it }
            .pointerInput(state) {
                detectDragGestures(
                    onDragStart = { state.strokes.add(mutableListOf(it)); state.version++ },
                    onDrag = { change, _ -> change.consume(); state.strokes.lastOrNull()?.add(change.position); state.version++ }
                )
            }
    ) {
        state.version   // read to subscribe to changes
        for (s in state.strokes) {
            if (s.size < 2) { s.firstOrNull()?.let { drawCircle(ink, 2.dp.toPx(), it) }; continue }
            val path = Path().apply { moveTo(s[0].x, s[0].y); s.drop(1).forEach { lineTo(it.x, it.y) } }
            drawPath(path, ink, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}
