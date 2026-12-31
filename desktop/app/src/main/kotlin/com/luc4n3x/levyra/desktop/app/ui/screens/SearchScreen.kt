package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.luc4n3x.levyra.desktop.app.ui.components.listEntrance
import com.luc4n3x.levyra.desktop.app.ui.components.ShelfRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.state.SearchUiState
import com.luc4n3x.levyra.desktop.app.ui.components.CollectionCard
import com.luc4n3x.levyra.desktop.app.ui.components.EmptyState
import com.luc4n3x.levyra.desktop.app.ui.components.ErrorBanner
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraChip
import com.luc4n3x.levyra.desktop.app.ui.components.LoadingRow
import com.luc4n3x.levyra.desktop.app.ui.components.TrackActions
import com.luc4n3x.levyra.desktop.app.ui.components.TrackRow
import com.luc4n3x.levyra.desktop.app.ui.components.tracksTextInputFocus
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.desktop.app.ui.theme.LocalAccentColor
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.SearchFilter
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.domain.southAsianMusic
import com.luc4n3x.levyra.ui.i18n.searchBrowseCopy
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.BoxWithConstraints

@Composable
internal fun SearchScreen(
    state: SearchUiState,
    recentSearches: List<String>,
    contentCountry: String,
    actions: TrackActions,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onLoadMore: () -> Unit,
    onOpenCollection: (CollectionRef) -> Unit,
    onClearRecent: () -> Unit,
    localResults: List<Track>,
    artistPortraits: Map<String, String>,
    onRequestPortraits: (List<String>) -> Unit,
    onOpenArtist: (String) -> Unit,
    artistListeners: Map<String, Long>,
    onRequestListeners: (List<String>) -> Unit,
    moodTiles: List<BrowseTile>,
    onRequestMoodArtwork: (String) -> Unit,
    onOpenMoodTile: (BrowseTile) -> Unit,
    modifier: Modifier = Modifier
) {
    val resultsListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val strings = LocalStrings.current
    val accent = LocalAccentColor.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        SearchField(
            query = state.query,
            onQueryChange = onQueryChange,
            onSubmit = onSubmit
        )

        if (state.suggestions.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 10.dp
            ) {
                Column {
                    state.suggestions.forEach { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSubmit(suggestion) }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                        ) {
                            Icon(
                                imageVector = LevyraIcons.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        ShelfRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 8.dp)
        ) {
            items(SearchFilter.entries) { filter ->
                LevyraChip(
                    label = filterLabel(filter),
                    selected = filter == state.filter,
                    onClick = { onFilterChange(filter) }
                )
            }
        }

        if (localResults.isNotEmpty()) {
            LocalSearchResults(
                tracks = localResults,
                actions = actions,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        if (state.error.isNotBlank()) {
            ErrorBanner(
                message = if (state.refused) strings.searchRefused else state.error,
                actionLabel = strings.retry,
                onAction = { onSubmit(state.submittedQuery) },
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }

        when {
            state.loading -> LoadingRow(label = strings.loading)

            state.submittedQuery.isBlank() -> SearchLanding(
                country = contentCountry,
                recentSearches = recentSearches,
                artistPortraits = artistPortraits,
                onRequestPortraits = onRequestPortraits,
                onOpenArtist = onOpenArtist,
                artistListeners = artistListeners,
                onRequestListeners = onRequestListeners,
                moodTiles = moodTiles,
                onRequestMoodArtwork = onRequestMoodArtwork,
                onOpenMoodTile = onOpenMoodTile,
                onSelect = onSubmit,
                onClearRecent = onClearRecent,
                modifier = Modifier.weight(1f)
            )

            !state.hasResults -> EmptyState(
                icon = LevyraIcons.Search,
                title = strings.searchNoResults,
                modifier = Modifier.weight(1f)
            )

            state.page.tracks.isNotEmpty() -> LazyColumn(
                state = resultsListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                with(listEntrance(this, resultsListState)) {
                itemsIndexed(state.page.tracks, key = { _, track -> track.id }) { index, track ->
                    TrackRow(
                        track = track,
                        isCurrent = track.id == actions.currentTrackId,
                        isFavorite = actions.isFavorite(track),
                        onPlay = { actions.onPlay(state.page.tracks, index) },
                        onPlayNext = { actions.onPlayNext(track) },
                        onEnqueue = { actions.onEnqueue(track) },
                        onToggleFavorite = { actions.onToggleFavorite(track) },
                        onAddToPlaylist = { actions.onAddToPlaylist(track) }
                    )
                }
                if (state.canLoadMore) {
                    item {
                        TextButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                            Text(strings.loadMore)
                        }
                    }
                }
                if (state.loadingMore) {
                    item { LoadingRow(label = strings.loading) }
                }
                }
            }

            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 168.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.page.collections, key = { it.id }) { ref ->
                    CollectionCard(ref = ref, onClick = { onOpenCollection(ref) })
                }
                if (state.canLoadMore) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        TextButton(onClick = onLoadMore, modifier = Modifier.fillMaxWidth()) {
                            Text(strings.loadMore)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: (String) -> Unit
) {
    val strings = LocalStrings.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(strings.searchPlaceholder) },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = LevyraIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = LevyraIcons.Close,
                                contentDescription = strings.close,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit(query) }),
                modifier = Modifier.weight(1f).focusRequester(focus).tracksTextInputFocus()
            )
            Button(
                onClick = { onSubmit(query) },
                enabled = query.isNotBlank(),
                modifier = Modifier.height(48.dp)
            ) {
                Text(strings.searchAction)
            }
        }
    }
}

@Composable
private fun SearchLanding(
    country: String,
    recentSearches: List<String>,
    artistPortraits: Map<String, String>,
    onRequestPortraits: (List<String>) -> Unit,
    onOpenArtist: (String) -> Unit,
    artistListeners: Map<String, Long>,
    onRequestListeners: (List<String>) -> Unit,
    moodTiles: List<BrowseTile>,
    onRequestMoodArtwork: (String) -> Unit,
    onOpenMoodTile: (BrowseTile) -> Unit,
    onSelect: (String) -> Unit,
    onClearRecent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val regionalMusic = southAsianMusic[strings.languageCode]?.takeIf { it.country.equals(country, ignoreCase = true) }
        ?: southAsianMusic.getValue("ur").takeIf { it.country.equals(country, ignoreCase = true) }
    val artists = regionalMusic?.artists ?: discoveryForCountry(country).artists
    LaunchedEffect(artists) {
        onRequestPortraits(artists)
        onRequestListeners(artists)
    }
    val shared = remember(strings.languageCode) { SharedStrings.forCode(strings.languageCode) }
    val browseTitle = remember(strings.languageCode) { searchBrowseCopy(strings.languageCode).browseTitle }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columns = moodBrowseColumns(maxWidth)
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(top = 18.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (recentSearches.isNotEmpty()) {
                item(key = "recent") {
                    RecentSearches(
                        recentSearches = recentSearches,
                        onSelect = onSelect,
                        onClear = onClearRecent
                    )
                }
            }
            item(key = "artists") {
                Column(Modifier.padding(top = 10.dp)) {
                    SearchSectionTitle(strings.searchPopularArtists)
                    ShelfRow(
                        modifier = Modifier.padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 20.dp)
                    ) {
                        items(artists, key = { "artist-$it" }) { artist ->
                            ArtistBubble(
                                name = artist,
                                portraitUrl = artistPortraits[artist.lowercase()].orEmpty(),
                                onClick = { onOpenArtist(artist) },
                                subtitle = artistListeners[artist.lowercase()]?.let { "${formatViewCount(it, strings.languageCode)} ${shared.monthlyListeners}" }
                            )
                        }
                    }
                }
            }
            if (moodTiles.isNotEmpty()) {
                item(key = "browse-title") {
                    Box(Modifier.padding(top = 14.dp, bottom = 2.dp)) { SearchSectionTitle(browseTitle) }
                }
                moodBrowseRows(moodTiles, columns, "search-browse", onRequestMoodArtwork, onOpenMoodTile)
            }
        }
    }
}

@Composable
private fun SearchSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun RecentSearches(
    recentSearches: List<String>,
    onSelect: (String) -> Unit,
    onClear: () -> Unit
) {
    val strings = LocalStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchSectionTitle(strings.recentSearches)
            TextButton(onClick = onClear) {
                Text(strings.clearRecentSearches)
            }
        }
        recentSearches.forEach { entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { onSelect(entry) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                Icon(
                    imageVector = LevyraIcons.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(text = entry, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun filterLabel(filter: SearchFilter): String {
    val strings = LocalStrings.current
    return when (filter) {
        SearchFilter.SONGS -> strings.filterSongs
        SearchFilter.VIDEOS -> strings.filterVideos
        SearchFilter.ALBUMS -> strings.filterAlbums
        SearchFilter.PLAYLISTS -> strings.filterPlaylists
        SearchFilter.ARTISTS -> strings.filterArtists
    }
}

private data class SearchDiscovery(
    val quick: List<String>,
    val artists: List<String>,
    val countryKeyword: String
)

private fun discoveryForCountry(country: String): SearchDiscovery = when (country.trim().uppercase()) {
    "IT" -> SearchDiscovery(
        quick = listOf("Sfera Ebbasta", "Lazza", "Geolier", "Marracash", "top hits Italia", "rap italiano", "night drive", "gym bass"),
        artists = listOf("Sfera Ebbasta", "Lazza", "Geolier", "Marracash", "Annalisa", "Ultimo", "Tedua", "Ghali"),
        countryKeyword = "Italia"
    )
    "ES" -> SearchDiscovery(
        quick = listOf("Bad Bunny", "Rosalía", "Quevedo", "Aitana", "éxitos España", "reggaeton latino", "conducir de noche", "gym bass"),
        artists = listOf("Bad Bunny", "Rosalía", "Quevedo", "Aitana", "Feid", "Karol G", "Rauw Alejandro", "Bizarrap"),
        countryKeyword = "España"
    )
    "FR" -> SearchDiscovery(
        quick = listOf("Gazo", "Aya Nakamura", "Damso", "Ninho", "top hits France", "rap français", "conduite de nuit", "gym bass"),
        artists = listOf("Gazo", "Aya Nakamura", "Damso", "Ninho", "Tiakola", "SDM", "SCH", "Jul"),
        countryKeyword = "France"
    )
    "DE" -> SearchDiscovery(
        quick = listOf("Apache 207", "RAF Camora", "Luciano", "Ayliva", "top hits Deutschland", "deutschrap", "night drive", "gym bass"),
        artists = listOf("Apache 207", "RAF Camora", "Luciano", "Ayliva", "Ufo361", "Shirin David", "Kontra K", "Nina Chuba"),
        countryKeyword = "Deutschland"
    )
    "BR", "PT" -> SearchDiscovery(
        quick = listOf("Anitta", "Matuê", "Luísa Sonza", "Veigh", "top hits Brasil", "funk brasileiro", "dirigir à noite", "gym bass"),
        artists = listOf("Anitta", "Matuê", "Luísa Sonza", "Veigh", "Luan Santana", "MC Ryan SP", "WIU", "Marília Mendonça"),
        countryKeyword = "Brasil"
    )
    "NL" -> SearchDiscovery(
        quick = listOf("Frenna", "Suzan & Freek", "Antoon", "Boef", "Nederlandse hits", "nederlandse rap", "night drive", "gym bass"),
        artists = listOf("Frenna", "Suzan & Freek", "Antoon", "Boef", "Roxy Dekker", "Maan", "Ronnie Flex", "S10"),
        countryKeyword = "Nederland"
    )
    "PL" -> SearchDiscovery(
        quick = listOf("sanah", "Taco Hemingway", "Dawid Podsiadło", "Quebonafide", "polskie hity", "polski rap", "night drive", "gym bass"),
        artists = listOf("sanah", "Taco Hemingway", "Dawid Podsiadło", "Quebonafide", "PRO8L3M", "Mata", "Kizo", "Oki"),
        countryKeyword = "Polska"
    )
    "RO" -> SearchDiscovery(
        quick = listOf("Inna", "The Motans", "Delia", "Carla's Dreams", "hituri România", "rap românesc", "night drive", "gym bass"),
        artists = listOf("Inna", "The Motans", "Delia", "Carla's Dreams", "Irina Rimes", "Smiley", "Andra", "Theo Rose"),
        countryKeyword = "România"
    )
    "GR" -> SearchDiscovery(
        quick = listOf("Konstantinos Argiros", "Eleni Foureira", "Snik", "Helena Paparizou", "ελληνικά hits", "ελληνικό rap", "night drive", "gym bass"),
        artists = listOf("Konstantinos Argiros", "Eleni Foureira", "Snik", "Helena Paparizou", "Sakis Rouvas", "Josephine", "Light", "Melisses"),
        countryKeyword = "Greece"
    )
    "SE" -> SearchDiscovery(
        quick = listOf("Veronica Maggio", "Zara Larsson", "Hov1", "Miriam Bryant", "svenska hits", "svensk rap", "night drive", "gym bass"),
        artists = listOf("Veronica Maggio", "Zara Larsson", "Hov1", "Miriam Bryant", "Victor Leksell", "Benjamin Ingrosso", "Molly Sandén", "Darin"),
        countryKeyword = "Sweden"
    )
    "DK" -> SearchDiscovery(
        quick = listOf("Gilli", "Tobias Rahim", "MØ", "Medina", "danske hits", "dansk rap", "night drive", "gym bass"),
        artists = listOf("Gilli", "Tobias Rahim", "MØ", "Medina", "KESI", "Lamin", "Christopher", "Burhan G"),
        countryKeyword = "Denmark"
    )
    "CZ" -> SearchDiscovery(
        quick = listOf("Calin", "Ewa Farna", "Ben Cristovao", "Viktor Sheen", "české hity", "český rap", "night drive", "gym bass"),
        artists = listOf("Calin", "Ewa Farna", "Ben Cristovao", "Viktor Sheen", "Yzomandias", "Mirai", "Kryštof", "Pam Rabbit"),
        countryKeyword = "Czechia"
    )
    "UA" -> SearchDiscovery(
        quick = listOf("alyona alyona", "KALUSH", "Jerry Heil", "The Hardkiss", "українські хіти", "український реп", "нічна поїздка", "бас для тренувань"),
        artists = listOf("alyona alyona", "KALUSH", "Jerry Heil", "The Hardkiss", "Monatik", "Dorofeeva", "Okean Elzy", "Kazka"),
        countryKeyword = "Ukraine"
    )
    "RU" -> SearchDiscovery(
        quick = listOf("MiyaGi & Andy Panda", "Zivert", "Баста", "Клава Кока", "русские хиты", "русский рэп", "ночная поездка", "бас для тренировки"),
        artists = listOf("MiyaGi & Andy Panda", "Zivert", "Баста", "Клава Кока", "JONY", "Мот", "ANNA ASTI", "MACAN"),
        countryKeyword = "Russia"
    )
    "TR" -> SearchDiscovery(
        quick = listOf("Tarkan", "Sefo", "Mabel Matiz", "Simge", "Türkçe hitler", "Türkçe rap", "gece sürüşü", "spor bas"),
        artists = listOf("Tarkan", "Sefo", "Mabel Matiz", "Simge", "Ezhel", "UZI", "Semicenk", "Hadise"),
        countryKeyword = "Türkiye"
    )
    "CN" -> SearchDiscovery(
        quick = listOf("周杰伦", "邓紫棋", "薛之谦", "林俊杰", "2026 华语热歌", "中文说唱", "夜间驾驶歌单", "健身音乐"),
        artists = listOf("周杰伦", "邓紫棋", "薛之谦", "林俊杰", "陈奕迅", "王菲", "毛不易", "蔡依林"),
        countryKeyword = "China"
    )
    "JP" -> SearchDiscovery(
        quick = listOf("YOASOBI", "Ado", "Official髭男dism", "Mrs. GREEN APPLE", "2026 邦楽ヒット", "日本語ラップ", "夜のドライブ", "ワークアウト音楽"),
        artists = listOf("YOASOBI", "Ado", "Official髭男dism", "Mrs. GREEN APPLE", "Vaundy", "米津玄師", "King Gnu", "藤井風"),
        countryKeyword = "Japan"
    )
    "KR" -> SearchDiscovery(
        quick = listOf("BTS", "BLACKPINK", "NewJeans", "IVE", "2026 국내 인기곡", "한국 힙합", "야간 드라이브", "운동 음악"),
        artists = listOf("BTS", "BLACKPINK", "NewJeans", "IVE", "aespa", "Stray Kids", "SEVENTEEN", "IU"),
        countryKeyword = "Korea"
    )
    "IN" -> SearchDiscovery(
        quick = listOf("Arijit Singh", "Shreya Ghoshal", "Diljit Dosanjh", "A.R. Rahman", "2026 भारतीय हिट", "हिंदी रैप", "नाइट ड्राइव", "वर्कआउट संगीत"),
        artists = listOf("Arijit Singh", "Shreya Ghoshal", "A.R. Rahman", "Pritam", "Diljit Dosanjh", "Badshah", "Neha Kakkar", "AP Dhillon"),
        countryKeyword = "India"
    )
    "ID" -> SearchDiscovery(
        quick = listOf("Tulus", "Mahalini", "Hindia", "NIKI", "lagu Indonesia 2026", "rap Indonesia", "musik berkendara malam", "musik olahraga"),
        artists = listOf("Tulus", "Mahalini", "Hindia", "NIKI", "Tiara Andini", "Bernadya", "Pamungkas", "Lyodra"),
        countryKeyword = "Indonesia"
    )
    "VN" -> SearchDiscovery(
        quick = listOf("Sơn Tùng M-TP", "Mỹ Tâm", "Đen Vâu", "HIEUTHUHAI", "nhạc Việt 2026", "rap Việt", "nhạc lái xe ban đêm", "nhạc tập luyện"),
        artists = listOf("Sơn Tùng M-TP", "Mỹ Tâm", "Đen Vâu", "HIEUTHUHAI", "Hoàng Thùy Linh", "MONO", "Bích Phương", "tlinh"),
        countryKeyword = "Vietnam"
    )
    "TH" -> SearchDiscovery(
        quick = listOf("พีพี กฤษฏ์", "บิวกิ้น", "Tilly Birds", "Three Man Down", "เพลงไทย 2026", "แรปไทย", "เพลงขับรถกลางคืน", "เพลงออกกำลังกาย"),
        artists = listOf("พีพี กฤษฏ์", "บิวกิ้น", "Tilly Birds", "Three Man Down", "4EVE", "MILLI", "Jeff Satur", "NONT TANONT"),
        countryKeyword = "Thailand"
    )
    "PH" -> SearchDiscovery(
        quick = listOf("Cup of Joe", "BINI", "SB19", "Ben&Ben", "OPM hits 2026", "Pinoy rap", "kantang pang-night drive", "musikang pang-workout"),
        artists = listOf("Cup of Joe", "BINI", "SB19", "Ben&Ben", "Arthur Nery", "Dionela", "TJ Monterde", "December Avenue"),
        countryKeyword = "Philippines"
    )
    "IL" -> SearchDiscovery(
        quick = listOf("עומר אדם", "נועה קירל", "אושר כהן", "עדן חסון", "להיטים ישראליים 2026", "היפ הופ ישראלי", "מוזיקה לנסיעה בלילה", "מוזיקה לאימון"),
        artists = listOf("עומר אדם", "נועה קירל", "אושר כהן", "עדן חסון", "נס וסטילה", "טונה", "רביב כנר", "ישי ריבו"),
        countryKeyword = "Israel"
    )
    else -> SearchDiscovery(
        quick = listOf("The Weeknd", "Drake", "Taylor Swift", "Billie Eilish", "global top hits", "rap hits", "night drive", "gym bass"),
        artists = listOf("The Weeknd", "Drake", "Taylor Swift", "Billie Eilish", "SZA", "Travis Scott", "Dua Lipa", "Kendrick Lamar"),
        countryKeyword = "Global"
    )
}

@Composable
private fun LocalSearchResults(
    tracks: List<Track>,
    actions: TrackActions,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = strings.localMusic,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        tracks.forEachIndexed { index, track ->
            TrackRow(
                track = track,
                isCurrent = track.id == actions.currentTrackId,
                isFavorite = actions.isFavorite(track),
                onPlay = { actions.onPlay(tracks, index) },
                onPlayNext = { actions.onPlayNext(track) },
                onEnqueue = { actions.onEnqueue(track) },
                onToggleFavorite = { actions.onToggleFavorite(track) },
                onAddToPlaylist = { actions.onAddToPlaylist(track) },
                position = index + 1
            )
        }
    }
}
