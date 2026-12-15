package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object ModernGalleryIcons {

    /**
     * Sleek SF-Symbols-inspired Photos icon (filled when active):
     * Rounded landscape frame with minimalist twin peaks & glowing sun cutout.
     */
    val PhotosFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ModernPhotosFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                // Outer rounded frame (x: 2.5..21.5, y: 3.5..20.5, rx=4)
                moveTo(6.5f, 3.5f)
                lineTo(17.5f, 3.5f)
                curveTo(19.71f, 3.5f, 21.5f, 5.29f, 21.5f, 7.5f)
                lineTo(21.5f, 16.5f)
                curveTo(21.5f, 18.71f, 19.71f, 20.5f, 17.5f, 20.5f)
                lineTo(6.5f, 20.5f)
                curveTo(4.29f, 20.5f, 2.5f, 18.71f, 2.5f, 16.5f)
                lineTo(2.5f, 7.5f)
                curveTo(2.5f, 5.29f, 4.29f, 3.5f, 6.5f, 3.5f)
                close()

                // Sun cutout (circle center 16.2, 8.6, r=1.85)
                moveTo(16.2f, 6.75f)
                curveTo(17.22f, 6.75f, 18.05f, 7.58f, 18.05f, 8.6f)
                curveTo(18.05f, 9.62f, 17.22f, 10.45f, 16.2f, 10.45f)
                curveTo(15.18f, 10.45f, 14.35f, 9.62f, 14.35f, 8.6f)
                curveTo(14.35f, 7.58f, 15.18f, 6.75f, 16.2f, 6.75f)
                close()

                // Minimalist mountain ridge cutout
                moveTo(5.6f, 17.2f)
                lineTo(9.8f, 11.4f)
                curveTo(10.2f, 10.85f, 11.0f, 10.85f, 11.4f, 11.4f)
                lineTo(13.8f, 14.7f)
                lineTo(15.2f, 12.95f)
                curveTo(15.58f, 12.48f, 16.3f, 12.48f, 16.68f, 12.96f)
                lineTo(18.6f, 15.4f)
                curveTo(19.0f, 15.92f, 18.63f, 17.2f, 17.95f, 17.2f)
                close()
            }
        }.build()
    }

    val PhotosOutlined: ImageVector by lazy {
        ImageVector.Builder(
            name = "ModernPhotosOutlined",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Rounded outer frame stroke
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.5f, 4f)
                lineTo(17.5f, 4f)
                curveTo(19.43f, 4f, 21f, 5.57f, 21f, 7.5f)
                lineTo(21f, 16.5f)
                curveTo(21f, 18.43f, 19.43f, 20f, 17.5f, 20f)
                lineTo(6.5f, 20f)
                curveTo(4.57f, 20f, 3f, 18.43f, 3f, 16.5f)
                lineTo(3f, 7.5f)
                curveTo(3f, 5.57f, 4.57f, 4f, 6.5f, 4f)
                close()
            }
            // Sun dot
            path(
                fill = SolidColor(Color.Black)
            ) {
                moveTo(16f, 7.2f)
                curveTo(16.88f, 7.2f, 17.6f, 7.92f, 17.6f, 8.8f)
                curveTo(17.6f, 9.68f, 16.88f, 10.4f, 16f, 10.4f)
                curveTo(15.12f, 10.4f, 14.4f, 9.68f, 14.4f, 8.8f)
                curveTo(14.4f, 7.92f, 15.12f, 7.2f, 16f, 7.2f)
                close()
            }
            // Smooth mountain contour line
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 16.8f)
                lineTo(8.9f, 11.1f)
                curveTo(9.45f, 10.52f, 10.37f, 10.55f, 10.88f, 11.16f)
                lineTo(13.6f, 14.4f)
                lineTo(15.3f, 12.6f)
                curveTo(15.82f, 12.05f, 16.7f, 12.06f, 17.2f, 12.63f)
                lineTo(20.5f, 16.4f)
            }
        }.build()
    }

    /**
     * Sleek Apple-Photos-inspired stacked Albums icon:
     * Subtle layered rear album tabs above a rounded front card.
     */
    val AlbumsFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ModernAlbumsFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Top subtle stacked bar
            path(fill = SolidColor(Color.Black), fillAlpha = 0.5f) {
                moveTo(7.2f, 3.2f)
                lineTo(16.8f, 3.2f)
                curveTo(17.4f, 3.2f, 17.8f, 3.6f, 17.8f, 4.1f)
                curveTo(17.8f, 4.6f, 17.4f, 4.9f, 16.8f, 4.9f)
                lineTo(7.2f, 4.9f)
                curveTo(6.6f, 4.9f, 6.2f, 4.6f, 6.2f, 4.1f)
                curveTo(6.2f, 3.6f, 6.6f, 3.2f, 7.2f, 3.2f)
                close()
            }
            // Middle stacked bar
            path(fill = SolidColor(Color.Black), fillAlpha = 0.78f) {
                moveTo(5.3f, 5.7f)
                lineTo(18.7f, 5.7f)
                curveTo(19.3f, 5.7f, 19.7f, 6.1f, 19.7f, 6.6f)
                curveTo(19.7f, 7.1f, 19.3f, 7.4f, 18.7f, 7.4f)
                lineTo(5.3f, 7.4f)
                curveTo(4.7f, 7.4f, 4.3f, 7.1f, 4.3f, 6.6f)
                curveTo(4.3f, 6.1f, 4.7f, 5.7f, 5.3f, 5.7f)
                close()
            }
            // Main front rounded album cover
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.2f, 8.3f)
                lineTo(17.8f, 8.3f)
                curveTo(19.84f, 8.3f, 21.5f, 9.96f, 21.5f, 12f)
                lineTo(21.5f, 17.3f)
                curveTo(21.5f, 19.34f, 19.84f, 21f, 17.8f, 21f)
                lineTo(6.2f, 21f)
                curveTo(4.16f, 21f, 2.5f, 19.34f, 2.5f, 17.3f)
                lineTo(2.5f, 12f)
                curveTo(2.5f, 9.96f, 4.16f, 8.3f, 6.2f, 8.3f)
                close()
            }
        }.build()
    }

    val AlbumsOutlined: ImageVector by lazy {
        ImageVector.Builder(
            name = "ModernAlbumsOutlined",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Top subtle tab line
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(7.5f, 3.8f)
                lineTo(16.5f, 3.8f)
            }
            // Middle subtle tab line
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(5.2f, 6.3f)
                lineTo(18.8f, 6.3f)
            }
            // Front rounded card outline
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.2f, 8.8f)
                lineTo(17.8f, 8.8f)
                curveTo(19.57f, 8.8f, 21f, 10.23f, 21f, 12f)
                lineTo(21f, 17.1f)
                curveTo(21f, 18.87f, 19.57f, 20.3f, 17.8f, 20.3f)
                lineTo(6.2f, 20.3f)
                curveTo(4.43f, 20.3f, 3f, 18.87f, 3f, 17.1f)
                lineTo(3f, 12f)
                curveTo(3f, 10.23f, 4.43f, 8.8f, 6.2f, 8.8f)
                close()
            }
        }.build()
    }

    /**
     * Sleek Apple-style Memories icon:
     * Rounded cinema/story highlight card with centered play triangle & top sparkle curve.
     */
    val MemoriesFilled: ImageVector by lazy {
        ImageVector.Builder(
            name = "ModernMemoriesFilled",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Subtle rear memory layer
            path(fill = SolidColor(Color.Black), fillAlpha = 0.55f) {
                moveTo(6.6f, 3.2f)
                lineTo(17.4f, 3.2f)
                curveTo(18.0f, 3.2f, 18.4f, 3.6f, 18.4f, 4.1f)
                curveTo(18.4f, 4.6f, 18.0f, 4.9f, 17.4f, 4.9f)
                lineTo(6.6f, 4.9f)
                curveTo(6.0f, 4.9f, 5.6f, 4.6f, 5.6f, 4.1f)
                curveTo(5.6f, 3.6f, 6.0f, 3.2f, 6.6f, 3.2f)
                close()
            }
            // Front memory card with EvenOdd play triangle cutout
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.EvenOdd
            ) {
                moveTo(6.2f, 6.0f)
                lineTo(17.8f, 6.0f)
                curveTo(19.84f, 6.0f, 21.5f, 7.66f, 21.5f, 9.7f)
                lineTo(21.5f, 17.3f)
                curveTo(21.5f, 19.34f, 19.84f, 21.0f, 17.8f, 21.0f)
                lineTo(6.2f, 21.0f)
                curveTo(4.16f, 21.0f, 2.5f, 19.34f, 2.5f, 17.3f)
                lineTo(2.5f, 9.7f)
                curveTo(2.5f, 7.66f, 4.16f, 6.0f, 6.2f, 6.0f)
                close()

                // Centered rounded play triangle cutout
                moveTo(10.1f, 10.6f)
                curveTo(10.1f, 10.02f, 10.74f, 9.67f, 11.23f, 9.98f)
                lineTo(15.65f, 12.88f)
                curveTo(16.10f, 13.17f, 16.10f, 13.83f, 15.65f, 14.12f)
                lineTo(11.23f, 17.02f)
                curveTo(10.74f, 17.33f, 10.1f, 16.98f, 10.1f, 16.4f)
                close()
            }
        }.build()
    }

    val MemoriesOutlined: ImageVector by lazy {
        ImageVector.Builder(
            name = "ModernMemoriesOutlined",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Subtle rear memory bar
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.65f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6.6f, 4.0f)
                lineTo(17.4f, 4.0f)
            }
            // Front card outline
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.2f, 6.5f)
                lineTo(17.8f, 6.5f)
                curveTo(19.57f, 6.5f, 21f, 7.93f, 21f, 9.7f)
                lineTo(21f, 17.1f)
                curveTo(21f, 18.87f, 19.57f, 20.3f, 17.8f, 20.3f)
                lineTo(6.2f, 20.3f)
                curveTo(4.43f, 20.3f, 3f, 18.87f, 3f, 17.1f)
                lineTo(3f, 9.7f)
                curveTo(3f, 7.93f, 4.43f, 6.5f, 6.2f, 6.5f)
                close()
            }
            // Centered play triangle
            path(
                fill = SolidColor(Color.Black)
            ) {
                moveTo(10.3f, 10.8f)
                curveTo(10.3f, 10.28f, 10.87f, 9.97f, 11.3f, 10.25f)
                lineTo(15.2f, 12.85f)
                curveTo(15.6f, 13.11f, 15.6f, 13.69f, 15.2f, 13.95f)
                lineTo(11.3f, 16.55f)
                curveTo(10.87f, 16.83f, 10.3f, 16.52f, 10.3f, 16.0f)
                close()
            }
        }.build()
    }

    /**
     * Minimalist Apple-style 4-tile grid density icon.
     */
    val GridDensity: ImageVector by lazy {
        ImageVector.Builder(
            name = "ModernGridDensity",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            val strokeColor = SolidColor(Color.Black)
            fun addSquare(left: Float, top: Float, size: Float) {
                val r = 1.6f
                val right = left + size
                val bottom = top + size
                path(
                    stroke = strokeColor,
                    strokeLineWidth = 1.7f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                ) {
                    moveTo(left + r, top)
                    lineTo(right - r, top)
                    curveTo(right - r * 0.4f, top, right, top + r * 0.4f, right, top + r)
                    lineTo(right, bottom - r)
                    curveTo(right, bottom - r * 0.4f, right - r * 0.4f, bottom, right - r, bottom)
                    lineTo(left + r, bottom)
                    curveTo(left + r * 0.4f, bottom, left, bottom - r * 0.4f, left, bottom - r)
                    lineTo(left, top + r)
                    curveTo(left, top + r * 0.4f, left + r * 0.4f, top, left + r, top)
                    close()
                }
            }
            addSquare(4f, 4f, 6.8f)
            addSquare(13.2f, 4f, 6.8f)
            addSquare(4f, 13.2f, 6.8f)
            addSquare(13.2f, 13.2f, 6.8f)
        }.build()
    }

    /**
     * Sleek Apple-style Selection Circle Check icon.
     */
    val SelectCircle: ImageVector by lazy {
        ImageVector.Builder(
            name = "ModernSelectCircle",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Circle center (12,12), r=8.5
                moveTo(12f, 3.5f)
                curveTo(16.69f, 3.5f, 20.5f, 7.31f, 20.5f, 12f)
                curveTo(20.5f, 16.69f, 16.69f, 20.5f, 12f, 20.5f)
                curveTo(7.31f, 20.5f, 3.5f, 16.69f, 3.5f, 12f)
                curveTo(3.5f, 7.31f, 7.31f, 3.5f, 12f, 3.5f)
                close()
                // Crisp checkmark
                moveTo(8.5f, 12.2f)
                lineTo(10.8f, 14.5f)
                lineTo(15.6f, 9.7f)
            }
        }.build()
    }
}
