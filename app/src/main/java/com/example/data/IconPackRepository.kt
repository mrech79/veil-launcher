package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.AppItem
import com.example.model.IconPackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.concurrent.ConcurrentHashMap

class IconPackRepository(
    private val context: Context,
) {
    private val packageManager: PackageManager = context.packageManager
    private val parsedAppFilterCache = ConcurrentHashMap<String, ParsedIconPack>()
    private val drawableListCache = ConcurrentHashMap<String, List<String>>()
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()

    private data class ParsedIconPack(
        val componentMap: Map<String, String>,
        val packageMap: Map<String, String>,
    )

    suspend fun getInstalledIconPacks(): List<IconPackInfo> = withContext(Dispatchers.IO) {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme",
        )
        val packs = linkedMapOf<String, IconPackInfo>()
        for (action in actions) {
            val resolved = runCatching {
                packageManager.queryIntentActivities(Intent(action), PackageManager.GET_META_DATA)
            }.getOrDefault(emptyList())
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || packs.containsKey(pkg)) continue
                val label = runCatching {
                    info.loadLabel(packageManager).toString()
                }.getOrDefault(pkg)
                packs[pkg] = IconPackInfo(packageName = pkg, label = label)
            }
        }
        packs.values.sortedBy { it.label.lowercase() }
    }

    suspend fun loadPackIconsForApps(
        packPackage: String,
        apps: List<AppItem>,
    ): Map<String, ImageBitmap> = withContext(Dispatchers.IO) {
        if (apps.isEmpty()) return@withContext emptyMap()
        val parsed = getOrParseAppFilter(packPackage) ?: return@withContext emptyMap()
        val resources = runCatching { packageManager.getResourcesForApplication(packPackage) }
            .getOrNull() ?: return@withContext emptyMap()

        val result = HashMap<String, ImageBitmap>(apps.size)
        for (app in apps) {
            val componentId = "ComponentInfo{${app.packageName}/${app.className}}"
            val drawableName = parsed.componentMap[componentId]
                ?: parsed.packageMap[app.packageName]
                ?: continue
            val bitmap = loadBitmapFromResources(resources, packPackage, drawableName)
            if (bitmap != null) {
                result[app.componentKey] = bitmap
            }
        }
        result
    }

    suspend fun loadPackDrawableNames(packPackage: String): List<String> = withContext(Dispatchers.IO) {
        drawableListCache[packPackage]?.let { return@withContext it }
        val resources = runCatching { packageManager.getResourcesForApplication(packPackage) }
            .getOrNull() ?: return@withContext emptyList()

        val names = LinkedHashSet<String>()
        parsePackXml(resources, packPackage, "drawable") { parser ->
            if (parser.name.equals("item", ignoreCase = true)) {
                val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                if (!drawable.isNullOrBlank()) {
                    names.add(drawable)
                }
            }
        }

        if (names.isEmpty()) {
            // Fallback: use distinct drawables referenced by appfilter.xml
            getOrParseAppFilter(packPackage)?.let { parsed ->
                names.addAll(parsed.componentMap.values)
                names.addAll(parsed.packageMap.values)
            }
        }

        val sorted = names.sorted()
        drawableListCache[packPackage] = sorted
        sorted
    }

    suspend fun loadBitmapForDrawable(
        packPackage: String,
        drawableName: String,
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "$packPackage/$drawableName"
        bitmapCache[cacheKey]?.let { return@withContext it }
        val resources = runCatching { packageManager.getResourcesForApplication(packPackage) }
            .getOrNull() ?: return@withContext null
        loadBitmapFromResources(resources, packPackage, drawableName)
    }

    private fun getOrParseAppFilter(packPackage: String): ParsedIconPack? {
        parsedAppFilterCache[packPackage]?.let { return it }
        val resources = runCatching { packageManager.getResourcesForApplication(packPackage) }
            .getOrNull() ?: return null

        val componentMap = HashMap<String, String>()
        val packageMap = HashMap<String, String>()
        parsePackXml(resources, packPackage, "appfilter") { parser ->
            if (parser.name.equals("item", ignoreCase = true)) {
                val component = parser.getAttributeValue(null, "component")?.trim()
                val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                    componentMap[component] = drawable
                    if (component.startsWith("ComponentInfo{") && component.contains("/")) {
                        val pkg = component.removePrefix("ComponentInfo{").substringBefore("/")
                        packageMap.putIfAbsent(pkg, drawable)
                    }
                }
            }
        }

        val parsed = ParsedIconPack(componentMap = componentMap, packageMap = packageMap)
        parsedAppFilterCache[packPackage] = parsed
        return parsed
    }

    private inline fun parsePackXml(
        resources: Resources,
        packPackage: String,
        xmlName: String,
        crossinline onStartTag: (XmlPullParser) -> Unit,
    ) {
        val xmlResId = resources.getIdentifier(xmlName, "xml", packPackage)
        if (xmlResId != 0) {
            runCatching {
                resources.getXml(xmlResId).use { parser ->
                    var eventType = parser.eventType
                    while (eventType != XmlPullParser.END_DOCUMENT) {
                        if (eventType == XmlPullParser.START_TAG) {
                            onStartTag(parser)
                        }
                        eventType = parser.next()
                    }
                }
            }
            return
        }

        runCatching {
            resources.assets.open("$xmlName.xml").use { stream ->
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(stream, "UTF-8")
                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT) {
                    if (eventType == XmlPullParser.START_TAG) {
                        onStartTag(parser)
                    }
                    eventType = parser.next()
                }
            }
        }
    }

    private fun loadBitmapFromResources(
        resources: Resources,
        packPackage: String,
        drawableName: String,
    ): ImageBitmap? {
        val cacheKey = "$packPackage/$drawableName"
        bitmapCache[cacheKey]?.let { return it }

        val cleanName = drawableName.substringBeforeLast('.')
        val resId = resources.getIdentifier(cleanName, "drawable", packPackage)
            .takeIf { it != 0 }
            ?: resources.getIdentifier(cleanName, "mipmap", packPackage)
        if (resId == 0) return null

        val drawable = runCatching {
            resources.getDrawable(resId, null)
        }.getOrNull() ?: return null

        val imageBitmap = drawableToImageBitmap(drawable, maxSizePx = 128)
        if (imageBitmap != null) {
            bitmapCache[cacheKey] = imageBitmap
        }
        return imageBitmap
    }

    private fun drawableToImageBitmap(drawable: Drawable, maxSizePx: Int): ImageBitmap? {
        return runCatching {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val bmp = drawable.bitmap
                val scaled = if (bmp.width > maxSizePx || bmp.height > maxSizePx) {
                    Bitmap.createScaledBitmap(bmp, maxSizePx, maxSizePx, true)
                } else {
                    bmp
                }
                return scaled.asImageBitmap()
            }
            val width = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
            val height = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}
