package cn.wzu.jwxt.network

import cn.wzu.jwxt.data.WebDavConfig
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * 极简 WebDAV：PUT / GET（兼容坚果云等）。
 * 成绩助手备份文件名：wzu_scores_sync.json
 */
class WebDavClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    data class Result(
        val success: Boolean,
        val message: String,
        val body: String = "",
        val code: Int = 0,
    )

    fun put(config: WebDavConfig, filename: String, content: String): Result {
        if (!config.isConfigured) return Result(false, "请先配置 WebDAV")
        return try {
            val url = joinUrl(config.url, filename)
            val body = content.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(url)
                .put(body)
                .header("Authorization", Credentials.basic(config.user, config.pass))
                .header("User-Agent", UA)
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (resp.isSuccessful) Result(true, "上传成功", text, resp.code)
                else Result(false, "HTTP ${resp.code}: ${text.take(120)}", text, resp.code)
            }
        } catch (e: Exception) {
            Result(false, e.message ?: "上传失败")
        }
    }

    fun get(config: WebDavConfig, filename: String): Result {
        if (!config.isConfigured) return Result(false, "请先配置 WebDAV")
        return try {
            val url = joinUrl(config.url, filename)
            val req = Request.Builder()
                .url(url)
                .get()
                .header("Authorization", Credentials.basic(config.user, config.pass))
                .header("User-Agent", UA)
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                when {
                    resp.isSuccessful -> Result(true, "下载成功", text, resp.code)
                    resp.code == 404 -> Result(false, "云端暂无备份文件", code = 404)
                    else -> Result(false, "HTTP ${resp.code}: ${text.take(120)}", text, resp.code)
                }
            }
        } catch (e: Exception) {
            Result(false, e.message ?: "下载失败")
        }
    }

    companion object {
        /** 与成绩助手一致的主备份文件名 */
        const val LEGACY_LATEST = "wzu_scores_sync.json"
        const val ENCRYPTED_LATEST = "wzu_jwxt_sync.enc.json"
        private const val UA =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36"

        fun joinUrl(base: String, filename: String): String {
            val b = base.trim().let { if (it.endsWith("/")) it else "$it/" }
            return b + filename.trimStart('/')
        }
    }
}
