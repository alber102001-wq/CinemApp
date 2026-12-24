package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val apkUrl: String,
    val releaseNotes: String,
)

object AppUpdater {
    private const val REPO_SLUG = "/alber102001-wq/cinemapp/releases/download/"
    private const val RELEASES_API = "https://api.github.com/repos/alber102001-wq/CinemApp/releases?per_page=5"
    private const val MAX_JSON_BYTES = 512L * 1024L
    private const val MAX_APK_BYTES = 60L * 1024L * 1024L

    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .build()

    suspend fun checkForUpdate(currentVersion: String = BuildConfig.VERSION_NAME): AppUpdateInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(RELEASES_API)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "CinemApp/${BuildConfig.VERSION_NAME} (Android)")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.let { readLimitedString(it, MAX_JSON_BYTES) } ?: return@use null
                    val arr = JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val rel = arr.optJSONObject(i) ?: continue
                        if (rel.optBoolean("draft", false)) continue
                        val tag = rel.optString("tag_name").trim()
                        val remoteVer = extractNumericVersion(tag)
                        if (remoteVer.isEmpty()) continue
                        if (compareVersions(remoteVer, extractNumericVersion(currentVersion)) <= 0) {
                            return@use null
                        }
                        val assets = rel.optJSONArray("assets") ?: continue
                        var apkUrl: String? = null
                        for (j in 0 until assets.length()) {
                            val asset = assets.optJSONObject(j) ?: continue
                            val name = asset.optString("name")
                            val url = asset.optString("browser_download_url")
                            if (name.endsWith(".apk", ignoreCase = true) && isTrustedReleaseAssetUrl(url)) {
                                apkUrl = url
                                break
                            }
                        }
                        if (apkUrl != null) {
                            return@use AppUpdateInfo(
                                versionName = remoteVer,
                                tagName = tag,
                                apkUrl = apkUrl,
                                releaseNotes = rel.optString("body").trim().take(500),
                            )
                        }
                    }
                    null
                }
            }.getOrNull()
        }

    suspend fun downloadApk(
        context: Context,
        apkUrl: String,
        onProgress: (Float) -> Unit,
    ): File? = withContext(Dispatchers.IO) {
        if (!isTrustedReleaseAssetUrl(apkUrl)) return@withContext null
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val outFile = File(dir, "cinemapp-update.apk")
            val tmpFile = File(dir, "cinemapp-update.apk.tmp")

            val req = Request.Builder()
                .url(apkUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "CinemApp/${BuildConfig.VERSION_NAME} (Android)")
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                // Verify final redirected URL is still HTTPS on trusted GitHub / GitHubusercontent CDN
                val finalUrl = resp.request.url.toString()
                if (!isTrustedGithubCdnOrRepoUrl(finalUrl)) return@use null
                val body = resp.body ?: return@use null
                val totalBytes = body.contentLength()
                if (totalBytes > MAX_APK_BYTES) return@use null

                body.byteStream().use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                tmpFile.delete()
                                return@use null
                            }
                            output.write(buffer, 0, read)
                            if (totalBytes > 0L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
                if (!verifyDownloadedApkMatchesApp(context, tmpFile)) {
                    tmpFile.delete()
                    return@use null
                }
                if (!tmpFile.renameTo(outFile)) {
                    tmpFile.copyTo(outFile, overwrite = true)
                    tmpFile.delete()
                }
                outFile
            }
        }.getOrNull()
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createInstallPermissionIntent(context: Context): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            null
        }
    }

    fun createInstallApkIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    internal fun isTrustedReleaseAssetUrl(rawUrl: String): Boolean {
        if (!rawUrl.startsWith("https://", ignoreCase = true)) return false
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        val host = uri.host?.lowercase() ?: return false
        val path = uri.path?.lowercase() ?: return false
        return host == "github.com" && path.startsWith(REPO_SLUG) && path.endsWith(".apk")
    }

    internal fun isTrustedGithubCdnOrRepoUrl(rawUrl: String): Boolean {
        if (!rawUrl.startsWith("https://", ignoreCase = true)) return false
        val host = runCatching { URI(rawUrl).host?.lowercase() }.getOrNull() ?: return false
        return host == "github.com" ||
            host == "objects.githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    private fun readLimitedString(body: ResponseBody, maxBytes: Long): String? {
        if (body.contentLength() > maxBytes) return null
        body.byteStream().use { input ->
            val buf = ByteArray(8192)
            val out = ByteArrayOutputStream()
            var total = 0L
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                total += n
                if (total > maxBytes) return null
                out.write(buf, 0, n)
            }
            return out.toByteArray().toString(Charsets.UTF_8)
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyDownloadedApkMatchesApp(context: Context, apkFile: File): Boolean {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                PackageManager.GET_SIGNATURES
            }
            val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return@runCatching false
            if (archiveInfo.packageName != context.packageName) return@runCatching false

            val installedInfo = pm.getPackageInfo(context.packageName, flags)
            val archiveDigests = extractCertSha256(archiveInfo)
            val installedDigests = extractCertSha256(installedInfo)
            archiveDigests.isNotEmpty() && archiveDigests.any { it in installedDigests }
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun extractCertSha256(pkgInfo: android.content.pm.PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signInfo = pkgInfo.signingInfo ?: return emptySet()
            if (signInfo.hasMultipleSigners()) signInfo.apkContentsSigners else signInfo.signingCertificateHistory
        } else {
            pkgInfo.signatures
        } ?: return emptySet()
        return sigs.mapNotNull { sig ->
            runCatching {
                MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                    .joinToString("") { "%02x".format(it) }
            }.getOrNull()
        }.toSet()
    }

    internal fun extractNumericVersion(raw: String): String {
        val match = Regex("(\\d+(?:\\.\\d+)*)").find(raw) ?: return ""
        return match.groupValues[1]
    }

    internal fun compareVersions(a: String, b: String): Int {
        val pa = a.split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
