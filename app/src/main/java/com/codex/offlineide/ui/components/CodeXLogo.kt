package com.codex.offlineide.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codex.offlineide.data.model.ProjectLanguage
import com.codex.offlineide.ui.theme.CodeXColors

@Composable
fun CodeXLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val neon = CodeXColors.NeonViolet

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF15192B), Color(0xFF0E111D)),
                ),
            )
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(listOf(neon, secondary)),
                shape = RoundedCornerShape(12.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.64f)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)

            // Left bracket '<'
            val leftBracket = Path().apply {
                moveTo(w * 0.30f, h * 0.24f)
                lineTo(w * 0.08f, h * 0.50f)
                lineTo(w * 0.30f, h * 0.76f)
            }
            drawPath(leftBracket, brush = Brush.linearGradient(listOf(primary, neon)), style = stroke)

            // Right bracket '>'
            val rightBracket = Path().apply {
                moveTo(w * 0.70f, h * 0.24f)
                lineTo(w * 0.92f, h * 0.50f)
                lineTo(w * 0.70f, h * 0.76f)
            }
            drawPath(rightBracket, brush = Brush.linearGradient(listOf(neon, secondary)), style = stroke)

            // Center X monogram
            drawLine(
                brush = Brush.linearGradient(listOf(primary, secondary)),
                start = Offset(w * 0.36f, h * 0.28f),
                end = Offset(w * 0.64f, h * 0.72f),
                strokeWidth = w * 0.14f,
                cap = StrokeCap.Round,
            )
            drawLine(
                brush = Brush.linearGradient(listOf(secondary, primary)),
                start = Offset(w * 0.64f, h * 0.28f),
                end = Offset(w * 0.36f, h * 0.72f),
                strokeWidth = w * 0.14f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun CodeXBrandHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CodeXLogoMark(size = 44.dp)
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "CodeX",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "OFFLINE IDE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = "Python • Java • HTML • CSS",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun LanguageBadge(
    language: ProjectLanguage,
    modifier: Modifier = Modifier,
) {
    val badgeColor = when (language) {
        ProjectLanguage.PYTHON -> CodeXColors.PythonYellow
        ProjectLanguage.JAVA -> CodeXColors.JavaOrange
        ProjectLanguage.HTML -> CodeXColors.HtmlCoral
        ProjectLanguage.CSS -> CodeXColors.CssCyan
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(badgeColor.copy(alpha = 0.15f))
            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = language.shortBadge,
            style = MaterialTheme.typography.labelSmall,
            color = badgeColor,
            fontWeight = FontWeight.Bold,
        )
    }
}
