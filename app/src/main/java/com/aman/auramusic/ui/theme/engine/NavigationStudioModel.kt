package com.aman.auramusic.ui.theme.engine

import org.json.JSONArray
import org.json.JSONObject

enum class AuraNavStyle(
    val storageId: String,
    val title: String,
    val description: String
) {
    AuraMusicGlass(
        storageId = "aura_music_glass",
        title = "Aura Music Glass",
        description = "Floating lens capsule with lifted refracting pill, specular bevel rim, and scroll collapse."
    ),
    LiquidCapsule(
        storageId = "liquid_capsule",
        title = "Glass Dock",
        description = "Refractive frosted glass capsule paired with a detached circular Search orb."
    ),
    LiquidGlass(
        storageId = "liquid_glass",
        title = "Liquid Glass",
        description = "Single unified frosted glass pill with AGSL rim refraction."
    ),
    YtMusic(
        storageId = "yt_music",
        title = "Classic Dock",
        description = "Clean flat docked navigation bar matched to the bottom edge."
    );

    val floating: Boolean
        get() = this == AuraMusicGlass ||
            this == LiquidGlass ||
            this == LiquidCapsule

    val separatesSearch: Boolean
        get() = this == AuraMusicGlass || this == LiquidCapsule

    companion object {
        private const val V1_FLOATING_GLASS_ID_HASH = -1713584606

        internal fun storedStyle(value: String?): AuraNavStyle? {
            if (value != null && value.length == 12 && value.endsWith("_glass") &&
                value.hashCode() == V1_FLOATING_GLASS_ID_HASH
            ) return AuraMusicGlass
            return entries.firstOrNull { it.storageId == value }
        }

        fun from(value: String?): AuraNavStyle = storedStyle(value) ?: LiquidCapsule

        val studioOrder: List<AuraNavStyle> = listOf(
            LiquidCapsule,
            LiquidGlass,
            YtMusic
        )
    }
}

enum class NavLabelMode(val storageId: String, val label: String) {
    Always("always", "Always"),
    ActiveOnly("active", "Active Only"),
    Expanding("expanding", "Expanding"),
    Never("never", "Never");

    companion object {
        fun from(value: String?): NavLabelMode? = when (value) {
            "always", "compact" -> Always
            "active" -> ActiveOnly
            "expanding" -> Expanding
            "never" -> Never
            else -> null
        }
    }
}

enum class NavIndicator(val storageId: String, val label: String) {
    Floating("floating", "Floating"),
    Pill("pill", "Pill"),
    Morph("morph", "Morph"),
    Circle("circle", "Circle"),
    Dot("dot", "Dot"),
    Line("line", "Line"),
    None("none", "None");

    val filled: Boolean
        get() = this == Pill || this == Morph || this == Circle || this == Floating

    val expandsAsPill: Boolean
        get() = this == Pill || this == Morph || this == Circle || this == Floating

    companion object {
        fun from(value: String?): NavIndicator? = entries.firstOrNull { it.storageId == value }
    }
}

enum class NavBackground(val storageId: String, val label: String) {
    Solid("solid", "Solid"),
    Gradient("gradient", "Gradient"),
    Translucent("translucent", "Translucent");

    companion object {
        fun from(value: String?): NavBackground? = entries.firstOrNull { it.storageId == value }
    }
}

enum class NavMotion(val storageId: String, val label: String) {
    Off("off", "Off"),
    Slow("slow", "Slow"),
    Fast("fast", "Fast");

    companion object {
        fun from(value: String?): NavMotion? = when (value) {
            "off" -> Off
            "slow", "expressive", "spring" -> Slow
            "fast", "standard", "minimal" -> Fast
            else -> null
        }
    }
}

enum class NavColorSource(val storageId: String, val label: String) {
    Theme("theme", "Theme"),
    Custom("custom", "Custom"),
    Artwork("artwork", "Artwork");

    companion object {
        fun from(value: String?): NavColorSource? = when (value) {
            "theme", "dynamic" -> Theme
            "custom" -> Custom
            "artwork" -> Artwork
            else -> null
        }
    }
}

enum class NavSurfaceTone(val storageId: String, val label: String) {
    Auto("auto", "Auto"),
    Light("light", "Light"),
    Dark("dark", "Dark");

    companion object {
        fun from(value: String?): NavSurfaceTone? = when (value) {
            "auto", "glass" -> Auto
            "light" -> Light
            "dark", "amoled" -> Dark
            else -> null
        }
    }
}

enum class NavIndicatorTone(val storageId: String, val label: String) {
    Tonal("tonal", "Tonal"),
    Vivid("vivid", "Vivid"),
    Neutral("neutral", "Neutral");

    companion object {
        fun from(value: String?): NavIndicatorTone? = entries.firstOrNull { it.storageId == value }
    }
}

enum class AuraNavDestination(val storageId: String, val defaultLabel: String) {
    HOME("home", "Home"),
    NEW("new", "New"),
    LIBRARY("library", "Library"),
    SEARCH("search", "Search");

    companion object {
        val defaultOrder: List<AuraNavDestination> = listOf(HOME, NEW, LIBRARY, SEARCH)
        val essential: Set<AuraNavDestination> = setOf(HOME, SEARCH)

        fun from(value: String?): AuraNavDestination? =
            entries.firstOrNull { it.storageId == value }
    }
}

data class NavStyleSpec(
    val height: IntRange,
    val corner: IntRange,
    val indicators: List<NavIndicator>,
    val backgrounds: List<NavBackground>,
    val defaults: NavTuning
)

data class NavTuning(
    val order: List<AuraNavDestination> = AuraNavDestination.defaultOrder,
    val hidden: Set<AuraNavDestination> = emptySet(),
    val labels: NavLabelMode = NavLabelMode.Always,
    val indicator: NavIndicator = NavIndicator.Pill,
    val background: NavBackground = NavBackground.Solid,
    val iconDp: Int = 23,
    val heightDp: Int = 66,
    val motion: NavMotion = NavMotion.Fast,
    val intensity: Int = 60,
    val colorSource: NavColorSource = NavColorSource.Theme,
    val accent: Int = DEFAULT_ACCENT,
    val surfaceTone: NavSurfaceTone = NavSurfaceTone.Auto,
    val indicatorTone: NavIndicatorTone = NavIndicatorTone.Tonal,
    val opacity: Int = 100,
    val inactiveAlpha: Int = 82,
    val cornerDp: Int = 28,
    val spacingDp: Int = 2,
    val paddingDp: Int = 5,
    val indicatorScale: Int = 100,
    val haptics: Boolean = true,
    // Aura Music Glass optical & behavior tuning
    val blurDp: Int = 9,
    val vibrancy: Int = 150,
    val lensHeight: Int = 60,
    val lensAmount: Int = 69,
    val rimOpacity: Int = 55,
    val puckOpacity: Int = 24,
    val depthEffect: Boolean = true,
    val chromaticAberration: Boolean = false,
    val liftedPill: Boolean = true,
    val separateSearchOrb: Boolean = false,
    val scrollCollapse: Boolean = false
) {
    fun visibleOrder(): List<AuraNavDestination> = order.filterNot { it in hidden }

    fun normalized(style: AuraNavStyle): NavTuning {
        val spec = NavigationStudioSettings.spec(style)
        val known = order.filter { it in AuraNavDestination.defaultOrder }.distinct()
        val merged = known + AuraNavDestination.defaultOrder.filterNot { it in known }
        return copy(
            order = merged,
            hidden = hidden.filter { it in AuraNavDestination.defaultOrder && it !in AuraNavDestination.essential }.toSet(),
            indicator = indicator.takeIf { it in spec.indicators } ?: spec.defaults.indicator,
            background = background.takeIf { it in spec.backgrounds } ?: spec.defaults.background,
            iconDp = iconDp.coerceIn(ICON_RANGE),
            heightDp = heightDp.coerceIn(spec.height),
            intensity = intensity.coerceIn(0, 100),
            accent = accent or OPAQUE,
            opacity = opacity.coerceIn(OPACITY_RANGE),
            inactiveAlpha = inactiveAlpha.coerceIn(INACTIVE_RANGE),
            cornerDp = cornerDp.coerceIn(spec.corner),
            spacingDp = if (style == AuraNavStyle.LiquidCapsule) spec.defaults.spacingDp else spacingDp.coerceIn(SPACING_RANGE),
            paddingDp = if (style == AuraNavStyle.LiquidCapsule) spec.defaults.paddingDp else paddingDp.coerceIn(PADDING_RANGE),
            indicatorScale = indicatorScale.coerceIn(INDICATOR_SCALE_RANGE),
            blurDp = blurDp.coerceIn(BLUR_RANGE),
            vibrancy = vibrancy.coerceIn(VIBRANCY_RANGE),
            lensHeight = lensHeight.coerceIn(0, 100),
            lensAmount = lensAmount.coerceIn(0, 100),
            rimOpacity = rimOpacity.coerceIn(0, 100),
            puckOpacity = puckOpacity.coerceIn(PUCK_OPACITY_RANGE),
            separateSearchOrb = if (style.floating) separateSearchOrb else false,
            scrollCollapse = if (style.floating) scrollCollapse else false
        )
    }

    fun moved(from: Int, to: Int): NavTuning {
        if (from !in order.indices || to !in order.indices || from == to) return this
        return copy(order = order.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun withVisibility(destination: AuraNavDestination, visible: Boolean): NavTuning = when {
        destination in AuraNavDestination.essential -> this
        visible -> copy(hidden = hidden - destination)
        else -> copy(hidden = hidden + destination)
    }

    internal fun toJson(): JSONObject = JSONObject().apply {
        put("order", JSONArray(order.map(AuraNavDestination::storageId)))
        put("hidden", JSONArray(hidden.map(AuraNavDestination::storageId)))
        put("labels", labels.storageId)
        put("indicator", indicator.storageId)
        put("background", background.storageId)
        put("icon", iconDp)
        put("height", heightDp)
        put("motion", motion.storageId)
        put("intensity", intensity)
        put("colors", colorSource.storageId)
        put("accent", accent)
        put("surface", surfaceTone.storageId)
        put("indicatorTone", indicatorTone.storageId)
        put("opacity", opacity)
        put("inactive", inactiveAlpha)
        put("corner", cornerDp)
        put("spacing", spacingDp)
        put("padding", paddingDp)
        put("indicatorScale", indicatorScale)
        put("haptics", haptics)
        put("blurDp", blurDp)
        put("vibrancy", vibrancy)
        put("lensHeight", lensHeight)
        put("lensAmount", lensAmount)
        put("rimOpacity", rimOpacity)
        put("puckOpacity", puckOpacity)
        put("depthEffect", depthEffect)
        put("chromaticAberration", chromaticAberration)
        put("liftedPill", liftedPill)
        put("separateSearchOrb", separateSearchOrb)
        put("scrollCollapse", scrollCollapse)
    }

    companion object {
        val ICON_RANGE = 20..30
        val OPACITY_RANGE = 50..100
        val INACTIVE_RANGE = 50..100
        val SPACING_RANGE = 0..16
        val PADDING_RANGE = 0..24
        val INDICATOR_SCALE_RANGE = 80..120
        val BLUR_RANGE = 0..24
        val VIBRANCY_RANGE = 0..200
        val PUCK_OPACITY_RANGE = 10..100
        const val DEFAULT_ACCENT = 0xFFFA2D48.toInt()
        private const val OPAQUE = 0xFF000000.toInt()

        internal fun fromJson(json: JSONObject, style: AuraNavStyle): NavTuning {
            val defaults = NavigationStudioSettings.spec(style).defaults
            fun JSONArray.destinations(): List<AuraNavDestination> =
                (0 until length()).mapNotNull { AuraNavDestination.from(optString(it)) }
            return NavTuning(
                order = json.optJSONArray("order")?.destinations() ?: defaults.order,
                hidden = json.optJSONArray("hidden")?.destinations()?.toSet() ?: defaults.hidden,
                labels = NavLabelMode.from(json.optString("labels")) ?: defaults.labels,
                indicator = NavIndicator.from(json.optString("indicator")) ?: defaults.indicator,
                background = NavBackground.from(json.optString("background")) ?: defaults.background,
                iconDp = json.optInt("icon", defaults.iconDp),
                heightDp = json.optInt("height", defaults.heightDp),
                motion = NavMotion.from(json.optString("motion")) ?: defaults.motion,
                intensity = json.optInt("intensity", defaults.intensity),
                colorSource = NavColorSource.from(json.optString("colors")) ?: defaults.colorSource,
                accent = json.optInt("accent", defaults.accent),
                surfaceTone = NavSurfaceTone.from(json.optString("surface")) ?: defaults.surfaceTone,
                indicatorTone = NavIndicatorTone.from(json.optString("indicatorTone")) ?: defaults.indicatorTone,
                opacity = json.optInt("opacity", defaults.opacity),
                inactiveAlpha = json.optInt("inactive", defaults.inactiveAlpha),
                cornerDp = json.optInt("corner", defaults.cornerDp),
                spacingDp = json.optInt("spacing", defaults.spacingDp),
                paddingDp = json.optInt("padding", defaults.paddingDp),
                indicatorScale = json.optInt("indicatorScale", defaults.indicatorScale),
                haptics = json.optBoolean("haptics", defaults.haptics),
                blurDp = json.optInt("blurDp", defaults.blurDp),
                vibrancy = json.optInt("vibrancy", defaults.vibrancy),
                lensHeight = json.optInt("lensHeight", defaults.lensHeight),
                lensAmount = json.optInt("lensAmount", defaults.lensAmount),
                rimOpacity = json.optInt("rimOpacity", defaults.rimOpacity),
                puckOpacity = json.optInt("puckOpacity", defaults.puckOpacity),
                depthEffect = json.optBoolean("depthEffect", defaults.depthEffect),
                chromaticAberration = json.optBoolean("chromaticAberration", defaults.chromaticAberration),
                liftedPill = json.optBoolean("liftedPill", defaults.liftedPill),
                separateSearchOrb = json.optBoolean("separateSearchOrb", defaults.separateSearchOrb),
                scrollCollapse = json.optBoolean("scrollCollapse", defaults.scrollCollapse)
            ).normalized(style)
        }
    }
}

data class NavigationStudioSettings(
    val style: AuraNavStyle = AuraNavStyle.LiquidCapsule,
    val tunings: Map<AuraNavStyle, NavTuning> = emptyMap()
) {
    fun tuningFor(target: AuraNavStyle): NavTuning =
        tunings[target]?.normalized(target) ?: spec(target).defaults

    fun activeTuning(): NavTuning = tuningFor(style)

    fun withStyle(target: AuraNavStyle): NavigationStudioSettings = copy(style = target)

    fun updateTuning(target: AuraNavStyle, transform: (NavTuning) -> NavTuning): NavigationStudioSettings {
        val next = transform(tuningFor(target)).normalized(target)
        return copy(
            tunings = if (next == spec(target).defaults) tunings - target else tunings + (target to next)
        )
    }

    fun resetStyle(target: AuraNavStyle): NavigationStudioSettings = copy(tunings = tunings - target)

    fun normalized(): NavigationStudioSettings = copy(
        tunings = tunings
            .mapValues { (target, tuning) -> tuning.normalized(target) }
            .filter { (target, tuning) -> tuning != spec(target).defaults }
    )

    fun toLegacyNavBarStyle(): NavBarStyle = when (style) {
        AuraNavStyle.AuraMusicGlass,
        AuraNavStyle.LiquidCapsule,
        AuraNavStyle.LiquidGlass -> NavBarStyle.LIQUID_CAPSULE
        AuraNavStyle.YtMusic -> NavBarStyle.DOCKED_CLASSIC
    }

    fun encode(): String = JSONObject().apply {
        put("version", STORAGE_VERSION)
        put("style", style.storageId)
        put("tunings", JSONObject().apply {
            normalized().tunings.forEach { (target, tuning) -> put(target.storageId, tuning.toJson()) }
        })
    }.toString()

    companion object {
        const val STORAGE_VERSION = 1

        private val auraMusicGlassSpec = NavStyleSpec(
            height = 58..78,
            corner = 26..40,
            indicators = listOf(NavIndicator.Floating, NavIndicator.Pill, NavIndicator.Dot, NavIndicator.Line, NavIndicator.None),
            backgrounds = listOf(NavBackground.Translucent),
            defaults = NavTuning(
                labels = NavLabelMode.Always,
                indicator = NavIndicator.Floating,
                background = NavBackground.Translucent,
                indicatorTone = NavIndicatorTone.Neutral,
                iconDp = 24,
                heightDp = 68,
                motion = NavMotion.Slow,
                intensity = 65,
                opacity = 58,
                cornerDp = 40,
                spacingDp = 0,
                paddingDp = 4,
                blurDp = 9,
                vibrancy = 180,
                lensHeight = 60,
                lensAmount = 69,
                rimOpacity = 58,
                puckOpacity = 26,
                depthEffect = true,
                chromaticAberration = false,
                liftedPill = true,
                separateSearchOrb = true,
                scrollCollapse = true
            )
        )

        private val liquidGlassSpec = NavStyleSpec(
            height = 56..76,
            corner = 20..40,
            indicators = listOf(NavIndicator.Floating, NavIndicator.Pill, NavIndicator.Dot, NavIndicator.Line),
            backgrounds = listOf(NavBackground.Translucent),
            defaults = NavTuning(
                labels = NavLabelMode.Expanding,
                indicator = NavIndicator.Floating,
                background = NavBackground.Translucent,
                iconDp = 23,
                heightDp = 64,
                motion = NavMotion.Slow,
                intensity = 55,
                opacity = 68,
                cornerDp = 40,
                spacingDp = 2,
                paddingDp = 6,
                blurDp = 12,
                vibrancy = 140,
                lensHeight = 52,
                lensAmount = 58,
                rimOpacity = 55,
                puckOpacity = 24,
                depthEffect = false,
                chromaticAberration = false,
                liftedPill = true,
                separateSearchOrb = false,
                scrollCollapse = false
            )
        )

        private val liquidCapsuleSpec = liquidGlassSpec.copy(
            height = 58..58,
            corner = 32..32,
            defaults = liquidGlassSpec.defaults.copy(
                labels = NavLabelMode.Always,
                indicator = NavIndicator.Floating,
                indicatorTone = NavIndicatorTone.Neutral,
                heightDp = 58,
                opacity = 60,
                cornerDp = 32,
                spacingDp = 1,
                paddingDp = 3,
                blurDp = 9,
                vibrancy = 155,
                lensHeight = 60,
                lensAmount = 65,
                rimOpacity = 62,
                puckOpacity = 22,
                depthEffect = true,
                liftedPill = true,
                separateSearchOrb = true,
                scrollCollapse = true
            )
        )

        private val ytMusicSpec = NavStyleSpec(
            height = 56..72,
            corner = 0..0,
            indicators = listOf(NavIndicator.None, NavIndicator.Line, NavIndicator.Dot),
            backgrounds = listOf(NavBackground.Solid),
            defaults = NavTuning(
                labels = NavLabelMode.Always,
                indicator = NavIndicator.None,
                background = NavBackground.Solid,
                iconDp = 23,
                heightDp = 60,
                motion = NavMotion.Fast,
                intensity = 0,
                colorSource = NavColorSource.Custom,
                accent = 0xFFFFFFFF.toInt(),
                surfaceTone = NavSurfaceTone.Dark,
                cornerDp = 0,
                spacingDp = 0,
                paddingDp = 0,
                liftedPill = false,
                separateSearchOrb = false,
                scrollCollapse = false
            )
        )

        fun spec(style: AuraNavStyle): NavStyleSpec = when (style) {
            AuraNavStyle.AuraMusicGlass -> auraMusicGlassSpec
            AuraNavStyle.LiquidCapsule -> liquidCapsuleSpec
            AuraNavStyle.LiquidGlass -> liquidGlassSpec
            AuraNavStyle.YtMusic -> ytMusicSpec
        }

        fun fromLegacyStyle(navBarStyle: NavBarStyle): NavigationStudioSettings = when (navBarStyle) {
            NavBarStyle.LIQUID_CAPSULE -> NavigationStudioSettings(style = AuraNavStyle.LiquidCapsule)
            NavBarStyle.DOCKED_CLASSIC -> NavigationStudioSettings(style = AuraNavStyle.YtMusic)
        }

        fun decode(raw: String?): NavigationStudioSettings {
            if (raw.isNullOrBlank()) return NavigationStudioSettings()
            return runCatching {
                val json = JSONObject(raw)
                val tuningsJson = json.optJSONObject("tunings")
                val tunings = buildMap {
                    tuningsJson?.keys()?.forEach { key ->
                        val target = AuraNavStyle.storedStyle(key) ?: return@forEach
                        val tuning = tuningsJson.optJSONObject(key) ?: return@forEach
                        put(target, NavTuning.fromJson(tuning, target))
                    }
                }
                NavigationStudioSettings(
                    style = AuraNavStyle.from(json.optString("style")),
                    tunings = tunings
                ).normalized()
            }.getOrDefault(NavigationStudioSettings())
        }
    }
}
