package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AttendanceCounts
import com.example.data.model.AttendanceStatus
import com.example.ui.theme.ClassAccentPalette
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAttendanceColors
import com.example.util.DateAndShareUtils

@Composable
fun statusColors(status: AttendanceStatus): Pair<Color, Color> {
    val palette = LocalAttendanceColors.current
    return when (status) {
        AttendanceStatus.HADIR -> palette.hadir to palette.hadirContainer
        AttendanceStatus.SAKIT -> palette.sakit to palette.sakitContainer
        AttendanceStatus.IZIN -> palette.izin to palette.izinContainer
        AttendanceStatus.ALPA -> palette.alpa to palette.alpaContainer
    }
}

@Composable
fun statusOnContainerColor(status: AttendanceStatus): Color {
    val palette = LocalAttendanceColors.current
    return when (status) {
        AttendanceStatus.HADIR -> palette.onHadirContainer
        AttendanceStatus.SAKIT -> palette.onSakitContainer
        AttendanceStatus.IZIN -> palette.onIzinContainer
        AttendanceStatus.ALPA -> palette.onAlpaContainer
    }
}

fun classAccentColor(colorIndex: Long): Color {
    val idx = colorIndex.toInt().mod(ClassAccentPalette.size)
    return ClassAccentPalette[idx]
}

@Composable
fun StudentAvatar(
    fullName: String,
    genderCode: String,
    size: Dp = 44.dp,
    status: AttendanceStatus? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAttendanceColors.current
    val bgColor = when {
        status != null -> statusColors(status).second
        genderCode == "P" -> palette.izinContainer
        else -> palette.hadirContainer
    }
    val textColor = when {
        status != null -> statusOnContainerColor(status)
        genderCode == "P" -> palette.onIzinContainer
        else -> palette.onHadirContainer
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
    ) {
        Text(
            text = DateAndShareUtils.initials(fullName),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = if (size >= 48.dp) 16.sp else 13.sp,
            ),
            color = textColor,
            maxLines = 1,
        )
    }
}

@Composable
fun StatusPillButton(
    status: AttendanceStatus,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "status_${status.code.lowercase()}",
) {
    val (solid, container) = statusColors(status)
    val onContainer = statusOnContainerColor(status)
    val bg by animateColorAsState(
        targetValue = if (selected) solid else container.copy(alpha = 0.55f),
        animationSpec = spring(stiffness = 500f),
        label = "status_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else onContainer.copy(alpha = 0.85f),
        animationSpec = spring(stiffness = 500f),
        label = "status_fg",
    )
    val borderColor = if (selected) solid else onContainer.copy(alpha = 0.14f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
    ) {
        Text(
            text = status.shortLabel,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun StatusBadge(
    status: AttendanceStatus,
    modifier: Modifier = Modifier,
) {
    val (_, container) = statusColors(status)
    val onContainer = statusOnContainerColor(status)
    Surface(
        color = container,
        shape = RoundedCornerShape(99.dp),
        modifier = modifier,
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = onContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
fun StackedAttendanceBar(
    counts: AttendanceCounts,
    totalStudents: Int,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
) {
    val palette = LocalAttendanceColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val denom = maxOf(totalStudents, counts.totalRecorded, 1).toFloat()

    val hadirFrac by animateFloatAsState(counts.hadir / denom, tween(450), label = "h")
    val sakitFrac by animateFloatAsState(counts.sakit / denom, tween(450), label = "s")
    val izinFrac by animateFloatAsState(counts.izin / denom, tween(450), label = "i")
    val alpaFrac by animateFloatAsState(counts.alpa / denom, tween(450), label = "a")

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(99.dp))
            .background(trackColor),
    ) {
        var startX = 0f
        val segments = listOf(
            hadirFrac to palette.hadir,
            sakitFrac to palette.sakit,
            izinFrac to palette.izin,
            alpaFrac to palette.alpa,
        )
        segments.forEach { (frac, color) ->
            if (frac > 0f) {
                val segWidth = (size.width * frac).coerceAtMost(size.width - startX)
                drawRect(
                    color = color,
                    topLeft = Offset(startX, 0f),
                    size = Size(segWidth, size.height),
                )
                startX += segWidth
            }
        }
    }
}

@Composable
fun AttendanceDonutChart(
    counts: AttendanceCounts,
    size: Dp = 160.dp,
    strokeWidth: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAttendanceColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val total = counts.totalRecorded

    val hadirSweep by animateFloatAsState(
        targetValue = if (total == 0) 0f else (counts.hadir.toFloat() / total) * 360f,
        animationSpec = tween(600),
        label = "donut_h",
    )
    val sakitSweep by animateFloatAsState(
        targetValue = if (total == 0) 0f else (counts.sakit.toFloat() / total) * 360f,
        animationSpec = tween(600),
        label = "donut_s",
    )
    val izinSweep by animateFloatAsState(
        targetValue = if (total == 0) 0f else (counts.izin.toFloat() / total) * 360f,
        animationSpec = tween(600),
        label = "donut_i",
    )
    val alpaSweep by animateFloatAsState(
        targetValue = if (total == 0) 0f else (counts.alpa.toFloat() / total) * 360f,
        animationSpec = tween(600),
        label = "donut_a",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            var currentAngle = -90f
            val arcs = listOf(
                hadirSweep to palette.hadir,
                sakitSweep to palette.sakit,
                izinSweep to palette.izin,
                alpaSweep to palette.alpa,
            )
            arcs.forEach { (sweep, color) ->
                if (sweep > 0.5f) {
                    drawArc(
                        color = color,
                        startAngle = currentAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt),
                    )
                    currentAngle += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (total == 0) "—" else "${counts.attendancePercent}%",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (total == 0) "Belum ada" else "Kehadiran",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun EmptyClassroomState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actionTestTag: String = "empty_state_action_button",
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_classroom_1798163045800)
    } else null

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        AsyncImage(
            model = R.drawable.img_empty_classroom_1798163045800,
            contentDescription = stringResource(R.string.cd_empty_classroom),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(24.dp)),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag(actionTestTag),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ErrorStateBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun MetricMiniChip(
    label: String,
    value: Int,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 1.dp,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = value.toString(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
