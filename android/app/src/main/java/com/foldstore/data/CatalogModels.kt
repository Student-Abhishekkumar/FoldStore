package com.foldstore.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CatalogResponse(
    @SerialName("generated_at") val generatedAt: String = "",
    val count: Int = 0,
    val apps: List<StoreApp> = emptyList(),
)

@Serializable
data class StoreApp(
    val id: String,
    val name: String,
    val developer: String,
    val tagline: String = "",
    val category: String = "Tools",
    @SerialName("icon_url") val iconUrl: String,
    @SerialName("github_url") val githubUrl: String,
    val version: String,
    @SerialName("apk_url") val apkUrl: String,
    @SerialName("apk_size_mb") val apkSizeMb: Double = 0.0,
    @SerialName("apk_sha256") val apkSha256: String? = null,
    val license: String = "Custom",
    val stars: Int = 0,
    @SerialName("trust_score") val trustScore: Int = 0,
    @SerialName("trust_tier") val trustTier: String = "fresh",
    val checks: TrustChecks = TrustChecks(),
    @SerialName("package_name") val packageName: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val keywords: List<String> = emptyList(),
    @SerialName("stars_per_day") val starsPerDay: Double = 0.0,
    @SerialName("is_new") val isNew: Boolean = false,
)

@Serializable
data class TrustChecks(
    @SerialName("oss_license") val ossLicense: Boolean = false,
    val active: Boolean = false,
    @SerialName("apk_release") val apkRelease: Boolean = false,
    @SerialName("fdroid_listed") val fdroidListed: Boolean = false,
    val checksum: Boolean = false,
)

enum class StoreTab(val label: String) {
    DISCOVER("Discover"),
    TRUSTED("Trusted"),
    NEW("New"),
    UPDATES("Updates"),
    INSTALLED("Installed"),
}

enum class SortMode(val label: String) {
    TOP_STARS("Top rated"),
    TRENDING("Trending"),
    SAFEST("Safest"),
}

enum class AppInstallState {
    NOT_INSTALLED,
    INSTALLED,
    UPDATE_AVAILABLE,
}

data class StoreAppUi(
    val app: StoreApp,
    val installState: AppInstallState = AppInstallState.NOT_INSTALLED,
    val installedVersion: String? = null,
    /** Package name resolved from catalog metadata, install history, or cached APK. */
    val resolvedPackageName: String? = null,
)

/** A newer FoldStore release found on GitHub Releases (in-app self-update). */
data class SelfUpdateInfo(
    val version: String,
    val apkUrl: String,
    val sha256: String? = null,
    val notes: String = "",
)

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val body: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val digest: String? = null,
)
