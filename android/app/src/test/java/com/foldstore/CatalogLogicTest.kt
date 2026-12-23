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
}
