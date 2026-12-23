package com.foldstore.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.foldstore.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class CatalogRepository(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val cacheFile = File(context.filesDir, "catalog_cache.json")
    private val installedPrefs = context.getSharedPreferences("foldstore_installed", Context.MODE_PRIVATE)

    suspend fun loadCatalog(forceRefresh: Boolean = false): Result<CatalogResponse> =
        withContext(Dispatchers.IO) {
            // Always try a fresh fetch; fall back to the cached copy only when offline.
            // Try primary URL (emulator alias in debug, GitHub Pages in release), then fallback.
            val urls = listOf(BuildConfig.CATALOG_URL, BuildConfig.CATALOG_FALLBACK_URL).distinct()
            var lastError: Throwable? = null
            val failures = mutableListOf<String>()
            for (url in urls) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("Accept", "application/json")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            error("HTTP ${resp.code} from $url")
                        }
                        val body = resp.body?.string() ?: error("Empty catalog body")
                        val parsed = CatalogLogic.parseCatalog(body)
                        cacheFile.writeText(body)
                        return@withContext Result.success(parsed)
                    }
                } catch (t: Throwable) {
                    lastError = t
                    failures += "$url (${t.message ?: t.javaClass.simpleName})"
                }
            }

            // Offline fallback to last cached catalog.
            if (cacheFile.exists()) {
                runCatching { CatalogLogic.parseCatalog(cacheFile.readText()) }
                    .onSuccess { return@withContext Result.success(it) }
            }

            val detail = failures.joinToString("; ")
            Result.failure(
                IllegalStateException(
                    if (detail.isEmpty()) "Unable to load catalog" else "Failed to load catalog: $detail",
                    lastError,
                )
            )
        }

    /**
     * Checks GitHub Releases for a newer FoldStore build. Returns null when offline,
     * already up to date, or no installable APK asset is available.
     */
    suspend fun checkSelfUpdate(currentVersion: String): SelfUpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder()
                .url(BuildConfig.RELEASES_API_URL)
                .header("Accept", "application/vnd.github+json")
                .build()
            val releaseJson = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return@withContext null
            val release = CatalogLogic.json.decodeFromString(GitHubRelease.serializer(), releaseJson)
            val tag = release.tagName.trim()
            if (tag.isEmpty() || !CatalogLogic.isUpdateAvailable(currentVersion, tag)) {
                return@withContext null
            }
            val apkAsset = release.assets.firstOrNull { it.name.equals("app-release.apk", ignoreCase = true) }
                ?: release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
                ?: return@withContext null
            if (apkAsset.browserDownloadUrl.isBlank()) return@withContext null

            // Prefer GitHub's asset digest; fall back to the published .sha256 file.
            var sha = apkAsset.digest?.trim()?.lowercase()?.removePrefix("sha256:")
                ?.takeIf { it.length == 64 }
            if (sha == null) {
                val shaAsset = release.assets.firstOrNull { it.name.endsWith(".sha256", ignoreCase = true) }
                if (shaAsset != null && shaAsset.browserDownloadUrl.isNotBlank()) {
                    sha = fetchSha256(shaAsset.browserDownloadUrl)
                }
            }
            SelfUpdateInfo(
                version = tag,
                apkUrl = apkAsset.browserDownloadUrl,
                sha256 = sha,
                notes = release.body.orEmpty(),
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun fetchSha256(url: String): String? {
        return try {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val text = resp.body?.string().orEmpty()
                Regex("[0-9a-fA-F]{64}").find(text)?.value?.lowercase()
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun decorateWithInstallState(apps: List<StoreApp>): List<StoreAppUi> {
        val pm = context.packageManager
        return apps.map { app ->
            val pkg = resolvePackageName(app)
            if (pkg.isNullOrBlank()) {
                StoreAppUi(app = app)
            } else {
                val installedVersion = getInstalledVersion(pm, pkg)
                val state = when {
                    installedVersion == null -> AppInstallState.NOT_INSTALLED
                    CatalogLogic.isUpdateAvailable(installedVersion, app.version) ->
                        AppInstallState.UPDATE_AVAILABLE
                    else -> AppInstallState.INSTALLED
                }
                StoreAppUi(
                    app = app,
                    installState = state,
                    installedVersion = installedVersion,
                    resolvedPackageName = pkg,
                )
            }
        }
    }

    /**
     * Catalog package names come from F-Droid metadata when available. For GitHub-only
     * apps, use the package name recorded from the downloaded APK (or backfill it from
     * a cached APK) so Installed/Open detection works after an in-app install.
     */
    private fun resolvePackageName(app: StoreApp): String? {
        val fromCatalog = app.packageName?.takeIf { it.isNotBlank() }
        if (fromCatalog != null) return fromCatalog
        installedPrefs.getString(app.id, null)?.takeIf { it.isNotBlank() }?.let { return it }

        val fromCache = findPackageNameInCachedApk(app.id) ?: return null
        installedPrefs.edit().putString(app.id, fromCache).apply()
        return fromCache
    }

    private fun findPackageNameInCachedApk(appId: String): String? {
        val prefix = appId.replace("/", "_") + "_"
        val apkDir = File(context.cacheDir, "apks")
        val cached = apkDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith(prefix) && it.name.endsWith(".apk") }
            ?.maxByOrNull { it.lastModified() }
            ?: return null
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(cached.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(cached.absolutePath, 0)
        }
        return info?.packageName?.takeIf { it.isNotBlank() }
    }

    private fun getInstalledVersion(pm: PackageManager, packageName: String): String? {
        return try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            info.versionName
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }
}
