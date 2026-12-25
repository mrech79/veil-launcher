package com.example.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Visual specification passed to `GlassOrbIcon` containing the crisp multi-tone vector artwork
 * and paired luminous gradient accent colors.
 */
@Immutable
data class OrbIconStyle(
    val icon: ImageVector,
    val primaryColor: Color,
    val secondaryColor: Color,
    val contentDescription: String = "",
)

/**
 * Keyword-based resolver mapping Spotify playlists, built-in launcher categories, and
 * user-created folders to matching glowing glass orb icon styles.
 */
object OrbCategoryIconMapper {

    // Spotify / Playlist orb styles
    val pianoRainStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.PianoRain,
            primaryColor = Color(0xFFFFE082),
            secondaryColor = Color(0xFFD99B26),
            contentDescription = "Piano, rain, or ambient playlist",
        )
    }

    val thunderstormStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.StormLightning,
            primaryColor = Color(0xFFA855F7),
            secondaryColor = Color(0xFF6366F1),
            contentDescription = "Thunderstorm or lightning playlist",
        )
    }

    val daylistStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.DaylistSunCloud,
            primaryColor = Color(0xFFFDE047),
            secondaryColor = Color(0xFFF97316),
            contentDescription = "Daylist, morning, or mix playlist",
        )
    }

    val topHitsStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.TopHitsStarBars,
            primaryColor = Color(0xFFFFD54F),
            secondaryColor = Color(0xFFF59E0B),
            contentDescription = "Top hits or charts playlist",
        )
    }

    val metalStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.MetalRockHand,
            primaryColor = Color(0xFFEF4444),
            secondaryColor = Color(0xFF991B1B),
            contentDescription = "Metal or heavy music playlist",
        )
    }

    val popStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.PopDiscoMic,
            primaryColor = Color(0xFFF43F9E),
            secondaryColor = Color(0xFFC026D3),
            contentDescription = "Pop, dance, or party playlist",
        )
    }

    val rockStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.RockGuitar,
            primaryColor = Color(0xFFFF4D2D),
            secondaryColor = Color(0xFFFF8A00),
            contentDescription = "Rock or classic rock playlist",
        )
    }

    val trueCrimeStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.TrueCrime,
            primaryColor = Color(0xFFD97706),
            secondaryColor = Color(0xFFF59E0B),
            contentDescription = "True crime, podcast, or mystery playlist",
        )
    }

    val alternativeStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.AlternativeRetro,
            primaryColor = Color(0xFF2DD4BF),
            secondaryColor = Color(0xFFEC4899),
            contentDescription = "Alternative, indie, or retro playlist",
        )
    }

    val generalMusicStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.MusicHeadphonesNote,
            primaryColor = Color(0xFF22D3EE),
            secondaryColor = Color(0xFF3B82F6),
            contentDescription = "Music playlist",
        )
    }

    // Main Launcher Category & Custom Folder orb styles
    val healthCategoryStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.HealthHeart,
            primaryColor = Color(0xFFFF3B5C),
            secondaryColor = Color(0xFFFF758F),
            contentDescription = "Health category",
        )
    }

    val financeCategoryStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.FinanceWallet,
            primaryColor = Color(0xFF10E07D),
            secondaryColor = Color(0xFFFFD166),
            contentDescription = "Finance category",
        )
    }

    val shoppingCategoryStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.ShoppingCart,
            primaryColor = Color(0xFF9BE81E),
            secondaryColor = Color(0xFFFFE64D),
            contentDescription = "Shopping category",
        )
    }

    val socialCategoryStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.SocialChatBubbles,
            primaryColor = Color(0xFF12E8FF),
            secondaryColor = Color(0xFF2E7BFF),
            contentDescription = "Social category",
        )
    }

    val mediaCategoryStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.MediaHeadphonesWave,
            primaryColor = Color(0xFFA855F7),
            secondaryColor = Color(0xFF22D3EE),
            contentDescription = "Media category",
        )
    }

    val homeCategoryStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.HomeHouse,
            primaryColor = Color(0xFFFFB74D),
            secondaryColor = Color(0xFFF97316),
            contentDescription = "Home category",
        )
    }

    val utilitiesCategoryStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.UtilitiesTools,
            primaryColor = Color(0xFF60A5FA),
            secondaryColor = Color(0xFFFBBF24),
            contentDescription = "Utilities category",
        )
    }

    val workCategoryStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.WorkBriefcase,
            primaryColor = Color(0xFF2563EB),
            secondaryColor = Color(0xFF38BDF8),
            contentDescription = "Work category",
        )
    }

    val customFolderStyle: OrbIconStyle by lazy {
        OrbIconStyle(
            icon = OrbCategoryVectors.CustomFolder,
            primaryColor = Color(0xFF67E8F9),
            secondaryColor = Color(0xFFCBD5E1),
            contentDescription = "Custom folder",
        )
    }

    /**
     * Resolves a Spotify playlist name and optional description to a glowing orb icon style.
     * Thunderstorm keywords are checked before rain so storm playlists map to the storm orb.
     */
    fun resolveSpotifyPlaylist(name: String, description: String = ""): OrbIconStyle {
        val text = buildSearchText(name, description)
        if (text.isEmpty()) return generalMusicStyle

        return when {
            matchesAny(text, stormKeywords) -> thunderstormStyle
            matchesAny(text, pianoAmbientKeywords) -> pianoRainStyle
            matchesAny(text, daylistKeywords) -> daylistStyle
            matchesAny(text, topHitsKeywords) -> topHitsStyle
            matchesAny(text, metalKeywords) -> metalStyle
            matchesAny(text, popKeywords) -> popStyle
            matchesAny(text, rockKeywords) -> rockStyle
            matchesAny(text, trueCrimeKeywords) -> trueCrimeStyle
            matchesAny(text, alternativeKeywords) -> alternativeStyle
            else -> generalMusicStyle
        }
    }

    /**
     * Convenience overload for [SpotifySleepPlaylist].
     */
    fun resolveSpotifyPlaylist(playlist: SpotifySleepPlaylist): OrbIconStyle =
        resolveSpotifyPlaylist(name = playlist.name)

    /**
     * Resolves a built-in launcher category or user-created folder to a glowing orb icon style.
     * Explicit non-default [FolderIconKey] values take precedence, followed by case-insensitive
     * keyword matching on [name], falling back to the soft cyan/silver custom folder orb.
     */
    fun resolveCategory(name: String, iconKey: String? = null): OrbIconStyle {
        when (iconKey) {
            FolderIconKey.HEART,
            FolderIconKey.HEALTH_ECG,
            FolderIconKey.WELLNESS,
            FolderIconKey.FITNESS,
            -> return healthCategoryStyle

            FolderIconKey.FINANCE,
            FolderIconKey.FINANCE_BANK_CARD,
            FolderIconKey.FINANCE_CARDS_GROWTH,
            -> return financeCategoryStyle

            FolderIconKey.SHOPPING -> return shoppingCategoryStyle

            FolderIconKey.SOCIAL,
            FolderIconKey.SOCIAL_CHAT_BUBBLES,
            FolderIconKey.SOCIAL_DUAL_USERS,
            FolderIconKey.CHAT,
            FolderIconKey.MAIL,
            -> return socialCategoryStyle

            FolderIconKey.MEDIA,
            FolderIconKey.ENTERTAINMENT_HEADPHONES,
            FolderIconKey.MUSIC,
            FolderIconKey.GAMES,
            FolderIconKey.CAMERA,
            -> return mediaCategoryStyle

            FolderIconKey.HOME -> return homeCategoryStyle

            FolderIconKey.TOOLS,
            FolderIconKey.UTILITIES_WRENCH_SLIDER,
            FolderIconKey.SECURITY,
            FolderIconKey.CODE,
            -> return utilitiesCategoryStyle

            FolderIconKey.WORK,
            FolderIconKey.WORK_BRIEFCASE_OUTLINE,
            FolderIconKey.CALENDAR,
            FolderIconKey.READING,
            -> return workCategoryStyle
        }

        val text = buildSearchText(name)
        if (text.isEmpty()) return customFolderStyle

        return when {
            matchesAny(text, healthCategoryKeywords) -> healthCategoryStyle
            matchesAny(text, financeCategoryKeywords) -> financeCategoryStyle
            matchesAny(text, shoppingCategoryKeywords) -> shoppingCategoryStyle
            matchesAny(text, socialCategoryKeywords) -> socialCategoryStyle
            matchesAny(text, mediaCategoryKeywords) -> mediaCategoryStyle
            matchesAny(text, homeCategoryKeywords) -> homeCategoryStyle
            matchesAny(text, utilitiesCategoryKeywords) -> utilitiesCategoryStyle
            matchesAny(text, workCategoryKeywords) -> workCategoryStyle
            else -> customFolderStyle
        }
    }

    /**
     * Convenience overload for [AppFolder].
     */
    fun resolveFolder(folder: AppFolder): OrbIconStyle =
        resolveCategory(name = folder.name, iconKey = folder.iconKey)

    private fun buildSearchText(primary: String, secondary: String = ""): String =
        if (secondary.isBlank()) primary.trim().lowercase()
        else "${primary.trim()} ${secondary.trim()}".lowercase()

    private fun matchesAny(text: String, keywords: List<String>): Boolean =
        keywords.any { keyword -> containsKeyword(text, keyword) }

    /**
     * Zero-allocation word-boundary matcher for single tokens, plus substring matching for
     * multi-word phrases and hyphenated terms.
     */
    private fun containsKeyword(text: String, keyword: String): Boolean {
        if (keyword.isEmpty() || text.length < keyword.length) return false
        if (keyword.any { it == ' ' || it == '-' }) {
            return text.contains(keyword)
        }
        var searchFrom = 0
        while (searchFrom <= text.length - keyword.length) {
            val index = text.indexOf(keyword, startIndex = searchFrom)
            if (index < 0) return false
            val beforeOk = index == 0 || !text[index - 1].isLetterOrDigit()
            val endIndex = index + keyword.length
            val afterOk = endIndex == text.length || !text[endIndex].isLetterOrDigit()
            if (beforeOk && afterOk) return true
            searchFrom = index + 1
        }
        return false
    }

    // Spotify keyword tables
    private val stormKeywords = listOf(
        "thunderstorm", "thunder", "storm", "storms", "lightning", "tempest", "squall", "monsoon",
    )
    private val pianoAmbientKeywords = listOf(
        "piano", "rain", "rainfall", "rainy", "sleep", "sleeping", "bedtime", "ambient",
        "lullaby", "meditation", "calm", "zen", "drone", "soft", "nocturne", "lo-fi", "lofi",
    )
    private val daylistKeywords = listOf(
        "daylist", "morning", "sunrise", "sunshine", "wake", "mix", "daily mix", "daily",
        "coffee", "bright", "discover", "release radar",
    )
    private val topHitsKeywords = listOf(
        "top hits", "top", "hits", "chart", "charts", "trending", "viral", "billboard",
        "popular", "best of", "hot", "essentials", "favorites", "favourites",
    )
    private val metalKeywords = listOf(
        "metal", "heavy", "heavy metal", "thrash", "death metal", "doom", "djent",
        "metalcore", "hardcore", "sludge",
    )
    private val popKeywords = listOf(
        "pop", "k-pop", "kpop", "dance", "party", "disco", "club", "edm", "rave",
        "house", "synthpop", "upbeat", "funk", "electronic",
    )
    private val rockKeywords = listOf(
        "classic rock", "hard rock", "rock", "guitar", "anthem", "garage rock", "riff", "blues",
    )
    private val trueCrimeKeywords = listOf(
        "true crime", "crime", "podcast", "podcasts", "mystery", "detective", "noir",
        "murder", "thriller", "audiobook", "story", "stories", "documentary",
    )
    private val alternativeKeywords = listOf(
        "alternative", "alt", "alt rock", "indie", "retro", "vintage", "cassette",
        "vinyl", "throwback", "oldies", "new wave", "shoegaze", "80s", "90s", "70s",
    )

    // Launcher category keyword tables
    private val healthCategoryKeywords = listOf(
        "health", "fitness", "wellness", "medical", "workout", "gym", "heart", "vital", "care",
    )
    private val financeCategoryKeywords = listOf(
        "finance", "banking", "bank", "money", "wallet", "budget", "invest", "investing",
        "payment", "payments", "pay", "crypto", "taxes", "tax",
    )
    private val shoppingCategoryKeywords = listOf(
        "shopping", "shop", "store", "stores", "buy", "market", "cart", "retail", "orders", "deals",
    )
    private val socialCategoryKeywords = listOf(
        "social", "chat", "message", "messages", "messaging", "mail", "email",
        "friends", "people", "community", "comms", "communication",
    )
    private val mediaCategoryKeywords = listOf(
        "media", "entertainment", "music", "audio", "video", "videos", "stream", "streaming",
        "movies", "tv", "photo", "photos", "camera", "game", "games", "gaming",
    )
    private val homeCategoryKeywords = listOf(
        "home", "house", "smart home", "iot", "family", "living", "automation",
    )
    private val utilitiesCategoryKeywords = listOf(
        "utilities", "utility", "tools", "tool", "settings", "system", "dev", "developer",
        "code", "security", "calculator", "clock", "files",
    )
    private val workCategoryKeywords = listOf(
        "work", "office", "productivity", "business", "job", "career",
        "tasks", "notes", "docs", "calendar", "enterprise",
    )
}

/**
 * Multi-tone custom vector artwork tailored for Veil Launcher's dark translucent glass orbs.
 * Zero external PNG assets are required.
 */
private object OrbCategoryVectors {

    private inline fun buildOrbVector(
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
        alpha: Float = 1f,
        crossinline pathData: PathBuilder.() -> Unit,
    ) {
        path(
            fill = SolidColor(Color(colorHex)),
            fillAlpha = alpha,
            stroke = null,
            pathFillType = PathFillType.NonZero,
        ) {
            pathData()
        }
    }

    private inline fun ImageVector.Builder.strokePath(
        colorHex: Long,
        strokeWidth: Float = 1.4f,
        alpha: Float = 1f,
        crossinline pathData: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color(colorHex)),
            strokeAlpha = alpha,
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

    private fun PathBuilder.starPath(cx: Float, cy: Float, outerR: Float, innerR: Float) {
        val points = 10
        for (i in 0 until points) {
            val angle = -PI / 2.0 + i * (PI / 5.0)
            val r = if (i % 2 == 0) outerR else innerR
            val x = cx + (cos(angle) * r).toFloat()
            val y = cy + (sin(angle) * r).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    // -------------------------------------------------------------------------
    // Spotify / Playlist Vectors
    // -------------------------------------------------------------------------

    // Grand piano with open golden lid, ivory keys, note, and raindrop
    val PianoRain: ImageVector by lazy {
        buildOrbVector("OrbPianoRain") {
            // Open angled lid
            fillPath(0xFFF59E0B) {
                moveTo(9.2f, 11.4f)
                lineTo(18.6f, 5.8f)
                lineTo(20.6f, 7.3f)
                lineTo(12.2f, 12.2f)
                close()
            }
            fillPath(0xFFFDE68A) {
                moveTo(10.0f, 11.1f)
                lineTo(18.2f, 6.4f)
                lineTo(19.0f, 7.1f)
                lineTo(11.4f, 11.6f)
                close()
            }
            // Lid prop stick
            strokePath(0xFFFCD34D, strokeWidth = 0.9f) {
                moveTo(17.8f, 11.4f)
                lineTo(18.6f, 7.4f)
            }
            // Piano legs
            strokePath(0xFFD97706, strokeWidth = 1.4f) {
                moveTo(6.2f, 16.0f)
                verticalLineTo(20.2f)
                moveTo(12.2f, 16.4f)
                verticalLineTo(20.0f)
                moveTo(18.4f, 14.8f)
                verticalLineTo(18.8f)
            }
            // Piano body
            fillPath(0xFF451A03) {
                moveTo(4.0f, 12.4f)
                lineTo(13.2f, 10.6f)
                lineTo(20.4f, 12.2f)
                lineTo(20.4f, 15.2f)
                lineTo(13.0f, 16.8f)
                lineTo(4.0f, 15.6f)
                close()
            }
            // Gold trim highlight across body
            strokePath(0xFFFFE082, strokeWidth = 1.1f) {
                moveTo(4.2f, 12.5f)
                lineTo(13.2f, 10.8f)
                lineTo(20.2f, 12.3f)
            }
            // Keyboard strip
            fillPath(0xFFFFFBEB) {
                moveTo(4.2f, 14.0f)
                lineTo(12.4f, 15.0f)
                lineTo(12.4f, 16.6f)
                lineTo(4.2f, 15.4f)
                close()
            }
            strokePath(0xFF451A03, strokeWidth = 0.75f) {
                moveTo(6.0f, 14.3f)
                verticalLineTo(15.2f)
                moveTo(7.9f, 14.5f)
                verticalLineTo(15.4f)
                moveTo(9.8f, 14.7f)
                verticalLineTo(15.6f)
            }
            // Floating music note (top-left)
            strokePath(0xFFFFE082, strokeWidth = 1.15f) {
                moveTo(7.0f, 9.4f)
                verticalLineTo(5.6f)
                lineTo(10.0f, 4.8f)
                verticalLineTo(8.3f)
            }
            fillPath(0xFFFDE047) {
                circle(6.2f, 9.5f, 1.0f)
                circle(9.2f, 8.4f, 1.0f)
            }
            // Subtle luminous raindrops (upper-center)
            fillPath(0xFF7DD3FC) {
                moveTo(12.4f, 3.2f)
                curveTo(12.4f, 3.2f, 11.4f, 4.8f, 11.4f, 5.4f)
                arcTo(1.0f, 1.0f, 0f, isMoreThanHalf = false, isPositiveArc = false, 13.4f, 5.4f)
                curveTo(13.4f, 4.8f, 12.4f, 3.2f, 12.4f, 3.2f)
                close()
                moveTo(14.8f, 4.5f)
                curveTo(14.8f, 4.5f, 14.1f, 5.6f, 14.1f, 6.0f)
                arcTo(0.7f, 0.7f, 0f, isMoreThanHalf = false, isPositiveArc = false, 15.5f, 6.0f)
                curveTo(15.5f, 5.6f, 14.8f, 4.5f, 14.8f, 4.5f)
                close()
            }
        }
    }

    // Storm cloud with glowing lightning bolt and rain streaks
    val StormLightning: ImageVector by lazy {
        buildOrbVector("OrbStormLightning") {
            // Back rain streaks
            strokePath(0xFF818CF8, strokeWidth = 1.25f) {
                moveTo(7.2f, 15.6f)
                lineTo(6.1f, 18.0f)
                moveTo(16.6f, 15.6f)
                lineTo(15.5f, 18.0f)
                moveTo(9.0f, 18.2f)
                lineTo(8.1f, 20.1f)
                moveTo(18.0f, 18.2f)
                lineTo(17.1f, 20.1f)
            }
            // Storm cloud body
            fillPath(0xFF6366F1) {
                roundedRect(4.2f, 8.6f, 19.8f, 14.4f, 2.9f)
                circle(9.0f, 8.4f, 3.8f)
                circle(14.2f, 7.2f, 3.4f)
                circle(17.2f, 9.8f, 2.6f)
            }
            // Top cloud highlight sheen
            fillPath(0xFFC4B5FD, alpha = 0.85f) {
                circle(9.0f, 8.0f, 2.7f)
                circle(14.0f, 6.9f, 2.3f)
                roundedRect(6.4f, 9.2f, 17.6f, 11.8f, 1.3f)
            }
            // Glowing jagged lightning bolt
            fillPath(0xFFE0F2FE) {
                moveTo(13.2f, 11.6f)
                lineTo(9.8f, 16.2f)
                horizontalLineTo(12.2f)
                lineTo(10.8f, 20.8f)
                lineTo(15.4f, 14.8f)
                horizontalLineTo(12.8f)
                close()
            }
            fillPath(0xFFDDD6FE) {
                moveTo(12.8f, 12.6f)
                lineTo(10.7f, 15.6f)
                horizontalLineTo(12.6f)
                lineTo(11.8f, 18.6f)
                lineTo(14.3f, 15.2f)
                horizontalLineTo(12.4f)
                close()
            }
        }
    }

    // Golden sun rising behind clouds with floating music note
    val DaylistSunCloud: ImageVector by lazy {
        buildOrbVector("OrbDaylistSunCloud") {
            // Sun rays
            strokePath(0xFFFDE047, strokeWidth = 1.25f) {
                moveTo(12.0f, 2.8f)
                verticalLineTo(4.4f)
                moveTo(6.2f, 5.2f)
                lineTo(7.4f, 6.4f)
                moveTo(17.8f, 5.2f)
                lineTo(16.6f, 6.4f)
                moveTo(3.8f, 10.6f)
                horizontalLineTo(5.4f)
                moveTo(18.6f, 10.6f)
                horizontalLineTo(20.2f)
            }
            // Warm radiant sun sphere
            fillPath(0xFFF97316) { circle(12.0f, 10.4f, 4.9f) }
            fillPath(0xFFFACC15) { circle(12.0f, 10.2f, 4.1f) }
            fillPath(0xFFFEF08A) { circle(11.2f, 9.2f, 2.1f) }
            // Foreground billowing cloud
            fillPath(0xFFF1F5F9) {
                roundedRect(3.4f, 13.4f, 17.6f, 18.6f, 2.6f)
                circle(7.6f, 13.2f, 3.0f)
                circle(12.2f, 12.6f, 2.8f)
            }
            fillPath(0xFFFFFFFF) {
                roundedRect(5.2f, 13.8f, 15.8f, 16.4f, 1.3f)
                circle(8.0f, 13.0f, 2.0f)
            }
            // Floating music note at bottom-right
            fillPath(0xFFF59E0B) {
                circle(16.4f, 19.2f, 1.45f)
            }
            strokePath(0xFFFDE047, strokeWidth = 1.45f) {
                moveTo(17.6f, 19.0f)
                verticalLineTo(13.8f)
                lineTo(20.4f, 13.0f)
            }
        }
    }

    // Gold star over equalizer chart bars
    val TopHitsStarBars: ImageVector by lazy {
        buildOrbVector("OrbTopHitsStarBars") {
            // Equalizer chart bars behind the star
            fillPath(0xFFD97706) {
                roundedRect(4.0f, 14.0f, 6.8f, 20.0f, 0.9f)
                roundedRect(8.4f, 10.8f, 11.2f, 20.0f, 0.9f)
                roundedRect(12.8f, 8.2f, 15.6f, 20.0f, 0.9f)
                roundedRect(17.2f, 12.2f, 20.0f, 20.0f, 0.9f)
            }
            fillPath(0xFFFBBF24) {
                roundedRect(4.4f, 14.4f, 6.4f, 19.6f, 0.7f)
                roundedRect(8.8f, 11.2f, 10.8f, 19.6f, 0.7f)
                roundedRect(13.2f, 8.6f, 15.2f, 19.6f, 0.7f)
                roundedRect(17.6f, 12.6f, 19.6f, 19.6f, 0.7f)
            }
            // Hero golden star
            fillPath(0xFFF59E0B) { starPath(12.0f, 10.6f, 6.6f, 2.8f) }
            fillPath(0xFFFEF08A) { starPath(12.0f, 10.2f, 5.1f, 2.1f) }
            // Sparkles
            fillPath(0xFFFFFFFF) {
                circle(5.8f, 6.2f, 0.8f)
                circle(18.4f, 5.6f, 0.75f)
                circle(19.6f, 8.8f, 0.55f)
            }
        }
    }

    // Rock-horns hand with studded wristband (Metal / Heavy)
    val MetalRockHand: ImageVector by lazy {
        buildOrbVector("OrbMetalRockHand") {
            // Subtle crimson lightning sparks framing hand
            fillPath(0xFFEF4444) {
                moveTo(4.6f, 5.4f)
                lineTo(3.4f, 8.6f)
                horizontalLineTo(5.0f)
                lineTo(4.2f, 11.2f)
                lineTo(6.6f, 7.6f)
                horizontalLineTo(5.0f)
                close()
                moveTo(19.4f, 5.4f)
                lineTo(17.6f, 8.6f)
                horizontalLineTo(19.0f)
                lineTo(18.2f, 11.2f)
                lineTo(20.6f, 7.6f)
                horizontalLineTo(19.0f)
                close()
            }
            // Index & pinky horns
            fillPath(0xFFCBD5E1) {
                roundedRect(7.4f, 3.6f, 9.7f, 12.2f, 1.15f)
                roundedRect(14.3f, 5.0f, 16.6f, 12.6f, 1.15f)
            }
            // Palm body
            fillPath(0xFFE2E8F0) {
                roundedRect(7.3f, 9.4f, 16.7f, 16.8f, 2.6f)
            }
            // Folded middle & ring fingers
            fillPath(0xFF94A3B8) {
                roundedRect(9.8f, 8.8f, 12.0f, 13.0f, 1.0f)
                roundedRect(12.0f, 9.0f, 14.2f, 13.0f, 1.0f)
            }
            // Thumb locking across folded fingers
            fillPath(0xFFF1F5F9) {
                roundedRect(7.4f, 10.6f, 14.0f, 12.8f, 1.05f)
            }
            // Knuckle divider shading
            strokePath(0xFF475569, strokeWidth = 0.8f) {
                moveTo(12.0f, 9.4f)
                verticalLineTo(11.0f)
                moveTo(9.8f, 10.8f)
                lineTo(13.6f, 10.8f)
            }
            // Dark studded wristband cuff
            fillPath(0xFF7F1D1D) {
                roundedRect(7.6f, 16.6f, 16.4f, 20.0f, 1.2f)
            }
            fillPath(0xFFEF4444) {
                roundedRect(7.6f, 16.6f, 16.4f, 17.6f, 0.5f)
            }
            fillPath(0xFFFCA5A5) {
                circle(9.8f, 18.6f, 0.65f)
                circle(12.0f, 18.6f, 0.65f)
                circle(14.2f, 18.6f, 0.65f)
            }
        }
    }

    // Disco ball + angled microphone + music notes (Pop / Dance / Party)
    val PopDiscoMic: ImageVector by lazy {
        buildOrbVector("OrbPopDiscoMic") {
            // Disco ball (upper-right)
            fillPath(0xFFC026D3) { circle(15.2f, 8.6f, 4.4f) }
            fillPath(0xFFF472B6) { circle(14.4f, 7.8f, 3.2f) }
            fillPath(0xFFFCE7F3) { circle(13.8f, 7.1f, 1.6f) }
            strokePath(0xFFFFFFFF, strokeWidth = 0.6f, alpha = 0.72f) {
                moveTo(11.2f, 8.6f)
                horizontalLineTo(19.2f)
                moveTo(12.0f, 6.4f)
                horizontalLineTo(18.4f)
                moveTo(12.0f, 10.8f)
                horizontalLineTo(18.4f)
                moveTo(15.2f, 4.4f)
                verticalLineTo(12.8f)
            }
            // Disco ball hanging string
            strokePath(0xFFFBCFE8, strokeWidth = 0.9f) {
                moveTo(15.2f, 2.6f)
                verticalLineTo(4.4f)
            }
            // Angled microphone handle (lower-left)
            strokePath(0xFFF43F9E, strokeWidth = 2.6f) {
                moveTo(9.8f, 14.0f)
                lineTo(5.8f, 19.2f)
            }
            strokePath(0xFFFCE7F3, strokeWidth = 1.0f) {
                moveTo(9.4f, 13.8f)
                lineTo(6.0f, 18.2f)
            }
            // Microphone grille head
            fillPath(0xFFE879F9) { circle(10.8f, 12.6f, 2.9f) }
            fillPath(0xFFFDF4FF) { circle(10.2f, 12.0f, 1.7f) }
            strokePath(0xFFA21CAF, strokeWidth = 0.85f) {
                moveTo(8.5f, 11.4f)
                lineTo(12.2f, 14.8f)
            }
            // Tiny music note & sparkle
            strokePath(0xFFFBCFE8, strokeWidth = 1.1f) {
                moveTo(16.8f, 18.8f)
                verticalLineTo(14.8f)
                lineTo(19.4f, 14.0f)
                verticalLineTo(17.6f)
            }
            fillPath(0xFFF472B6) {
                circle(16.0f, 18.9f, 0.9f)
                circle(18.6f, 17.7f, 0.9f)
            }
            fillPath(0xFFFFFFFF) {
                circle(6.2f, 7.6f, 0.7f)
                circle(19.6f, 5.2f, 0.6f)
            }
        }
    }

    // Fiery electric guitar with energy bolts (Rock / Classic Rock)
    val RockGuitar: ImageVector by lazy {
        buildOrbVector("OrbRockGuitar") {
            // Flanking amber energy bolts
            fillPath(0xFFFBBF24) {
                moveTo(6.4f, 4.4f)
                lineTo(4.6f, 8.2f)
                horizontalLineTo(6.6f)
                lineTo(5.6f, 11.0f)
                lineTo(8.4f, 6.8f)
                horizontalLineTo(6.4f)
                close()
                moveTo(18.6f, 12.6f)
                lineTo(16.6f, 15.8f)
                horizontalLineTo(18.2f)
                lineTo(17.4f, 18.6f)
                lineTo(20.2f, 14.6f)
                horizontalLineTo(18.6f)
                close()
            }
            // Neck & headstock angled up-right
            strokePath(0xFFFDBA74, strokeWidth = 2.0f) {
                moveTo(11.6f, 12.4f)
                lineTo(18.0f, 5.6f)
            }
            fillPath(0xFFDC2626) {
                moveTo(17.2f, 4.2f)
                lineTo(19.8f, 3.6f)
                lineTo(19.6f, 6.6f)
                lineTo(17.4f, 6.2f)
                close()
            }
            // Guitar body (double-cutaway silhouette)
            fillPath(0xFFFF4D2D) {
                circle(9.2f, 15.6f, 4.4f)
                circle(12.2f, 12.8f, 2.8f)
            }
            // White glossy pickguard & inner body highlight
            fillPath(0xFFFFF7ED) {
                circle(10.0f, 16.0f, 2.1f)
            }
            // Bridge & fretboard stripe
            strokePath(0xFF7C2D12, strokeWidth = 1.2f) {
                moveTo(7.4f, 17.6f)
                lineTo(9.8f, 15.2f)
                moveTo(11.4f, 12.6f)
                lineTo(17.6f, 6.0f)
            }
        }
    }

    // Magnifying glass + fedora hat (True Crime / Podcast / Mystery)
    val TrueCrime: ImageVector by lazy {
        buildOrbVector("OrbTrueCrime") {
            // Fedora hat peeking behind upper-right
            fillPath(0xFF92400E) {
                roundedRect(11.2f, 4.6f, 18.6f, 8.6f, 1.5f)
            }
            fillPath(0xFFD97706) {
                roundedRect(9.2f, 7.6f, 20.6f, 9.5f, 0.95f)
                roundedRect(11.6f, 4.8f, 18.2f, 6.8f, 1.1f)
            }
            // Hat band
            fillPath(0xFFFDE68A) {
                roundedRect(11.2f, 6.9f, 18.6f, 7.9f, 0.4f)
            }
            // Magnifying glass handle
            strokePath(0xFFB45309, strokeWidth = 2.6f) {
                moveTo(14.0f, 15.2f)
                lineTo(18.6f, 19.8f)
            }
            strokePath(0xFFFBBF24, strokeWidth = 1.0f) {
                moveTo(14.3f, 15.0f)
                lineTo(18.0f, 18.7f)
            }
            // Magnifying glass rim & tinted lens
            fillPath(0xFFF59E0B) { circle(10.0f, 11.4f, 5.4f) }
            fillPath(0xFF291808) { circle(10.0f, 11.4f, 4.0f) }
            // Fingerprint arcs inside lens
            strokePath(0xFFFCD34D, strokeWidth = 0.85f, alpha = 0.85f) {
                moveTo(8.0f, 11.4f)
                arcTo(2.0f, 2.0f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12.0f, 11.4f)
                moveTo(8.8f, 12.0f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 11.2f, 12.0f)
            }
            // Lens glint
            strokePath(0xFFFFFBEB, strokeWidth = 1.1f, alpha = 0.85f) {
                moveTo(7.4f, 9.8f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.6f, 8.2f)
            }
        }
    }

    // Retro cassette + vinyl disc + note (Alternative / Indie / Retro)
    val AlternativeRetro: ImageVector by lazy {
        buildOrbVector("OrbAlternativeRetro") {
            // Vinyl disc peeking right
            fillPath(0xFF1E1B4B) { circle(15.2f, 13.8f, 5.2f) }
            strokePath(0xFFEC4899, strokeWidth = 0.8f, alpha = 0.85f) {
                moveTo(15.2f, 9.8f)
                arcTo(4.0f, 4.0f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.1f, 17.8f)
            }
            fillPath(0xFFEC4899) { circle(15.2f, 13.8f, 2.1f) }
            fillPath(0xFF0F172A) { circle(15.2f, 13.8f, 0.7f) }
            // Cassette body on left
            fillPath(0xFF0D9488) {
                roundedRect(2.8f, 8.0f, 14.2f, 16.4f, 1.5f)
            }
            fillPath(0xFF2DD4BF) {
                roundedRect(4.0f, 9.2f, 13.0f, 12.2f, 0.7f)
            }
            // Cassette tape reels
            fillPath(0xFF0F172A) {
                circle(6.4f, 13.2f, 1.3f)
                circle(10.6f, 13.2f, 1.3f)
            }
            fillPath(0xFF99F6E4) {
                circle(6.4f, 13.2f, 0.55f)
                circle(10.6f, 13.2f, 0.55f)
            }
            // Bottom trapezoid window
            fillPath(0xFF134E4A) {
                moveTo(4.8f, 16.4f)
                lineTo(5.6f, 14.8f)
                horizontalLineTo(11.4f)
                lineTo(12.2f, 16.4f)
                close()
            }
            // Floating retro note (top-right)
            strokePath(0xFFF472B6, strokeWidth = 1.15f) {
                moveTo(16.6f, 7.6f)
                verticalLineTo(4.0f)
                lineTo(19.6f, 3.4f)
                verticalLineTo(6.8f)
            }
            fillPath(0xFF5EEAD4) {
                circle(15.8f, 7.8f, 0.9f)
                circle(18.8f, 7.0f, 0.9f)
            }
        }
    }

    // Cyan/blue headphones + floating music note (Fallback General Music)
    val MusicHeadphonesNote: ImageVector by lazy {
        buildOrbVector("OrbMusicHeadphonesNote") {
            // Headband arc
            strokePath(0xFF3B82F6, strokeWidth = 2.3f) {
                moveTo(4.6f, 13.8f)
                verticalLineTo(11.2f)
                arcTo(7.4f, 7.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.4f, 11.2f)
                verticalLineTo(13.8f)
            }
            strokePath(0xFF67E8F9, strokeWidth = 0.95f) {
                moveTo(6.0f, 8.2f)
                arcTo(6.8f, 6.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.0f, 8.2f)
            }
            // Ear cups
            fillPath(0xFF2563EB) {
                roundedRect(3.0f, 12.2f, 7.4f, 19.2f, 1.9f)
                roundedRect(16.6f, 12.2f, 21.0f, 19.2f, 1.9f)
            }
            fillPath(0xFF67E8F9) {
                roundedRect(5.6f, 13.2f, 7.5f, 18.2f, 0.9f)
                roundedRect(16.5f, 13.2f, 18.4f, 18.2f, 0.9f)
            }
            // Floating crisp music note in center
            strokePath(0xFFE0F2FE, strokeWidth = 1.45f) {
                moveTo(11.2f, 16.4f)
                verticalLineTo(10.8f)
                lineTo(14.8f, 9.8f)
                verticalLineTo(15.0f)
            }
            fillPath(0xFFE0F2FE) {
                circle(10.1f, 16.6f, 1.35f)
                circle(13.7f, 15.2f, 1.35f)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Main Launcher Category & Custom Folder Vectors
    // -------------------------------------------------------------------------

    // Crimson/rose heart with crisp white ECG pulse line (Health)
    val HealthHeart: ImageVector by lazy {
        buildOrbVector("OrbHealthHeart") {
            fillPath(0xFFE11D48) {
                moveTo(12.0f, 20.4f)
                curveTo(12.0f, 20.4f, 3.2f, 14.6f, 3.2f, 8.8f)
                arcTo(4.6f, 4.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12.0f, 6.2f)
                arcTo(4.6f, 4.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.8f, 8.8f)
                curveTo(20.8f, 14.6f, 12.0f, 20.4f, 12.0f, 20.4f)
                close()
            }
            fillPath(0xFFFF758F) {
                moveTo(5.0f, 8.6f)
                arcTo(3.2f, 3.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.6f, 6.4f)
                curveTo(8.5f, 7.2f, 6.5f, 8.9f, 5.2f, 11.2f)
                close()
            }
            strokePath(0xFFFFFFFF, strokeWidth = 1.75f) {
                moveTo(3.2f, 11.8f)
                horizontalLineTo(7.3f)
                lineTo(9.2f, 8.0f)
                lineTo(11.8f, 15.2f)
                lineTo(14.3f, 9.4f)
                lineTo(15.9f, 11.8f)
                horizontalLineTo(20.8f)
            }
        }
    }

    // Emerald wallet with glowing gold coins peeking out (Finance)
    val FinanceWallet: ImageVector by lazy {
        buildOrbVector("OrbFinanceWallet") {
            // Gold coins peeking from top
            fillPath(0xFFF59E0B) {
                circle(9.2f, 6.6f, 2.7f)
                circle(13.6f, 7.4f, 2.2f)
            }
            fillPath(0xFFFFE082) {
                circle(9.2f, 6.4f, 1.9f)
                circle(13.6f, 7.2f, 1.5f)
            }
            // Wallet back shell
            fillPath(0xFF047857) {
                roundedRect(3.2f, 7.4f, 19.6f, 18.8f, 2.3f)
            }
            // Wallet front flap
            fillPath(0xFF10E07D) {
                roundedRect(3.2f, 9.2f, 20.2f, 19.4f, 2.1f)
            }
            // Top stitched highlight
            strokePath(0xFFA7F3D0, strokeWidth = 0.85f, alpha = 0.85f) {
                moveTo(5.6f, 11.4f)
                horizontalLineTo(12.2f)
            }
            // Clasp tab
            fillPath(0xFF6EE7B7) {
                roundedRect(14.4f, 12.2f, 21.2f, 16.2f, 1.6f)
            }
            // Gold clasp button
            fillPath(0xFFFFD166) {
                circle(17.1f, 14.2f, 1.15f)
            }
        }
    }

    // Lime/gold shopping cart (Shopping)
    val ShoppingCart: ImageVector by lazy {
        buildOrbVector("OrbShoppingCart") {
            strokePath(0xFFFFE64D, strokeWidth = 2.0f) {
                moveTo(2.8f, 5.2f)
                horizontalLineTo(5.4f)
                lineTo(7.6f, 14.8f)
                horizontalLineTo(18.6f)
            }
            fillPath(0xFF84CC16) {
                moveTo(6.3f, 7.4f)
                horizontalLineTo(20.6f)
                arcTo(1.0f, 1.0f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.5f, 8.7f)
                lineTo(19.6f, 14.2f)
                arcTo(1.3f, 1.3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.4f, 15.1f)
                horizontalLineTo(7.8f)
                close()
            }
            fillPath(0xFFFEF08A) {
                roundedRect(8.4f, 9.1f, 18.8f, 10.6f, 0.7f)
                roundedRect(9.2f, 11.9f, 17.8f, 13.2f, 0.6f)
            }
            fillPath(0xFFFFE64D) {
                circle(9.2f, 18.4f, 1.75f)
                circle(17.6f, 18.4f, 1.75f)
            }
            fillPath(0xFF365314) {
                circle(9.2f, 18.4f, 0.7f)
                circle(17.6f, 18.4f, 0.7f)
            }
        }
    }

    // Overlapping electric cyan/blue chat bubbles (Social)
    val SocialChatBubbles: ImageVector by lazy {
        buildOrbVector("OrbSocialChatBubbles") {
            // Back speech bubble
            fillPath(0xFF2E7BFF) {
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
            // Front electric cyan bubble
            fillPath(0xFF06B6D4) {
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
            fillPath(0xFF67E8F9) {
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

    // Violet/cyan headphones with centered equalizer soundwave (Media)
    val MediaHeadphonesWave: ImageVector by lazy {
        buildOrbVector("OrbMediaHeadphonesWave") {
            strokePath(0xFFA855F7, strokeWidth = 2.35f) {
                moveTo(4.4f, 14.0f)
                verticalLineTo(11.3f)
                arcTo(7.6f, 7.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.6f, 11.3f)
                verticalLineTo(14.0f)
            }
            strokePath(0xFF67E8F9, strokeWidth = 0.95f) {
                moveTo(5.8f, 8.2f)
                arcTo(7.0f, 7.0f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.2f, 8.2f)
            }
            fillPath(0xFF7C3AED) {
                roundedRect(2.8f, 12.2f, 7.2f, 19.4f, 2.0f)
                roundedRect(16.8f, 12.2f, 21.2f, 19.4f, 2.0f)
            }
            fillPath(0xFF22D3EE) {
                roundedRect(5.2f, 13.2f, 7.4f, 18.4f, 0.9f)
                roundedRect(16.6f, 13.2f, 18.8f, 18.4f, 0.9f)
            }
            // Equalizer soundwave bars inside headphones
            strokePath(0xFFC4B5FD, strokeWidth = 1.45f) {
                moveTo(9.2f, 14.4f)
                verticalLineTo(16.6f)
                moveTo(14.8f, 14.2f)
                verticalLineTo(16.8f)
            }
            strokePath(0xFF67E8F9, strokeWidth = 1.55f) {
                moveTo(11.1f, 12.8f)
                verticalLineTo(18.2f)
                moveTo(12.9f, 11.8f)
                verticalLineTo(19.0f)
            }
        }
    }

    // Warm amber/orange house with lit golden windows (Home)
    val HomeHouse: ImageVector by lazy {
        buildOrbVector("OrbHomeHouse") {
            fillPath(0xFFF97316) {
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
            // Lit warm windows flanking front door
            fillPath(0xFFFEF08A) {
                roundedRect(6.5f, 12.4f, 9.0f, 14.9f, 0.55f)
                roundedRect(15.0f, 12.4f, 17.5f, 14.9f, 0.55f)
            }
            // Welcoming front door
            fillPath(0xFFFFF7ED) {
                roundedRect(10.1f, 14.0f, 13.9f, 20.2f, 1.0f)
            }
            fillPath(0xFFC2410C) {
                circle(13.0f, 17.2f, 0.55f)
            }
        }
    }

    // Crossed steel-blue wrench & amber screwdriver (Utilities)
    val UtilitiesTools: ImageVector by lazy {
        buildOrbVector("OrbUtilitiesTools") {
            // Diagonal metallic steel-blue wrench (bottom-left to top-right)
            fillPath(0xFF93C5FD) {
                moveTo(15.6f, 3.6f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 13.2f, 9.4f)
                lineTo(4.6f, 18.0f)
                arcTo(1.9f, 1.9f, 0f, isMoreThanHalf = false, isPositiveArc = false, 7.2f, 20.6f)
                lineTo(15.8f, 12.0f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20.6f, 6.6f)
                lineTo(17.9f, 9.3f)
                lineTo(15.6f, 7.0f)
                lineTo(18.3f, 4.3f)
                arcTo(3.8f, 3.8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 15.6f, 3.6f)
                close()
            }
            // Screwdriver steel shaft (top-left to bottom-right)
            strokePath(0xFFE2E8F0, strokeWidth = 1.9f) {
                moveTo(5.6f, 5.8f)
                lineTo(13.8f, 14.0f)
            }
            // Screwdriver flat tip
            fillPath(0xFFCBD5E1) {
                moveTo(3.6f, 3.8f)
                lineTo(6.6f, 5.2f)
                lineTo(5.2f, 6.6f)
                close()
            }
            // Screwdriver warm amber handle
            strokePath(0xFFFBBF24, strokeWidth = 3.8f) {
                moveTo(14.4f, 14.6f)
                lineTo(18.8f, 19.0f)
            }
            strokePath(0xFFFEF08A, strokeWidth = 1.1f) {
                moveTo(15.0f, 14.4f)
                lineTo(18.4f, 17.8f)
            }
        }
    }

    // Cobalt/cyan structured briefcase (Work)
    val WorkBriefcase: ImageVector by lazy {
        buildOrbVector("OrbWorkBriefcase") {
            strokePath(0xFF60A5FA, strokeWidth = 2.0f) {
                moveTo(9.0f, 7.2f)
                verticalLineTo(5.2f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.4f, 3.8f)
                horizontalLineTo(13.6f)
                arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.0f, 5.2f)
                verticalLineTo(7.2f)
            }
            fillPath(0xFF2563EB) {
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
            fillPath(0xFFE0F2FE) {
                roundedRect(10.5f, 10.8f, 13.5f, 14.4f, 0.8f)
            }
        }
    }

    // Soft cyan/silver layered folder (User-Created / Custom Folders Default)
    val CustomFolder: ImageVector by lazy {
        buildOrbVector("OrbCustomFolder") {
            // Back tab shell
            fillPath(0xFF64748B) {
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
            // Front luminous cyan-silver flap
            fillPath(0xFF67E8F9) {
                roundedRect(3.2f, 8.6f, 20.8f, 19.4f, 1.8f)
            }
            // Soft silver specular sheen strip
            fillPath(0xFFE2E8F0) {
                roundedRect(5.0f, 10.2f, 19.0f, 11.6f, 0.7f)
            }
        }
    }
}
