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

    fun decorateWithInstallState(apps: List<StoreApp>): List<StoreAppUi> {
        val pm = context.packageManager
        return apps.map { app ->
            val pkg = app.packageName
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
                )
            }
        }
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
