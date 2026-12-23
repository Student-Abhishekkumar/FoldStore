package com.foldstore.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class ApkInstaller(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val apkDir = File(context.cacheDir, "apks").apply { mkdirs() }
    private val installedPrefs = context.getSharedPreferences("foldstore_installed", Context.MODE_PRIVATE)

    /**
     * Downloads the APK, verifies SHA-256 when provided, remembers its package name,
     * and launches Android's native PackageInstaller confirmation screen.
     */
    suspend fun downloadAndInstall(
        app: StoreApp,
        onProgress: (Float) -> Unit,
    ): Result<Unit> {
        val safeName = app.id.replace("/", "_") + "_" +
            CatalogLogic.normalizeVersion(app.version).ifEmpty { "latest" } + ".apk"
        return downloadVerifiedApk(app.apkUrl, safeName, app.apkSha256, onProgress)
            .mapCatching { apk ->
                if (!apk.packageName.isNullOrBlank()) {
                    installedPrefs.edit().putString(app.id, apk.packageName).apply()
                }
                launchInstaller(apk.file)
            }
    }

    /** Downloads any APK from [sourceUrl], verifies SHA-256, and launches the installer. */
    suspend fun downloadAndInstallApk(
        sourceUrl: String,
        fileName: String,
        expectedSha256: String?,
        onProgress: (Float) -> Unit,
    ): Result<Unit> = downloadVerifiedApk(sourceUrl, fileName, expectedSha256, onProgress)
        .mapCatching { apk -> launchInstaller(apk.file) }

    private data class VerifiedApk(
        val file: File,
        val packageName: String?,
        val versionName: String?,
    )

    private suspend fun downloadVerifiedApk(
        sourceUrl: String,
        fileName: String,
        expectedSha256: String?,
        onProgress: (Float) -> Unit,
    ): Result<VerifiedApk> = withContext(Dispatchers.IO) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(permIntent)
                error("Allow 'Install unknown apps' for FoldStore, then tap Install again.")
            }

            val safeName = fileName.replace("/", "_").replace("\\", "_").ifBlank { "update.apk" }
            val target = File(apkDir, safeName)

            val request = Request.Builder().url(sourceUrl).build()
            val digest = MessageDigest.getInstance("SHA-256")
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                val body = resp.body ?: error("Empty APK response")
                val total = body.contentLength()
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (total > 0) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }

            val expectedSha = expectedSha256?.trim()?.lowercase()
            if (expectedSha.isNullOrEmpty()) {
                target.delete()
                error("APK has no SHA-256 checksum — blocked for safety.")
            }
            val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
            if (actualSha != expectedSha) {
                target.delete()
                error("SHA-256 verification failed! APK was deleted for safety.")
            }

            val archiveInfo = readArchiveInfo(target)
            onProgress(1f)
            VerifiedApk(target, archiveInfo?.packageName, archiveInfo?.versionName)
        }
    }

    private fun readArchiveInfo(file: File): android.content.pm.PackageInfo? {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(file.absolutePath, 0)
        }
    }

    /**
     * Opens the system PackageInstaller session directly (instead of an implicit
     * ACTION_VIEW intent, which some devices resolve to a browser).
     */
    private fun launchInstaller(file: File) {
        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL,
        ).apply {
            setSize(file.length())
        }
        val sessionId = packageInstaller.createSession(params)
        val session = packageInstaller.openSession(sessionId)
        try {
            session.openWrite("base.apk", 0, file.length()).use { output ->
                file.inputStream().use { input -> input.copyTo(output) }
                session.fsync(output)
            }
            val resultIntent = Intent(context, InstallResultReceiver::class.java).apply {
                action = InstallResultReceiver.ACTION_INSTALL_RESULT
                putExtra(InstallResultReceiver.EXTRA_SESSION_ID, sessionId)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE
            } else {
                android.app.PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = android.app.PendingIntent.getBroadcast(
                context,
                sessionId,
                resultIntent,
                flags,
            )
            session.commit(pendingIntent.intentSender)
        } catch (t: Throwable) {
            session.abandon()
            throw t
        } finally {
            session.close()
        }
    }
}
