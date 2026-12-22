package com.foldstore.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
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

    /**
     * Downloads the APK, verifies SHA-256 when provided, and launches Android's
     * native PackageInstaller confirmation screen.
     */
    suspend fun downloadAndInstall(
        app: StoreApp,
        onProgress: (Float) -> Unit,
    ): Result<Unit> {
        val safeName = app.id.replace("/", "_") + "_" +
            CatalogLogic.normalizeVersion(app.version).ifEmpty { "latest" } + ".apk"
        return downloadAndInstallApk(app.apkUrl, safeName, app.apkSha256, onProgress)
    }

    /** Downloads any APK from [sourceUrl], verifies SHA-256, and launches the installer. */
    suspend fun downloadAndInstallApk(
        sourceUrl: String,
        fileName: String,
        expectedSha256: String?,
        onProgress: (Float) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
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

            onProgress(1f)

            val apkUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                target,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }
    }
}
