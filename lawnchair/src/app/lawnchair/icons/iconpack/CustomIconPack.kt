package app.lawnchair.icons.iconpack

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.graphics.drawable.Drawable
import android.util.Xml
import app.lawnchair.icons.ClockMetadata
import app.lawnchair.icons.ExtendedBitmapDrawable
import app.lawnchair.icons.picker.IconEntry
import app.lawnchair.icons.picker.IconPickerCategory
import app.lawnchair.icons.picker.IconPickerItem
import app.lawnchair.icons.picker.IconType
import com.android.launcher3.R
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory

class CustomIconPack(context: Context, packPackageName: String) : IconPack(context, packPackageName) {

    private val packResources = context.packageManager.getResourcesForApplication(packPackageName)
    private val componentMap = mutableMapOf<ComponentName, IconEntry>()
    private val packageMap = mutableMapOf<String, IconEntry>()
    private val calendarMap = mutableMapOf<ComponentName, IconEntry>()
    private val clockMap = mutableMapOf<ComponentName, IconEntry>()
    private val clockMetas = mutableMapOf<IconEntry, ClockMetadata>()
    private val idCache = mutableMapOf<String, Int>()
    private val normalizedCache = mutableMapOf<ComponentName, IconEntry?>()

    override val label = context.packageManager.let { pm ->
        pm.getApplicationInfo(packPackageName, 0).loadLabel(pm).toString()
    }

    init {
        startLoad()
    }

    override fun getIcon(componentName: ComponentName): IconEntry? {
        componentMap[componentName]?.let { return it }
        packageMap[componentName.packageName]?.let { return it }
        return normalizedCache.getOrPut(componentName) {
            resolveNormalizedIcon(componentName)
        }
    }

    override fun getCalendar(componentName: ComponentName) = calendarMap[componentName]
    override fun getClock(entry: IconEntry) = clockMetas[entry]

    override fun getCalendars(): MutableSet<ComponentName> = calendarMap.keys
    override fun getClocks(): MutableSet<ComponentName> = clockMap.keys

    override fun getIcon(iconEntry: IconEntry, iconDpi: Int): Drawable? {
        val id = getDrawableId(iconEntry.name)
        if (id == 0) return null
        return try {
            ExtendedBitmapDrawable.wrap(
                packResources,
                packResources.getDrawableForDensity(id, iconDpi, null),
                true,
            )
        } catch (_: Resources.NotFoundException) {
            null
        }
    }

    fun createFromExternalPicker(icon: Intent.ShortcutIconResource): IconPickerItem? {
        @SuppressLint("DiscouragedApi")
        val id = packResources.getIdentifier(icon.resourceName, null, null)
        if (id == 0) return null
        val simpleName = packResources.getResourceEntryName(id)
        return IconPickerItem(packPackageName, simpleName, simpleName, IconType.Normal)
    }

    override fun loadInternal() {
        val xmlCandidates = listOf("appfilter", "icon_config", "theme_resources", "icons")
        for (xmlName in xmlCandidates) {
            val parser = getXml(xmlName) ?: continue
            parseIconPackXml(parser)
        }
        componentMap.forEach { (componentName, iconEntry) ->
            if (clockMetas.containsKey(iconEntry)) {
                clockMap[componentName] = iconEntry
            }
        }
    }

    private fun parseIconPackXml(parseXml: XmlPullParser) {
        val compStart = "ComponentInfo{"
        val compStartLength = compStart.length
        val compEnd = "}"
        val compEndLength = compEnd.length
        try {
            while (parseXml.next() != XmlPullParser.END_DOCUMENT) {
                if (parseXml.eventType != XmlPullParser.START_TAG) continue
                val name = parseXml.name
                val isCalendar = name == "calendar"
                when (name) {
                    "item", "calendar" -> {
                        var componentName: String? = parseXml["component"]
                        val pkgAttr: String? = parseXml["package"]
                        val rawDrawable = parseXml[if (isCalendar) "prefix" else "drawable"]
                        val drawableName = cleanDrawableName(rawDrawable)
                        if (drawableName != null) {
                            if (componentName != null) {
                                if (componentName.startsWith(compStart) && componentName.endsWith(compEnd)) {
                                    componentName = componentName.substring(
                                        compStartLength,
                                        componentName.length - compEndLength,
                                    )
                                } else if (componentName.startsWith("PackageInfo{") && componentName.endsWith(compEnd)) {
                                    val extractedPkg = componentName.substring(
                                        "PackageInfo{".length,
                                        componentName.length - compEndLength,
                                    )
                                    if (!isCalendar && extractedPkg.isNotBlank()) {
                                        packageMap.putIfAbsent(
                                            extractedPkg,
                                            IconEntry(packPackageName, drawableName, IconType.Normal),
                                        )
                                    }
                                    continue
                                }
                                val parsed = ComponentName.unflattenFromString(componentName)
                                if (parsed != null) {
                                    if (isCalendar) {
                                        calendarMap.putIfAbsent(
                                            parsed,
                                            IconEntry(packPackageName, drawableName, IconType.Calendar),
                                        )
                                    } else {
                                        componentMap.putIfAbsent(
                                            parsed,
                                            IconEntry(packPackageName, drawableName, IconType.Normal),
                                        )
                                    }
                                } else if (!isCalendar && componentName.isNotBlank()) {
                                    packageMap.putIfAbsent(
                                        componentName,
                                        IconEntry(packPackageName, drawableName, IconType.Normal),
                                    )
                                }
                            } else if (!isCalendar && !pkgAttr.isNullOrBlank()) {
                                packageMap.putIfAbsent(
                                    pkgAttr,
                                    IconEntry(packPackageName, drawableName, IconType.Normal),
                                )
                            }
                        }
                    }
                    "AppIcon" -> {
                        val compOrPkg = parseXml["name"]
                        val drawableName = cleanDrawableName(parseXml["image"] ?: parseXml["drawable"])
                        if (!compOrPkg.isNullOrBlank() && drawableName != null) {
                            val parsed = ComponentName.unflattenFromString(compOrPkg)
                            if (parsed != null) {
                                componentMap.putIfAbsent(
                                    parsed,
                                    IconEntry(packPackageName, drawableName, IconType.Normal),
                                )
                            } else {
                                packageMap.putIfAbsent(
                                    compOrPkg,
                                    IconEntry(packPackageName, drawableName, IconType.Normal),
                                )
                            }
                        }
                    }
                    "drawable" -> {
                        val target = parseXml["name"]
                        val text = try {
                            parseXml.nextText()
                        } catch (_: Exception) {
                            null
                        }
                        val drawableName = cleanDrawableName(text)
                        if (!target.isNullOrBlank() && drawableName != null) {
                            val parsed = ComponentName.unflattenFromString(target)
                            if (parsed != null) {
                                componentMap.putIfAbsent(
                                    parsed,
                                    IconEntry(packPackageName, drawableName, IconType.Normal),
                                )
                            } else {
                                packageMap.putIfAbsent(
                                    target,
                                    IconEntry(packPackageName, drawableName, IconType.Normal),
                                )
                            }
                        }
                    }
                    "dynamic-clock" -> {
                        val drawableName = cleanDrawableName(parseXml["drawable"])
                        if (drawableName != null && parseXml is XmlResourceParser) {
                            clockMetas[IconEntry(packPackageName, drawableName, IconType.Normal)] = ClockMetadata(
                                parseXml.getAttributeIntValue(null, "hourLayerIndex", -1),
                                parseXml.getAttributeIntValue(null, "minuteLayerIndex", -1),
                                parseXml.getAttributeIntValue(null, "secondLayerIndex", -1),
                                parseXml.getAttributeIntValue(null, "defaultHour", 0),
                                parseXml.getAttributeIntValue(null, "defaultMinute", 0),
                                parseXml.getAttributeIntValue(null, "defaultSecond", 0),
                            )
                        }
                    }
                }
            }
        } catch (_: PackageManager.NameNotFoundException) {
        } catch (_: XmlPullParserException) {
        } catch (_: IOException) {
        } catch (_: IllegalStateException) {
        } finally {
            if (parseXml is XmlResourceParser) {
                try {
                    parseXml.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun resolveNormalizedIcon(componentName: ComponentName): IconEntry? {
        val pkg = componentName.packageName
        val cls = componentName.className
        val candidates = listOf(
            "${pkg}__$cls",
            "${pkg}_$cls",
            pkg,
        ).map { raw ->
            raw.lowercase(Locale.ROOT)
                .replace('.', '_')
                .replace('/', '_')
                .replace('$', '_')
        }
        for (candidate in candidates) {
            if (getDrawableId(candidate) != 0) {
                return IconEntry(packPackageName, candidate, IconType.Normal)
            }
        }
        return null
    }

    private fun cleanDrawableName(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
            .removePrefix("@drawable/")
            .removePrefix("@mipmap/")
            .removeSuffix(".png")
            .removeSuffix(".webp")
            .removeSuffix(".xml")
        return trimmed.ifBlank { null }
    }

    override fun getAllIcons(): Flow<List<IconPickerCategory>> = flow {
        load()
        val result = mutableListOf<IconPickerCategory>()
        var currentTitle: String? = null
        val currentItems = mutableListOf<IconPickerItem>()
        suspend fun endCategory() {
            if (currentItems.isEmpty()) return
            val title = currentTitle ?: context.getString(R.string.icon_picker_default_category)
            result.add(IconPickerCategory(title, ArrayList(currentItems)))
            currentTitle = null
            currentItems.clear()
            emit(ArrayList(result))
        }
        val parser = getXml("drawable")
        while (parser != null && parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "category" -> {
                    val title = parser["title"] ?: continue
                    endCategory()
                    currentTitle = title
                }
                "item" -> {
                    val drawableName = cleanDrawableName(parser["drawable"]) ?: continue
                    val resId = getDrawableId(drawableName)
                    if (resId != 0) {
                        val item = IconPickerItem(packPackageName, drawableName, drawableName, IconType.Normal)
                        currentItems.add(item)
                    }
                }
            }
        }
        endCategory()
    }.flowOn(Dispatchers.IO)

    @SuppressLint("DiscouragedApi")
    private fun getDrawableId(name: String) = idCache.getOrPut(name) {
        val drawableId = packResources.getIdentifier(name, "drawable", packPackageName)
        if (drawableId != 0) {
            drawableId
        } else {
            packResources.getIdentifier(name, "mipmap", packPackageName)
        }
    }

    private fun getXml(name: String): XmlPullParser? {
        val res: Resources
        try {
            res = context.packageManager.getResourcesForApplication(packPackageName)
            @SuppressLint("DiscouragedApi")
            val resourceId = res.getIdentifier(name, "xml", packPackageName)
            return if (0 != resourceId) {
                context.packageManager.getXml(packPackageName, resourceId, null)
            } else {
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(res.assets.open("$name.xml"), Xml.Encoding.UTF_8.toString())
                parser
            }
        } catch (_: PackageManager.NameNotFoundException) {
        } catch (_: IOException) {
        } catch (_: XmlPullParserException) {
        }
        return null
    }
}

private operator fun XmlPullParser.get(key: String): String? = this.getAttributeValue(null, key)
