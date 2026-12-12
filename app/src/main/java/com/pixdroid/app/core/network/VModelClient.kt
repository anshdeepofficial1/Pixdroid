package com.pixdroid.app.core.network

import com.pixdroid.app.BuildConfig
import com.pixdroid.app.core.model.AdvancedSettings
import com.pixdroid.app.core.model.NetworkSettings
import com.pixdroid.app.core.model.UploadMethod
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
 * Contract source: https://vmodel.ai/docs/api (create/get task, credits).
 * VModel's public API requires files to be passed as HTTP URLs and does not
 * document an API-token file-upload endpoint. Output URLs may require the same Bearer token and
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
        method: UploadMethod,
        thirdPartyConsent: Boolean,
        onProgress: (sent: Long, total: Long) -> Unit = { _, _ -> }
    ): String = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() <= 0L) {
            throw ProviderException("BAD_FILE", "The selected image could not be read.", false)
        }
        val ext = extension.lowercase().replace(".", "").ifBlank { "png" }
        if (ext !in setOf("png", "jpg", "jpeg", "webp")) {
            throw ProviderException("BAD_FILE", "Unsupported image type for upload.", false)
        }
        if (method == UploadMethod.ASK_EVERY_TIME) {
            throw ProviderException("UPLOAD_METHOD_REQUIRED", "Choose an upload method before generation.", false)
        }
        if (method == UploadMethod.TEMPORARY_HOSTING) {
            if (!thirdPartyConsent) {
                throw ProviderException("UPLOAD_CONSENT_REQUIRED", "Temporary hosting requires your consent for this generation.", false)
            }
            return@withContext validateUploadedImageUrl(uploadTemporary(file, ext, onProgress))
        }
        throw ProviderException(
            "DIRECT_UPLOAD_UNSUPPORTED",
            "VModel's public API accepts image URLs but does not provide a documented direct-upload endpoint. Choose Temporary Image Hosting and allow the third-party upload.",
            false
        )
    }

    /** Confirms that the provider can receive a real HTTPS image URL before a paid task is submitted. */
    private fun validateUploadedImageUrl(value: String): String {
        val parsed = runCatching { URL(value) }.getOrNull()
            ?: throw ProviderException("UPLOAD_URL_INVALID", "The upload service returned an invalid image URL.", false)
        if (parsed.protocol != "https") {
            throw ProviderException("UPLOAD_URL_INVALID", "The uploaded image URL is not HTTPS.", false)
        }
        val request = Request.Builder().url(value).get()
            .header("Accept", "image/*")
            .header("Range", "bytes=0-31")
            .apply { if (isVModelHost(parsed.host)) header("Authorization", "Bearer ${token()}") }
            .build()
        client().newBuilder().followRedirects(true).build().newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ProviderException(
                    "UPLOAD_URL_UNREACHABLE",
                    "The image uploaded, but its URL could not be read (HTTP ${response.code}). Review Upload Method and retry.",
                    response.code == 429 || response.code >= 500,
                    httpStatus = response.code
                )
            }
            val type = response.body?.contentType()?.toString()
            if (type != null && !type.startsWith("image/", true) && !type.startsWith("application/octet-stream", true)) {
                throw ProviderException("UPLOAD_URL_NOT_IMAGE", "The upload URL returned $type instead of an image.", false)
            }
        }
        return value
    }

    /** Explicitly opted-in public-link temporary hosting; never receives the VModel key. */
    private suspend fun uploadTemporary(file: File, ext: String, onProgress: (Long, Long) -> Unit): String {
        val mime = when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            else -> "image/png"
        }.toMediaType()
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", "pixdroid.$ext", ProgressRequestBody(file, mime, onProgress))
            .build()
        val request = Request.Builder()
            .url("https://tmpfiles.org/api/v1/upload")
            .header("User-Agent", "Pixdroid/${BuildConfig.VERSION_NAME} (Android)")
            .post(body).build()
        val response = try {
            execute(request, retries = 0)
        } catch (e: ProviderException) {
            throw ProviderException("TEMP_UPLOAD", "Temporary hosting failed (${e.code}). Check connectivity and retry.", e.retryable)
        }
        val pageUrl = runCatching {
            JSONObject(response).optJSONObject("data")?.optString("url").orEmpty()
        }.getOrDefault("")
        val page = runCatching { URL(pageUrl) }.getOrNull()
        if (page == null || page.protocol != "https" || page.host != "tmpfiles.org") {
            throw ProviderException("TEMP_UPLOAD", "Temporary hosting returned an invalid upload page.", false)
        }
        val pageRequest = Request.Builder().url(pageUrl)
            .header("User-Agent", "Pixdroid/${BuildConfig.VERSION_NAME} (Android)")
            .get().build()
        val html = execute(pageRequest, retries = 0)
        val direct = Regex("""href=[\"'](https://tmpfiles\.org/dl/[^\"']+)[\"']""")
            .find(html)?.groupValues?.getOrNull(1)
            ?.replace("&amp;", "&")
            ?: throw ProviderException("TEMP_UPLOAD", "Temporary hosting did not return a direct image URL.", false)
        return direct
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
