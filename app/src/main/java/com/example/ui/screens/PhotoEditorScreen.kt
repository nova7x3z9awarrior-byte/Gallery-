package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.Crop
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.editor.CropAspect
import com.example.data.editor.EditParams
import com.example.data.editor.EditorFilter
import com.example.data.editor.ImageEditorProcessor
import com.example.data.editor.NormalizedCropRect
import com.example.data.model.MediaItem
import com.example.ui.theme.AppleBlue
import com.example.ui.theme.BottomBarBlack
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TactileCard
import com.example.ui.theme.TactileCardElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix

private enum class EditorTab {
    FILTERS,
    ADJUST,
    CROP
}

private enum class DragCorner {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    MOVE
}

@Composable
fun PhotoEditorScreen(
    item: MediaItem,
    onCancel: () -> Unit,
    onSave: (EditParams, (Boolean) -> Unit) -> Unit
) {
    BackHandler(onBack = onCancel)

    val context = LocalContext.current
    var baseBitmap by remember(item.uri) { mutableStateOf<Bitmap?>(null) }
    var history by remember(item.id) { mutableStateOf(listOf(EditParams())) }
    var historyIndex by remember(item.id) { mutableIntStateOf(0) }
    val params = history.getOrElse(historyIndex) { EditParams() }
    var draftParams by remember(item.id) { mutableStateOf(params) }
    LaunchedEffect(historyIndex, history) {
        draftParams = history.getOrElse(historyIndex) { EditParams() }
    }

    var activeTab by remember { mutableStateOf(EditorTab.FILTERS) }
    var isSaving by remember { mutableStateOf(false) }

    fun commitParams(newParams: EditParams) {
        val current = history.getOrElse(historyIndex) { EditParams() }
        if (newParams == current) return
        val trimmed = history.take(historyIndex + 1)
        history = (trimmed + newParams).takeLast(30)
        historyIndex = history.lastIndex
        draftParams = newParams
    }

    LaunchedEffect(item.uri) {
        baseBitmap = ImageEditorProcessor.loadPreviewBitmap(context, item.uri, maxDimension = 1280)
    }

    // Apply exact bitmap rotation + straighten + flip so Crop preview is 100% WYSIWYG with saved output
    val transformedBitmap = remember(
        baseBitmap,
        draftParams.rotationDegrees,
        draftParams.straightenDegrees,
        draftParams.flipHorizontal
    ) {
        val src = baseBitmap ?: return@remember null
        ImageEditorProcessor.applyGeometryToBitmap(
            source = src,
            rotationDegrees = draftParams.rotationDegrees,
            straightenDegrees = draftParams.straightenDegrees,
            flipHorizontal = draftParams.flipHorizontal
        )
    }

    val composeMatrix = remember(
        draftParams.filter,
        draftParams.brightness,
        draftParams.contrast,
        draftParams.saturation
    ) {
        ComposeColorMatrix(ImageEditorProcessor.buildColorMatrix(draftParams).array)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Action Bar (Cancel, Undo/Redo, Reset, Save)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onCancel,
                enabled = !isSaving,
                modifier = Modifier.testTag("editor_cancel")
            ) {
                Text("Cancel", color = TextSecondary, fontSize = 15.sp)
            }

            Spacer(modifier = Modifier.weight(1f))

            IconButton(
                onClick = { if (historyIndex > 0) historyIndex-- },
                enabled = !isSaving && historyIndex > 0,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (historyIndex > 0) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = { if (historyIndex < history.lastIndex) historyIndex++ },
                enabled = !isSaving && historyIndex < history.lastIndex,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (historyIndex < history.lastIndex) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }
            TextButton(
                onClick = { commitParams(EditParams()) },
                enabled = !isSaving && draftParams != EditParams()
            ) {
                Text("Reset", color = TextPrimary, fontSize = 14.sp)
            }

            TextButton(
                onClick = {
                    isSaving = true
                    onSave(draftParams) { isSaving = false }
                },
                enabled = !isSaving && transformedBitmap != null,
                modifier = Modifier.testTag("editor_save")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = AppleBlue,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = "Save",
                        color = AppleBlue,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Live WYSIWYG Preview Canvas with Interactive Crop Overlay
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = transformedBitmap
            if (bmp == null) {
                CircularProgressIndicator(color = AppleBlue)
            } else {
                val density = LocalDensity.current
                val maxW = with(density) { maxWidth.toPx() }
                val maxH = with(density) { maxHeight.toPx() }
                val bmpRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                val boxRatio = maxW / maxH.coerceAtLeast(1f)
                val (dispW, dispH) = if (bmpRatio > boxRatio) {
                    maxW to (maxW / bmpRatio)
                } else {
                    (maxH * bmpRatio) to maxH
                }
                val dispWDp = with(density) { dispW.toDp() }
                val dispHDp = with(density) { dispH.toDp() }

                Box(
                    modifier = Modifier
                        .size(dispWDp, dispHDp)
                        .clip(RoundedCornerShape(6.dp))
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Edited preview",
                        contentScale = ContentScale.FillBounds,
                        colorFilter = ColorFilter.colorMatrix(composeMatrix),
                        modifier = Modifier.fillMaxSize()
                    )

                    val rect = draftParams.cropRect
                    if (activeTab == EditorTab.CROP || !rect.isFull) {
                        CropOverlayCanvas(
                            cropRect = rect,
                            aspectRatio = draftParams.cropAspect.ratio,
                            imageRatio = bmpRatio,
                            interactive = activeTab == EditorTab.CROP,
                            onRectChange = { updated ->
                                draftParams = draftParams.copy(cropRect = updated)
                            },
                            onCommitRect = {
                                commitParams(draftParams)
                            }
                        )
                    }
                }
            }
        }

        // Tool Controls Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(BottomBarBlack)
                .padding(top = 10.dp, bottom = 8.dp)
        ) {
            when (activeTab) {
                EditorTab.FILTERS -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EditorFilter.entries.forEach { filter ->
                            val selected = draftParams.filter == filter
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) AppleBlue else TactileCard)
                                    .clickable { commitParams(draftParams.copy(filter = filter)) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                EditorTab.ADJUST -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        AdjustSliderRow(
                            label = "Brightness",
                            value = draftParams.brightness,
                            range = -0.4f..0.4f,
                            onValueChange = { draftParams = draftParams.copy(brightness = it) },
                            onCommit = { commitParams(draftParams) }
                        )
                        AdjustSliderRow(
                            label = "Contrast",
                            value = draftParams.contrast,
                            range = 0.6f..1.5f,
                            onValueChange = { draftParams = draftParams.copy(contrast = it) },
                            onCommit = { commitParams(draftParams) }
                        )
                        AdjustSliderRow(
                            label = "Saturation",
                            value = draftParams.saturation,
                            range = 0f..2f,
                            onValueChange = { draftParams = draftParams.copy(saturation = it) },
                            onCommit = { commitParams(draftParams) }
                        )
                    }
                }

                EditorTab.CROP -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Straighten slider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Straighten ${draftParams.straightenDegrees.roundToInt()}°",
                                color = TextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.width(96.dp)
                            )
                            Slider(
                                value = draftParams.straightenDegrees,
                                onValueChange = { draftParams = draftParams.copy(straightenDegrees = it) },
                                onValueChangeFinished = { commitParams(draftParams) },
                                valueRange = -45f..45f,
                                colors = SliderDefaults.colors(
                                    thumbColor = TextPrimary,
                                    activeTrackColor = AppleBlue,
                                    inactiveTrackColor = TactileCardElevated
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    val nextRot = (draftParams.rotationDegrees + 90) % 360
                                    val bmp = baseBitmap
                                    val rotatedW = if (nextRot == 90 || nextRot == 270) bmp?.height ?: 1 else bmp?.width ?: 1
                                    val rotatedH = if (nextRot == 90 || nextRot == 270) bmp?.width ?: 1 else bmp?.height ?: 1
                                    val nextCrop = ImageEditorProcessor.computeCenteredCropRect(
                                        rotatedW,
                                        rotatedH,
                                        draftParams.cropAspect.ratio
                                    )
                                    commitParams(draftParams.copy(rotationDegrees = nextRot, cropRect = nextCrop))
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(TactileCard, RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.RotateRight,
                                    contentDescription = "Rotate 90",
                                    tint = TextPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    commitParams(draftParams.copy(flipHorizontal = !draftParams.flipHorizontal))
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        if (draftParams.flipHorizontal) AppleBlue else TactileCard,
                                        RoundedCornerShape(12.dp)
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Flip,
                                    contentDescription = "Flip Horizontal",
                                    tint = TextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CropAspect.entries.forEach { aspect ->
                                    val selected = draftParams.cropAspect == aspect
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) AppleBlue else TactileCardElevated)
                                            .border(
                                                0.5.dp,
                                                if (selected) AppleBlue else Color.Transparent,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                val bmp = transformedBitmap
                                                val newRect = when (aspect) {
                                                    CropAspect.ORIGINAL -> NormalizedCropRect.FULL
                                                    CropAspect.FREE -> if (draftParams.cropRect.isFull) {
                                                        NormalizedCropRect(0.08f, 0.08f, 0.92f, 0.92f)
                                                    } else {
                                                        draftParams.cropRect
                                                    }
                                                    else -> ImageEditorProcessor.computeCenteredCropRect(
                                                        bmp?.width ?: 1,
                                                        bmp?.height ?: 1,
                                                        aspect.ratio
                                                    )
                                                }
                                                commitParams(draftParams.copy(cropAspect = aspect, cropRect = newRect))
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = aspect.label,
                                            color = TextPrimary,
                                            fontSize = 12.5.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EditorModeTab(
                    icon = Icons.Outlined.Palette,
                    label = "Filters",
                    selected = activeTab == EditorTab.FILTERS,
                    onClick = { activeTab = EditorTab.FILTERS }
                )
                EditorModeTab(
                    icon = Icons.Outlined.Tune,
                    label = "Adjust",
                    selected = activeTab == EditorTab.ADJUST,
                    onClick = { activeTab = EditorTab.ADJUST }
                )
                EditorModeTab(
                    icon = Icons.Outlined.Crop,
                    label = "Crop & Rotate",
                    selected = activeTab == EditorTab.CROP,
                    onClick = { activeTab = EditorTab.CROP }
                )
            }
        }
    }
}

@Composable
private fun CropOverlayCanvas(
    cropRect: NormalizedCropRect,
    aspectRatio: Float?,
    imageRatio: Float,
    interactive: Boolean,
    onRectChange: (NormalizedCropRect) -> Unit,
    onCommitRect: () -> Unit
) {
    var activeCorner by remember { mutableStateOf(DragCorner.NONE) }
    var currentRect by remember(cropRect) { mutableStateOf(cropRect) }

    val gestureMod = if (interactive) {
        Modifier.pointerInput(aspectRatio, imageRatio) {
            detectDragGestures(
                onDragStart = { start ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val l = currentRect.left * w
                    val t = currentRect.top * h
                    val r = currentRect.right * w
                    val b = currentRect.bottom * h
                    val tol = 56f
                    activeCorner = when {
                        abs(start.x - l) < tol && abs(start.y - t) < tol -> DragCorner.TOP_LEFT
                        abs(start.x - r) < tol && abs(start.y - t) < tol -> DragCorner.TOP_RIGHT
                        abs(start.x - l) < tol && abs(start.y - b) < tol -> DragCorner.BOTTOM_LEFT
                        abs(start.x - r) < tol && abs(start.y - b) < tol -> DragCorner.BOTTOM_RIGHT
                        start.x in l..r && start.y in t..b -> DragCorner.MOVE
                        else -> DragCorner.NONE
                    }
                },
                onDragEnd = {
                    activeCorner = DragCorner.NONE
                    onCommitRect()
                },
                onDragCancel = {
                    activeCorner = DragCorner.NONE
                },
                onDrag = { change, drag ->
                    change.consume()
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    val dx = drag.x / w
                    val dy = drag.y / h
                    val minSpan = 0.15f

                    var nl = currentRect.left
                    var nt = currentRect.top
                    var nr = currentRect.right
                    var nb = currentRect.bottom

                    when (activeCorner) {
                        DragCorner.MOVE -> {
                            val spanW = nr - nl
                            val spanH = nb - nt
                            nl = (nl + dx).coerceIn(0f, 1f - spanW)
                            nt = (nt + dy).coerceIn(0f, 1f - spanH)
                            nr = nl + spanW
                            nb = nt + spanH
                        }
                        DragCorner.TOP_LEFT -> {
                            nl = (nl + dx).coerceIn(0f, nr - minSpan)
                            nt = if (aspectRatio != null) {
                                val targetH = ((nr - nl) * imageRatio / aspectRatio)
                                (nb - targetH).coerceIn(0f, nb - minSpan)
                            } else {
                                (nt + dy).coerceIn(0f, nb - minSpan)
                            }
                        }
                        DragCorner.TOP_RIGHT -> {
                            nr = (nr + dx).coerceIn(nl + minSpan, 1f)
                            nt = if (aspectRatio != null) {
                                val targetH = ((nr - nl) * imageRatio / aspectRatio)
                                (nb - targetH).coerceIn(0f, nb - minSpan)
                            } else {
                                (nt + dy).coerceIn(0f, nb - minSpan)
                            }
                        }
                        DragCorner.BOTTOM_LEFT -> {
                            nl = (nl + dx).coerceIn(0f, nr - minSpan)
                            nb = if (aspectRatio != null) {
                                val targetH = ((nr - nl) * imageRatio / aspectRatio)
                                (nt + targetH).coerceIn(nt + minSpan, 1f)
                            } else {
                                (nb + dy).coerceIn(nt + minSpan, 1f)
                            }
                        }
                        DragCorner.BOTTOM_RIGHT -> {
                            nr = (nr + dx).coerceIn(nl + minSpan, 1f)
                            nb = if (aspectRatio != null) {
                                val targetH = ((nr - nl) * imageRatio / aspectRatio)
                                (nt + targetH).coerceIn(nt + minSpan, 1f)
                            } else {
                                (nb + dy).coerceIn(nt + minSpan, 1f)
                            }
                        }
                        DragCorner.NONE -> Unit
                    }

                    // Clamp if locked aspect ratio overflowed height
                    if (aspectRatio != null && activeCorner != DragCorner.MOVE && activeCorner != DragCorner.NONE) {
                        val normRatio = aspectRatio / imageRatio
                        val curW = nr - nl
                        val curH = nb - nt
                        if (curH * normRatio > 1f) {
                            // Keep inside vertical bounds
                            val adjustedW = (curH * normRatio).coerceIn(minSpan, 1f)
                            nr = (nl + adjustedW).coerceAtMost(1f)
                        }
                    }

                    val next = NormalizedCropRect(nl, nt, nr, nb)
                    currentRect = next
                    onRectChange(next)
                }
            )
        }
    } else {
        Modifier
    }

    Canvas(modifier = Modifier.fillMaxSize().then(gestureMod)) {
        val l = currentRect.left * size.width
        val t = currentRect.top * size.height
        val r = currentRect.right * size.width
        val b = currentRect.bottom * size.height
        val scrim = Color.Black.copy(alpha = 0.58f)

        // Dimmed regions outside crop rect
        drawRect(scrim, topLeft = Offset.Zero, size = Size(size.width, t))
        drawRect(scrim, topLeft = Offset(0f, b), size = Size(size.width, size.height - b))
        drawRect(scrim, topLeft = Offset(0f, t), size = Size(l, b - t))
        drawRect(scrim, topLeft = Offset(r, t), size = Size(size.width - r, b - t))

        // Crop border
        drawRect(
            color = Color.White,
            topLeft = Offset(l, t),
            size = Size(r - l, b - t),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
        )

        if (interactive) {
            // Rule-of-thirds grid lines
            val thirdW = (r - l) / 3f
            val thirdH = (b - t) / 3f
            for (i in 1..2) {
                drawLine(
                    color = Color.White.copy(alpha = 0.35f),
                    start = Offset(l + thirdW * i, t),
                    end = Offset(l + thirdW * i, b),
                    strokeWidth = 1.5f
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.35f),
                    start = Offset(l, t + thirdH * i),
                    end = Offset(r, t + thirdH * i),
                    strokeWidth = 1.5f
                )
            }

            // Corner handles
            val handleRadius = 11f
            listOf(
                Offset(l, t),
                Offset(r, t),
                Offset(l, b),
                Offset(r, b)
            ).forEach { corner ->
                drawCircle(color = AppleBlue, radius = handleRadius, center = corner)
                drawCircle(color = Color.White, radius = handleRadius - 4f, center = corner)
            }
        }
    }
}

@Composable
private fun AdjustSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onCommit: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextSecondary,
            fontSize = 12.sp,
            modifier = Modifier.width(74.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onCommit,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = TextPrimary,
                activeTrackColor = AppleBlue,
                inactiveTrackColor = TactileCardElevated
            ),
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
        )
    }
}

@Composable
private fun EditorModeTab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val color = if (selected) AppleBlue else TextSecondary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = color, modifier = Modifier.size(18.dp))
        Text(text = label, color = color, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
    }
}
