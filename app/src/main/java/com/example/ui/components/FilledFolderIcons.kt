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
import com.example.model.FolderIconKey

object FilledFolderIcons {
    private inline fun buildFilledIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply(block).build()

    private inline fun ImageVector.Builder.fillPath(
        colorHex: Long,
        crossinline pathData: PathBuilder.() -> Unit,
    ) {
        path(
            fill = SolidColor(Color(colorHex)),
            stroke = null,
            pathFillType = PathFillType.NonZero,
        ) {
            pathData()
        }
    }

    private inline fun ImageVector.Builder.strokeFillPath(
        colorHex: Long,
        strokeWidth: Float = 1.6f,
        crossinline pathData: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color(colorHex)),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
        ) {
            pathData()
        }
    }

    private fun PathBuilder.roundedRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
        moveTo(l + rad, t)
        lineTo(r - rad, t)
        arcTo(rad, rad, 0f, isMoreThanHalf = false, isPositiveArc = true, r, t + rad)
        lineTo(r, b - rad)
        arcTo(rad, rad, 0f, isMoreThanHalf = false, isPositiveArc = true, r - rad, b)
        lineTo(l + rad, b)
        arcTo(rad, rad, 0f, isMoreThanHalf = false, isPositiveArc = true, l, b - rad)
        lineTo(l, t + rad)
        arcTo(rad, rad, 0f, isMoreThanHalf = false, isPositiveArc = true, l + rad, t)
        close()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx, cy - r)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = false, cx, cy + r)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = false, cx, cy - r)
        close()
    }

    // Media / Headphones (blue/white)
    val Headphones: ImageVector by lazy {
        buildFilledIcon("FilledHeadphones") {
            strokeFillPath(0xFF2563EB, strokeWidth = 2.4f) {
                moveTo(4.2f, 13.8f)
                verticalLineTo(11.4f)
                arcTo(7.8f, 7.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.8f, 11.4f)
                verticalLineTo(13.8f)
            }
            strokeFillPath(0xFF60A5FA, strokeWidth = 1.0f) {
                moveTo(5.8f, 8.2f)
                arcTo(7.2f, 7.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.2f, 8.2f)
            }
            fillPath(0xFF1D4ED8) {
                roundedRect(2.6f, 12.2f, 7.2f, 19.6f, 2.0f)
                roundedRect(16.8f, 12.2f, 21.4f, 19.6f, 2.0f)
            }
            fillPath(0xFFFFFFFF) {
                roundedRect(5.2f, 13.2f, 7.4f, 18.8f, 1.0f)
                roundedRect(16.6f, 13.2f, 18.8f, 18.8f, 1.0f)
            }
            strokeFillPath(0xFFE0F2FE, strokeWidth = 1.45f) {
                moveTo(9.2f, 15.8f)
                lineTo(10.5f, 12.8f)
                lineTo(12.0f, 18.2f)
                lineTo(13.5f, 13.4f)
                lineTo(14.8f, 15.8f)
            }
        }
    }

    // Music (blue/white disc & note)
    val Music: ImageVector by lazy {
        buildFilledIcon("FilledMusic") {
            fillPath(0xFF2563EB) { circle(12f, 12f, 9.2f) }
            fillPath(0xFF60A5FA) { circle(12f, 12f, 7.4f) }
            fillPath(0xFFFFFFFF) {
                moveTo(10.4f, 7.0f)
                lineTo(16.8f, 5.8f)
                verticalLineTo(14.6f)
                arcTo(2.3f, 2.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.0f, 12.8f)
                verticalLineTo(8.5f)
                lineTo(11.6f, 9.2f)
                verticalLineTo(16.0f)
                arcTo(2.3f, 2.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.8f, 14.2f)
                close()
            }
        }
    }

    // Chat / Messages (gray/blue speech bubble)
    val ChatBubbles: ImageVector by lazy {
        buildFilledIcon("FilledChatBubbles") {
            // Back slate-gray speech bubble
            fillPath(0xFFCBD5E1) {
                moveTo(15.2f, 8.6f)
                curveTo(18.9f, 8.6f, 21.6f, 10.9f, 21.6f, 13.8f)
                curveTo(21.6f, 15.3f, 20.8f, 16.7f, 19.5f, 17.6f)
                lineTo(20.4f, 20.4f)
                lineTo(17.1f, 18.8f)
                curveTo(16.5f, 19.0f, 15.9f, 19.0f, 15.2f, 19.0f)
                curveTo(11.8f, 19.0f, 9.2f, 16.8f, 9.2f, 13.8f)
                curveTo(9.2f, 10.9f, 11.8f, 8.6f, 15.2f, 8.6f)
                close()
            }
            // Foreground vibrant sky-blue speech bubble
            fillPath(0xFF2563EB) {
                moveTo(9.6f, 4.2f)
                curveTo(5.4f, 4.2f, 2.2f, 6.8f, 2.2f, 10.1f)
                curveTo(2.2f, 12.0f, 3.2f, 13.7f, 4.9f, 14.8f)
                lineTo(3.9f, 18.2f)
                lineTo(7.8f, 16.0f)
                curveTo(8.4f, 16.1f, 9.0f, 16.1f, 9.6f, 16.1f)
                curveTo(13.8f, 16.1f, 17.0f, 13.4f, 17.0f, 10.1f)
                curveTo(17.0f, 6.8f, 13.8f, 4.2f, 9.6f, 4.2f)
                close()
            }
            fillPath(0xFF60A5FA) {
                moveTo(9.6f, 5.2f)
                curveTo(6.3f, 5.2f, 3.8f, 7.0f, 3.5f, 9.5f)
                curveTo(5.5f, 7.8f, 9.8f, 7.4f, 15.6f, 9.2f)
                curveTo(15.2f, 6.9f, 12.7f, 5.2f, 9.6f, 5.2f)
                close()
            }
            fillPath(0xFFFFFFFF) {
                circle(6.5f, 10.2f, 0.95f)
                circle(9.6f, 10.2f, 0.95f)
                circle(12.7f, 10.2f, 0.95f)
            }
        }
    }

    // Shopping / Cart (lime/yellow)
    val ShoppingCart: ImageVector by lazy {
        buildFilledIcon("FilledShoppingCart") {
            strokeFillPath(0xFFFACC15, strokeWidth = 2.0f) {
                moveTo(2.8f, 4.8f)
                horizontalLineTo(5.4f)
                lineTo(7.6f, 14.8f)
                horizontalLineTo(18.6f)
            }
            fillPath(0xFF84CC16) {
                moveTo(6.2f, 7.2f)
                horizontalLineTo(20.6f)
                arcTo(1.0f, 1.0f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.5f, 8.5f)
                lineTo(19.6f, 14.2f)
                arcTo(1.3f, 1.3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.4f, 15.1f)
                horizontalLineTo(7.8f)
                close()
            }
            fillPath(0xFFFEF08A) {
                roundedRect(8.4f, 9.0f, 18.8f, 10.6f, 0.7f)
                roundedRect(9.2f, 11.8f, 17.8f, 13.2f, 0.6f)
            }
            fillPath(0xFFFACC15) {
                circle(9.2f, 18.4f, 1.8f)
                circle(17.6f, 18.4f, 1.8f)
            }
            fillPath(0xFF3F6212) {
                circle(9.2f, 18.4f, 0.7f)
                circle(17.6f, 18.4f, 0.7f)
            }
        }
    }

    // Health / Heartbeat (coral/pink-red)
    val HealthHeart: ImageVector by lazy {
        buildFilledIcon("FilledHealthHeart") {
            fillPath(0xFFF43F5E) {
                moveTo(12.0f, 20.6f)
                curveTo(12.0f, 20.6f, 3.0f, 14.8f, 3.0f, 8.8f)
                arcTo(4.7f, 4.7f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12.0f, 6.2f)
                arcTo(4.7f, 4.7f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.0f, 8.8f)
                curveTo(21.0f, 14.8f, 12.0f, 20.6f, 12.0f, 20.6f)
                close()
            }
            fillPath(0xFFFB7185) {
                moveTo(5.0f, 8.4f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.6f, 6.4f)
                curveTo(8.5f, 7.2f, 6.4f, 8.8f, 5.2f, 11.2f)
                curveTo(4.9f, 10.2f, 4.9f, 9.2f, 5.0f, 8.4f)
                close()
            }
            strokeFillPath(0xFFFFFFFF, strokeWidth = 1.75f) {
                moveTo(3.5f, 11.8f)
                horizontalLineTo(7.4f)
                lineTo(9.3f, 8.0f)
                lineTo(11.8f, 15.2f)
                lineTo(14.3f, 9.4f)
                lineTo(15.9f, 11.8f)
                horizontalLineTo(20.5f)
            }
        }
    }

    // Work / Briefcase (sky/royal blue)
    val WorkBriefcase: ImageVector by lazy {
        buildFilledIcon("FilledWorkBriefcase") {
            strokeFillPath(0xFF1E3A8A, strokeWidth = 2.0f) {
                moveTo(9.0f, 7.2f)
                verticalLineTo(5.2f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.4f, 3.8f)
                horizontalLineTo(13.6f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.0f, 5.2f)
                verticalLineTo(7.2f)
            }
            fillPath(0xFF1D4ED8) {
                roundedRect(2.8f, 6.8f, 21.2f, 19.6f, 2.2f)
            }
            fillPath(0xFF38BDF8) {
                moveTo(2.8f, 9.0f)
                arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.0f, 6.8f)
                horizontalLineTo(19.0f)
                arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.2f, 9.0f)
                verticalLineTo(11.8f)
                quadTo(12.0f, 14.2f, 2.8f, 11.8f)
                close()
            }
            fillPath(0xFFFFFFFF) {
                roundedRect(10.5f, 10.8f, 13.5f, 14.4f, 0.8f)
            }
        }
    }

    // Home (warm orange)
    val Home: ImageVector by lazy {
        buildFilledIcon("FilledHome") {
            fillPath(0xFFFB923C) {
                roundedRect(5.0f, 10.4f, 19.0f, 20.2f, 1.5f)
            }
            fillPath(0xFFEA580C) {
                moveTo(2.6f, 11.8f)
                lineTo(12.0f, 3.4f)
                lineTo(21.4f, 11.8f)
                lineTo(19.8f, 13.3f)
                lineTo(12.0f, 6.2f)
                lineTo(4.2f, 13.3f)
                close()
            }
            fillPath(0xFFFDBA74) {
                moveTo(12.0f, 5.6f)
                lineTo(18.6f, 11.4f)
                horizontalLineTo(5.4f)
                close()
            }
            fillPath(0xFFFFF7ED) {
                roundedRect(9.8f, 13.8f, 14.2f, 20.2f, 1.2f)
            }
            fillPath(0xFFC2410C) {
                circle(13.1f, 17.1f, 0.55f)
            }
        }
    }

    // Tools / Settings / Wrench (metallic/yellow-gray)
    val ToolsWrench: ImageVector by lazy {
        buildFilledIcon("FilledToolsWrench") {
            fillPath(0xFFCBD5E1) {
                moveTo(15.2f, 3.4f)
                arcTo(4.2f, 4.2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 12.6f, 9.8f)
                lineTo(4.4f, 18.0f)
                arcTo(2.0f, 2.0f, 0f, isMoreThanHalf = false, isPositiveArc = false, 7.2f, 20.8f)
                lineTo(15.4f, 12.6f)
                arcTo(4.2f, 4.2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20.8f, 6.8f)
                lineTo(17.8f, 9.8f)
                lineTo(15.2f, 7.2f)
                lineTo(18.2f, 4.2f)
                arcTo(4.2f, 4.2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 15.2f, 3.4f)
                close()
            }
            fillPath(0xFFFACC15) {
                moveTo(6.2f, 14.6f)
                lineTo(9.4f, 17.8f)
                lineTo(6.8f, 20.4f)
                arcTo(1.8f, 1.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.2f, 17.8f)
                close()
            }
            fillPath(0xFF64748B) {
                roundedRect(13.4f, 15.2f, 21.4f, 20.4f, 2.6f)
            }
            fillPath(0xFFFACC15) {
                circle(18.7f, 17.8f, 1.75f)
            }
        }
    }

    // Settings Gear (metallic/yellow-gray for Veil Orb Settings slot)
    val SettingsGear: ImageVector by lazy {
        buildFilledIcon("FilledSettingsGear") {
            fillPath(0xFF94A3B8) {
                roundedRect(10.3f, 2.5f, 13.7f, 21.5f, 1.1f)
                roundedRect(2.5f, 10.3f, 21.5f, 13.7f, 1.1f)
            }
            fillPath(0xFFCBD5E1) {
                moveTo(5.6f, 4.2f)
                lineTo(19.8f, 18.4f)
                lineTo(18.4f, 19.8f)
                lineTo(4.2f, 5.6f)
                close()
                moveTo(18.4f, 4.2f)
                lineTo(19.8f, 5.6f)
                lineTo(5.6f, 19.8f)
                lineTo(4.2f, 18.4f)
                close()
            }
            fillPath(0xFFE2E8F0) { circle(12f, 12f, 6.8f) }
            fillPath(0xFFFACC15) { circle(12f, 12f, 3.6f) }
            fillPath(0xFF334155) { circle(12f, 12f, 1.7f) }
        }
    }

    // Star / Favorites (gold)
    val Star: ImageVector by lazy {
        buildFilledIcon("FilledStar") {
            fillPath(0xFFF59E0B) {
                moveTo(12.0f, 2.8f)
                lineTo(14.9f, 8.6f)
                lineTo(21.3f, 9.5f)
                lineTo(16.6f, 14.0f)
                lineTo(17.7f, 20.4f)
                lineTo(12.0f, 17.4f)
                lineTo(6.3f, 20.4f)
                lineTo(7.4f, 14.0f)
                lineTo(2.7f, 9.5f)
                lineTo(9.1f, 8.6f)
                close()
            }
            fillPath(0xFFFDE047) {
                moveTo(12.0f, 4.2f)
                lineTo(14.2f, 8.9f)
                lineTo(19.3f, 9.7f)
                lineTo(12.0f, 12.6f)
                lineTo(4.7f, 9.7f)
                lineTo(9.8f, 8.9f)
                close()
            }
        }
    }

    // Calendar / Events (indigo)
    val Calendar: ImageVector by lazy {
        buildFilledIcon("FilledCalendar") {
            fillPath(0xFFEEF2FF) {
                roundedRect(3.2f, 4.6f, 20.8f, 20.4f, 2.2f)
            }
            fillPath(0xFF4F46E5) {
                moveTo(3.2f, 6.8f)
                arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 5.4f, 4.6f)
                horizontalLineTo(18.6f)
                arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.8f, 6.8f)
                verticalLineTo(9.8f)
                horizontalLineTo(3.2f)
                close()
            }
            fillPath(0xFFC7D2FE) {
                roundedRect(7.0f, 2.6f, 9.0f, 6.0f, 0.9f)
                roundedRect(15.0f, 2.6f, 17.0f, 6.0f, 0.9f)
            }
            fillPath(0xFF6366F1) {
                circle(8.0f, 13.0f, 1.1f)
                circle(12.0f, 13.0f, 1.1f)
                circle(16.0f, 13.0f, 1.1f)
                circle(8.0f, 17.0f, 1.1f)
                circle(12.0f, 17.0f, 1.1f)
            }
            fillPath(0xFFF59E0B) {
                circle(16.0f, 17.0f, 1.3f)
            }
        }
    }

    // Finance / Wallet (emerald)
    val FinanceWallet: ImageVector by lazy {
        buildFilledIcon("FilledFinanceWallet") {
            fillPath(0xFF047857) {
                roundedRect(3.0f, 5.4f, 19.8f, 18.8f, 2.4f)
            }
            fillPath(0xFF10B981) {
                roundedRect(3.0f, 7.6f, 20.2f, 19.2f, 2.2f)
            }
            fillPath(0xFF6EE7B7) {
                roundedRect(14.6f, 11.2f, 21.4f, 15.6f, 1.6f)
            }
            fillPath(0xFFFCD34D) {
                circle(17.2f, 13.4f, 1.15f)
                circle(8.2f, 5.2f, 2.2f)
            }
            fillPath(0xFF065F46) {
                roundedRect(5.2f, 10.6f, 11.6f, 12.2f, 0.7f)
            }
        }
    }

    // Travel / Map (teal)
    val TravelMap: ImageVector by lazy {
        buildFilledIcon("FilledTravelMap") {
            fillPath(0xFF0D9488) {
                moveTo(3.2f, 6.2f)
                lineTo(8.8f, 4.0f)
                lineTo(15.2f, 6.4f)
                lineTo(20.8f, 4.2f)
                verticalLineTo(17.8f)
                lineTo(15.2f, 20.0f)
                lineTo(8.8f, 17.6f)
                lineTo(3.2f, 19.8f)
                close()
            }
            fillPath(0xFF2DD4BF) {
                moveTo(8.8f, 4.0f)
                lineTo(15.2f, 6.4f)
                verticalLineTo(20.0f)
                lineTo(8.8f, 17.6f)
                close()
            }
            fillPath(0xFFFFFFFF) {
                moveTo(12.0f, 6.0f)
                arcTo(3.6f, 3.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.6f, 9.6f)
                curveTo(15.6f, 12.2f, 12.0f, 16.0f, 12.0f, 16.0f)
                curveTo(12.0f, 16.0f, 8.4f, 12.2f, 8.4f, 9.6f)
                arcTo(3.6f, 3.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12.0f, 6.0f)
                close()
            }
            fillPath(0xFF0F766E) { circle(12.0f, 9.6f, 1.35f) }
        }
    }

    // Camera / Photos (purple)
    val Camera: ImageVector by lazy {
        buildFilledIcon("FilledCamera") {
            fillPath(0xFF9333EA) {
                moveTo(7.4f, 4.4f)
                horizontalLineTo(16.6f)
                lineTo(18.0f, 6.8f)
                horizontalLineTo(6.0f)
                close()
            }
            fillPath(0xFF7C3AED) {
                roundedRect(2.8f, 6.4f, 21.2f, 19.2f, 2.4f)
            }
            fillPath(0xFFC084FC) { circle(12.0f, 12.8f, 4.6f) }
            fillPath(0xFF3B0764) { circle(12.0f, 12.8f, 3.1f) }
            fillPath(0xFFF3E8FF) { circle(10.8f, 11.6f, 1.0f) }
            fillPath(0xFFFDE047) { circle(18.0f, 9.2f, 0.9f) }
        }
    }

    // Weather / Cloud (cyan)
    val WeatherCloud: ImageVector by lazy {
        buildFilledIcon("FilledWeatherCloud") {
            fillPath(0xFFFBBF24) { circle(16.4f, 8.6f, 3.6f) }
            fillPath(0xFF06B6D4) {
                roundedRect(4.0f, 12.2f, 20.0f, 18.6f, 3.2f)
                circle(9.2f, 11.4f, 4.2f)
                circle(14.6f, 12.6f, 3.4f)
            }
            fillPath(0xFFA5F3FC) {
                roundedRect(5.6f, 13.6f, 18.4f, 17.2f, 1.8f)
                circle(9.4f, 12.2f, 2.8f)
            }
        }
    }

    // Folder (vibrant blue/amber default)
    val Folder: ImageVector by lazy {
        buildFilledIcon("FilledFolder") {
            fillPath(0xFFD97706) {
                moveTo(3.2f, 6.2f)
                arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.8f, 4.6f)
                horizontalLineTo(9.8f)
                lineTo(11.8f, 7.0f)
                horizontalLineTo(19.2f)
                arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.8f, 8.6f)
                verticalLineTo(18.0f)
                arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.2f, 19.6f)
                horizontalLineTo(4.8f)
                arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.2f, 18.0f)
                close()
            }
            fillPath(0xFFFBBF24) {
                roundedRect(3.2f, 8.6f, 20.8f, 19.4f, 1.8f)
            }
            fillPath(0xFFFEF08A) {
                roundedRect(5.0f, 10.2f, 19.0f, 11.4f, 0.6f)
            }
        }
    }

    // Games (violet/cyan)
    val Games: ImageVector by lazy {
        buildFilledIcon("FilledGames") {
            fillPath(0xFF6366F1) {
                roundedRect(2.6f, 7.4f, 21.4f, 16.8f, 4.4f)
            }
            fillPath(0xFFFFFFFF) {
                roundedRect(6.8f, 9.8f, 8.4f, 14.4f, 0.6f)
                roundedRect(5.3f, 11.3f, 9.9f, 12.9f, 0.6f)
            }
            fillPath(0xFF22D3EE) { circle(15.2f, 13.0f, 1.0f) }
            fillPath(0xFFFACC15) { circle(17.6f, 11.2f, 1.0f) }
        }
    }

    // News (crimson/white)
    val News: ImageVector by lazy {
        buildFilledIcon("FilledNews") {
            fillPath(0xFFF8FAFC) {
                roundedRect(3.4f, 4.4f, 20.6f, 19.6f, 2.0f)
            }
            fillPath(0xFFEF4444) {
                roundedRect(5.4f, 6.6f, 12.6f, 11.4f, 1.0f)
            }
            fillPath(0xFF64748B) {
                roundedRect(14.0f, 7.0f, 18.6f, 8.4f, 0.6f)
                roundedRect(14.0f, 9.8f, 18.6f, 11.2f, 0.6f)
                roundedRect(5.4f, 13.2f, 18.6f, 14.6f, 0.6f)
                roundedRect(5.4f, 16.0f, 15.2f, 17.4f, 0.6f)
            }
        }
    }

    // Food (orange/cream)
    val Food: ImageVector by lazy {
        buildFilledIcon("FilledFood") {
            fillPath(0xFFF97316) {
                moveTo(3.4f, 15.2f)
                arcTo(8.6f, 8.0f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.6f, 15.2f)
                close()
            }
            fillPath(0xFFEA580C) { circle(12.0f, 6.2f, 1.4f) }
            fillPath(0xFFFDE68A) {
                roundedRect(2.4f, 16.2f, 21.6f, 18.6f, 1.1f)
            }
        }
    }

    // Reading (amber/cream)
    val Reading: ImageVector by lazy {
        buildFilledIcon("FilledReading") {
            fillPath(0xFFD97706) {
                roundedRect(2.8f, 5.4f, 21.2f, 18.8f, 1.8f)
            }
            fillPath(0xFFFFFBEB) {
                roundedRect(4.4f, 6.8f, 11.3f, 17.2f, 1.0f)
                roundedRect(12.7f, 6.8f, 19.6f, 17.2f, 1.0f)
            }
        }
    }

    // Security (cobalt/emerald)
    val Security: ImageVector by lazy {
        buildFilledIcon("FilledSecurity") {
            fillPath(0xFF0EA5E9) {
                moveTo(12.0f, 3.0f)
                lineTo(19.6f, 6.2f)
                verticalLineTo(12.2f)
                curveTo(19.6f, 16.6f, 16.2f, 19.8f, 12.0f, 21.2f)
                curveTo(7.8f, 19.8f, 4.4f, 16.6f, 4.4f, 12.2f)
                verticalLineTo(6.2f)
                close()
            }
            strokeFillPath(0xFFFFFFFF, strokeWidth = 2.0f) {
                moveTo(8.8f, 12.0f)
                lineTo(11.1f, 14.3f)
                lineTo(15.6f, 9.6f)
            }
        }
    }

    // Code (slate/mint)
    val Code: ImageVector by lazy {
        buildFilledIcon("FilledCode") {
            fillPath(0xFF1E293B) {
                roundedRect(2.8f, 4.6f, 21.2f, 19.4f, 2.4f)
            }
            fillPath(0xFF334155) {
                roundedRect(2.8f, 4.6f, 21.2f, 8.2f, 2.4f)
            }
            strokeFillPath(0xFF34D399, strokeWidth = 2.0f) {
                moveTo(6.8f, 11.4f)
                lineTo(10.0f, 13.8f)
                lineTo(6.8f, 16.2f)
                moveTo(12.2f, 16.2f)
                horizontalLineTo(16.8f)
            }
        }
    }
}

fun filledFolderIconForKey(iconKey: String): ImageVector = when (iconKey) {
    FolderIconKey.MUSIC -> FilledFolderIcons.Music
    FolderIconKey.MEDIA,
    FolderIconKey.ENTERTAINMENT_HEADPHONES -> FilledFolderIcons.Headphones
    FolderIconKey.HOME -> FilledFolderIcons.Home
    FolderIconKey.CHAT,
    FolderIconKey.SOCIAL,
    FolderIconKey.SOCIAL_CHAT_BUBBLES,
    FolderIconKey.SOCIAL_DUAL_USERS,
    FolderIconKey.MAIL -> FilledFolderIcons.ChatBubbles
    FolderIconKey.SHOPPING -> FilledFolderIcons.ShoppingCart
    FolderIconKey.HEART,
    FolderIconKey.HEALTH_ECG,
    FolderIconKey.WELLNESS,
    FolderIconKey.FITNESS -> FilledFolderIcons.HealthHeart
    FolderIconKey.WORK,
    FolderIconKey.WORK_BRIEFCASE_OUTLINE -> FilledFolderIcons.WorkBriefcase
    FolderIconKey.TOOLS,
    FolderIconKey.UTILITIES_WRENCH_SLIDER -> FilledFolderIcons.ToolsWrench
    FolderIconKey.STAR -> FilledFolderIcons.Star
    FolderIconKey.CALENDAR -> FilledFolderIcons.Calendar
    FolderIconKey.FINANCE,
    FolderIconKey.FINANCE_BANK_CARD,
    FolderIconKey.FINANCE_CARDS_GROWTH -> FilledFolderIcons.FinanceWallet
    FolderIconKey.TRAVEL -> FilledFolderIcons.TravelMap
    FolderIconKey.CAMERA -> FilledFolderIcons.Camera
    FolderIconKey.CLOUD -> FilledFolderIcons.WeatherCloud
    FolderIconKey.GAMES -> FilledFolderIcons.Games
    FolderIconKey.NEWS -> FilledFolderIcons.News
    FolderIconKey.FOOD -> FilledFolderIcons.Food
    FolderIconKey.READING -> FilledFolderIcons.Reading
    FolderIconKey.SECURITY -> FilledFolderIcons.Security
    FolderIconKey.CODE -> FilledFolderIcons.Code
    FolderIconKey.WORK_DOCUMENT_FOLDER,
    FolderIconKey.DEFAULT -> FilledFolderIcons.Folder
    else -> FilledFolderIcons.Folder
}
