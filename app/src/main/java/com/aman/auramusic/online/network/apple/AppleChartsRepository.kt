// Adapted from Levyra DeepSound (GPL-3.0): AppleMusicEditorialRepository,
// AppleMusicCatalogPage, AppleMusicHomeShelves, and ChartsRepository.
package com.aman.auramusic.online.network.apple

import com.aman.auramusic.online.model.AudioSource
import com.aman.auramusic.online.model.OnlineSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

enum class AppleCatalogItemKind { Album, Playlist, Song, Artist, Video, Other }

enum class AppleCatalogShelfKind { Header, Hero, Songs, Grid, Videos, Footer, Other }

data class AppleCatalogItem(
    val id: String,
    val kind: AppleCatalogItemKind,
    val title: String,
    val subtitle: String,
    val heading: String = "",
    val description: String = "",
    val artworkTemplate: String = "",
    val coverArtworkTemplate: String = "",
    val backgroundColor: Int? = null,
    val url: String = "",
    val explicit: Boolean = false,
    val durationMs: Long = 0L,
    val album: String = ""
) {
    fun artworkUrl(size: Int): String = AppleCatalogArtwork.url(artworkTemplate, size, size)

    fun inheritAlbumHeader(header: AppleCatalogItem?): AppleCatalogItem {
        header ?: return this
        return copy(
            subtitle = subtitle.ifBlank { header.subtitle },
            artworkTemplate = artworkTemplate.ifBlank { header.artworkTemplate },
            album = album.ifBlank { header.title }
        )
    }
}

data class AppleCatalogShelf(
    val id: String,
    val title: String,
    val kind: AppleCatalogShelfKind,
    val items: List<AppleCatalogItem>,
    val rows: Int = 1,
    val roomId: String = ""
)

data class AppleCatalogPage(
    val storefront: String,
    val shelves: List<AppleCatalogShelf>,
    val fetchedAtMs: Long
) {
    fun shelf(predicate: (AppleCatalogShelf) -> Boolean): AppleCatalogShelf? = shelves.firstOrNull(predicate)
}

data class AppleDailyChart(
    val playlistId: String,
    val label: String,
    val global: Boolean,
    val storefrontHint: String = ""
)

data class AppleCityChart(
    val playlistId: String,
    val badge: String,
    val name: String,
    val storefront: String = ""
)

data class AppleChartPlaylist(
    val id: String,
    val title: String,
    val curator: String,
    val description: String,
    val artworkUrl: String,
    val tracks: List<OnlineSong>,
    val fetchedAtMs: Long
)

object AppleStorefronts {
    fun normalize(value: String?): String {
        val code = value.orEmpty().trim().lowercase(Locale.ROOT)
        return if (code.length == 2 && code.all { it in 'a'..'z' }) code else "us"
    }

    fun language(value: String?): String {
        val code = value.orEmpty().trim().lowercase(Locale.ROOT).substringBefore('_').substringBefore('-')
        return if (code.length in 2..3 && code.all { it in 'a'..'z' }) code else "en"
    }
}

internal object AppleCatalogArtwork {
    fun url(template: String, width: Int, height: Int): String {
        if (template.isBlank()) return ""
        if (!template.contains("{w}")) return template
        return template
            .replace("{w}", width.toString())
            .replace("{h}", height.toString())
            .replace("{c}", "cc")
            .replace("{f}", "jpg")
    }
}

internal object AppleCatalogIds {
    private val playlistId = Regex("^pl\\.[a-z0-9-]{8,64}$")

    fun playlist(value: String): String? = value.trim().lowercase(Locale.ROOT).takeIf(playlistId::matches)

    fun playlistIdFromUrl(url: String): String? =
        url.substringAfterLast('/').substringBefore('?').let(::playlist)

    fun isCatalogUrl(url: String): Boolean {
        val parsed = runCatching { URI(url) }.getOrNull() ?: return false
        return parsed.scheme == "https" && parsed.host == "music.apple.com" && parsed.port == -1 && parsed.userInfo == null
    }
}

internal object AppleChartHomeShelves {
    private val chartTitle = Regex("^(?:Top|Топ)[\\s-]*\\d+\\s*[:：]", RegexOption.IGNORE_CASE)

    fun chartParts(title: String): Pair<String, String>? {
        val match = chartTitle.find(title) ?: return null
        val badge = title.substring(0, match.range.last).trim()
        val name = title.substring(match.range.last + 1).trim()
        if (name.isBlank()) return null
        return badge to name
    }
}

internal object AppleDailyTop100 {
    const val GLOBAL_PLAYLIST_ID = "pl.d25f5d1181894928af76c85c967f8f31"
    private val leadingMarkets = listOf("us", "gb", "in")
    val countryCharts = mapOf(
        "it" to "pl.737e067787df485a8062e2c4927d94db",
        "us" to "pl.606afcbb70264d2eb2b51d8dbcfa6a12",
        "gb" to "pl.c2273b7e89b44121b3093f67228918e7",
        "es" to "pl.0d656d7feae64198bc5fb1b02786ed75",
        "fr" to "pl.6e8cfd81d51042648fa36c9df5236b8d",
        "de" to "pl.c10a2c113db14685a0b09fa5834d8e8b",
        "pt" to "pl.5437c1490ac74e9e9505fc7d1f201655",
        "br" to "pl.11ac7cc7d09741c5822e8c66e5c7edbb",
        "mx" to "pl.df3f10ca27b1479087de2cd3f9f6716b",
        "nl" to "pl.26fb1998d54a4b3192be548529a97f8e",
        "pl" to "pl.8c91cbb0ef4e48308dbbba4238135eaf",
        "ro" to "pl.0c6bea611ad54c79b854299bc515a5a6",
        "gr" to "pl.0f15f3a8ba014979b9fdd7a0ef906dca",
        "se" to "pl.5876877c387b4ffb8860ac3ea2c244c3",
        "dk" to "pl.d08496850bc840a4874e877177a69f9f",
        "cz" to "pl.e447d9ba54254130a76143bf6fdfa65c",
        "ua" to "pl.815f78effb3844909a8259d759ecbddb",
        "ru" to "pl.728bd30a9247487c80a483f4168a9dcd",
        "tr" to "pl.f3e0d6ef238542609572c18b0de1513b",
        "sa" to "pl.a5365fa3b6ec4a34994339ca100801ae",
        "cn" to "pl.fde851dc95ce4ffbb74028dfd254ced5",
        "jp" to "pl.043a2c9876114d95a4659988497567be",
        "kr" to "pl.d3d10c32fbc540b38e266367dc8cb00c",
        "in" to "pl.c0e98d2423e54c39b3df955c24df3cc5",
        "id" to "pl.2b7e089dc9ef4dd7a18429df9c6e26a3",
        "vn" to "pl.550110ec6feb4ae0aff364bcde6d1372",
        "th" to "pl.c509137d97214632a087129ece060a3d",
        "ph" to "pl.b9eb00f9d195440e8b0bdf19b8db7f34",
        "tw" to "pl.741ff34016704547853b953ec5181d83",
        "il" to "pl.0c9765e5330048af96c2336fa7bc3525",
        "hu" to "pl.cee165c3a51e466481bde5de75d6dee3",
        "bg" to "pl.040cf0b4c7e9467eb9eed2d33e7a29d6",
        "fi" to "pl.acea41a017664a8ebcd5aa1622aecc88",
        "no" to "pl.05a67957c3974729aac67c01247e55b6",
        "sk" to "pl.2e50996a5bf44ab78cbb5c34b1992701",
        "my" to "pl.a165defeeccb4b17a59bb5c85637b9b7",
        "ar" to "pl.7ae8594e422f44658e58212d876d9323",
        "ca" to "pl.79bac9045a2540e0b195e983df8ba569",
        "au" to "pl.18be1cf04dfd4ffb9b6b0453e8fae8f1"
    )
    private val knownCharts = countryCharts.values.toSet()
    private val idToCountry = countryCharts.entries.associate { (cc, id) -> id to cc }
    private val titlePrefix = Regex("""^\s*(?:le\s+)?(?:top|топ|トップ)\s*-?\s*100\s*[:：\-–]?\s*""", RegexOption.IGNORE_CASE)

    fun storefrontForPlaylist(playlistId: String): String? = idToCountry[playlistId]

    fun charts(page: AppleCatalogPage?, storefront: String): List<AppleDailyChart> {
        val all = page?.shelves.orEmpty().asSequence()
            .flatMap { shelf -> shelf.items.asSequence() }
            .filter { item -> item.kind == AppleCatalogItemKind.Playlist }
            .mapNotNull { item ->
                val id = AppleCatalogIds.playlist(item.id) ?: AppleCatalogIds.playlistIdFromUrl(item.url) ?: return@mapNotNull null
                val known = id == GLOBAL_PLAYLIST_ID || id in knownCharts
                if (!known && !item.title.contains("100")) return@mapNotNull null
                AppleDailyChart(id, label(item.title), id == GLOBAL_PLAYLIST_ID, idToCountry[id].orEmpty())
            }
            .distinctBy { it.playlistId }
            .toList()
        val countries = all.filterNot { it.global }
        val byId = countries.associateBy { it.playlistId }
        val local = countryCharts[AppleStorefronts.normalize(storefront)]?.let(byId::get) ?: countries.firstOrNull()
        val leading = leadingMarkets.mapNotNull { countryCharts[it]?.let(byId::get) }
        val (known, other) = countries.partition { it.playlistId in knownCharts }
        return (listOfNotNull(local, all.firstOrNull { it.global }) + leading + known + other).distinct()
    }

    fun defaults(storefront: String): List<AppleDailyChart> {
        val front = AppleStorefronts.normalize(storefront)
        val localEntry = countryCharts[front]?.let { id ->
            val name = Locale("", front.uppercase(Locale.ROOT)).getDisplayCountry(Locale.ENGLISH).ifBlank { front.uppercase(Locale.ROOT) }
            AppleDailyChart(id, name, false, front)
        }
        val fixed = listOf(
            AppleDailyChart(GLOBAL_PLAYLIST_ID, "Global", true, ""),
            AppleDailyChart(countryCharts.getValue("in"), "India", false, "in"),
            AppleDailyChart(countryCharts.getValue("us"), "USA", false, "us"),
            AppleDailyChart(countryCharts.getValue("gb"), "UK", false, "gb"),
            AppleDailyChart(countryCharts.getValue("jp"), "Japan", false, "jp"),
            AppleDailyChart(countryCharts.getValue("kr"), "South Korea", false, "kr"),
            AppleDailyChart(countryCharts.getValue("br"), "Brazil", false, "br"),
            AppleDailyChart(countryCharts.getValue("fr"), "France", false, "fr"),
            AppleDailyChart(countryCharts.getValue("de"), "Germany", false, "de")
        )
        return (listOfNotNull(localEntry) + fixed).distinctBy { it.playlistId }
    }

    fun label(title: String): String {
        val trimmed = title.trim()
        return trimmed.replaceFirst(titlePrefix, "").trim().ifEmpty { trimmed }
            .replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

    fun isCountryChart(playlistId: String): Boolean = playlistId == GLOBAL_PLAYLIST_ID || playlistId in knownCharts
}

internal object AppleCityCharts {
    const val FALLBACK_STOREFRONT = "us"
    const val MIN_LOCAL_CHARTS = 3
    private const val MAX_CHARTS = 30
    private const val COUNTRY_CHART_SIZE = "100"

    fun charts(page: AppleCatalogPage?): List<AppleCityChart> =
        page?.shelves.orEmpty().asSequence()
            .flatMap { shelf -> shelf.items.asSequence() }
            .filter { item -> item.kind == AppleCatalogItemKind.Playlist }
            .mapNotNull { item ->
                val id = AppleCatalogIds.playlist(item.id) ?: AppleCatalogIds.playlistIdFromUrl(item.url) ?: return@mapNotNull null
                val (badge, name) = AppleChartHomeShelves.chartParts(item.title) ?: return@mapNotNull null
                if (badge.filter(Char::isDigit) == COUNTRY_CHART_SIZE || AppleDailyTop100.isCountryChart(id)) return@mapNotNull null
                AppleCityChart(id, badge, name)
            }
            .distinctBy { it.playlistId }
            .take(MAX_CHARTS)
            .toList()

    inline fun withFallback(storefront: String, local: List<AppleCityChart>, global: () -> List<AppleCityChart>): List<AppleCityChart> {
        if (local.size >= MIN_LOCAL_CHARTS || storefront == FALLBACK_STOREFRONT) return local
        return (local + global().map { it.copy(storefront = FALLBACK_STOREFRONT) }).distinctBy { it.playlistId }
    }
}

internal object AppleCatalogPageParser {
    private val serverData = Regex("<script[^>]*id=\"serialized-server-data\"[^>]*>(.*?)</script>", RegexOption.DOT_MATCHES_ALL)
    private const val MAX_SHELVES = 40
    private const val MAX_ITEMS = 100

    fun parse(html: String, storefront: String, fetchedAtMs: Long): AppleCatalogPage? {
        val sections = sections(html) ?: return null
        val shelves = ArrayList<AppleCatalogShelf>()
        for (index in 0 until minOf(sections.length(), MAX_SHELVES)) {
            val section = sections.optJSONObject(index) ?: continue
            parseShelf(section)?.let(shelves::add)
        }
        if (shelves.isEmpty()) return null
        return AppleCatalogPage(storefront, shelves, fetchedAtMs)
    }

    internal fun sections(html: String): JSONArray? {
        val payload = serverData.find(html)?.groupValues?.get(1)?.let(::decodeEntities) ?: return null
        val root = runCatching { JSONObject(payload) }.getOrNull() ?: return null
        return pageNode(root)?.optJSONArray("sections")
    }

    private fun pageNode(root: JSONObject): JSONObject? {
        var node: Any? = root
        repeat(6) {
            when (val current = node) {
                is JSONObject -> {
                    if (current.has("sections")) return current
                    node = current.opt("data")
                }
                is JSONArray -> node = current.opt(0)
                else -> return null
            }
        }
        return null
    }

    private fun parseShelf(section: JSONObject): AppleCatalogShelf? {
        val itemKind = section.optString("itemKind")
        val kind = when (itemKind) {
            "containerDetailHeaderLockup", "headerComponentModel" -> AppleCatalogShelfKind.Header
            "flowcaseLockup" -> AppleCatalogShelfKind.Hero
            "trackLockup" -> AppleCatalogShelfKind.Songs
            "squareLockup", "bubbleLockup", "mixedContentTypeLockup" -> AppleCatalogShelfKind.Grid
            "verticalVideoLockup", "horizontalLockup" -> AppleCatalogShelfKind.Videos
            else -> return null
        }
        val title = sectionTitle(section)
        val items = section.optJSONArray("items") ?: return null
        val parsed = ArrayList<AppleCatalogItem>()
        for (index in 0 until minOf(items.length(), MAX_ITEMS)) {
            val item = items.optJSONObject(index) ?: continue
            parseItem(item)?.let(parsed::add)
        }
        val distinct = parsed.distinctBy { "${it.kind}:${it.id}" }
        if (distinct.isEmpty()) return null
        val rows = section.optJSONObject("presentation")?.optJSONObject("layout")?.optInt("numberOfRows", 1) ?: 1
        return AppleCatalogShelf(section.optString("id"), title, kind, distinct, rows.coerceIn(1, 4), sectionRoomId(section))
    }

    private fun sectionRoomId(section: JSONObject): String =
        section.optJSONObject("header")?.optJSONObject("item")?.optJSONObject("titleLink")
            ?.optJSONObject("segue")?.optJSONObject("destination")?.optJSONObject("intent")
            ?.optString("id").orEmpty().takeIf { id -> id.isNotEmpty() && id.all(Char::isDigit) }.orEmpty()

    private fun sectionTitle(section: JSONObject): String =
        section.optJSONObject("header")?.optJSONObject("item")?.let { header ->
            header.optJSONObject("titleLink")?.optString("title").orEmpty().ifBlank { header.optString("title") }
        }.orEmpty().trim()

    internal fun parseItem(item: JSONObject): AppleCatalogItem? {
        val title = item.optJSONArray("titleLinks")?.firstTitle().orEmpty().ifBlank { item.optString("title") }.trim()
        if (title.isBlank()) return null
        val descriptor = descriptorOf(item)
        val kind = kindOf(descriptor?.optString("kind"))
        val id = descriptor?.optJSONObject("identifiers")?.optString("storeAdamID").orEmpty()
            .ifBlank { item.optString("id") }
        val artwork = item.optJSONObject("artwork")?.optJSONObject("dictionary")
        val cover = item.optJSONObject("coverArtwork")?.optJSONObject("dictionary")
        return AppleCatalogItem(
            id = id,
            kind = kind,
            title = title,
            subtitle = subtitleOf(item),
            heading = item.optString("heading").trim(),
            description = item.optString("description").trim(),
            artworkTemplate = httpsUrl(artwork),
            coverArtworkTemplate = httpsUrl(cover),
            backgroundColor = (cover ?: artwork)?.optString("bgColor")?.let(::parseColor),
            url = descriptor?.optString("url").orEmpty().takeIf { it.startsWith("https://music.apple.com/") }.orEmpty(),
            explicit = item.optBoolean("showExplicitBadge", false),
            durationMs = item.optLong("duration", 0L).coerceAtLeast(0L),
            album = item.optJSONArray("tertiaryLinks")?.firstTitle().orEmpty().trim()
        )
    }

    private fun kindOf(value: String?): AppleCatalogItemKind = when (value) {
        "album" -> AppleCatalogItemKind.Album
        "playlist" -> AppleCatalogItemKind.Playlist
        "song" -> AppleCatalogItemKind.Song
        "artist" -> AppleCatalogItemKind.Artist
        "musicVideo", "uploadedVideo" -> AppleCatalogItemKind.Video
        else -> AppleCatalogItemKind.Other
    }

    private fun subtitleOf(item: JSONObject): String =
        item.optJSONArray("subtitleLinks")?.joinedTitles().orEmpty().ifBlank { item.optString("subtitle") }.trim()

    private fun httpsUrl(dictionary: JSONObject?): String =
        dictionary?.optString("url").orEmpty().takeIf { it.startsWith("https://") }.orEmpty()

    private fun descriptorOf(item: JSONObject): JSONObject? =
        item.optJSONObject("contentDescriptor")
            ?: item.optJSONObject("segue")?.optJSONObject("destination")?.optJSONObject("contentDescriptor")
            ?: item.optJSONArray("items")?.optJSONObject(0)?.optJSONObject("contentDescriptor")

    private fun JSONArray.firstTitle(): String? = optJSONObject(0)?.optString("title")

    private fun JSONArray.joinedTitles(): String = buildList {
        for (index in 0 until length()) {
            optJSONObject(index)?.optString("title")?.trim()?.takeIf(String::isNotBlank)?.let(::add)
        }
    }.joinToString(", ")

    private fun parseColor(value: String): Int? {
        val hex = value.trim().removePrefix("#")
        if (hex.length != 6) return null
        return hex.toLongOrNull(16)?.let { (0xFF000000 or it).toInt() }
    }

    private fun decodeEntities(value: String): String =
        if (value.trimStart().startsWith("{") || value.trimStart().startsWith("[")) value
        else value.replace("&quot;", "\"").replace("&#34;", "\"").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&#39;", "'").replace("&apos;", "'").replace("&amp;", "&")
}

internal object AppleChartFeedParser {
    private val appleArtworkSize = Regex("\\d+x\\d+bb")

    fun modern(body: String, limit: Int = 100): List<OnlineSong> {
        val results = runCatching {
            JSONObject(body).optJSONObject("feed")?.optJSONArray("results")
        }.getOrNull() ?: return emptyList()
        val tracks = ArrayList<OnlineSong>(minOf(results.length(), limit).coerceAtLeast(0))
        for (index in 0 until results.length()) {
            if (tracks.size >= limit) break
            val entry = results.optJSONObject(index) ?: continue
            val title = entry.optString("name").trim()
            if (title.isBlank()) continue
            tracks += buildChartSong(
                title = title,
                artist = entry.optString("artistName").trim(),
                album = entry.optString("collectionName").trim(),
                artwork = upgradeArtwork(entry.optString("artworkUrl100")),
                durationMs = 0L
            )
        }
        return tracks
    }

    fun classic(body: String, limit: Int = 100): List<OnlineSong> {
        val entries = runCatching {
            JSONObject(body).optJSONObject("feed")?.optJSONArray("entry")
        }.getOrNull() ?: return emptyList()
        val tracks = ArrayList<OnlineSong>(minOf(entries.length(), limit).coerceAtLeast(0))
        for (index in 0 until entries.length()) {
            if (tracks.size >= limit) break
            val entry = entries.optJSONObject(index) ?: continue
            val title = entry.optJSONObject("im:name")?.optString("label").orEmpty().trim()
            if (title.isBlank()) continue
            val images = entry.optJSONArray("im:image")
            val artwork = images?.optJSONObject((images.length() - 1).coerceAtLeast(0))?.optString("label").orEmpty()
            tracks += buildChartSong(
                title = title,
                artist = entry.optJSONObject("im:artist")?.optString("label").orEmpty().trim(),
                album = entry.optJSONObject("im:collection")?.optJSONObject("im:name")?.optString("label").orEmpty().trim(),
                artwork = upgradeArtwork(artwork),
                durationMs = 0L
            )
        }
        return tracks
    }

    fun upgradeArtwork(url: String): String =
        if (url.isBlank()) url else url.replace(appleArtworkSize, "600x600bb")

    fun buildChartSong(
        title: String,
        artist: String,
        album: String = "",
        artwork: String = "",
        durationMs: Long = 0L
    ): OnlineSong {
        val cleanTitle = title.trim()
        val cleanArtist = artist.trim().ifBlank { "Various Artists" }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$cleanTitle|$cleanArtist".lowercase(Locale.ROOT).toByteArray(StandardCharsets.UTF_8))
        val id = "chart-apple-" + digest.take(8).joinToString("") { "%02x".format(it) }
        return OnlineSong(
            id = id,
            title = cleanTitle,
            artist = cleanArtist,
            album = album.trim(),
            artworkUrl = artwork,
            durationSeconds = (durationMs / 1000L).coerceAtLeast(0L),
            source = AudioSource.YOUTUBE,
            format = "Apple Music Charts"
        )
    }
}

class AppleChartsRepository(
    baseClient: OkHttpClient = OkHttpClient(),
    private val cacheRoot: File? = null
) {
    private val httpClient: OkHttpClient = baseClient.newBuilder()
        .addNetworkInterceptor { chain ->
            if (!AppleCatalogIds.isCatalogUrl(chain.request().url.toString())) {
                throw java.io.IOException("Apple catalog redirect rejected")
            }
            chain.proceed(chain.request())
        }
        .build()

    private val feedClient: OkHttpClient = baseClient
    private val pages = ConcurrentHashMap<String, AppleCatalogPage>()
    private val playlists = ConcurrentHashMap<String, AppleChartPlaylist>()
    private val cacheDirectory: File? = cacheRoot?.let { File(it, CACHE_DIRECTORY) }

    suspend fun dailyTop100(storefront: String, language: String = "en"): List<AppleDailyChart> =
        withContext(Dispatchers.IO) {
            val front = AppleStorefronts.normalize(storefront)
            val lang = AppleStorefronts.language(language)
            val page = loadPage(DAILY_TOP_100_PATH, "dailytop100", front, lang)
            val parsed = AppleDailyTop100.charts(page, front)
            parsed.ifEmpty { AppleDailyTop100.defaults(front) }
        }

    suspend fun cityCharts(storefront: String, language: String = "en"): List<AppleCityChart> =
        withContext(Dispatchers.IO) {
            val front = AppleStorefronts.normalize(storefront)
            val lang = AppleStorefronts.language(language)
            val local = AppleCityCharts.charts(loadPage(NEW_PATH, "new", front, lang))
            AppleCityCharts.withFallback(front, local) {
                AppleCityCharts.charts(loadPage(NEW_PATH, "new", AppleCityCharts.FALLBACK_STOREFRONT, lang))
            }
        }

    suspend fun fetchChartPlaylist(
        storefront: String,
        playlistId: String,
        language: String = "en"
    ): AppleChartPlaylist? = withContext(Dispatchers.IO) {
        val id = playlistId.takeIf { it.matches(Regex("pl[.][A-Za-z0-9-]{1,100}")) } ?: return@withContext null
        val front = AppleStorefronts.normalize(storefront)
        val lang = AppleStorefronts.language(language)
        val key = "playlist:$front:$lang:$id"
        playlists[key]?.takeIf { System.currentTimeMillis() - it.fetchedAtMs < PLAYLIST_TTL_MS }?.let { return@withContext it }

        val html = fetchCatalogHtml("https://music.apple.com/$front/playlist/aura/$id?l=$lang")
        val now = System.currentTimeMillis()
        if (html != null) {
            val page = AppleCatalogPageParser.parse(html, front, now)
            val header = page?.shelf { it.kind == AppleCatalogShelfKind.Header }?.items?.firstOrNull()
            val tracks = page?.shelves
                .orEmpty()
                .filter { it.kind == AppleCatalogShelfKind.Songs }
                .flatMap { it.items }
                .mapNotNull { item ->
                    if (item.kind != AppleCatalogItemKind.Song) null
                    else AppleChartFeedParser.buildChartSong(
                        title = item.title,
                        artist = item.subtitle,
                        album = item.album,
                        artwork = item.artworkUrl(600),
                        durationMs = item.durationMs
                    )
                }
                .distinctBy { it.id }
            if (tracks.isNotEmpty()) {
                return@withContext AppleChartPlaylist(
                    id = id,
                    title = header?.title.orEmpty(),
                    curator = header?.subtitle.orEmpty().ifBlank { "Apple Music" },
                    description = header?.description.orEmpty(),
                    artworkUrl = header?.artworkUrl(600).orEmpty(),
                    tracks = tracks,
                    fetchedAtMs = now
                ).also { playlists[key] = it }
            }
        }

        // Fallback to Apple's public RSS top songs feed (adapted from Levyra ChartsRepository)
        val rssCountry = AppleDailyTop100.storefrontForPlaylist(id) ?: front
        val fallbackTracks = fetchAppleRssTopSongs(rssCountry, 100)
        if (fallbackTracks.isNotEmpty()) {
            return@withContext AppleChartPlaylist(
                id = id,
                title = "",
                curator = "Apple Music Charts",
                description = "",
                artworkUrl = fallbackTracks.firstOrNull()?.artworkUrl.orEmpty(),
                tracks = fallbackTracks,
                fetchedAtMs = now
            ).also { playlists[key] = it }
        }
        null
    }

    private fun fetchAppleRssTopSongs(country: String, limit: Int): List<OnlineSong> {
        val modern = fetchJson("https://rss.marketingtools.apple.com/api/v2/$country/music/most-played/$limit/songs.json")
            ?.let { AppleChartFeedParser.modern(it, limit) }
            .orEmpty()
        if (modern.isNotEmpty()) return modern
        return fetchJson("https://itunes.apple.com/$country/rss/topsongs/limit=$limit/json")
            ?.let { AppleChartFeedParser.classic(it, limit) }
            .orEmpty()
    }

    private fun loadPage(segment: String, cacheName: String, front: String, lang: String): AppleCatalogPage? {
        val key = "$cacheName-$front-$lang"
        val now = System.currentTimeMillis()
        pages[key]?.takeIf { now - it.fetchedAtMs < PAGE_TTL_MS }?.let { return it }
        val stored = readStored(key, front)
        if (stored != null && now - stored.fetchedAtMs < PAGE_TTL_MS) {
            pages[key] = stored
            return stored
        }
        val html = fetchCatalogHtml("https://music.apple.com/$front/$segment?l=$lang")
        val fresh = html?.let { AppleCatalogPageParser.parse(it, front, now) }
        if (fresh != null) {
            pages[key] = fresh
            persist(key, fresh)
            return fresh
        }
        return stored?.takeIf { now - it.fetchedAtMs < MAX_STALE_MS }
    }

    private fun fetchCatalogHtml(url: String): String? {
        if (!AppleCatalogIds.isCatalogUrl(url)) return null
        return try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "text/html")
                .header("Accept-Language", Locale.getDefault().toLanguageTag())
                .header("User-Agent", USER_AGENT)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful || !AppleCatalogIds.isCatalogUrl(resp.request.url.toString())) return@use null
                val source = resp.body?.source() ?: return@use null
                val buffer = okio.Buffer()
                var done = false
                while (!done && buffer.size < MAX_PAGE_BYTES) {
                    done = source.read(buffer, 64L * 1024L) == -1L
                }
                if (buffer.size >= MAX_PAGE_BYTES) null else buffer.readUtf8()
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchJson(url: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .build()
            feedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()?.takeIf { it.isNotBlank() }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            null
        }
    }

    private fun readStored(key: String, storefront: String): AppleCatalogPage? = runCatching {
        val dir = cacheDirectory ?: return null
        val file = File(dir, "$key.json")
        if (!file.isFile) return null
        val root = JSONObject(file.readText())
        val shelvesJson = root.optJSONArray("shelves") ?: return null
        val shelves = (0 until shelvesJson.length()).mapNotNull { i ->
            val s = shelvesJson.optJSONObject(i) ?: return@mapNotNull null
            val kind = runCatching { AppleCatalogShelfKind.valueOf(s.optString("kind")) }.getOrNull() ?: return@mapNotNull null
            val itemsJson = s.optJSONArray("items") ?: return@mapNotNull null
            val items = (0 until itemsJson.length()).mapNotNull { j ->
                val it = itemsJson.optJSONObject(j) ?: return@mapNotNull null
                val iKind = runCatching { AppleCatalogItemKind.valueOf(it.optString("kind")) }.getOrNull() ?: return@mapNotNull null
                val title = it.optString("title").takeIf(String::isNotBlank) ?: return@mapNotNull null
                AppleCatalogItem(
                    id = it.optString("id"),
                    kind = iKind,
                    title = title,
                    subtitle = it.optString("subtitle"),
                    artworkTemplate = it.optString("artwork"),
                    url = it.optString("url")
                )
            }
            if (items.isEmpty()) null else AppleCatalogShelf(s.optString("id"), s.optString("title"), kind, items)
        }
        if (shelves.isEmpty()) null else AppleCatalogPage(storefront, shelves, root.optLong("fetchedAtMs"))
    }.getOrNull()

    private fun persist(key: String, page: AppleCatalogPage) {
        val dir = cacheDirectory ?: return
        runCatching {
            dir.mkdirs()
            val root = JSONObject()
                .put("fetchedAtMs", page.fetchedAtMs)
                .put("shelves", JSONArray().apply {
                    page.shelves.forEach { shelf ->
                        put(JSONObject()
                            .put("id", shelf.id)
                            .put("title", shelf.title)
                            .put("kind", shelf.kind.name)
                            .put("items", JSONArray().apply {
                                shelf.items.forEach { item ->
                                    put(JSONObject()
                                        .put("id", item.id)
                                        .put("kind", item.kind.name)
                                        .put("title", item.title)
                                        .put("subtitle", item.subtitle)
                                        .put("artwork", item.artworkTemplate)
                                        .put("url", item.url))
                                }
                            }))
                    }
                })
            val target = File(dir, "$key.json")
            val tmp = File(dir, "$key.json.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(target)) {
                target.delete()
                tmp.renameTo(target)
            }
        }
    }

    companion object {
        private const val NEW_PATH = "new"
        private const val DAILY_TOP_100_PATH = "room/6504092645"
        private const val CACHE_DIRECTORY = "apple_charts"
        private const val PAGE_TTL_MS = 6L * 60L * 60L * 1000L
        private const val PLAYLIST_TTL_MS = 3L * 60L * 60L * 1000L
        private const val MAX_STALE_MS = 7L * 24L * 60L * 60L * 1000L
        private const val MAX_PAGE_BYTES = 6L * 1024L * 1024L
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
