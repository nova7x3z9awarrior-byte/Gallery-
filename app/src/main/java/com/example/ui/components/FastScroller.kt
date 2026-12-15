package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.TactileCardElevated
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun GridFastScroller(
    gridState: LazyGridState,
    totalItemCount: Int,
    sectionLabelForIndex: (Int) -> String,
    modifier: Modifier = Modifier
) {
    if (totalItemCount < 24) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }
    var isRecentlyScrolled by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val isScrolling = gridState.isScrollInProgress
    LaunchedEffect(isScrolling, isDragging) {
        if (isScrolling || isDragging) {
            isRecentlyScrolled = true
        } else {
            delay(1400L)
            isRecentlyScrolled = false
        }
    }

    val maxScrollableIndex = (totalItemCount - 1).coerceAtLeast(1)
    val currentFraction = if (isDragging) {
        dragFraction
    } else {
        (gridState.firstVisibleItemIndex.toFloat() / maxScrollableIndex.toFloat()).coerceIn(0f, 1f)
    }

    val activeIndex = (currentFraction * maxScrollableIndex).roundToInt().coerceIn(0, maxScrollableIndex)
    val dateBubbleText = sectionLabelForIndex(activeIndex)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = 72.dp, bottom = 92.dp, end = 4.dp)
    ) {
        val trackHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val thumbHeightDp = 44.dp
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
        val usableRangePx = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val thumbOffsetPx = (currentFraction * usableRangePx).roundToInt()

        AnimatedVisibility(
            visible = isRecentlyScrolled || isDragging,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.offset { IntOffset(0, thumbOffsetPx) }
            ) {
                if (isDragging && dateBubbleText.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(TactileCardElevated)
                            .border(0.75.dp, Color(0xFF3A3A3D), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = dateBubbleText,
                            color = TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(thumbHeightDp)
                        .pointerInput(totalItemCount, usableRangePx) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    isDragging = true
                                    dragFraction = (gridState.firstVisibleItemIndex.toFloat() / maxScrollableIndex)
                                        .coerceIn(0f, 1f)
                                },
                                onDragEnd = { isDragging = false },
                                onDragCancel = { isDragging = false },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val next = (dragFraction + dragAmount / usableRangePx).coerceIn(0f, 1f)
                                    dragFraction = next
                                    val targetIdx = (next * maxScrollableIndex).roundToInt()
                                        .coerceIn(0, maxScrollableIndex)
                                    scope.launch {
                                        gridState.scrollToItem(targetIdx)
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (isDragging) 8.dp else 5.dp)
                            .height(thumbHeightDp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isDragging) AppleBlue else Color(0xCCAEAEB2))
                    )
                }
            }
        }
    }
}
