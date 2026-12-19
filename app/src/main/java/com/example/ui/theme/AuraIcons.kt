package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight custom Material-style vector icons so AuraPlay avoids the ~7 MB
 * material-icons-extended artifact and stays well under 10 MB total APK size.
 */
object AuraIcons {

    val Play: ImageVector by lazy {
        icon("Play") {
            path(fill = SolidColor(Color.White)) {
                moveTo(8f, 5.14f)
                verticalLineTo(18.86f)
                curveTo(8f, 19.65f, 8.87f, 20.12f, 9.54f, 19.7f)
                lineTo(20.14f, 12.84f)
                curveTo(20.75f, 12.45f, 20.75f, 11.55f, 20.14f, 11.16f)
                lineTo(9.54f, 4.3f)
                curveTo(8.87f, 3.88f, 8f, 4.35f, 8f, 5.14f)
                close()
            }
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 5f)
                horizontalLineTo(10.5f)
                verticalLineTo(19f)
                horizontalLineTo(7f)
                close()
                moveTo(13.5f, 5f)
                horizontalLineTo(17f)
                verticalLineTo(19f)
                horizontalLineTo(13.5f)
                close()
            }
        }
    }

    val SkipNext: ImageVector by lazy {
        icon("SkipNext") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 18f)
                lineTo(14.5f, 12f)
                lineTo(6f, 6f)
                verticalLineTo(18f)
                close()
                moveTo(16f, 6f)
                verticalLineTo(18f)
                horizontalLineTo(18f)
                verticalLineTo(6f)
                horizontalLineTo(16f)
                close()
            }
        }
    }

    val SkipPrevious: ImageVector by lazy {
        icon("SkipPrevious") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 6f)
                horizontalLineTo(8f)
                verticalLineTo(18f)
                horizontalLineTo(6f)
                close()
                moveTo(9.5f, 12f)
                lineTo(18f, 18f)
                verticalLineTo(6f)
                close()
            }
        }
    }

    val Shuffle: ImageVector by lazy {
        icon("Shuffle") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(16f, 4f)
                horizontalLineTo(20f)
                verticalLineTo(8f)
                moveTo(4f, 20f)
                lineTo(20f, 4f)
                moveTo(20f, 16f)
                verticalLineTo(20f)
                horizontalLineTo(16f)
                moveTo(15f, 15f)
                lineTo(20f, 20f)
                moveTo(4f, 4f)
                lineTo(9f, 9f)
            }
        }
    }

    val Repeat: ImageVector by lazy {
        icon("Repeat") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(17f, 2f)
                lineTo(21f, 6f)
                lineTo(17f, 10f)
                moveTo(3f, 11f)
                verticalLineTo(9f)
                curveTo(3f, 7.34f, 4.34f, 6f, 6f, 6f)
                horizontalLineTo(21f)
                moveTo(7f, 22f)
                lineTo(3f, 18f)
                lineTo(7f, 14f)
                moveTo(21f, 13f)
                verticalLineTo(15f)
                curveTo(21f, 16.66f, 19.66f, 18f, 18f, 18f)
                horizontalLineTo(3f)
            }
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                verticalLineTo(15f)
                moveTo(7f, 10f)
                lineTo(12f, 15f)
                lineTo(17f, 10f)
                moveTo(5f, 19f)
                horizontalLineTo(19f)
            }
        }
    }

    val OfflinePin: ImageVector by lazy {
        icon("OfflinePin") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveTo(6.48f, 22f, 12f, 22f)
                reflectiveCurveTo(22f, 17.52f, 22f, 12f)
                reflectiveCurveTo(17.52f, 2f, 12f, 2f)
                close()
                moveTo(10.3f, 14.7f)
                lineTo(7.4f, 11.8f)
                lineTo(8.8f, 10.4f)
                lineTo(10.3f, 11.9f)
                lineTo(15.2f, 7f)
                lineTo(16.6f, 8.4f)
                lineTo(10.3f, 14.7f)
                close()
                moveTo(7f, 17f)
                verticalLineTo(15.5f)
                horizontalLineTo(17f)
                verticalLineTo(17f)
                horizontalLineTo(7f)
                close()
            }
        }
    }

    val Backspace: ImageVector by lazy {
        icon("Backspace") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd) {
                moveTo(22f, 3f)
                horizontalLineTo(7f)
                curveTo(6.31f, 3f, 5.77f, 3.35f, 5.41f, 3.88f)
                lineTo(0f, 12f)
                lineTo(5.41f, 20.11f)
                curveTo(5.77f, 20.64f, 6.31f, 21f, 7f, 21f)
                horizontalLineTo(22f)
                curveTo(23.1f, 21f, 24f, 20.1f, 24f, 19f)
                verticalLineTo(5f)
                curveTo(24f, 3.9f, 23.1f, 3f, 22f, 3f)
                close()
                moveTo(19f, 15.59f)
                lineTo(17.59f, 17f)
                lineTo(14f, 13.41f)
                lineTo(10.41f, 17f)
                lineTo(9f, 15.59f)
                lineTo(12.59f, 12f)
                lineTo(9f, 8.41f)
                lineTo(10.41f, 7f)
                lineTo(14f, 10.59f)
                lineTo(17.59f, 7f)
                lineTo(19f, 8.41f)
                lineTo(15.41f, 12f)
                lineTo(19f, 15.59f)
                close()
            }
        }
    }

    val QueueMusic: ImageVector by lazy {
        icon("QueueMusic") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 6f)
                horizontalLineTo(16f)
                moveTo(4f, 10f)
                horizontalLineTo(16f)
                moveTo(4f, 14f)
                horizontalLineTo(11f)
                moveTo(15f, 14f)
                verticalLineTo(19f)
                moveTo(15f, 14f)
                lineTo(20f, 13f)
                verticalLineTo(18f)
            }
        }
    }

    val PlaylistAdd: ImageVector by lazy {
        icon("PlaylistAdd") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 6f)
                horizontalLineTo(15f)
                moveTo(3f, 11f)
                horizontalLineTo(15f)
                moveTo(3f, 16f)
                horizontalLineTo(10f)
                moveTo(17f, 13f)
                verticalLineTo(21f)
                moveTo(13f, 17f)
                horizontalLineTo(21f)
            }
        }
    }

    val BatteryEco: ImageVector by lazy {
        icon("BatteryEco") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(13f, 2f)
                lineTo(4f, 14f)
                horizontalLineTo(11f)
                lineTo(10f, 22f)
                lineTo(20f, 10f)
                horizontalLineTo(13f)
                close()
            }
        }
    }

    val Timer: ImageVector by lazy {
        icon("Timer") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 2f)
                horizontalLineTo(15f)
                moveTo(12f, 13f)
                lineTo(15.5f, 9.5f)
                moveTo(12f, 5f)
                curveTo(7.58f, 5f, 4f, 8.58f, 4f, 13f)
                reflectiveCurveTo(7.58f, 21f, 12f, 21f)
                reflectiveCurveTo(20f, 17.42f, 20f, 13f)
                reflectiveCurveTo(16.42f, 5f, 12f, 5f)
                close()
            }
        }
    }

    val WifiOff: ImageVector by lazy {
        icon("WifiOff") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2f, 2f)
                lineTo(22f, 22f)
                moveTo(8.53f, 16.11f)
                arcToRelative(6f, 6f, 0f, false, true, 6.95f, 0f)
                moveTo(12f, 20f)
                horizontalLineTo(12.01f)
                moveTo(5f, 12.55f)
                arcToRelative(10.94f, 10.94f, 0f, false, true, 5.17f, -2.39f)
                moveTo(1.42f, 9f)
                arcToRelative(15.91f, 15.91f, 0f, false, true, 4.7f, -2.88f)
                moveTo(16.72f, 11.06f)
                arcToRelative(10.94f, 10.94f, 0f, false, true, 2.28f, 1.49f)
            }
        }
    }

    val CloudStream: ImageVector by lazy {
        icon("CloudStream") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6.5f, 19f)
                horizontalLineTo(17.5f)
                curveTo(19.98f, 19f, 22f, 16.98f, 22f, 14.5f)
                curveTo(22f, 12.14f, 20.18f, 10.21f, 17.86f, 10.02f)
                curveTo(17.16f, 6.6f, 14.14f, 4f, 10.5f, 4f)
                curveTo(6.36f, 4f, 3f, 7.36f, 3f, 11.5f)
                curveTo(3f, 11.79f, 3.02f, 12.08f, 3.05f, 12.36f)
                curveTo(2.41f, 13.16f, 2f, 14.18f, 2f, 15.25f)
                curveTo(2f, 17.32f, 3.68f, 19f, 5.75f, 19f)
                horizontalLineTo(6.5f)
                close()
            }
        }
    }

    val MusicNote: ImageVector by lazy {
        icon("MusicNote") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 18f)
                verticalLineTo(5f)
                lineTo(21f, 3f)
                verticalLineTo(16f)
                moveTo(9f, 18f)
                curveTo(9f, 19.66f, 7.66f, 21f, 6f, 21f)
                reflectiveCurveTo(3f, 19.66f, 3f, 18f)
                reflectiveCurveTo(4.34f, 15f, 6f, 15f)
                reflectiveCurveTo(9f, 16.34f, 9f, 18f)
                close()
                moveTo(21f, 16f)
                curveTo(21f, 17.66f, 19.66f, 19f, 18f, 19f)
                reflectiveCurveTo(15f, 17.66f, 15f, 16f)
                reflectiveCurveTo(16.34f, 13f, 18f, 13f)
                reflectiveCurveTo(21f, 14.34f, 21f, 16f)
                close()
            }
        }
    }

    val FolderAudio: ImageVector by lazy {
        icon("FolderAudio") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 7f)
                curveTo(3f, 5.9f, 3.9f, 5f, 5f, 5f)
                horizontalLineTo(10f)
                lineTo(12f, 7f)
                horizontalLineTo(19f)
                curveTo(20.1f, 7f, 21f, 7.9f, 21f, 9f)
                verticalLineTo(17f)
                curveTo(21f, 18.1f, 20.1f, 19f, 19f, 19f)
                horizontalLineTo(5f)
                curveTo(3.9f, 19f, 3f, 18.1f, 3f, 17f)
                close()
            }
        }
    }

    val LinkStream: ImageVector by lazy {
        icon("LinkStream") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(10f, 13f)
                arcToRelative(5f, 5f, 0f, false, false, 7.54f, 0.54f)
                lineTo(20.54f, 10.54f)
                arcToRelative(5f, 5f, 0f, false, false, -7.07f, -7.07f)
                lineTo(11.75f, 5.18f)
                moveTo(14f, 11f)
                arcToRelative(5f, 5f, 0f, false, false, -7.54f, -0.54f)
                lineTo(3.46f, 13.46f)
                arcToRelative(5f, 5f, 0f, false, false, 7.07f, 7.07f)
                lineTo(12.24f, 18.82f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        icon("ChevronDown") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        icon("Sparkles") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                lineTo(14.4f, 8.6f)
                lineTo(21f, 11f)
                lineTo(14.4f, 13.4f)
                lineTo(12f, 20f)
                lineTo(9.6f, 13.4f)
                lineTo(3f, 11f)
                lineTo(9.6f, 8.6f)
                close()
            }
        }
    }

    val Home: ImageVector by lazy {
        icon("Home") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 10.5f)
                lineTo(12f, 3f)
                lineTo(21f, 10.5f)
                moveTo(5f, 9.5f)
                verticalLineTo(19.5f)
                curveTo(5f, 20.33f, 5.67f, 21f, 6.5f, 21f)
                horizontalLineTo(17.5f)
                curveTo(18.33f, 21f, 19f, 20.33f, 19f, 19.5f)
                verticalLineTo(9.5f)
                moveTo(9.5f, 21f)
                verticalLineTo(14.5f)
                curveTo(9.5f, 13.95f, 9.95f, 13.5f, 10.5f, 13.5f)
                horizontalLineTo(13.5f)
                curveTo(14.05f, 13.5f, 14.5f, 13.95f, 14.5f, 14.5f)
                verticalLineTo(21f)
            }
        }
    }

    val AlbumDisc: ImageVector by lazy {
        icon("AlbumDisc") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveTo(6.48f, 22f, 12f, 22f)
                reflectiveCurveTo(22f, 17.52f, 22f, 12f)
                reflectiveCurveTo(17.52f, 2f, 12f, 2f)
                close()
                moveTo(12f, 9f)
                curveTo(10.34f, 9f, 9f, 10.34f, 9f, 12f)
                reflectiveCurveTo(10.34f, 15f, 12f, 15f)
                reflectiveCurveTo(15f, 13.66f, 15f, 12f)
                reflectiveCurveTo(13.66f, 9f, 12f, 9f)
                close()
            }
        }
    }

    val History: ImageVector by lazy {
        icon("History") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 12f)
                arcToRelative(9f, 9f, 0f, true, false, 3f, -6.7f)
                lineTo(3f, 8f)
                moveTo(3f, 3f)
                verticalLineTo(8f)
                horizontalLineTo(8f)
                moveTo(12f, 7f)
                verticalLineTo(12f)
                lineTo(15.5f, 14f)
            }
        }
    }

    val ArtistMic: ImageVector by lazy {
        icon("ArtistMic") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2f)
                curveTo(10.34f, 2f, 9f, 3.34f, 9f, 5f)
                verticalLineTo(11f)
                curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f)
                reflectiveCurveTo(15f, 12.66f, 15f, 11f)
                verticalLineTo(5f)
                curveTo(15f, 3.34f, 13.66f, 2f, 12f, 2f)
                close()
                moveTo(19f, 10f)
                verticalLineTo(11f)
                curveTo(19f, 14.87f, 15.87f, 18f, 12f, 18f)
                reflectiveCurveTo(5f, 14.87f, 5f, 11f)
                verticalLineTo(10f)
                moveTo(12f, 18f)
                verticalLineTo(22f)
                moveTo(8f, 22f)
                horizontalLineTo(16f)
            }
        }
    }

    val SoundWave: ImageVector by lazy {
        icon("SoundWave") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3f, 10f)
                verticalLineTo(14f)
                moveTo(7.5f, 6f)
                verticalLineTo(18f)
                moveTo(12f, 3f)
                verticalLineTo(21f)
                moveTo(16.5f, 7f)
                verticalLineTo(17f)
                moveTo(21f, 10f)
                verticalLineTo(14f)
            }
        }
    }

    val SpotifyWaves: ImageVector by lazy {
        icon("SpotifyWaves") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                reflectiveCurveTo(6.48f, 22f, 12f, 22f)
                reflectiveCurveTo(22f, 17.52f, 22f, 12f)
                reflectiveCurveTo(17.52f, 2f, 12f, 2f)
                close()
                moveTo(7.2f, 9.6f)
                quadTo(12.2f, 8.1f, 17.2f, 10.4f)
                moveTo(8.1f, 12.8f)
                quadTo(12.1f, 11.7f, 16.1f, 13.5f)
                moveTo(9.0f, 15.8f)
                quadTo(12.0f, 15.1f, 15.0f, 16.4f)
            }
        }
    }

    val Copy: ImageVector by lazy {
        icon("Copy") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(9f, 9f)
                lineTo(19f, 9f)
                lineTo(19f, 19f)
                lineTo(9f, 19f)
                close()
                moveTo(5f, 15f)
                lineTo(5f, 5f)
                lineTo(15f, 5f)
            }
        }
    }

    val ExpandMore: ImageVector by lazy {
        icon("ExpandMore") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 9f)
                lineTo(12f, 15f)
                lineTo(18f, 9f)
            }
        }
    }

    val ExpandLess: ImageVector by lazy {
        icon("ExpandLess") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(6f, 15f)
                lineTo(12f, 9f)
                lineTo(18f, 15f)
            }
        }
    }

    private fun icon(name: String, builder: ImageVector.Builder.() -> Unit): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply(builder).build()
    }
}
