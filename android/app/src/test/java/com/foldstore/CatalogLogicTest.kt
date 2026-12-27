package com.foldstore.data

import com.foldstore.data.AppInstallState
import com.foldstore.data.CatalogLogic
import com.foldstore.data.StoreApp
import com.foldstore.data.StoreAppUi
import com.foldstore.data.StoreTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogLogicTest {

    @Test
    fun formatStarsCompactly() {
        assertEquals("950", CatalogLogic.formatStars(950))
        assertEquals("1.2k", CatalogLogic.formatStars(1234))
        assertEquals("25k", CatalogLogic.formatStars(25000))
        assertEquals("120k", CatalogLogic.formatStars(120400))
    }

    @Test
    fun normalizeAndCompareVersions() {
        assertEquals("1.4.2", CatalogLogic.normalizeVersion("v1.4.2-release"))
        assertEquals("1.0.15", CatalogLogic.normalizeVersion("locker-v1.0.15"))
        assertEquals("26.1", CatalogLogic.normalizeVersion("K9MAIL_26_1"))
        assertEquals("32.99", CatalogLogic.normalizeVersion("32.99s"))
        assertEquals("1.2", CatalogLogic.normalizeVersion("release-1.2"))
        assertEquals("", CatalogLogic.normalizeVersion("latest"))
        assertTrue(CatalogLogic.isUpdateAvailable("1.4.0", "v1.4.2"))
        assertTrue(CatalogLogic.isUpdateAvailable("1.9", "2.0.0"))
        assertTrue(CatalogLogic.isUpdateAvailable("1.0.14", "locker-v1.0.15"))
        assertFalse(CatalogLogic.isUpdateAvailable("v1.4.2", "1.4.2"))
        assertFalse(CatalogLogic.isUpdateAvailable("2.0.0", "1.9.9"))
        assertFalse(CatalogLogic.isUpdateAvailable("1.0.15", "locker-v1.0.15"))
    }

    @Test
    fun filterAppsSortsByStarsDescending() {
        val verified = StoreAppUi(
            app = StoreApp(
                id = "a/one",
                name = "FoldNotes",
                developer = "alice",
                category = "Productivity",
                iconUrl = "https://example.com/1.png",
                githubUrl = "https://github.com/a/one",
                version = "v1.0.0",
                apkUrl = "https://example.com/1.apk",
                stars = 500,
                trustScore = 88,
                trustTier = "verified",
            ),
            installState = AppInstallState.INSTALLED,
            installedVersion = "1.0.0",
        )
        val fresh = StoreAppUi(
            app = StoreApp(
                id = "b/two",
                name = "SnapVPN",
                developer = "bob",
                category = "Privacy",
                iconUrl = "https://example.com/2.png",
                githubUrl = "https://github.com/b/two",
                version = "v0.2.0",
                apkUrl = "https://example.com/2.apk",
                stars = 2400,
                trustScore = 46,
                trustTier = "fresh",
            ),
        )
        val list = listOf(verified, fresh)

        // All / Discover sorts strictly by GitHub stars descending.
        assertEquals(listOf(fresh, verified), CatalogLogic.filterApps(list, StoreTab.DISCOVER, "All", ""))
        assertEquals(listOf(verified), CatalogLogic.filterApps(list, StoreTab.TRUSTED, "All", ""))
        assertEquals(listOf(fresh), CatalogLogic.filterApps(list, StoreTab.NEW, "All", ""))
        assertEquals(listOf(verified), CatalogLogic.filterApps(list, StoreTab.INSTALLED, "All", ""))
        assertEquals(listOf(fresh), CatalogLogic.filterApps(list, StoreTab.DISCOVER, "Privacy", "snap"))
    }

    @Test
    fun updatesTabListsOnlyAppsWithNewerCatalogVersions() {
        val base = StoreApp(
            id = "a/one",
            name = "FoldNotes",
            developer = "alice",
            category = "Tools",
            iconUrl = "https://example.com/1.png",
            githubUrl = "https://github.com/a/one",
            version = "v2.0.0",
            apkUrl = "https://example.com/1.apk",
            stars = 12000,
            trustScore = 88,
            trustTier = "verified",
        )
        val installed = StoreAppUi(
            app = base,
            installState = AppInstallState.INSTALLED,
            installedVersion = "2.0.0",
            resolvedPackageName = "com.example.one",
        )
        val updatable = StoreAppUi(
            app = base.copy(id = "b/two", name = "SnapVPN", version = "v3.0.0"),
            installState = AppInstallState.UPDATE_AVAILABLE,
            installedVersion = "2.9.0",
            resolvedPackageName = "com.example.two",
        )
        val available = StoreAppUi(app = base.copy(id = "c/three", name = "Fresh App"))
        val all = listOf(installed, updatable, available)

        assertEquals(listOf(updatable), CatalogLogic.filterApps(all, StoreTab.UPDATES, "All", ""))
        assertEquals(1, CatalogLogic.updateAvailableCount(all))
        assertEquals(0, CatalogLogic.updateAvailableCount(listOf(installed, available)))
    }

    private fun testApp(
        id: String,
        name: String,
        category: String,
        stars: Int,
        trustScore: Int = 50,
        trustTier: String = "trusted",
        tagline: String = "",
        keywords: List<String> = emptyList(),
        starsPerDay: Double = 0.0,
        isNew: Boolean = false,
        state: AppInstallState = AppInstallState.NOT_INSTALLED,
    ): StoreAppUi = StoreAppUi(
        app = StoreApp(
            id = id,
            name = name,
            developer = "dev",
            tagline = tagline,
            category = category,
            iconUrl = "https://example.com/icon.png",
            githubUrl = "https://github.com/$id",
            version = "v1.0.0",
            apkUrl = "https://example.com/app.apk",
            stars = stars,
            trustScore = trustScore,
            trustTier = trustTier,
            keywords = keywords,
            starsPerDay = starsPerDay,
            isNew = isNew,
        ),
        installState = state,
    )

    @Test
    fun semanticSearchMatchesSynonymsAndKeywords() {
        val music = testApp("a/music", "TuneWave", "Music", 20000, tagline = "Stream audio songs", keywords = listOf("playlist"))
        val notes = testApp("b/notes", "MemoPad", "Productivity", 30000, tagline = "Capture ideas")
        val list = listOf(notes, music)

        // Hinglish query term expands to the music vocabulary.
        val gaane = CatalogLogic.filterApps(list, StoreTab.DISCOVER, "All", "gaane")
        assertEquals(listOf(music), gaane)

        // Keyword-field terms are searchable too.
        val playlist = CatalogLogic.filterApps(list, StoreTab.DISCOVER, "All", "playlist")
        assertEquals(listOf(music), playlist)
    }

    @Test
    fun trendingAndSafestSortModes() {
        val big = testApp("a/big", "BigApp", "Tools", 100000, trustScore = 60, starsPerDay = 1.0)
        val rising = testApp("b/rising", "RisingApp", "Tools", 11000, trustScore = 95, starsPerDay = 400.0)
        val list = listOf(big, rising)

        assertEquals(listOf(big, rising), CatalogLogic.filterApps(list, StoreTab.DISCOVER, "All", "", SortMode.TOP_STARS))
        assertEquals(listOf(rising, big), CatalogLogic.filterApps(list, StoreTab.DISCOVER, "All", "", SortMode.TRENDING))
        assertEquals(listOf(rising, big), CatalogLogic.filterApps(list, StoreTab.DISCOVER, "All", "", SortMode.SAFEST))
    }

    @Test
    fun recommendationsPreferInstalledCategories() {
        val installedMusic = testApp("a/installed", "OldTune", "Music", 20000, state = AppInstallState.INSTALLED)
        val musicPick = testApp("b/music2", "NewTune", "Music", 12000, trustScore = 80)
        val toolsPick = testApp("c/tools", "HandyTool", "Tools", 90000, trustScore = 100)
        val list = listOf(installedMusic, toolsPick, musicPick)

        val recs = CatalogLogic.recommendations(list)
        assertEquals(listOf(musicPick, toolsPick), recs)
        // Nothing installed yet -> no personalised row.
        assertEquals(emptyList<StoreAppUi>(), CatalogLogic.recommendations(listOf(musicPick, toolsPick)))
    }

    @Test
    fun newTabIncludesCatalogNewApps() {
        val freshByCatalog = testApp("a/new", "JustLanded", "Tools", 15000, trustTier = "verified", isNew = true)
        val old = testApp("b/old", "Oldfaithful", "Tools", 15000, trustTier = "verified")
        assertEquals(
            listOf(freshByCatalog),
            CatalogLogic.filterApps(listOf(old, freshByCatalog), StoreTab.NEW, "All", ""),
        )
    }
}
