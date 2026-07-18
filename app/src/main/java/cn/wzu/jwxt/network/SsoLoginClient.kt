package cn.wzu.jwxt.network

import android.util.Base64
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.Security
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * 统一身份认证登录：source.wzu.edu.cn
 * 流程对齐学校前端 / 已有 Python·JS 实现：
 * GET login?service=zfiotlogin → 取 execution + AES key
 * → AES-ECB/PKCS7 加密密码 → POST 表单 → 跟随跳转拿到 jwxt Cookie
 */
class SsoLoginClient(
    private val client: OkHttpClient,
) {
    data class Result(
        val success: Boolean,
        val message: String,
        val jsessionId: String = "",
        val javajw: String = "",
    )

    fun login(username: String, password: String): Result {
        val user = username.trim()
        val pass = password
        if (user.isBlank() || pass.isBlank()) {
            return Result(false, "学号和密码不能为空")
        }

        return try {
            // 1) 登录页
            val pageReq = Request.Builder()
                .url(FULL_LOGIN_URL)
                .get()
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()

            val pageHtml: String
            client.newCall(pageReq).execute().use { resp ->
                pageHtml = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || pageHtml.isBlank()) {
                    return Result(false, "无法访问登录页 HTTP ${resp.code}")
                }
            }

            val execution = extractExecution(pageHtml)
            val cryptoKey = extractCryptoKey(pageHtml)
            if (execution.isBlank() || cryptoKey.isBlank()) {
                return Result(false, "无法获取登录参数(execution/key)，页面结构可能已变更")
            }

            val encPwd = aesEncryptEcbBase64(pass, cryptoKey)
                ?: return Result(false, "密码加密失败")

            // 2) 提交登录（允许跟随重定向到 jwxt SSO）
            val form = FormBody.Builder()
                .add("username", user)
                .add("password", encPwd)
                .add("type", "UsernamePassword")
                .add("_eventId", "submit")
                .add("geolocation", "")
                .add("execution", execution)
                .add("captcha_code", "")
                .add("croypto", cryptoKey)
                .build()

            val loginReq = Request.Builder()
                .url(FULL_LOGIN_URL)
                .post(form)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Origin", SSO_ORIGIN)
                .header("Referer", FULL_LOGIN_URL)
                .build()

            val finalUrl: String
            val loginBody: String
            client.newCall(loginReq).execute().use { resp ->
                loginBody = resp.body?.string().orEmpty()
                finalUrl = resp.request.url.toString()
            }

            if (loginBody.contains("密码错误") || loginBody.contains("用户名或密码错误")) {
                return Result(false, "账号或密码错误")
            }
            if (loginBody.contains("验证码") && loginBody.contains("错误")) {
                return Result(false, "需要验证码，请稍后再试或用 Cookie 登录")
            }
            // 仍停在统一认证页
            if ((finalUrl.contains("source.wzu.edu.cn") && finalUrl.contains("login")) ||
                (loginBody.contains("统一身份认证") && !finalUrl.contains("jwxt.wzu.edu.cn"))
            ) {
                return Result(false, "登录验证失败（可能需验证码或二次认证）")
            }

            // 3) 访问教务首页确认并收集 Cookie
            val homeReq = Request.Builder()
                .url(HOME_URL)
                .get()
                .header("User-Agent", USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml")
                .build()

            client.newCall(homeReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return Result(false, "登录后验证失败 HTTP ${resp.code}")
                }
                if (body.contains("source.wzu.edu.cn/login") || body.contains("login_slogin")) {
                    return Result(false, "登录后仍未进入教务，请检查账号或改用 Cookie")
                }
            }

            val jarCookies = client.cookieJar.loadForRequest(
                okhttp3.HttpUrl.Builder()
                    .scheme("https")
                    .host("jwxt.wzu.edu.cn")
                    .build(),
            )
            var jsession = ""
            var javajw = ""
            for (c in jarCookies) {
                when (c.name) {
                    "JSESSIONID" -> jsession = c.value
                    "javajw" -> javajw = c.value
                }
            }
            // 也扫 source 域上可能种的 cookie 路径差异：再 load jwglxt path
            val jar2 = client.cookieJar.loadForRequest(
                okhttp3.HttpUrl.Builder()
                    .scheme("https")
                    .host("jwxt.wzu.edu.cn")
                    .encodedPath("/jwglxt/")
                    .build(),
            )
            for (c in jar2) {
                when (c.name) {
                    "JSESSIONID" -> if (jsession.isBlank()) jsession = c.value
                    "javajw" -> if (javajw.isBlank()) javajw = c.value
                }
            }

            if (jsession.isBlank()) {
                return Result(false, "登录流程完成但未拿到 JSESSIONID")
            }

            Result(true, "登录成功", jsessionId = jsession, javajw = javajw)
        } catch (e: java.net.SocketTimeoutException) {
            Result(false, "连接超时")
        } catch (e: java.io.IOException) {
            Result(false, "网络错误: ${e.message}")
        } catch (e: Exception) {
            Result(false, "登录异常: ${e.message}")
        }
    }

    companion object {
        private const val SSO_ORIGIN = "https://source.wzu.edu.cn"
        private const val LOGIN_URL = "https://source.wzu.edu.cn/login"
        private const val SERVICE_URL = "https://jwxt.wzu.edu.cn/sso/zfiotlogin"
        val FULL_LOGIN_URL: String =
            "$LOGIN_URL?service=${java.net.URLEncoder.encode(SERVICE_URL, "UTF-8")}"
        const val HOME_URL = "https://jwxt.wzu.edu.cn/jwglxt/xtgl/index_initMenu.html"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        init {
            // 确保 BouncyCastle 可用（部分机型 AES/ECB 走 BC 更稳）
            try {
                val bc = org.bouncycastle.jce.provider.BouncyCastleProvider()
                if (Security.getProvider(bc.name) == null) {
                    Security.addProvider(bc)
                }
            } catch (_: Throwable) {
            }
        }

        fun extractExecution(html: String): String {
            Regex("""id\s*=\s*["']login-page-flowkey["'][^>]*>([^<]+)""")
                .find(html)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank()) return it }
            Regex("""name\s*=\s*["']execution["'][^>]*value\s*=\s*["']([^"']*)["']""")
                .find(html)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank()) return it }
            Regex("""value\s*=\s*["']([^"']*)["'][^>]*name\s*=\s*["']execution["']""")
                .find(html)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank()) return it }
            return ""
        }

        fun extractCryptoKey(html: String): String {
            Regex("""id\s*=\s*["']login-croypto["'][^>]*>([^<]+)""")
                .find(html)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank()) return it }
            Regex("""name\s*=\s*["']croypto["'][^>]*value\s*=\s*["']([^"']*)["']""")
                .find(html)?.groupValues?.get(1)?.trim()?.let { if (it.isNotBlank()) return it }
            return ""
        }

        /**
         * AES/ECB/PKCS5Padding，密钥为 Base64；输出 Base64 密文。
         * 与 CryptoJS AES.encrypt(..., ECB, Pkcs7).toString() / Python pad+AES.ECB 一致。
         */
        fun aesEncryptEcbBase64(password: String, keyBase64: String): String? {
            return try {
                val keyBytes = Base64.decode(keyBase64, Base64.DEFAULT)
                val cipher = try {
                    Cipher.getInstance("AES/ECB/PKCS5Padding", "BC")
                } catch (_: Exception) {
                    Cipher.getInstance("AES/ECB/PKCS5Padding")
                }
                cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"))
                val encrypted = cipher.doFinal(password.toByteArray(Charsets.UTF_8))
                Base64.encodeToString(encrypted, Base64.NO_WRAP)
            } catch (_: Exception) {
                null
            }
        }
    }
}
