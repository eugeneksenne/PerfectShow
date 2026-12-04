package com.wonderful.ishow.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.ishow.ui.theme.AtelierColors
import kotlin.math.roundToInt

/**
 * Interactive Before / After comparison divider handle & pill badges.
 * Left of [splitFraction] shows "BEFORE" (bare skin); right shows "AFTER" (glam).
 */
@Composable
fun SplitCompareOverlay(
    splitFraction: Float,
    onSplitChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    leftLabel: String = "BEFORE",
    rightLabel: String = "AFTER"
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        val dividerXPx = (splitFraction.coerceIn(0.06f, 0.94f) * widthPx)

        // Top comparison pills
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SplitLabelPill(text = leftLabel)
            SplitLabelPill(text = rightLabel, accent = true)
        }

        // Hairline vertical divider
        Box(
            modifier = Modifier
                .offset { IntOffset(dividerXPx.roundToInt(), 0) }
                .width(2.dp)
                .fillMaxHeight()
                .background(AtelierColors.ChampagneGold.copy(alpha = 0.92f))
        )

        // Draggable 48dp circular handle
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (dividerXPx - with(density) { 24.dp.toPx() }).roundToInt(),
                        y = 0
                    )
                }
                .align(Alignment.CenterStart)
                .size(48.dp)
                .testTag("split_compare_handle")
                .semantics { contentDescription = "Drag to compare before and after makeup" }
                .pointerInput(widthPx) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        val next = ((splitFraction * widthPx + dragAmount) / widthPx).coerceIn(0.06f, 0.94f)
                        onSplitChange(next)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(AtelierColors.VelvetCard.copy(alpha = 0.92f))
                    .border(1.5.dp, AtelierColors.ChampagneGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CompareArrows,
                    contentDescription = null,
                    tint = AtelierColors.ChampagneGold,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SplitLabelPill(
    text: String,
    accent: Boolean = false
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (accent) AtelierColors.ChampagneGold.copy(alpha = 0.22f)
                else Color.Black.copy(alpha = 0.45f)
            )
            .border(
                width = 1.dp,
                color = if (accent) AtelierColors.ChampagneGold.copy(alpha = 0.7f)
                else Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(50)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp
            ),
            color = if (accent) AtelierColors.ChampagneGold else AtelierColors.IvoryText
        )
    }
}
