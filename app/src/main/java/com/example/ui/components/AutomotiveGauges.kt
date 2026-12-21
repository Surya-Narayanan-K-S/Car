package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.TextSecondary

@Composable
fun SpeedometerGauge(speed: Float, maxSpeed: Float = 120f, modifier: Modifier = Modifier) {
    val fraction = (speed / maxSpeed).coerceIn(0f, 1f)
    val sweepAngle = 240f
    val startAngle = 150f
    val secColor = MaterialTheme.colorScheme.secondary

    Box(modifier = modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 16.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = Color.DarkGray.copy(alpha = 0.4f),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            drawArc(
                brush = Brush.sweepGradient(listOf(ElectricCyan, secColor)),
                startAngle = startAngle,
                sweepAngle = sweepAngle * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${speed.toInt()}",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 42.sp,
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                text = "KM/H",
                color = TextSecondary,
                fontSize = 12.sp,
                letterSpacing = 2.sp
            )
        }
    }
}

@Composable
fun RpmGauge(rpm: Int, maxRpm: Int = 8000, modifier: Modifier = Modifier) {
    val fraction = (rpm.toFloat() / maxRpm).coerceIn(0f, 1f)
    val sweepAngle = 240f
    val startAngle = 150f
    val secColor = MaterialTheme.colorScheme.secondary
    val tertColor = MaterialTheme.colorScheme.tertiary

    Box(modifier = modifier.size(160.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 12.dp.toPx()
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = Color.DarkGray.copy(alpha = 0.4f),
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            drawArc(
                brush = Brush.sweepGradient(listOf(secColor, tertColor)),
                startAngle = startAngle,
                sweepAngle = sweepAngle * fraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$rpm",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 28.sp,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "RPM",
                color = TextSecondary,
                fontSize = 10.sp,
                letterSpacing = 2.sp
            )
        }
    }
}
