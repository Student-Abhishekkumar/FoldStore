package com.foldstore.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.foldstore.data.AppInstallState
import com.foldstore.data.CatalogLogic
import com.foldstore.data.SortMode
import com.foldstore.data.StoreAppUi
import com.foldstore.data.StoreTab
import com.foldstore.ui.StoreUiState
import com.foldstore.ui.theme.AnimeCard
import com.foldstore.ui.theme.categoryColor
import com.foldstore.ui.theme.starBadgeColor
import com.foldstore.ui.theme.trustTierColor

@Composable
fun StoreScreen(
    state: StoreUiState,
    isDarkTheme: Boolean = false,
    onToggleTheme: () -> Unit = {},
    onSelectTab: (StoreTab) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectSortMode: (SortMode) -> Unit,
    onQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenDetail: (StoreAppUi) -> Unit,
    onDismissDetail: () -> Unit,
    onPrimaryAction: (StoreAppUi) -> Unit,
    onOpenGitHub: (String) -> Unit,
    onDismissMessage: () -> Unit,
    onUpdateFoldStore: () -> Unit,
    onDismissSelfUpdate: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onDismissMessage()
    }

    val categoryCounts = remember(state.allApps) {
        state.allApps.groupingBy { it.app.category }.eachCount()
    }
    val appCount = state.allApps.size
    val verifiedCount = remember(state.allApps) {
        state.allApps.count { it.app.trustTier == "verified" }
    }
    val categoryCount = remember(state.allApps) {
        state.allApps.map { it.app.category }.distinct().size
    }
    val updateCount = remember(state.allApps) {
        CatalogLogic.updateAvailableCount(state.allApps)
    }
    val featuredApp = remember(state.allApps) {
        state.allApps.maxByOrNull { it.app.stars }
    }

    val sectionTitle = when {
        state.query.isNotBlank() -> "Search results"
        state.selectedTab == StoreTab.DISCOVER -> "Top apps"
        state.selectedTab == StoreTab.TRUSTED -> "Trusted picks"
        state.selectedTab == StoreTab.NEW -> "New arrivals"
        state.selectedTab == StoreTab.UPDATES -> "Updates available"
        else -> "Installed apps"
    }
    val sectionSubtitle = when {
        state.isLoading || state.allApps.isEmpty() -> ""
        state.selectedTab == StoreTab.UPDATES -> when (state.visibleApps.size) {
            0 -> "All up to date"
            1 -> "1 update ready"
            else -> "${state.visibleApps.size} updates ready"
        }
        state.visibleApps.size == state.allApps.size -> when (state.sortMode) {
            SortMode.TRENDING -> "Trending now"
            SortMode.SAFEST -> "Safest first"
            SortMode.TOP_STARS -> "Sorted by stars"
        }
        else -> "${state.visibleApps.size} of ${state.allApps.size} apps"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            StoreBottomBar(
                selectedTab = state.selectedTab,
                updateCount = updateCount,
                onSelectTab = onSelectTab,
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                StoreTopBar(
                    isRefreshing = state.isRefreshing,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onRefresh = onRefresh,
                )
            }

            state.selfUpdate?.let { update ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SelfUpdateBanner(
                        version = update.version,
                        progress = state.selfUpdateProgress,
                        onUpdate = onUpdateFoldStore,
                        onDismiss = onDismissSelfUpdate,
                    )
                }
            }

            if (
                state.selectedTab == StoreTab.DISCOVER &&
                state.query.isBlank() &&
                !state.isLoading
            ) {
                featuredApp?.let { feat ->
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        FeaturedCard(
                            item = feat,
                            progress = state.downloadProgress[feat.app.id],
                            onCardClick = { onOpenDetail(feat) },
                            onActionClick = { onPrimaryAction(feat) },
                        )
                    }
                }
            }

            if (updateCount > 0 && state.selectedTab != StoreTab.UPDATES) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    UpdatesAvailableBanner(
                        count = updateCount,
                        onReview = { onSelectTab(StoreTab.UPDATES) },
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                SearchField(
                    query = state.query,
                    onQueryChange = onQueryChange,
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                CategoryPills(
                    categories = state.categories,
                    selectedCategory = state.selectedCategory,
                    counts = categoryCounts,
                    totalCount = appCount,
                    onSelectCategory = onSelectCategory,
                )
            }

            if (state.query.isBlank()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SortPills(
                        selectedSortMode = state.sortMode,
                        onSelectSortMode = onSelectSortMode,
                    )
                }
            }

            if (
                state.selectedTab == StoreTab.DISCOVER &&
                state.query.isBlank() &&
                state.recommendedApps.isNotEmpty()
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeader(
                        title = "Recommended for you",
                        subtitle = "Based on your installed apps",
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.height(208.dp),
                    ) {
                        items(state.recommendedApps, key = { "rec-" + it.app.id }) { rec ->
                            Box(modifier = Modifier.width(168.dp)) {
                                AppGridCard(
                                    item = rec,
                                    progress = state.downloadProgress[rec.app.id],
                                    onCardClick = { onOpenDetail(rec) },
                                    onActionClick = { onPrimaryAction(rec) },
                                    onGitHubClick = { onOpenGitHub(rec.app.githubUrl) },
                                )
                            }
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                SectionHeader(
                    title = sectionTitle,
                    subtitle = sectionSubtitle,
                )
            }

            if (state.query.isNotBlank() && !state.isLoading && state.visibleApps.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    AiSummaryCard(query = state.query, count = state.visibleApps.size)
                }
            }

            when {
                state.isLoading -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                strokeWidth = 3.dp,
                            )
                        }
                    }
                }

                state.error != null && state.allApps.isEmpty() -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ErrorState(
                            message = state.error ?: "Failed to load catalog",
                            onRetry = onRefresh,
                        )
                    }
                }

                state.visibleApps.isEmpty() -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyState(
                            hasQuery = state.query.isNotBlank(),
                            isUpdatesTab = state.selectedTab == StoreTab.UPDATES,
                        )
                    }
                }

                else -> {
                    items(state.visibleApps, key = { it.app.id }) { item ->
                        AppGridCard(
                            item = item,
                            progress = state.downloadProgress[item.app.id],
                            onCardClick = { onOpenDetail(item) },
                            onActionClick = { onPrimaryAction(item) },
                            onGitHubClick = { onOpenGitHub(item.app.githubUrl) },
                        )
                    }
                }
            }
        }
    }

    state.selectedApp?.let { selected ->
        AppDetailSheet(
            item = selected,
            progress = state.downloadProgress[selected.app.id],
            onDismiss = onDismissDetail,
            onInstallClick = { onPrimaryAction(selected) },
            onGitHubClick = { onOpenGitHub(selected.app.githubUrl) },
        )
    }
}

@Composable
private fun StoreTopBar(
    isRefreshing: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimeStarLogo(modifier = Modifier.size(36.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "FoldStore",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Surface(
            onClick = onToggleTheme,
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(13.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 1.dp,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = if (isDarkTheme) "Switch to light theme" else "Switch to dark theme",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (isRefreshing) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )
            }
        } else {
            Surface(
                onClick = onRefresh,
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(13.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 1.dp,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh catalog",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StoreBottomBar(
    selectedTab: StoreTab,
    updateCount: Int,
    onSelectTab: (StoreTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            NavigationBar(
                containerColor = Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
            ) {
        StoreTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            val icon = when (tab) {
                StoreTab.DISCOVER -> Icons.Outlined.Explore
                StoreTab.TRUSTED -> Icons.Outlined.Verified
                StoreTab.NEW -> Icons.Outlined.NewReleases
                StoreTab.UPDATES -> Icons.Outlined.Update
                StoreTab.INSTALLED -> Icons.Outlined.Apps
            }
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    if (tab == StoreTab.UPDATES && updateCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ) {
                                    Text(
                                        text = if (updateCount > 99) "99+" else updateCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            },
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
        }
    }
    }
}

@Composable
private fun SelfUpdateBanner(
    version: String,
    progress: Float?,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FoldStore $version available",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Update inside the app — no GitHub download needed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (progress == null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = onUpdate,
                        modifier = Modifier.height(36.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    ) {
                        Text(
                            text = "UPDATE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            if (progress != null) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Downloading FoldStore update… ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Spacer(modifier = Modifier.height(2.dp))
                TextButton(
                    onClick = onDismiss,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                ) {
                    Text("Later", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun UpdatesAvailableBanner(
    count: Int,
    onReview: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.32f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Update,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (count == 1) "1 app update available" else "$count app updates available",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Newer APK versions are ready in the catalog",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onReview,
                modifier = Modifier.height(36.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            ) {
                Text(
                    text = "Review",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun HeroCard(
    appCount: Int,
    verifiedCount: Int,
    categoryCount: Int,
    isLoading: Boolean,
) {
    val shape = RoundedCornerShape(26.dp)
    val gradient = Brush.linearGradient(
        listOf(
            Color(0xFFC81E36),
            Color(0xFF9A1024),
            Color(0xFF5E0A18),
        ),
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(gradient)
            .border(1.dp, Color(0xFFE2B95C).copy(alpha = 0.55f), shape)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f),
                    radius = size.width * 0.30f,
                    center = Offset(size.width * 0.94f, -size.height * 0.08f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.width * 0.22f,
                    center = Offset(size.width * 0.02f, size.height * 1.04f),
                )
            }
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Column {
            Text(
                text = "FOLDSTORE CATALOG",
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.2.sp,
                color = Color(0xFFF5D48A),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Open-source apps you can trust.",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Curated by stars, license safety and release checks.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HeroStat(
                    value = if (isLoading) "—" else appCount.toString(),
                    label = "Apps",
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    value = if (isLoading) "—" else verifiedCount.toString(),
                    label = "Verified",
                    modifier = Modifier.weight(1f),
                )
                HeroStat(
                    value = if (isLoading) "—" else categoryCount.toString(),
                    label = "Categories",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun HeroStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 4.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            maxLines = 1,
        )
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.5.sp),
            color = Color.White.copy(alpha = 0.86f),
            maxLines = 1,
        )
    }
}

@Composable
private fun FeaturedCard(
    item: StoreAppUi,
    progress: Float?,
    onCardClick: () -> Unit,
    onActionClick: () -> Unit,
) {
    val app = item.app
    Surface(
        onClick = onCardClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFFE11D48),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White,
            ) {
                Text(
                    text = "★ FEATURED PICK",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = Color(0xFFE11D48),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = app.iconUrl,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(Color.White)
                        .border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(17.dp)),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.tagline.ifBlank { "Open-source Android app on GitHub." },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFE1E8),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, Color.White),
                ) {
                    Text(
                        text = app.category,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (app.starsPerDay > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFDCFCE7),
                        border = BorderStroke(1.5.dp, Color.White),
                    ) {
                        Text(
                            text = "▲ +${CatalogLogic.formatVelocity(app.starsPerDay)} this week",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF166534),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Downloading… ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val label = when (item.installState) {
                        AppInstallState.NOT_INSTALLED -> "Install"
                        AppInstallState.UPDATE_AVAILABLE -> "Update"
                        AppInstallState.INSTALLED -> "Open"
                    }
                    Button(
                        onClick = onActionClick,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFFE11D48),
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                    ) {
                        Text(text = label, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                    OutlinedButton(
                        onClick = onCardClick,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(2.dp, Color.White),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                    ) {
                        Text(text = "Details", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "${if (app.apkSizeMb % 1.0 == 0.0) app.apkSizeMb.toInt().toString() else app.apkSizeMb.toString()} MB · ${app.version}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AiSummaryCard(query: String, count: Int) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(shape = RoundedCornerShape(50), color = Color(0xFFEC4899)) {
                Text(
                    text = "✦ AI UNDERSTANDS INTENT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "\"$query\" — showing $count ${if (count == 1) "match" else "matches"} ranked by meaning, not just keywords.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.inverseOnSurface,
            )
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = {
            Text(
                text = "Search apps or describe it",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFFEC4899),
                    modifier = Modifier.padding(end = 8.dp),
                ) {
                    Text(
                        text = "✦ AI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        },
        shape = RoundedCornerShape(50),
        textStyle = MaterialTheme.typography.bodyMedium,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface,
            focusedBorderColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

@Composable
private fun CategoryPills(
    categories: List<String>,
    selectedCategory: String,
    counts: Map<String, Int>,
    totalCount: Int,
    onSelectCategory: (String) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        items(categories, key = { it }) { cat ->
            val selected = cat == selectedCategory
            val count = if (cat == "All") totalCount else counts[cat] ?: 0
            Surface(
                onClick = { onSelectCategory(cat) },
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    2.dp,
                    MaterialTheme.colorScheme.onSurface,
                ),
                shadowElevation = if (selected) 3.dp else 1.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SortPills(
    selectedSortMode: SortMode,
    onSelectSortMode: (SortMode) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(SortMode.entries, key = { it.name }) { mode ->
            val selected = mode == selectedSortMode
            Surface(
                onClick = { onSelectSortMode(mode) },
                shape = RoundedCornerShape(50),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    2.dp,
                    MaterialTheme.colorScheme.onSurface,
                ),
                shadowElevation = if (selected) 3.dp else 1.dp,
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(14.dp),
        ) {
            Text("Retry", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EmptyState(
    hasQuery: Boolean,
    isUpdatesTab: Boolean = false,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = when {
                    hasQuery -> "No apps match this filter."
                    isUpdatesTab -> "All installed apps are up to date."
                    else -> "No apps in this category yet."
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isUpdatesTab && !hasQuery) {
                    "When a catalog app gets a newer release, its UPDATE button and this tab will light up."
                } else {
                    "Try another tab, category or search term."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AppGridCard(
    item: StoreAppUi,
    progress: Float?,
    onCardClick: () -> Unit,
    onActionClick: () -> Unit,
    onGitHubClick: () -> Unit,
) {
    val app = item.app
    val tierColor = trustTierColor(app.trustTier)
    val gold = starBadgeColor()

    AnimeCard(
        accentColor = tierColor,
        onClick = onCardClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(bottomStart = 99.dp, bottomEnd = 99.dp))
                    .background(categoryColor(app.category))
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = app.iconUrl,
                    contentDescription = app.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            2.dp,
                            MaterialTheme.colorScheme.onSurface,
                            RoundedCornerShape(14.dp),
                        ),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.developer,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Text(
                text = app.tagline.ifBlank { "Open-source Android app on GitHub." },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 32.dp),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CardBadge(
                    text = "★ ${CatalogLogic.formatStars(app.stars)}",
                    color = gold,
                    filled = true,
                )
                CardBadge(
                    text = CatalogLogic.rankLabel(app.trustTier),
                    color = tierColor,
                    filled = true,
                )
            }

            if (app.starsPerDay > 0) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFFDCFCE7),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface),
                ) {
                    Text(
                        text = "▲ +${CatalogLogic.formatVelocity(app.starsPerDay)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF166534),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            if (progress != null) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                    Text(
                        text = "Downloading… ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val label = when (item.installState) {
                        AppInstallState.NOT_INSTALLED -> "GET"
                        AppInstallState.UPDATE_AVAILABLE -> "UPDATE"
                        AppInstallState.INSTALLED -> "OPEN"
                    }
                    Button(
                        onClick = onActionClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    Surface(
                        onClick = onGitHubClick,
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Code,
                                contentDescription = "Open GitHub",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CardBadge(
    text: String,
    color: Color,
    filled: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (filled) color.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (filled) color.copy(alpha = 0.28f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun AnimeStarLogo(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFFC81E36),
                        Color(0xFF7E0B1C),
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f

            fun sparkle(scale: Float): Path {
                val rx = (w / 2f) * scale
                val ry = (h / 2f) * scale
                val inner = 0.26f
                return Path().apply {
                    moveTo(cx, cy - ry)
                    lineTo(cx + rx * inner, cy - ry * inner)
                    lineTo(cx + rx, cy)
                    lineTo(cx + rx * inner, cy + ry * inner)
                    lineTo(cx, cy + ry)
                    lineTo(cx - rx * inner, cy + ry * inner)
                    lineTo(cx - rx, cy)
                    lineTo(cx - rx * inner, cy - ry * inner)
                    close()
                }
            }

            drawPath(sparkle(1f), color = Color(0xFFFFF4D0))
            drawPath(sparkle(0.46f), color = Color(0xFF9A1024))
        }
    }
}
