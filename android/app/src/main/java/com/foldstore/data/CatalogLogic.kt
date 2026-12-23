package com.foldstore.data

import kotlinx.serialization.json.Json

object CatalogLogic {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun parseCatalog(rawJson: String): CatalogResponse {
        return json.decodeFromString(CatalogResponse.serializer(), rawJson)
    }

    /**
     * Format GitHub star count compactly (e.g., 24795 -> "24.8k", 950 -> "950").
     */
    fun formatStars(stars: Int): String = when {
        stars >= 1_000_000 -> String.format("%.1fM", stars / 1_000_000.0).removeSuffix(".0M") + if (stars % 1_000_000 == 0) "M" else ""
        stars >= 1_000 -> {
            val k = stars / 1_000.0
            if (k >= 100) "${k.toInt()}k" else String.format("%.1fk", k).replace(".0k", "k")
        }
        else -> stars.toString()
    }

    // First dotted numeric version in a tag, allowing a leading "v" or a non-alphanumeric
    // separator before it, e.g. "v1.4.2-release", "locker-v1.0.15", "K9MAIL_26_1", "32.99s".
    private val versionPattern = Regex("""(?i)(?:^|[^a-z0-9]|v)(\d+(?:\.\d+)*)""")

    /**
     * Normalize version tags like "v1.4.2-release" -> "1.4.2" for update checks.
     */
    fun normalizeVersion(version: String?): String {
        if (version.isNullOrBlank()) return ""
        val candidate = version.trim().replace('_', '.')
        val match = versionPattern.find(candidate) ?: return ""
        return match.groupValues[1].trimEnd('.')
    }

    /**
     * Returns true if [remoteVersion] appears newer than [installedVersion].
     */
    fun isUpdateAvailable(installedVersion: String?, remoteVersion: String?): Boolean {
        val inst = normalizeVersion(installedVersion)
        val rem = normalizeVersion(remoteVersion)
        if (inst.isEmpty() || rem.isEmpty() || inst == rem) return false

        val instParts = inst.split(".").map { it.toIntOrNull() ?: 0 }
        val remParts = rem.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(instParts.size, remParts.size)
        for (i in 0 until maxLen) {
            val a = instParts.getOrElse(i) { 0 }
            val b = remParts.getOrElse(i) { 0 }
            if (b > a) return true
            if (b < a) return false
        }
        return false
    }

    /**
     * Filter apps by tab, category ("All" shows everyone), and query,
     * always sorted strictly by GitHub stars descending.
     */
    fun filterApps(
        items: List<StoreAppUi>,
        tab: StoreTab,
        category: String,
        query: String,
    ): List<StoreAppUi> {
        val q = query.trim().lowercase()
        return items.filter { item ->
            val app = item.app
            val tabMatch = when (tab) {
                StoreTab.DISCOVER -> true
                StoreTab.TRUSTED -> app.trustTier == "verified" || app.trustScore >= 70
                StoreTab.NEW -> app.trustTier == "fresh"
                StoreTab.UPDATES -> item.installState == AppInstallState.UPDATE_AVAILABLE
                StoreTab.INSTALLED -> item.installState != AppInstallState.NOT_INSTALLED
            }
            if (!tabMatch) return@filter false

            val catMatch = category == "All" || app.category.equals(category, ignoreCase = true)
            if (!catMatch) return@filter false

            if (q.isEmpty()) return@filter true
            app.name.lowercase().contains(q) ||
                app.category.lowercase().contains(q) ||
                app.developer.lowercase().contains(q)
        }.sortedWith(
            compareByDescending<StoreAppUi> { it.app.stars }
                .thenByDescending { it.app.trustScore }
        )
    }

    /** Number of installed apps that have a newer catalog version ready to install. */
    fun updateAvailableCount(items: List<StoreAppUi>): Int =
        items.count { it.installState == AppInstallState.UPDATE_AVAILABLE }

    fun rankLabel(tier: String): String = when (tier) {
        "verified" -> "S-RANK"
        "trusted" -> "A-RANK"
        "fresh" -> "NEW"
        else -> "B"
    }

    fun trustLabel(tier: String): String = when (tier) {
        "verified" -> "Verified"
        "trusted" -> "Trusted"
        "fresh" -> "Fresh"
        else -> "Unverified"
    }
}
