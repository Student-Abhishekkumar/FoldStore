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
    fun formatStars(stars: Int): String = when {        stars >= 1_000_000 -> String.format("%.1fM", stars / 1_000_000.0).removeSuffix(".0M") + if (stars % 1_000_000 == 0) "M" else ""
        stars >= 1_000 -> {
            val k = stars / 1_000.0
            if (k >= 100) "${k.toInt()}k" else String.format("%.1fk", k).replace(".0k", "k")
        }
        else -> stars.toString()
    }

    /** Star velocity for badges, e.g. 412.0 -> "412/day", 1911.0 -> "1.9k/day". */
    fun formatVelocity(perDay: Double): String = when {
        perDay >= 1000 -> String.format("%.1fk/day", perDay / 1000.0).replace(".0k/day", "k/day")
        else -> "${perDay.toInt()}/day"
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

    private val tokenPattern = Regex("[a-z0-9]+")

    /**
     * Small synonym expansion for semantic-ish search, including common
     * Hinglish terms. Original user terms always keep full weight;
     * expansions count less, so exact matches still rank first.
     */
    private val synonyms: Map<String, List<String>> = mapOf(
        "music" to listOf("audio", "song", "songs", "playlist", "player", "mp3"),
        "gaane" to listOf("music", "audio", "songs"),
        "song" to listOf("music", "audio", "playlist"),
        "photo" to listOf("photos", "gallery", "camera", "picture", "image"),
        "photos" to listOf("photo", "gallery", "camera", "picture", "image"),
        "picture" to listOf("photo", "gallery", "image"),
        "video" to listOf("player", "stream", "watch", "media"),
        "notes" to listOf("note", "memo", "journal"),
        "note" to listOf("notes", "memo", "journal"),
        "chat" to listOf("messenger", "message", "messages"),
        "message" to listOf("chat", "messenger", "messages"),
        "pay" to listOf("payment", "upi", "wallet", "finance", "money"),
        "payment" to listOf("pay", "upi", "wallet", "finance"),
        "money" to listOf("finance", "wallet", "payment", "expense", "pay"),
        "password" to listOf("vault", "authenticator", "security", "otp", "accounts"),
        "map" to listOf("maps", "location", "navigation", "gps"),
        "maps" to listOf("map", "location", "navigation", "gps"),
        "download" to listOf("downloader", "torrent", "fetch"),
        "read" to listOf("reader", "ebook", "books", "manga", "rss"),
        "book" to listOf("books", "reader", "ebook", "novel"),
        "books" to listOf("book", "reader", "ebook", "novel"),
        "game" to listOf("games", "emulator", "retro", "play"),
        "games" to listOf("game", "emulator", "retro", "play"),
        "file" to listOf("files", "explorer", "storage", "manager"),
        "files" to listOf("file", "explorer", "storage", "manager"),
        "alarm" to listOf("clock", "timer", "reminder"),
        "clock" to listOf("alarm", "timer", "reminder"),
        "camera" to listOf("photo", "gallery", "picture"),
        "vpn" to listOf("proxy", "privacy", "tunnel"),
        "keyboard" to listOf("ime", "typing", "input"),
    )

    private fun tokenize(text: String): List<String> =
        tokenPattern.findAll(text.lowercase()).map { it.value }.filter { it.length >= 2 }.toList()

    private fun expandedQueryTokens(query: String): Map<String, Double> {
        val weights = mutableMapOf<String, Double>()
        for (term in tokenize(query)) {
            weights[term] = (weights[term] ?: 0.0) + 1.0
            for (syn in synonyms[term].orEmpty()) {
                weights[syn] = (weights[syn] ?: 0.0) + 0.6
            }
        }
        return weights
    }

    private fun documentTokens(app: StoreApp): List<String> {
        val tokens = mutableListOf<String>()
        repeat(3) { tokens += tokenize(app.name) }
        repeat(2) { tokens += tokenize(app.category) }
        tokens += tokenize(app.tagline)
        tokens += tokenize(app.developer)
        app.keywords.forEach { tokens += tokenize(it) }
        return tokens
    }

    /**
     * TF-IDF cosine scores for [query] over [pool] (on-device, no model
     * download): rare terms matter more, name matches weigh most.
     */
    private fun semanticScores(pool: List<StoreAppUi>, query: String): Map<String, Double> {
        val qWeights = expandedQueryTokens(query)
        if (qWeights.isEmpty() || pool.isEmpty()) return emptyMap()
        val docs = pool.associate { it.app.id to documentTokens(it.app) }
        val docFreq = mutableMapOf<String, Int>()
        docs.values.forEach { doc -> doc.toSet().forEach { docFreq[it] = (docFreq[it] ?: 0) + 1 } }
        val n = pool.size.toDouble()
        fun idf(term: String): Double {
            val df = docFreq[term] ?: 0
            return kotlin.math.ln((n + 1.0) / (df + 0.5)) + 1.0
        }
        val qVector = qWeights.mapValues { (term, w) -> w * idf(term) }
        val qNorm = kotlin.math.sqrt(qVector.values.sumOf { it * it }).coerceAtLeast(1e-9)
        return pool.associate { item ->
            val doc = docs[item.app.id].orEmpty()
            if (doc.isEmpty()) {
                item.app.id to 0.0
            } else {
                val counts = doc.groupingBy { it }.eachCount()
                var dot = 0.0
                var normSq = 0.0
                for ((term, count) in counts) {
                    val tfidf = count.toDouble() * idf(term)
                    normSq += tfidf * tfidf
                    dot += tfidf * (qVector[term] ?: 0.0)
                }
                val score = dot / (kotlin.math.sqrt(normSq).coerceAtLeast(1e-9) * qNorm)
                item.app.id to score
            }
        }
    }

    /**
     * Filter apps by tab, category ("All" shows everyone), and query.
     * Blank query sorts by [sortMode]; a query runs TF-IDF semantic
     * ranking (with exact-substring fallback) and sorts by relevance.
     */
    fun filterApps(
        items: List<StoreAppUi>,
        tab: StoreTab,
        category: String,
        query: String,
        sortMode: SortMode = SortMode.TOP_STARS,
    ): List<StoreAppUi> {
        val q = query.trim().lowercase()
        val pool = items.filter { item ->
            val app = item.app
            val tabMatch = when (tab) {
                StoreTab.DISCOVER -> true
                StoreTab.TRUSTED -> app.trustTier == "verified" || app.trustScore >= 70
                StoreTab.NEW -> app.trustTier == "fresh" || app.isNew
                StoreTab.UPDATES -> item.installState == AppInstallState.UPDATE_AVAILABLE
                StoreTab.INSTALLED -> item.installState != AppInstallState.NOT_INSTALLED
            }
            if (!tabMatch) return@filter false
            category == "All" || app.category.equals(category, ignoreCase = true)
        }

        if (q.isEmpty()) {
            return when (sortMode) {
                SortMode.TOP_STARS -> pool.sortedWith(
                    compareByDescending<StoreAppUi> { it.app.stars }
                        .thenByDescending { it.app.trustScore }
                )
                SortMode.TRENDING -> pool.sortedWith(
                    compareByDescending<StoreAppUi> { it.app.starsPerDay }
                        .thenByDescending { it.app.stars }
                )
                SortMode.SAFEST -> pool.sortedWith(
                    compareByDescending<StoreAppUi> { it.app.trustScore }
                        .thenByDescending { it.app.stars }
                )
            }
        }

        val scores = semanticScores(pool, q)
        return pool.filter { item ->
            val app = item.app
            (scores[app.id] ?: 0.0) > 0.0 ||
                app.name.lowercase().contains(q) ||
                app.category.lowercase().contains(q) ||
                app.developer.lowercase().contains(q) ||
                app.tagline.lowercase().contains(q) ||
                app.keywords.any { it.lowercase().contains(q) }
        }.sortedWith(
            compareByDescending<StoreAppUi> { scores[it.app.id] ?: 0.0 }
                .thenByDescending { it.app.stars }
        )
    }

    /**
     * "Recommended for you": not-yet-installed apps scored by category
     * affinity with the user's installed apps, trust, star velocity and
     * novelty. Empty when nothing is installed yet (UI hides the row).
     */
    fun recommendations(items: List<StoreAppUi>, limit: Int = 10): List<StoreAppUi> {
        val installed = items.filter { it.installState != AppInstallState.NOT_INSTALLED }
        if (installed.isEmpty()) return emptyList()
        val affinity = installed.groupingBy { it.app.category.lowercase() }.eachCount()
        return items
            .filter { it.installState == AppInstallState.NOT_INSTALLED }
            .sortedWith(
                compareByDescending<StoreAppUi> { item ->
                    val app = item.app
                    (affinity[app.category.lowercase()] ?: 0) * 100.0 +
                        app.trustScore +
                        minOf(app.starsPerDay, 50.0) +
                        if (app.isNew) 10.0 else 0.0
                }.thenByDescending { it.app.stars }
            )
            .take(limit)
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
