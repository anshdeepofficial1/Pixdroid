package com.pixdroid.app.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import com.pixdroid.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class AppRelease(val version: String, val apkUrl: String, val bytes: Long)

object ReleaseUpdater {
    const val releasesPage = "https://github.com/anshdeepofficial1/Pixdroid/releases"
    private const val latest = "https://api.github.com/repos/anshdeepofficial1/Pixdroid/releases/latest"
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS).build()

    suspend fun check(): AppRelease? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(latest).header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Pixdroid-Android").build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "GitHub update check failed (HTTP ${response.code})." }
            val release = JSONObject(response.body?.string().orEmpty())
            val version = release.getString("tag_name").removePrefix("v")
            if (!isNewer(version, BuildConfig.VERSION_NAME)) return@withContext null
            val assets = release.getJSONArray("assets")
            val filename = "Pixdroid-v$version.apk"
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name") == filename) {
                    val expected = "$releasesPage/download/v$version/$filename"
                    check(asset.optString("browser_download_url") == expected) { "Unexpected APK location." }
                    return@withContext AppRelease(version, expected, asset.optLong("size"))
                }
            }
            error("The latest release has no matching Android APK.")
        }
    }

    @Suppress("DEPRECATION")
    suspend fun download(context: Context, release: AppRelease, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        check(release.bytes in 1L..200_000_000L) { "Unrecognized APK size." }
        val file = File(context.cacheDir, "pixdroid-update.apk")
        try {
            client.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { response ->
                check(response.isSuccessful) { "APK download failed (HTTP ${response.code})." }
                val body = response.body ?: error("Missing APK.")
                var received = 0L
                body.byteStream().use { input ->
                    file.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var previousPercent = -1
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            received += count
                            check(received <= release.bytes) { "APK exceeds its published size." }
                            output.write(buffer, 0, count)
                            val percent = (received * 100 / release.bytes).toInt()
                            if (percent != previousPercent) {
                                previousPercent = percent
                                progress(percent / 100f)
                            }
                        }
                    }
                }
                check(received == release.bytes) { "Incomplete APK download." }
            }
            val pm = context.packageManager
            val candidate = pm.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
                ?: error("The downloaded APK could not be verified.")
            val installed = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            check(candidate.packageName == installed.packageName && candidate.longVersionCode > installed.longVersionCode) {
                "This APK is not an upgrade for your installed app."
            }
            val currentCerts = installed.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet()
            val newCerts = candidate.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet()
            check(!currentCerts.isNullOrEmpty() && currentCerts == newCerts) {
                "Signing key mismatch. Android cannot upgrade this build without uninstalling. Your API key and data have not been changed."
            }
            file
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openInstallPermission(context: Context) {
        context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")))
    }
}

internal fun isNewer(candidate: String, installed: String): Boolean {
    fun parts(value: String): List<Int>? {
        val nums = value.substringBefore('-').split('.').map { it.toIntOrNull() ?: return null }
        return nums.takeIf { it.size == 3 && it.all { n -> n >= 0 } }
    }
    val a = parts(candidate) ?: return false
    val b = parts(installed) ?: return false
    for (i in 0..2) if (a[i] != b[i]) return a[i] > b[i]
    return false
}
