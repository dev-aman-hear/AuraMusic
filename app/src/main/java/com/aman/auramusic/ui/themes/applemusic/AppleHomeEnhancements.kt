// Adapted from Exhale Android (GPL-3.0): HomeAmbientArtwork, HomeFeedFilter, and chipFeedContent.
package com.aman.auramusic.ui.themes.applemusic

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aman.auramusic.online.model.OnlineSong
import com.aman.auramusic.online.network.piped.BrowseItemKind
import com.aman.auramusic.online.network.piped.BrowseSectionItem
import com.aman.auramusic.online.network.piped.BrowseShelf
import com.aman.auramusic.online.network.piped.CategoryBrowsePage

internal data class HomeMoodChip(
    val id: String,
    val label: String,
    val tint: Color
)

internal val ExhaleHomeMoodChips = listOf(
    HomeMoodChip("relax", "Relax", Color(0xFF206D89)),
    HomeMoodChip("energize", "Energize", Color(0xFFDE702C)),
    HomeMoodChip("workout", "Workout", Color(0xFF4657C0)),
    HomeMoodChip("focus", "Focus", Color(0xFF315470)),
    HomeMoodChip("commute", "Commute", Color(0xFF905839)),
    HomeMoodChip("party", "Party", Color(0xFFCB2950)),
    HomeMoodChip("chill", "Chill", Color(0xFF207A70)),
    HomeMoodChip("feel_good", "Feel Good", Color(0xFF9E5A16))
)

/**
 * Exhale's live blurred now-playing artwork behind Home: fades in smoothly, drifts with
 * parallax on scroll, and deepens its page-color scrim as the user reads down the feed.
 */
@Composable
internal fun BoxScope.ExhaleHomeAmbientArtwork(
    artworkUrl: String?,
    pageBackground: Color,
    scrolledPx: () -> Float
) {
    val active = !artworkUrl.isNullOrBlank()
    val shown by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(900),
        label = "exhale-home-ambient"
    )
    if (shown <= 0.01f && !active) return

    val dark = pageBackground.luminance() < 0.45f
    val scrimTop = if (dark) 0.30f else 0.56f
    val scrimFoot = if (dark) 0.72f else 0.88f

    Crossfade(
        targetState = artworkUrl,
        animationSpec = tween(700),
        modifier = Modifier
            .matchParentSize()
            .graphicsLayer {
                clip = true
                alpha = shown * (if (dark) 0.72f else 0.55f)
            },
        label = "exhale-ambient-art"
    ) { url ->
        if (!url.isNullOrBlank()) {
            AppleMusicArtworkFrame(
                artworkUrl = url,
                contentDescription = null,
                shape = androidx.compose.ui.graphics.RectangleShape,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.24f
                        scaleY = 1.24f
                        translationY = -(scrolledPx() * 0.125f).coerceIn(0f, 64.dp.toPx())
                    }
                    .blur(48.dp)
            )
        }
    }

    Box(
        Modifier
            .matchParentSize()
            .drawWithContent {
                val read = (scrolledPx() / (size.height * 0.55f)).coerceIn(0f, 1f)
                val top = scrimTop + (scrimFoot - scrimTop) * 0.6f * read
                val foot = scrimFoot + (0.94f - scrimFoot) * read
                drawRect(
                    Brush.verticalGradient(
                        0f to pageBackground.copy(alpha = top * shown + (1f - shown)),
                        0.48f to pageBackground.copy(alpha = ((top + foot) / 2f) * shown + (1f - shown)),
                        1f to pageBackground.copy(alpha = foot * shown + (1f - shown))
                    )
                )
            }
    )
}

/**
 * Exhale HomeChipBackdrop: tinted header wash when a mood filter chip is active.
 */
@Composable
internal fun BoxScope.ExhaleHomeChipBackdrop(
    chip: HomeMoodChip?,
    pageBackground: Color,
    scrolledPx: () -> Float
) {
    val target = chip?.tint ?: Color.Transparent
    val animatedTint by animateColorAsState(target, tween(420), label = "home-chip-tint")
    if (chip == null && animatedTint.alpha < 0.01f) return
    Box(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.55f)
            .graphicsLayer {
                val scrolled = scrolledPx()
                alpha = (1f - scrolled / (size.height.coerceAtLeast(1f))).coerceIn(0f, 1f)
                translationY = -scrolled * 0.35f
            }
            .background(
                Brush.verticalGradient(
                    0f to animatedTint.copy(alpha = 0.48f),
                    0.55f to animatedTint.copy(alpha = 0.16f),
                    1f to Color.Transparent
                )
            )
    )
}

/**
 * Exhale HomeFeedFilterRow: horizontal scrollable mood filter chips ("All" + mood pills).
 */
@Composable
internal fun ExhaleHomeMoodFilterRow(
    chips: List<HomeMoodChip>,
    selectedChip: HomeMoodChip?,
    onSelect: (HomeMoodChip?) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = AppleMusicDesign.background.luminance() < 0.5f
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "chip-all") {
            HomeFilterPill(
                label = "All",
                selected = selectedChip == null,
                dark = dark,
                tint = AppleMusicDesign.accent,
                onClick = { onSelect(null) }
            )
        }
        items(chips, key = { it.id }) { chip ->
            HomeFilterPill(
                label = chip.label,
                selected = selectedChip?.id == chip.id,
                dark = dark,
                tint = chip.tint,
                onClick = { onSelect(if (selectedChip?.id == chip.id) null else chip) }
            )
        }
    }
}

@Composable
private fun HomeFilterPill(
    label: String,
    selected: Boolean,
    dark: Boolean,
    tint: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val bg = when {
        selected -> if (dark) Color.White else tint
        dark -> Color.White.copy(alpha = 0.10f)
        else -> Color.Black.copy(alpha = 0.06f)
    }
    val ink = when {
        selected -> if (dark) Color.Black else Color.White
        else -> AppleMusicDesign.label
    }
    Box(
        modifier = Modifier
            .clip(shape)
            .background(bg)
            .exhaleSpecularRim(shape, strength = if (selected) 0.35f else if (dark) 0.28f else 0.16f, width = 0.65.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = ink,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * Fallback helper that groups flat search results into Exhale-style varied shelves
 * (Hero editorial carousel + Spotlight/Compact horizontal shelves) if a live
 * InnerTube category browse page returns empty.
 */
internal fun fallbackMoodShelves(label: String, songs: List<OnlineSong>): List<BrowseShelf> {
    val distinct = songs.distinctBy { it.id.ifBlank { "${it.title}|${it.artist}" } }
    if (distinct.isEmpty()) return emptyList()
    val toItem: (OnlineSong) -> BrowseSectionItem = { song ->
        BrowseSectionItem(
            id = song.id.ifBlank { song.title },
            title = song.title,
            subtitle = song.artist,
            artworkUrl = song.artworkUrl,
            kind = BrowseItemKind.SONG,
            song = song
        )
    }
    val hero = distinct.take(5).map(toItem)
    val rest = distinct.drop(5).map(toItem)
    val shelves = mutableListOf<BrowseShelf>()
    if (hero.isNotEmpty()) shelves += BrowseShelf("$label Spotlight", hero)
    if (rest.isNotEmpty()) {
        val mid = (rest.size + 1) / 2
        val firstRow = rest.take(mid)
        val secondRow = rest.drop(mid)
        if (firstRow.isNotEmpty()) shelves += BrowseShelf("$label Essentials", firstRow)
        if (secondRow.isNotEmpty()) shelves += BrowseShelf("More $label", secondRow)
    }
    return shelves
}

internal fun resolveChipShelves(
    label: String,
    page: CategoryBrowsePage?,
    fallbackSongs: List<OnlineSong>
): List<BrowseShelf> {
    val live = page?.shelves?.filter { it.items.isNotEmpty() }.orEmpty()
    return if (live.isNotEmpty()) live else fallbackMoodShelves(label, fallbackSongs)
}
