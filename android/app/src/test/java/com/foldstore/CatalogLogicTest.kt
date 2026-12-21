package com.foldstore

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
        assertTrue(CatalogLogic.isUpdateAvailable("1.4.0", "v1.4.2"))
        assertTrue(CatalogLogic.isUpdateAvailable("1.9", "2.0.0"))
        assertFalse(CatalogLogic.isUpdateAvailable("v1.4.2", "1.4.2"))
        assertFalse(CatalogLogic.isUpdateAvailable("2.0.0", "1.9.9"))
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
    fun filterAppsSearchesByPackageNameAndApkFileName() {
        val app = StoreAppUi(
            app = StoreApp(
                id = "c/three",
                name = "MyApp",
                developer = "carol",
                category = "Tools",
                iconUrl = "https://example.com/3.png",
                githubUrl = "https://github.com/c/three",
                version = "v1.0.0",
                apkUrl = "https://example.com/MyApp-release.apk",
                packageName = "com.example.myapp",
            ),
            installState = AppInstallState.NOT_INSTALLED,
        )
        val list = listOf(app)
        assertEquals(
            listOf(app),
            CatalogLogic.filterApps(list, StoreTab.DISCOVER, "All", "com.example.myapp"),
        )
        assertEquals(
            listOf(app),
            CatalogLogic.filterApps(list, StoreTab.DISCOVER, "All", "MyApp-release.apk"),
        )
        assertEquals(0, CatalogLogic.filterApps(list, StoreTab.DISCOVER, "All", "nope.apk").size)
    }
}
