package com.fuitepulse.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fuitepulse.android.BuildConfig
import com.fuitepulse.android.data.BreachItem
import com.fuitepulse.android.data.BreachSources
import com.fuitepulse.android.data.SourceCategory
import com.fuitepulse.android.worker.NotificationHelper

@Composable
fun FuitePulseScreen(
    viewModel: FuitePulseViewModel,
    onRequestNotificationPermission: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }

    // Si une actualité est ouverte, afficher directement sa Page d'actualité native (aucun renvoi externe)
    val opened = state.openArticle
    if (opened != null) {
        NewsArticlePage(
            item = opened,
            resolvedImage = state.resolvedImages[opened.id],
            fullBodyFr = state.articleBodiesFr[opened.id],
            isLoadingFullBody = state.loadingArticleId == opened.id,
            watchlistMatch = viewModel.findWatchlistMatch(opened),
            onBack = viewModel::closeNewsPage
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1020),
                        PillColors.Background,
                        Color(0xFF06080F)
                    )
                )
            )
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LiveHeaderPill(
                state = state,
                onRefresh = { viewModel.refresh(silent = false) }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (selectedTab) {
                    0 -> LiveFeedTab(
                        state = state,
                        viewModel = viewModel,
                        onOpenNewsPage = viewModel::openNewsPage
                    )
                    1 -> TimelineHistoryTab(
                        state = state,
                        viewModel = viewModel,
                        onOpenNewsPage = viewModel::openNewsPage
                    )
                    2 -> SourcesTab(
                        state = state,
                        onToggleSource = viewModel::onToggleSource,
                        onEnableAll = viewModel::onEnableAllSources,
                        onEnableTierAOnly = viewModel::onEnableTierAOnly
                    )
                    else -> AlertsAndSecurityTab(
                        state = state,
                        onToggleBackground = viewModel::onToggleBackgroundMonitoring,
                        onToggleAutoUpdate = viewModel::onToggleAutoUpdateCheck,
                        onCheckUpdate = { viewModel.checkForAppUpdate(manual = true) },
                        onInstallUpdate = viewModel::downloadAndInstallUpdate,
                        onAddKeyword = viewModel::onAddWatchlistKeyword,
                        onRemoveKeyword = viewModel::onRemoveWatchlistKeyword,
                        onRequestPermission = onRequestNotificationPermission
                    )
                }
            }
        }

        // Dock de navigation pilule flottant en bas (4 onglets)
        FloatingPillNavDock(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        )
    }
}

@Composable
private fun LiveHeaderPill(
    state: FuitePulseUiState,
    onRefresh: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        shape = CircleShape,
        color = PillColors.SurfaceCard,
        border = BorderStroke(1.dp, PillColors.BorderSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(PillColors.Cyan, PillColors.Coral)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "FuitePulse",
                            style = MaterialTheme.typography.titleMedium,
                            color = PillColors.TextPrimary
                        )
                        PulsingLiveDot(
                            color = if (state.isRefreshing || state.isTranslating) PillColors.Cyan else PillColors.Emerald
                        )
                        Text(
                            text = when {
                                state.isRefreshing -> "SYNCHRO..."
                                state.isTranslating -> "TRADUCTION FR..."
                                else -> "EN DIRECT"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isRefreshing || state.isTranslating) PillColors.Cyan else PillColors.Emerald
                        )
                    }

                    val healthy = if (state.statuses.isEmpty()) state.activeSourcesCount else state.healthySourcesCount
                    Text(
                        text = "$healthy/${state.activeSourcesCount} sources • ${state.archiveItems.size} fuites (1971–2026)",
                        style = MaterialTheme.typography.labelSmall,
                        color = PillColors.TextMuted
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = PillColors.SurfacePill,
                border = BorderStroke(1.dp, PillColors.BorderSoft),
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !state.isRefreshing, onClick = onRefresh)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = PillColors.Cyan
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Actualiser",
                            tint = PillColors.Cyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveFeedTab(
    state: FuitePulseUiState,
    viewModel: FuitePulseViewModel,
    onOpenNewsPage: (BreachItem) -> Unit
) {
    val filtered = state.filteredLiveItems

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PillSearchBar(
                query = state.searchQuery,
                placeholder = "Rechercher une entreprise, banque, date...",
                onQueryChange = viewModel::onSearchChange
            )
        }

        // Bandeau pilule automatique lorsqu'une nouvelle version APK est publiée sur GitHub
        if (state.availableUpdate != null) {
            item {
                val upd = state.availableUpdate
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(34.dp),
                    color = PillColors.EmeraldDim,
                    border = BorderStroke(1.5.dp, PillColors.Emerald.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(PillColors.Emerald),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = Color(0xFF04141F),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mise à jour ${upd.tagName} disponible",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PillColors.TextPrimary
                                )
                                Text(
                                    text = state.updateStatusMessage ?: upd.releaseNotes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PillColors.Emerald,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (state.isDownloadingUpdate) {
                            LinearProgressIndicator(
                                progress = { state.updateDownloadProgress / 100f },
                                color = PillColors.Emerald,
                                trackColor = PillColors.SurfaceCard,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                            )
                        }

                        Button(
                            onClick = viewModel::downloadAndInstallUpdate,
                            enabled = !state.isDownloadingUpdate,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = PillColors.Emerald),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val btnText = when {
                                state.isDownloadingUpdate -> "Téléchargement ${state.updateDownloadProgress}%..."
                                state.downloadedApkPath != null -> "Installer ${upd.tagName} maintenant"
                                else -> "Mettre à jour vers ${upd.tagName}"
                            }
                            Text(btnText, color = Color(0xFF04141F), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPillChip(
                    label = if (state.onlyDirectBreaches) "Fuites seules ✓" else "Fuites seules",
                    selected = state.onlyDirectBreaches,
                    accent = PillColors.Coral,
                    onClick = { viewModel.onToggleOnlyDirectBreaches(!state.onlyDirectBreaches) }
                )
                FilterPillChip(
                    label = "Tout (${state.liveItems.size})",
                    selected = state.selectedCategory == null,
                    accent = PillColors.Cyan,
                    onClick = { viewModel.onSelectCategory(null) }
                )
                SourceCategory.entries
                    .filter { it != SourceCategory.HISTORY }
                    .forEach { cat ->
                        FilterPillChip(
                            label = cat.label,
                            selected = state.selectedCategory == cat,
                            accent = categoryAccent(cat),
                            onClick = {
                                viewModel.onSelectCategory(if (state.selectedCategory == cat) null else cat)
                            }
                        )
                    }
            }
        }

        if (state.isLoading && filtered.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(38.dp),
                    color = PillColors.SurfaceCard,
                    border = BorderStroke(1.dp, PillColors.BorderSoft)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = PillColors.Cyan)
                        Text(
                            text = "Collecte et traduction FR de vos ${state.activeSourcesCount} sources...",
                            style = MaterialTheme.typography.titleMedium,
                            color = PillColors.TextPrimary
                        )
                        Text(
                            text = "HIBP (1 067+ fuites) • CERT mondiaux • CNIL • CISA • Europol • Labos & Presse cyber",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PillColors.TextSecondary
                        )
                    }
                }
            }
        } else if (filtered.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(38.dp),
                    color = PillColors.SurfaceCard,
                    border = BorderStroke(1.dp, PillColors.BorderSoft)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Aucune actualité pour ce filtre",
                            style = MaterialTheme.typography.titleMedium,
                            color = PillColors.TextPrimary
                        )
                        Text(
                            text = "Effacez la recherche ou explorez l'onglet « Histoire » (1971–2026).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PillColors.TextSecondary
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { breach ->
                PillBreachCard(
                    item = breach,
                    resolvedOgImage = state.resolvedImages[breach.id],
                    watchlistMatch = viewModel.findWatchlistMatch(breach),
                    onNeedOgImage = { viewModel.requestOgImageIfNeeded(breach) },
                    onNeedTranslation = { viewModel.requestTranslationIfNeeded(breach) },
                    onClick = { onOpenNewsPage(breach) }
                )
            }
        }
    }
}

/**
 * Onglet Chronologie complète : retrace toutes les fuites de données
 * des débuts de l'informatique (1971) jusqu'à 2026, avec filtrage par époque et tri chronologique.
 */
@Composable
private fun TimelineHistoryTab(
    state: FuitePulseUiState,
    viewModel: FuitePulseViewModel,
    onOpenNewsPage: (BreachItem) -> Unit
) {
    val archiveList = state.filteredArchiveItems

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Bandeau pilule récapitulatif de la frise 1971 → 2026
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(36.dp),
                color = PillColors.SurfaceElevated,
                border = BorderStroke(1.dp, PillColors.Amber.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(PillColors.AmberDim),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HistoryEdu,
                                contentDescription = null,
                                tint = PillColors.Amber,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Histoire des fuites (1971 – 2026)",
                                style = MaterialTheme.typography.titleMedium,
                                color = PillColors.TextPrimary
                            )
                            Text(
                                text = "${archiveList.size} pages d'actualité datées • De l'ère ARPANET à aujourd'hui",
                                style = MaterialTheme.typography.labelMedium,
                                color = PillColors.Amber
                            )
                        }
                    }

                    // Bouton pilule pour inverser l'ordre chronologique (1971→2026 ou 2026→1971)
                    Surface(
                        shape = CircleShape,
                        color = PillColors.SurfaceCard,
                        border = BorderStroke(1.dp, PillColors.Cyan.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = viewModel::onToggleTimelineOrder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = null,
                                tint = PillColors.Cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (state.timelineOldestFirst) {
                                    "Ordre : Depuis le début (1971 → 2026)"
                                } else {
                                    "Ordre : Plus récentes d'abord (2026 → 1971)"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = PillColors.Cyan
                            )
                        }
                    }
                }
            }
        }

        // Recherche pilule dans toute l'histoire
        item {
            PillSearchBar(
                query = state.timelineSearchQuery,
                placeholder = "Chercher une année (1984, 2013, 2024...) ou un site...",
                onQueryChange = viewModel::onTimelineSearchChange
            )
        }

        // Sélecteur d'époques / décennies en pilules
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimelineEra.entries.forEach { era ->
                    FilterPillChip(
                        label = era.label,
                        selected = state.selectedEra == era,
                        accent = PillColors.Amber,
                        onClick = { viewModel.onSelectEra(era) }
                    )
                }
            }
        }

        // Cartes chronologiques avec séparateurs d'année pilules
        itemsIndexed(archiveList, key = { _, item -> "arch_${item.id}" }) { index, breach ->
            val currentYear = extractYearUtc(breach.breachDateMillis)
            val prevYear = if (index > 0) extractYearUtc(archiveList[index - 1].breachDateMillis) else -1

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (currentYear != prevYear) {
                    YearDividerPill(year = currentYear)
                }
                PillBreachCard(
                    item = breach,
                    resolvedOgImage = state.resolvedImages[breach.id],
                    watchlistMatch = viewModel.findWatchlistMatch(breach),
                    onNeedOgImage = { viewModel.requestOgImageIfNeeded(breach) },
                    onNeedTranslation = { viewModel.requestTranslationIfNeeded(breach) },
                    onClick = { onOpenNewsPage(breach) }
                )
            }
        }
    }
}

@Composable
private fun YearDividerPill(year: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = PillColors.AmberDim,
            border = BorderStroke(1.dp, PillColors.Amber.copy(alpha = 0.6f))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = PillColors.Amber,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "ANNÉE $year",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = PillColors.Amber
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .size(height = 1.dp, width = 1.dp)
                .background(PillColors.BorderSoft)
        )
    }
}

@Composable
private fun PillSearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        color = PillColors.SurfaceCard,
        border = BorderStroke(1.dp, PillColors.BorderSoft)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = PillColors.Cyan,
                modifier = Modifier.size(20.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PillColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = PillColors.TextPrimary),
                    cursorBrush = SolidColor(PillColors.Cyan),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Effacer",
                    tint = PillColors.TextSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") }
                )
            }
        }
    }
}

@Composable
private fun FilterPillChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) accent.copy(alpha = 0.22f) else PillColors.SurfaceCard,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else PillColors.BorderSoft
        ),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accent else PillColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun SourcesTab(
    state: FuitePulseUiState,
    onToggleSource: (String, Boolean) -> Unit,
    onEnableAll: () -> Unit,
    onEnableTierAOnly: () -> Unit
) {
    var sourceQuery by remember { mutableStateOf("") }
    var sourceFilter by remember { mutableIntStateOf(0) } // 0=Toutes, 1=Niveau A, 2=France, 3=Actives

    val displayedSources = remember(sourceQuery, sourceFilter, state.disabledSourceIds) {
        val q = sourceQuery.trim().lowercase()
        BreachSources.all.filter { src ->
            when (sourceFilter) {
                1 -> if (src.tier != "A") return@filter false
                2 -> if (src.language != "FR") return@filter false
                3 -> if (src.id in state.disabledSourceIds) return@filter false
            }
            if (q.isNotBlank()) {
                val hay = "${src.name} ${src.description} ${src.category.label} niveau ${src.tier}".lowercase()
                if (!hay.contains(q)) return@filter false
            }
            true
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(34.dp),
                color = PillColors.SurfaceElevated,
                border = BorderStroke(1.dp, PillColors.Cyan.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(PillColors.CyanDim),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RssFeed,
                                contentDescription = null,
                                tint = PillColors.Cyan,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${BreachSources.all.size} sources vérifiées + Archives 1971–2026",
                                style = MaterialTheme.typography.titleMedium,
                                color = PillColors.TextPrimary
                            )
                            Text(
                                text = "Issu de votre catalogue CSV vérifié en direct (CERT nationaux, régulateurs, HIBP, labos et presse cyber).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PillColors.TextSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onEnableAll,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, PillColors.Cyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Tout activer (${BreachSources.all.size})", color = PillColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onEnableTierAOnly,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, PillColors.Emerald),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Niveau A seul", color = PillColors.Emerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            PillSearchBar(
                query = sourceQuery,
                placeholder = "Chercher une source (CERT, Microsoft, CNIL, Talos...)",
                onQueryChange = { sourceQuery = it }
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPillChip("Toutes (${BreachSources.all.size})", sourceFilter == 0, PillColors.Cyan) { sourceFilter = 0 }
                FilterPillChip("Niveau A (${BreachSources.all.count { it.tier == "A" }})", sourceFilter == 1, PillColors.Emerald) { sourceFilter = 1 }
                FilterPillChip("France (${BreachSources.all.count { it.language == "FR" }})", sourceFilter == 2, PillColors.Violet) { sourceFilter = 2 }
                FilterPillChip("Actives (${state.activeSourcesCount})", sourceFilter == 3, PillColors.Amber) { sourceFilter = 3 }
            }
        }

        items(displayedSources, key = { it.id }) { source ->
            val enabled = source.id !in state.disabledSourceIds
            val status = state.statuses[source.id]
            val accent = categoryAccent(source.category)
            val tierColor = when (source.tier) {
                "A" -> PillColors.Emerald
                "B" -> PillColors.Cyan
                else -> PillColors.Amber
            }
            val tierBg = when (source.tier) {
                "A" -> PillColors.EmeraldDim
                "B" -> PillColors.CyanDim
                else -> PillColors.AmberDim
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(34.dp),
                color = PillColors.SurfaceCard,
                border = BorderStroke(1.dp, if (enabled) PillColors.BorderSoft else PillColors.BorderSoft.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = categoryIcon(source.category),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = source.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (enabled) PillColors.TextPrimary else PillColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = source.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PillColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PillTag(
                                text = "Niveau ${source.tier}",
                                containerColor = tierBg,
                                contentColor = tierColor,
                                icon = Icons.Rounded.Star
                            )
                            PillTag(
                                text = if (source.language == "FR") "FR" else "Traduit FR",
                                containerColor = PillColors.SurfacePill,
                                contentColor = PillColors.Cyan
                            )
                            if (status != null) {
                                PillTag(
                                    text = if (status.ok) "${status.itemCount} infos" else "Hors ligne",
                                    containerColor = if (status.ok) PillColors.SurfaceElevated else PillColors.CoralDim,
                                    contentColor = if (status.ok) PillColors.TextPrimary else PillColors.Coral
                                )
                            }
                        }
                    }

                    Switch(
                        checked = enabled,
                        onCheckedChange = { onToggleSource(source.id, it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PillColors.Cyan,
                            uncheckedThumbColor = PillColors.TextMuted,
                            uncheckedTrackColor = PillColors.SurfacePill
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlertsAndSecurityTab(
    state: FuitePulseUiState,
    onToggleBackground: (Boolean) -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onRequestPermission: () -> Unit
) {
    val context = LocalContext.current
    var newKeyword by remember { mutableStateOf("") }
    val hasNotifPerm = NotificationHelper.hasNotificationPermission(context)
    val certSha256 = remember { getAppSignatureSha256(context) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Carte Mise à jour automatique de l'APK (GitHub Releases + vérification signature SHA-256)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(36.dp),
                color = PillColors.SurfaceCard,
                border = BorderStroke(1.dp, PillColors.Cyan.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(PillColors.CyanDim),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = PillColors.Cyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Mises à jour automatiques APK",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PillColors.TextPrimary
                                )
                                Text(
                                    text = "Version installée : v${BuildConfig.VERSION_NAME} • Vérif. signature avant installation",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PillColors.TextSecondary
                                )
                            }
                        }

                        Switch(
                            checked = state.autoUpdateCheck,
                            onCheckedChange = onToggleAutoUpdate,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PillColors.Cyan
                            )
                        )
                    }

                    state.updateStatusMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = PillColors.SurfaceElevated
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (state.availableUpdate != null) PillColors.Emerald else PillColors.TextPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (state.isDownloadingUpdate) {
                        LinearProgressIndicator(
                            progress = { state.updateDownloadProgress / 100f },
                            color = PillColors.Emerald,
                            trackColor = PillColors.SurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCheckUpdate,
                            enabled = !state.isCheckingUpdate && !state.isDownloadingUpdate,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, PillColors.Cyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (state.isCheckingUpdate) "Vérification..." else "Vérifier",
                                color = PillColors.Cyan,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (state.availableUpdate != null) {
                            Button(
                                onClick = onInstallUpdate,
                                enabled = !state.isDownloadingUpdate,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = PillColors.Emerald),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (state.isDownloadingUpdate) "${state.updateDownloadProgress}%" else "Installer ${state.availableUpdate.tagName}",
                                    color = Color(0xFF04141F),
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(36.dp),
                color = PillColors.SurfaceCard,
                border = BorderStroke(1.dp, PillColors.BorderSoft)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(PillColors.CoralDim),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = PillColors.Coral,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Veille arrière-plan",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PillColors.TextPrimary
                                )
                                Text(
                                    text = "Vérification auto toutes les 15 min + temps réel dans l'appli",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PillColors.TextSecondary
                                )
                            }
                        }

                        Switch(
                            checked = state.backgroundMonitoring,
                            onCheckedChange = onToggleBackground,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = PillColors.Emerald
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!hasNotifPerm) {
                            Button(
                                onClick = onRequestPermission,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = PillColors.Coral),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Autoriser les alertes", fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                if (!hasNotifPerm) onRequestPermission()
                                else NotificationHelper.sendTestNotification(context)
                            },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, PillColors.Cyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Tester une alerte", color = PillColors.Cyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(36.dp),
                color = PillColors.SurfaceCard,
                border = BorderStroke(1.dp, PillColors.BorderSoft)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Mots-clés surveillés en priorité",
                        style = MaterialTheme.typography.titleMedium,
                        color = PillColors.TextPrimary
                    )
                    Text(
                        text = "Ajoutez votre banque, opérateur ou service favori pour être alerté immédiatement en cas de fuite le concernant.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PillColors.TextSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            color = PillColors.SurfaceElevated,
                            border = BorderStroke(1.dp, PillColors.BorderSoft)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                if (newKeyword.isEmpty()) {
                                    Text(
                                        text = "Ex: Crédit Agricole, Bouygues...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PillColors.TextMuted
                                    )
                                }
                                BasicTextField(
                                    value = newKeyword,
                                    onValueChange = { newKeyword = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = PillColors.TextPrimary),
                                    cursorBrush = SolidColor(PillColors.Violet),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = PillColors.Violet,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (newKeyword.trim().length >= 2) {
                                        onAddKeyword(newKeyword)
                                        newKeyword = ""
                                    }
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Ajouter",
                                    tint = Color(0xFF140D29)
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.watchlist.forEach { kw ->
                            Surface(
                                shape = CircleShape,
                                color = PillColors.VioletDim,
                                border = BorderStroke(1.dp, PillColors.Violet.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { onRemoveKeyword(kw) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = kw,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PillColors.Violet
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Supprimer",
                                        tint = PillColors.Violet,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(36.dp),
                color = PillColors.SurfaceCard,
                border = BorderStroke(1.dp, PillColors.Cyan.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(PillColors.CyanDim),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = PillColors.Cyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Traduction 100 % français",
                            style = MaterialTheme.typography.titleMedium,
                            color = PillColors.TextPrimary
                        )
                        Text(
                            text = "Traduction neuronale HTTPS + dictionnaire cybersécurité FR + cache local persistant actifs pour toutes les sources et notifications.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PillColors.TextSecondary
                        )
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(36.dp),
                color = PillColors.SurfaceCard,
                border = BorderStroke(1.dp, PillColors.Emerald.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(PillColors.EmeraldDim),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = PillColors.Emerald,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Signature & Play Protect",
                                style = MaterialTheme.typography.titleMedium,
                                color = PillColors.TextPrimary
                            )
                            Text(
                                text = "APK signé v2/v3 • HTTPS strict • Zéro pisteurs",
                                style = MaterialTheme.typography.labelMedium,
                                color = PillColors.Emerald
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PillTag("Signature RSA officielle", PillColors.EmeraldDim, PillColors.Emerald, Icons.Rounded.CheckCircle)
                        PillTag("HTTPS uniquement", PillColors.CyanDim, PillColors.Cyan, Icons.Rounded.Shield)
                        PillTag("Permissions minimales", PillColors.SurfacePill, PillColors.TextPrimary)
                    }

                    Text(
                        text = "Empreinte SHA-256 du certificat :",
                        style = MaterialTheme.typography.labelMedium,
                        color = PillColors.TextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = PillColors.SurfaceElevated
                    ) {
                        Text(
                            text = certSha256,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = PillColors.Cyan,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingPillNavDock(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = Color(0xF0131A2B),
        border = BorderStroke(1.dp, PillColors.BorderSoft),
        shadowElevation = 14.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillNavItem(
                label = "Direct",
                icon = Icons.Rounded.Radar,
                selected = selectedTab == 0,
                accent = PillColors.Cyan,
                onClick = { onSelectTab(0) },
                modifier = Modifier.weight(1f)
            )
            PillNavItem(
                label = "Histoire",
                icon = Icons.Rounded.HistoryEdu,
                selected = selectedTab == 1,
                accent = PillColors.Amber,
                onClick = { onSelectTab(1) },
                modifier = Modifier.weight(1f)
            )
            PillNavItem(
                label = "Sources",
                icon = Icons.Rounded.RssFeed,
                selected = selectedTab == 2,
                accent = PillColors.Emerald,
                onClick = { onSelectTab(2) },
                modifier = Modifier.weight(1f)
            )
            PillNavItem(
                label = "Alertes",
                icon = Icons.Rounded.NotificationsActive,
                selected = selectedTab == 3,
                accent = PillColors.Coral,
                onClick = { onSelectTab(3) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PillNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) accent.copy(alpha = 0.2f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else PillColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) accent else PillColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
