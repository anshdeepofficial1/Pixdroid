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
import java.security.MessageDigest

data class ReleaseUpdate(val version: String, val apkUrl: String, val pageUrl: String, val notes: String)

class GitHubUpdater(private val context: Context) {
    private val client = OkHttpClient()

    suspend fun check(): ReleaseUpdate? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://api.github.com/repos/anshdeepofficial1/Pixdroid/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "Pixdroid/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("GitHub update check failed (HTTP ${response.code}).")
            val root = JSONObject(response.body.string())
            val version = root.getString("tag_name").removePrefix("v")
            if (compareVersions(version, BuildConfig.VERSION_NAME) <= 0) return@withContext null
            val assets = root.getJSONArray("assets")
            val apk = (0 until assets.length()).asSequence().map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk", true) }
                ?: error("The latest release does not contain an APK.")
            ReleaseUpdate(version, apk.getString("browser_download_url"), root.getString("html_url"), root.optString("body"))
        }
    }

    suspend fun downloadAndVerify(update: ReleaseUpdate): File = withContext(Dispatchers.IO) {
        val target = File(context.cacheDir, "updates/Pixdroid-${update.version}.apk")
        target.parentFile?.mkdirs()
        val part = File(target.absolutePath + ".part")
        val request = Request.Builder().url(update.apkUrl).header("User-Agent", "Pixdroid/${BuildConfig.VERSION_NAME}").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("APK download failed (HTTP ${response.code}).")
            part.outputStream().use { out -> response.body.byteStream().copyTo(out) }
        }
        if (part.length() < 100_000L) { part.delete(); error("Downloaded APK is unexpectedly small.") }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) error("Could not finalise the downloaded APK.")
        verifyArchive(target)
        target
    }

    private fun verifyArchive(apk: File) {
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val archive = context.packageManager.getPackageArchiveInfo(apk.absolutePath, flags)
            ?: error("Android could not read the downloaded APK.")
        if (archive.packageName != context.packageName) error("Update package mismatch: ${archive.packageName}.")
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        fun fingerprints(info: android.content.pm.SigningInfo?) = info?.apkContentsSigners
            ?.map { signature -> MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) } }
            ?.toSet().orEmpty()
        val current = fingerprints(installed.signingInfo)
        val incoming = fingerprints(archive.signingInfo)
        if (current.isEmpty() || incoming.isEmpty() || current != incoming) {
            apk.delete()
            error("Update signature does not match this installed Pixdroid build.")
        }
    }

    fun install(apk: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    private fun compareVersions(a: String, b: String): Int {
        val left = a.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val right = b.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        repeat(maxOf(left.size, right.size)) { index ->
            val result = (left.getOrElse(index) { 0 }).compareTo(right.getOrElse(index) { 0 })
            if (result != 0) return result
        }
        return 0
    }
}
