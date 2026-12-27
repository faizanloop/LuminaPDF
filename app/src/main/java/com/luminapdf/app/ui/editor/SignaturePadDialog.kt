package com.luminapdf.app.ui.editor

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

@Composable
fun SignaturePadDialog(
    onDismiss: () -> Unit,
    onConfirmSignature: (Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val currentStroke = remember { mutableStateListOf<Offset>() }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = "Draw Signature",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Sign smoothly below to place on your PDF",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        currentStroke.clear()
                                        currentStroke.add(offset)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentStroke.add(change.position)
                                    },
                                    onDragEnd = {
                                        if (currentStroke.isNotEmpty()) {
                                            strokes.add(currentStroke.toList())
                                        }
                                        currentStroke.clear()
                                    },
                                    onDragCancel = { currentStroke.clear() }
                                )
                            }
                    ) {
                        // Baseline guide
                        drawLine(
                            color = Color(0xFFE2E8F0),
                            start = Offset(24f, size.height * 0.76f),
                            end = Offset(size.width - 24f, size.height * 0.76f),
                            strokeWidth = 2f
                        )

                        val all = strokes + listOf(currentStroke.toList())
                        all.forEach { pts ->
                            if (pts.isNotEmpty()) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 1 until pts.size) {
                                        val p = pts[i - 1]
                                        val c = pts[i]
                                        quadraticTo(p.x, p.y, (p.x + c.x) * 0.5f, (p.y + c.y) * 0.5f)
                                    }
                                    lineTo(pts.last().x, pts.last().y)
                                }
                                drawPath(
                                    path = path,
                                    color = Color(0xFF0F172A),
                                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }

                    if (strokes.isEmpty() && currentStroke.isEmpty()) {
                        Text(
                            text = "Sign here",
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = {
                            strokes.clear()
                            currentStroke.clear()
                        }
                    ) {
                        Text("Clear")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                        Button(
                            enabled = strokes.isNotEmpty(),
                            onClick = {
                                val bmp = renderSignatureBitmap(strokes)
                                onConfirmSignature(bmp)
                            }
                        ) {
                            Text("Place", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun renderSignatureBitmap(strokes: List<List<Offset>>): Bitmap {
    val allPoints = strokes.flatten()
    if (allPoints.isEmpty()) {
        return Bitmap.createBitmap(300, 120, Bitmap.Config.ARGB_8888)
    }
    val minX = allPoints.minOf { it.x } - 16f
    val minY = allPoints.minOf { it.y } - 16f
    val maxX = allPoints.maxOf { it.x } + 16f
    val maxY = allPoints.maxOf { it.y } + 16f

    val w = (maxX - minX).toInt().coerceAtLeast(120)
    val h = (maxY - minY).toInt().coerceAtLeast(60)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#0F172A")
        style = Paint.Style.STROKE
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    strokes.forEach { pts ->
        if (pts.isNotEmpty()) {
            val path = AndroidPath()
            path.moveTo(pts.first().x - minX, pts.first().y - minY)
            for (i in 1 until pts.size) {
                val p = pts[i - 1]
                val c = pts[i]
                path.quadTo(
                    p.x - minX,
                    p.y - minY,
                    (p.x + c.x) * 0.5f - minX,
                    (p.y + c.y) * 0.5f - minY
                )
            }
            path.lineTo(pts.last().x - minX, pts.last().y - minY)
            canvas.drawPath(path, paint)
        }
    }
    return bmp
}
