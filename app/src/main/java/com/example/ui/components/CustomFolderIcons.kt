package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object CustomFolderIcons {
    private val strokeBrush = SolidColor(Color.Black)

    private inline fun buildOutlinedIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private inline fun ImageVector.Builder.strokePath(
        strokeWidth: Float = 1.65f,
        crossinline pathData: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = strokeBrush,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
        ) {
            pathData()
        }
    }

    val WrenchSlider: ImageVector by lazy {
        buildOutlinedIcon("WrenchSlider") {
            // Diagonal open-end wrench (bottom-left to top-right)
            strokePath {
                moveTo(16.6f, 4.3f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = false, 14.9f, 8.6f)
                lineTo(6.4f, 17.1f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = false, 4.7f, 20.6f)
                lineTo(6.3f, 19.0f)
                lineTo(7.7f, 20.4f)
                lineTo(9.3f, 18.8f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = false, 8.4f, 16.7f)
                lineTo(16.9f, 8.2f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19.8f, 6.2f)
                lineTo(18.1f, 7.9f)
                lineTo(16.7f, 6.5f)
                close()
            }
            // Crossed top-left wrench head & upper shaft
            strokePath {
                moveTo(4.4f, 6.5f)
                lineTo(6.0f, 8.1f)
                lineTo(7.4f, 6.7f)
                lineTo(5.8f, 5.1f)
                arcTo(2.6f, 2.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9.4f, 8.4f)
                lineTo(12.2f, 11.2f)
                moveTo(4.4f, 6.5f)
                arcTo(2.6f, 2.6f, 0f, isMoreThanHalf = false, isPositiveArc = false, 7.2f, 9.8f)
                lineTo(10.0f, 12.6f)
            }
            // Pill toggle switch with slider knob at bottom-right
            strokePath {
                moveTo(15.7f, 15.6f)
                horizontalLineTo(18.8f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.5f, 18.3f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.8f, 21.0f)
                horizontalLineTo(15.7f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = true, 13.0f, 18.3f)
                arcTo(2.7f, 2.7f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.7f, 15.6f)
                close()
            }
            strokePath {
                moveTo(16.0f, 16.95f)
                arcTo(1.35f, 1.35f, 0f, isMoreThanHalf = true, isPositiveArc = false, 16.0f, 19.65f)
                arcTo(1.35f, 1.35f, 0f, isMoreThanHalf = true, isPositiveArc = false, 16.0f, 16.95f)
                close()
            }
        }
    }

    val HeartEcg: ImageVector by lazy {
        buildOutlinedIcon("HeartEcg") {
            strokePath {
                moveTo(12.0f, 20.2f)
                curveTo(12.0f, 20.2f, 3.8f, 14.8f, 3.8f, 9.2f)
                arcTo(4.3f, 4.3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12.0f, 6.8f)
                arcTo(4.3f, 4.3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.2f, 9.2f)
                curveTo(20.2f, 14.8f, 12.0f, 20.2f, 12.0f, 20.2f)
                close()
            }
            strokePath {
                moveTo(2.4f, 11.8f)
                horizontalLineTo(7.2f)
                lineTo(9.2f, 8.2f)
                lineTo(11.8f, 15.2f)
                lineTo(14.4f, 9.5f)
                lineTo(16.0f, 11.8f)
                horizontalLineTo(21.6f)
            }
        }
    }

    val HeadphonesWave: ImageVector by lazy {
        buildOutlinedIcon("HeadphonesWave") {
            strokePath {
                moveTo(4.4f, 14.0f)
                verticalLineTo(11.3f)
                arcTo(7.6f, 7.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.6f, 11.3f)
                verticalLineTo(14.0f)
            }
            strokePath {
                moveTo(3.2f, 13.4f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.7f, 11.9f)
                horizontalLineTo(5.4f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 6.8f, 13.3f)
                verticalLineTo(18.1f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.4f, 19.5f)
                horizontalLineTo(4.7f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.2f, 18.0f)
                close()
            }
            strokePath {
                moveTo(17.2f, 13.3f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.6f, 11.9f)
                horizontalLineTo(19.3f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.8f, 13.4f)
                verticalLineTo(18.0f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.3f, 19.5f)
                horizontalLineTo(18.6f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.2f, 18.1f)
                close()
            }
            strokePath {
                moveTo(8.3f, 15.6f)
                horizontalLineTo(9.5f)
                lineTo(10.7f, 12.2f)
                lineTo(12.1f, 18.4f)
                lineTo(13.5f, 13.2f)
                lineTo(14.6f, 15.6f)
                horizontalLineTo(15.7f)
            }
        }
    }

    val ChatBubbles: ImageVector by lazy {
        buildOutlinedIcon("ChatBubbles") {
            // Front chat bubble
            strokePath {
                moveTo(9.5f, 5.0f)
                curveTo(5.6f, 5.0f, 2.5f, 7.4f, 2.5f, 10.4f)
                curveTo(2.5f, 12.1f, 3.5f, 13.6f, 5.1f, 14.6f)
                lineTo(4.2f, 17.6f)
                lineTo(7.6f, 15.6f)
                curveTo(8.2f, 15.7f, 8.8f, 15.8f, 9.5f, 15.8f)
                curveTo(13.4f, 15.8f, 16.5f, 13.4f, 16.5f, 10.4f)
                curveTo(16.5f, 7.4f, 13.4f, 5.0f, 9.5f, 5.0f)
                close()
            }
            // Three dots inside front bubble
            for (cx in listOf(6.6f, 9.5f, 12.4f)) {
                strokePath(strokeWidth = 1.45f) {
                    moveTo(cx, 9.8f)
                    arcTo(0.6f, 0.6f, 0f, isMoreThanHalf = true, isPositiveArc = false, cx, 11.0f)
                    arcTo(0.6f, 0.6f, 0f, isMoreThanHalf = true, isPositiveArc = false, cx, 9.8f)
                    close()
                }
            }
            // Back chat bubble peeking right-bottom
            strokePath {
                moveTo(16.4f, 8.5f)
                curveTo(19.4f, 9.1f, 21.5f, 11.2f, 21.5f, 13.7f)
                curveTo(21.5f, 15.1f, 20.8f, 16.4f, 19.5f, 17.3f)
                lineTo(20.2f, 19.8f)
                lineTo(17.3f, 18.3f)
                curveTo(16.6f, 18.5f, 15.8f, 18.6f, 15.0f, 18.6f)
                curveTo(12.5f, 18.6f, 10.4f, 17.5f, 9.3f, 15.8f)
            }
        }
    }

    val DualUsers: ImageVector by lazy {
        buildOutlinedIcon("DualUsers") {
            // Front user
            strokePath {
                moveTo(9.0f, 5.2f)
                arcTo(2.9f, 2.9f, 0f, isMoreThanHalf = true, isPositiveArc = false, 9.0f, 11.0f)
                arcTo(2.9f, 2.9f, 0f, isMoreThanHalf = true, isPositiveArc = false, 9.0f, 5.2f)
                close()
            }
            strokePath {
                moveTo(3.2f, 19.2f)
                curveTo(3.2f, 15.9f, 5.8f, 13.8f, 9.0f, 13.8f)
                curveTo(12.2f, 13.8f, 14.8f, 15.9f, 14.8f, 19.2f)
                close()
            }
            // Back user
            strokePath {
                moveTo(15.8f, 4.4f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 15.8f, 9.4f)
                arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, 15.8f, 4.4f)
                close()
            }
            strokePath {
                moveTo(14.3f, 12.2f)
                curveTo(14.8f, 12.0f, 15.3f, 11.9f, 15.8f, 11.9f)
                curveTo(18.7f, 11.9f, 20.8f, 13.8f, 20.8f, 16.8f)
                horizontalLineTo(15.6f)
            }
        }
    }

    val BankCard: ImageVector by lazy {
        buildOutlinedIcon("BankCard") {
            // Pediment roof
            strokePath {
                moveTo(3.2f, 8.2f)
                lineTo(11.5f, 3.6f)
                lineTo(19.8f, 8.2f)
                close()
            }
            strokePath(strokeWidth = 1.4f) {
                moveTo(11.5f, 5.5f)
                arcTo(0.75f, 0.75f, 0f, isMoreThanHalf = true, isPositiveArc = false, 11.5f, 7.0f)
                arcTo(0.75f, 0.75f, 0f, isMoreThanHalf = true, isPositiveArc = false, 11.5f, 5.5f)
                close()
            }
            // Columns & stepped base (clear of card region)
            strokePath {
                moveTo(5.5f, 8.2f)
                verticalLineTo(15.4f)
                moveTo(9.0f, 8.2f)
                verticalLineTo(15.4f)
                moveTo(12.5f, 8.2f)
                verticalLineTo(12.8f)
                moveTo(16.0f, 8.2f)
                verticalLineTo(12.8f)
                moveTo(3.6f, 15.4f)
                horizontalLineTo(12.0f)
                moveTo(2.8f, 17.8f)
                horizontalLineTo(12.0f)
            }
            // Foreground card at bottom-right
            strokePath {
                moveTo(13.2f, 13.0f)
                horizontalLineTo(20.2f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.4f, 14.2f)
                verticalLineTo(18.6f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.2f, 19.8f)
                horizontalLineTo(13.2f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12.0f, 18.6f)
                verticalLineTo(14.2f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 13.2f, 13.0f)
                close()
            }
            strokePath {
                moveTo(12.0f, 15.2f)
                horizontalLineTo(21.4f)
                moveTo(13.8f, 17.6f)
                horizontalLineTo(16.4f)
            }
        }
    }

    val CardsGrowth: ImageVector by lazy {
        buildOutlinedIcon("CardsGrowth") {
            // Upward growth trend line & arrowhead
            strokePath {
                moveTo(4.0f, 11.0f)
                lineTo(8.2f, 6.8f)
                lineTo(11.2f, 9.2f)
                lineTo(17.2f, 3.5f)
                moveTo(13.8f, 3.5f)
                horizontalLineTo(17.2f)
                verticalLineTo(6.9f)
            }
            // Peeking tilted background card
            strokePath {
                moveTo(5.6f, 13.0f)
                lineTo(4.1f, 10.8f)
                lineTo(8.5f, 8.9f)
            }
            // Front credit card
            strokePath {
                moveTo(7.2f, 11.2f)
                horizontalLineTo(19.4f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.8f, 12.6f)
                verticalLineTo(18.8f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.4f, 20.2f)
                horizontalLineTo(7.2f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.8f, 18.8f)
                verticalLineTo(12.6f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 7.2f, 11.2f)
                close()
            }
            strokePath {
                moveTo(5.8f, 13.8f)
                horizontalLineTo(20.8f)
                moveTo(7.7f, 16.3f)
                horizontalLineTo(12.0f)
                moveTo(7.7f, 18.0f)
                horizontalLineTo(10.3f)
            }
            strokePath(strokeWidth = 1.4f) {
                moveTo(16.2f, 16.1f)
                arcTo(1.05f, 1.05f, 0f, isMoreThanHalf = true, isPositiveArc = false, 16.2f, 18.2f)
                arcTo(1.05f, 1.05f, 0f, isMoreThanHalf = true, isPositiveArc = false, 16.2f, 16.1f)
                close()
                moveTo(18.0f, 16.1f)
                arcTo(1.05f, 1.05f, 0f, isMoreThanHalf = true, isPositiveArc = false, 18.0f, 18.2f)
                arcTo(1.05f, 1.05f, 0f, isMoreThanHalf = true, isPositiveArc = false, 18.0f, 16.1f)
                close()
            }
        }
    }

    val BriefcaseOutline: ImageVector by lazy {
        buildOutlinedIcon("BriefcaseOutline") {
            // Top handle
            strokePath {
                moveTo(9.2f, 6.8f)
                verticalLineTo(5.4f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.6f, 4.0f)
                horizontalLineTo(13.4f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.8f, 5.4f)
                verticalLineTo(6.8f)
            }
            // Briefcase body
            strokePath {
                moveTo(5.3f, 6.8f)
                horizontalLineTo(18.7f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.5f, 8.6f)
                verticalLineTo(17.8f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.7f, 19.6f)
                horizontalLineTo(5.3f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.5f, 17.8f)
                verticalLineTo(8.6f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.3f, 6.8f)
                close()
            }
            // Flap curve & center clasp
            strokePath {
                moveTo(3.5f, 11.4f)
                quadTo(7.0f, 12.8f, 10.6f, 12.8f)
                moveTo(13.4f, 12.8f)
                quadTo(17.0f, 12.8f, 20.5f, 11.4f)
            }
            strokePath {
                moveTo(11.1f, 11.4f)
                horizontalLineTo(12.9f)
                arcTo(0.5f, 0.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 13.4f, 11.9f)
                verticalLineTo(13.9f)
                arcTo(0.5f, 0.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12.9f, 14.4f)
                horizontalLineTo(11.1f)
                arcTo(0.5f, 0.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.6f, 13.9f)
                verticalLineTo(11.9f)
                arcTo(0.5f, 0.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 11.1f, 11.4f)
                close()
            }
        }
    }

    val DocumentFolder: ImageVector by lazy {
        buildOutlinedIcon("DocumentFolder") {
            // Back folder tab & shell
            strokePath {
                moveTo(3.5f, 19.2f)
                verticalLineTo(6.2f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.7f, 5.0f)
                horizontalLineTo(9.4f)
                lineTo(11.0f, 7.0f)
                horizontalLineTo(18.5f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.7f, 8.2f)
                verticalLineTo(10.0f)
            }
            // Angled open front flap
            strokePath {
                moveTo(3.5f, 19.2f)
                lineTo(6.0f, 10.8f)
                arcTo(1.0f, 1.0f, 0f, isMoreThanHalf = false, isPositiveArc = true, 7.0f, 10.0f)
                horizontalLineTo(20.4f)
                arcTo(1.0f, 1.0f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.4f, 11.3f)
                lineTo(19.0f, 19.2f)
                close()
            }
        }
    }
}
