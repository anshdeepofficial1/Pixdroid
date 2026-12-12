package com.pixdroid.app.core.network

import com.pixdroid.app.core.model.AdvancedSettings
import com.pixdroid.app.core.model.NetworkSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * VModel HTTP client.
 *
 * Contract source: https://vmodel.ai/docs/api (create/get task, credits) plus the
 * provider's own web client upload handshake:
 *   GET  /api/common/v1/upload/{ext} -> { result: { file_url, put_url } }
 *   PUT  {put_url}  (raw bytes, empty Content-Type) -> the input URL
 *
 * VModel only accepts image inputs as HTTPS URLs, so the handshake above is the
 * experimental key-only upload path; it may not be exposed to API accounts. Output URLs may require the same Bearer token and
 * are only ever given credentials when the host is vmodel.ai (or a subdomain).
 */
class VModelClient(
    private val tokenProvider: () -> String?,
    private val configProvider: () -> AdvancedSettings,
    private val networkProvider: () -> NetworkSettings
) {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun client(retryConnections: Boolean = true): OkHttpClient {
        val net = networkProvider()
        return OkHttpClient.Builder()
            .connectTimeout(net.connectTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(net.downloadTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .writeTimeout(net.uploadTimeoutMs.toLong(), TimeUnit.MILLISECONDS)
            .callTimeout((net.downloadTimeoutMs + net.uploadTimeoutMs).toLong(), TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(retryConnections)
            .followRedirects(false)
            .build()
    }

    private fun token(): String =
        tokenProvider()?.takeIf { it.isNotBlank() }
            ?: throw ProviderException("NO_KEY", "Add your VModel API key in Settings → Advanced → API Configuration.", false)

    private fun sanitizedBase(): String {
        val raw = configProvider().baseUrl.trim().trimEnd('/')
        val url = runCatching { URL(raw) }.getOrElse {
            throw ProviderException("BAD_ENDPOINT", "Provider endpoint is not a valid URL.", false)
        }
        if (url.protocol != "https" || !isVModelHost(url.host)) {
            throw ProviderException(
                "BAD_ENDPOINT",
                "For safety the endpoint must be HTTPS on vmodel.ai or a vmodel.ai subdomain.",
                false
            )
        }
        return raw
    }

    private fun isVModelHost(host: String): Boolean =
        host == "vmodel.ai" || host.endsWith(".vmodel.ai")

    private fun validatedVersion(): String {
        val version = configProvider().modelVersion.trim()
        if (!version.matches(Regex("^[a-f0-9]{64}$"))) {
            throw ProviderException(
                "BAD_MODEL",
                "Model version must be a 64-character lowercase hex identifier.",
                false
            )
        }
        return version
    }

    // ---- Core HTTP ---------------------------------------------------------

    private suspend fun execute(
        request: Request,
        retries: Int = networkProvider().retryLimit,
        allowNotFound: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        var attempt = 0
        var lastError: ProviderException? = null
        val baseDelay = networkProvider().backoffBaseMs.toLong()
        while (attempt <= retries) {
            try {
                client(request.method != "POST" || retries > 0).newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful) return@withContext body

                    val providerCode = parseProviderCode(body)
                    val message = parseProviderMessage(body)
                    val code = providerCode ?: response.code
                    val ex = ProviderException(
                        code = code.toString(),
                        message = message.ifBlank { defaultMessage(response.code) },
                        retryable = response.code == 429 || response.code >= 500,
                        httpStatus = response.code,
                        insufficientCredits = response.code == 402 || code == 402,
                        invalidKey = response.code == 401 || response.code == 403
                    )
                    if (allowNotFound && response.code == 404) return@withContext body
                    if (!ex.retryable || attempt == retries) throw ex
                    lastError = ex
                    val retryAfter = response.header("Retry-After")?.toLongOrNull()?.times(1000)
                    delay(retryAfter ?: (baseDelay * (1L shl attempt.coerceAtMost(5))))
                }
            } catch (io: IOException) {
                val ex = ProviderException(
                    code = "NETWORK",
                    message = "Could not reach VModel. Check your connection and try again.",
                    retryable = true
                )
                lastError = ex
                if (attempt == retries) throw ex
                delay(baseDelay * (1L shl attempt.coerceAtMost(5)))
            }
            attempt++
        }
        throw lastError ?: ProviderException("UNKNOWN", "The provider request failed.", true)
    }

    private fun parseProviderCode(body: String): Int? =
        runCatching { JSONObject(body).optInt("code", 0).takeIf { it != 0 } }.getOrNull()

    private fun parseProviderMessage(body: String): String = runCatching {
        val message = JSONObject(body).opt("message")
        when (message) {
            is JSONObject -> message.optString("en").ifBlank { message.toString() }
            is String -> message
            null -> ""
            else -> message.toString()
        }
    }.getOrElse { "" }

    private fun defaultMessage(http: Int): String = when (http) {
        400 -> "The provider rejected the request parameters."
        401 -> "Your VModel API key was rejected. Check it in API Configuration."
        402 -> "Insufficient VModel credits for this task."
        403 -> "VModel denied access. The key may be invalid or restricted."
        404 -> "The requested provider resource was not found."
        408 -> "The provider timed out while processing the request."
        429 -> "VModel rate limit reached. The app will retry with backoff."
        in 500..599 -> "VModel is temporarily unavailable. The app will retry."
        else -> "VModel returned HTTP $http."
    }

    private fun parseResult(body: String): JSONObject {
        val root = runCatching { JSONObject(body) }.getOrElse {
            throw ProviderException("BAD_RESPONSE", "VModel returned an unreadable response.", true)
        }
        val code = root.optInt("code", 0)
        val result = root.opt("result")
        if (code != 200 || result == null) {
            if (result is JSONObject && root.has("task_id")) return result
            throw ProviderException(
                code.toString(),
                parseProviderMessage(body).ifBlank { defaultMessage(code) },
                retryable = code == 408 || code == 429 || code >= 500,
                insufficientCredits = code == 402,
                invalidKey = code == 401 || code == 403
            )
        }
        // The get-task endpoint nests the prediction directly under result.
        return if (result is JSONObject) result else JSONObject().put("value", result)
    }

    // ---- Account -----------------------------------------------------------

    suspend fun credits(): Double = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("${sanitizedBase()}/api/users/v1/account/credits/left")
            .header("Authorization", "Bearer ${token()}")
            .post("{}".toRequestBody(jsonMedia))
            .build()
        val body = execute(request)
        val root = runCatching { JSONObject(body) }.getOrElse {
            throw ProviderException("BAD_RESPONSE", "Could not read the credit response.", true)
        }
        if (root.optInt("code", 0) != 200) {
            throw ProviderException(
                root.optInt("code", 0).toString(),
                parseProviderMessage(body).ifBlank { "Could not read credits." },
                retryable = false,
                insufficientCredits = root.optInt("code", 0) == 402,
                invalidKey = root.optInt("code", 0) == 401 || root.optInt("code", 0) == 403
            )
        }
        root.opt("result")?.toString()?.toDoubleOrNull()
            ?: throw ProviderException("BAD_RESPONSE", "Credit value missing from response.", false)
    }

    // ---- Upload ------------------------------------------------------------

    /**
     * Uploads a local file using VModel's signed pre-signed PUT handshake.
     * @return the HTTPS URL to pass as `input_image` / `ref_image`.
     */
    suspend fun upload(
        file: File,
        extension: String,
        onProgress: (sent: Long, total: Long) -> Unit = { _, _ -> }
    ): String = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() <= 0L) {
            throw ProviderException("BAD_FILE", "The selected image could not be read.", false)
        }
        val ext = extension.lowercase().replace(".", "").ifBlank { "png" }
        if (ext !in setOf("png", "jpg", "jpeg", "webp")) {
            throw ProviderException("BAD_FILE", "Unsupported image type for upload.", false)
        }
        if (configProvider().temporaryUpload) {
            if (!configProvider().temporaryHostAccepted) throw ProviderException("UPLOAD_CONSENT", "New temporary hosting requires your consent. Review Settings → Advanced → API configuration.", false)
            return@withContext uploadTemporary(file, ext, onProgress)
        }
        val handshake = Request.Builder()
            .url("${sanitizedBase()}/api/common/v1/upload/$ext")
            .header("Authorization", "Bearer ${token()}")
            .get()
            .build()
        val result = try {
            parseResult(execute(handshake))
        } catch (e: ProviderException) {
            if (e.httpStatus == 404 || e.code == "404") {
                throw ProviderException(
                    "UPLOAD_404",
                    "Direct VModel upload endpoint is unavailable. Use Fix upload and retry to choose temporary hosting.",
                    false, httpStatus = 404
                )
            }
            if (e.httpStatus in setOf(401, 403) || e.code in setOf("401", "403")) {
                throw ProviderException("UPLOAD_AUTH", "VModel denied direct image upload. A working credit balance does not grant upload permission. Check your account's upload access.", false, httpStatus = e.httpStatus)
            }
            throw e
        }
        val putUrl = result.optString("put_url")
        val fileUrl = result.optString("file_url")
        if (putUrl.isBlank() || fileUrl.isBlank()) {
            throw ProviderException("UPLOAD_FAILED", "VModel did not return an upload target.", true)
        }
        val put = runCatching { URL(putUrl) }.getOrNull()
            ?: throw ProviderException("UPLOAD_FAILED", "VModel returned an invalid upload URL.", false)
        if (put.protocol != "https") {
            throw ProviderException("UPLOAD_FAILED", "Upload target was not HTTPS.", false)
        }

        val progressBody = ProgressRequestBody(file, null, onProgress)
        val putRequest = Request.Builder()
            .url(putUrl)
            .put(progressBody)
            .header("Content-Type", "")
            .build()
        // Pre-signed storage URLs are fetched without the bearer token.
        client().newCall(putRequest).execute().use { response ->
            if (!response.isSuccessful) {
                throw ProviderException(
                    "UPLOAD_FAILED",
                    "Upload failed with HTTP ${response.code}. Check your connection and retry.",
                    retryable = response.code == 429 || response.code >= 500,
                    httpStatus = response.code
                )
            }
        }
        if (!fileUrl.startsWith("https://")) {
            throw ProviderException("UPLOAD_FAILED", "VModel returned a non-HTTPS image URL.", false)
        }
        fileUrl
    }

    /** Explicit consent is required for a new host. Neither API keys nor prompts are sent. */
    private suspend fun uploadTemporary(file: File, ext: String, onProgress: (Long, Long) -> Unit): String = withContext(Dispatchers.IO) {
        val mime = when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            else -> "image/png"
        }.toMediaType()
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("expire", "3600")
            .addFormDataPart("file", "pixdroid.$ext", ProgressRequestBody(file, mime, onProgress))
            .build()
        val request = Request.Builder().url("https://tmpfiles.org/api/v1/upload")
            .header("User-Agent", "Pixdroid/1.0.5").post(body).build()
        val response = try { execute(request, retries = 0) }
        catch (e: ProviderException) {
            throw ProviderException("TEMP_UPLOAD", "Temporary host rejected the upload (${e.httpStatus ?: e.code}). No generation request was submitted. Check the hosting service or your connection.", e.retryable, e.httpStatus)
        }
        val landing = runCatching { JSONObject(response).getJSONObject("data").getString("url") }.getOrNull()
            ?: throw ProviderException("TEMP_UPLOAD", "Temporary host returned no image link.", false)
        val page = runCatching { URL(landing) }.getOrNull()
        if (page == null || page.protocol != "https" || page.host != "tmpfiles.org" || page.userInfo != null) {
            throw ProviderException("TEMP_UPLOAD", "Temporary host returned an invalid link.", false)
        }
        val rawUrl = if (page.path.startsWith("/dl/")) landing else {
            val html = try { execute(Request.Builder().url(landing).get().build(), retries = 0) }
            catch (e: ProviderException) { throw ProviderException("TEMP_LINK", "Could not open the uploaded image link.", e.retryable, e.httpStatus) }
            extractTmpFilesLink(html) ?: throw ProviderException("TEMP_LINK", "Temporary host did not provide a direct image link.", false)
        }
        // Confirm the URL resolves to the actual image, not a landing/error page, before any paid submission.
        try {
            val n = minOf(16L, file.length()).toInt()
            val expected = ByteArray(n)
            java.io.DataInputStream(file.inputStream()).use { it.readFully(expected) }
            client(false).newCall(Request.Builder().url(rawUrl).header("Range", "bytes=0-${n - 1}").get().build()).execute().use { r ->
                val type = r.body?.contentType()?.toString().orEmpty()
                if (!r.isSuccessful || !(type.startsWith("image/") || type.startsWith("application/octet-stream")) ||
                    r.body?.source()?.readByteArray(n.toLong())?.contentEquals(expected) != true) {
                    throw ProviderException("TEMP_LINK", "The uploaded link does not return the original image. No credits were used for generation.", false, r.code)
                }
            }
        } catch (e: IOException) { throw ProviderException("TEMP_LINK", "Could not verify the uploaded image link. No generation request was submitted.", true) }
        rawUrl
    }

    // ---- Tasks -------------------------------------------------------------

    data class CreateTaskResult(val taskId: String, val taskCost: Double?)

    suspend fun createTask(input: JSONObject): CreateTaskResult = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("version", validatedVersion())
            .put("input", input)
        val request = Request.Builder()
            .url("${sanitizedBase()}/api/tasks/v1/create")
            .header("Authorization", "Bearer ${token()}")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        val result = try {
            parseResult(execute(request, retries = 0))
        } catch (e: ProviderException) {
            if (e.httpStatus == 404 || e.code == "404") {
                throw ProviderException("MODEL_404", "V-Editor create endpoint or model version was not found (404).", false)
            }
            if (e.retryable) {
                throw ProviderException("SUBMIT_UNCERTAIN", "Submission response was lost or unclear. Check your VModel account before starting a new paid request.", false)
            }
            throw e
        }
        val taskId = result.optString("task_id")
        if (taskId.isBlank()) {
            throw ProviderException("SUBMIT_UNCERTAIN", "VModel did not return a task ID. Check your account before retrying.", false)
        }
        CreateTaskResult(taskId, result.opt("task_cost")?.toString()?.toDoubleOrNull())
    }

    suspend fun getTask(taskId: String): ProviderTask = withContext(Dispatchers.IO) {
        if (!taskId.matches(Regex("^[A-Za-z0-9_-]{3,128}$"))) {
            throw ProviderException("BAD_TASK", "Invalid provider task identifier.", false)
        }
        val request = Request.Builder()
            .url("${sanitizedBase()}/api/tasks/v1/get/$taskId")
            .header("Authorization", "Bearer ${token()}")
            .get()
            .build()
        val result = try { parseResult(execute(request)) } catch (e: ProviderException) {
            if (e.httpStatus == 404 || e.code == "404") {
                throw ProviderException("TASK_404", "VModel could not find the submitted task (404).", false)
            }
            throw e
        }
        parseProviderTask(result, taskId)
    }

    // ---- Download ----------------------------------------------------------

    data class DownloadResult(val bytes: Long, val contentType: String?, val file: File)

    /**
     * Streams a result to disk. Credentials are only attached when the URL host is
     * vmodel.ai, so a tampered output URL cannot exfiltrate the API token.
     */
    suspend fun download(
        url: String,
        destination: File,
        onProgress: (received: Long, total: Long) -> Unit = { _, _ -> }
    ): DownloadResult = withContext(Dispatchers.IO) {
        val parsed = runCatching { URL(url) }.getOrNull()
            ?: throw ProviderException("BAD_URL", "The result URL is invalid.", false)
        if (parsed.protocol != "https") {
            throw ProviderException("BAD_URL", "Result download was not HTTPS.", false)
        }
        destination.parentFile?.mkdirs()
        val part = File(destination.parentFile, destination.name + ".part")
        if (part.exists()) part.delete()

        val builder = Request.Builder().url(url).get().header("Accept", "image/*")
        if (isVModelHost(parsed.host)) {
            builder.header("Authorization", "Bearer ${token()}")
        }
        client().newBuilder().followRedirects(true).followSslRedirects(false).build().newCall(builder.build()).execute().use { response: Response ->
            if (!response.isSuccessful) {
                throw ProviderException(
                    if (response.code == 404) "EXPIRED_URL" else response.code.toString(),
                    if (response.code == 404 || response.code == 403)
                        "The result link expired or was rejected. Refreshing the task usually fixes this."
                    else "Download failed with HTTP ${response.code}.",
                    retryable = response.code == 429 || response.code >= 500,
                    httpStatus = response.code
                )
            }
            val body = response.body ?: throw ProviderException("BAD_RESPONSE", "Empty download body.", true)
            val contentType = body.contentType()?.toString()
            if (contentType != null && !contentType.startsWith("image/", ignoreCase = true) &&
                !contentType.startsWith("application/octet-stream", ignoreCase = true)
            ) {
                throw ProviderException("BAD_FILE", "Provider returned $contentType instead of an image.", false)
            }
            val total = body.contentLength()
            var received = 0L
            part.outputStream().use { out ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        received += read
                        onProgress(received, total)
                    }
                    out.flush()
                }
            }
            if (received <= 0L || (total > 0 && received != total)) {
                part.delete()
                throw ProviderException("BAD_FILE", "Downloaded file was empty or incomplete.", true)
            }
            if (!part.renameTo(destination)) {
                part.delete()
                throw ProviderException("STORAGE", "Could not finalise the download.", true)
            }
            DownloadResult(received, contentType, destination)
        }
    }
}

data class ProviderTask(
    val taskId: String,
    val status: String,
    val output: List<String>,
    val error: String?,
    val totalTime: Double
)

class ProviderException(
    val code: String,
    override val message: String,
    val retryable: Boolean,
    val httpStatus: Int? = null,
    val insufficientCredits: Boolean = false,
    val invalidKey: Boolean = false
) : Exception(message)

/** Parses the get-task `result` object. Extracted so response handling is unit-testable. */
internal fun parseProviderTask(result: JSONObject, fallbackTaskId: String): ProviderTask =
    ProviderTask(
        taskId = result.optString("task_id", fallbackTaskId),
        status = result.optString("status", "starting").lowercase(java.util.Locale.ROOT),
        output = result.optJSONArray("output")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf(String::isNotBlank) }
        }.orEmpty(),
        error = result.optString("error").takeIf { it.isNotBlank() && it != "null" },
        totalTime = result.optDouble("total_time", 0.0)
    )

internal fun extractTmpFilesLink(html: String): String? =
    Regex("""(?:src|href)\s*=\s*["'](https://tmpfiles\.org/dl/[^"'\s]+)["']""", RegexOption.IGNORE_CASE)
        .findAll(html).map { it.groupValues[1].replace("&amp;", "&") }.firstOrNull { link ->
            runCatching { URL(link).let { it.protocol == "https" && it.host == "tmpfiles.org" && it.userInfo == null && it.path.startsWith("/dl/") } }.getOrDefault(false)
        }
