package dev.community.dionative.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.community.dionative.domain.model.LessonStatus
import dev.community.dionative.ui.theme.DioAmber
import dev.community.dionative.ui.theme.DioBorder
import dev.community.dionative.ui.theme.DioEmerald
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurfaceVariant
import dev.community.dionative.ui.theme.DioTextMuted
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioViolet

@Composable
fun GradientProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    heightDp: Int = 7
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(DioSurfaceVariant)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(heightDp.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(DioViolet, DioMagenta)
                        )
                    )
            )
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accentColor.copy(alpha = 0.16f))
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = DioTextPrimary
        )
    }
}

@Composable
fun LessonStatusIcon(
    status: LessonStatus,
    modifier: Modifier = Modifier
) {
    when (status) {
        LessonStatus.COMPLETED -> Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = "Concluída",
            tint = DioEmerald,
            modifier = modifier.size(22.dp)
        )

        LessonStatus.IN_PROGRESS -> Icon(
            imageVector = Icons.Rounded.PlayCircle,
            contentDescription = "Em andamento",
            tint = DioAmber,
            modifier = modifier.size(22.dp)
        )

        LessonStatus.PENDING -> Icon(
            imageVector = Icons.Rounded.RadioButtonUnchecked,
            contentDescription = "Pendente",
            tint = DioTextMuted,
            modifier = modifier.size(22.dp)
        )
    }
}

@Composable
fun CategoryBadge(
    text: String,
    accentColor: Color = DioViolet,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(accentColor.copy(alpha = 0.15f))
            .border(1.dp, DioBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = DioTextPrimary
        )
    }
}
