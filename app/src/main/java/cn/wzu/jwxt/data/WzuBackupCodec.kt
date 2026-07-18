package cn.wzu.jwxt.data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 与成绩助手 (android-app) WebDAV 备份兼容。
 *
 * 旧格式（明文 JSON，可被成绩助手 restoreFromPayload）：
 * {
 *   "wzu_accounts": "[{id,username,display},...]",
 *   "wzu_active_account_id": "学号",
 *   "wzu_acc_{id}_credentials": base64('{"u":"...","p":"..."}'),
 *   "wzu_acc_{id}_logged_in": "true",
 *   ...
 * }
 *
 * 新格式（可选加密信封，仅本 App）：
 * { "format":"wzu_jwxt_enc_v1", "salt":"...", "iv":"...", "cipher":"..." }
 * 解密后内层仍是旧格式 JSON。
 */
object WzuBackupCodec {

    data class ParsedBackup(
        val accounts: List<SavedAccount>,
        val activeId: String,
        val rawKeys: Map<String, String> = emptyMap(),
    )

    /** 导出为成绩助手可识别的明文 payload 字符串 */
    fun exportLegacyPlain(accounts: List<SavedAccount>, activeId: String): String {
        val root = JSONObject()
        val arr = JSONArray()
        accounts.forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id.ifBlank { a.username.lowercase() })
                    .put("username", a.username)
                    .put("display", a.displayName.ifBlank { a.username }),
            )
        }
        root.put("wzu_accounts", arr.toString())
        val active = activeId.ifBlank { accounts.firstOrNull()?.id.orEmpty() }
        if (active.isNotBlank()) {
            root.put("wzu_active_account_id", active)
        }
        accounts.forEach { a ->
            val id = a.id.ifBlank { a.username.lowercase() }
            if (a.password.isNotBlank()) {
                val credJson = JSONObject()
                    .put("u", a.username)
                    .put("p", a.password)
                    .toString()
                val b64 = Base64.encodeToString(
                    credJson.toByteArray(StandardCharsets.UTF_8),
                    Base64.NO_WRAP,
                )
                root.put("wzu_acc_${id}_credentials", b64)
                root.put("wzu_acc_${id}_logged_in", "true")
            }
        }
        // 标记来源，成绩助手会忽略未知键
        root.put("wzu_export_client", "jwxtnx")
        root.put("wzu_export_version", 1)
        return root.toString()
    }

    /**
     * 解析备份：自动识别
     * 1) 加密信封
     * 2) 成绩助手明文 localStorage dump
     */
    fun parse(
        raw: String,
        passphrase: String = "",
    ): ParsedBackup {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) error("备份为空")

        val text = if (looksEncrypted(trimmed)) {
            require(passphrase.isNotBlank()) { "该备份已加密，请填写备份口令" }
            decryptEnvelope(trimmed, passphrase)
        } else {
            trimmed
        }

        val root = JSONObject(text)
        // 加密内层或明文都应按 legacy 解析
        return parseLegacyObject(root)
    }

    fun looksEncrypted(raw: String): Boolean {
        return try {
            val o = JSONObject(raw.trim())
            o.optString("format") == "wzu_jwxt_enc_v1" && o.has("cipher")
        } catch (_: Exception) {
            false
        }
    }

    fun looksLegacy(raw: String): Boolean {
        return try {
            val o = JSONObject(raw.trim())
            o.has("wzu_accounts") || o.keys().asSequence().any { it.startsWith("wzu_") }
        } catch (_: Exception) {
            false
        }
    }

    /** 可选：用口令把 legacy 明文再包一层 */
    fun wrapEncrypted(legacyPlain: String, passphrase: String): String {
        require(passphrase.isNotBlank()) { "加密口令不能为空" }
        val salt = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        val iv = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, key, IvParameterSpec(iv))
        val encrypted = cipher.doFinal(legacyPlain.toByteArray(StandardCharsets.UTF_8))
        return JSONObject()
            .put("format", "wzu_jwxt_enc_v1")
            .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            .put("cipher", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .toString()
    }

    private fun decryptEnvelope(raw: String, passphrase: String): String {
        val o = JSONObject(raw)
        val salt = Base64.decode(o.getString("salt"), Base64.DEFAULT)
        val iv = Base64.decode(o.getString("iv"), Base64.DEFAULT)
        val cipherBytes = Base64.decode(o.getString("cipher"), Base64.DEFAULT)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, key, IvParameterSpec(iv))
        val plain = cipher.doFinal(cipherBytes)
        return String(plain, StandardCharsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 100_000, 256)
        val secret = factory.generateSecret(spec).encoded
        return SecretKeySpec(secret, "AES")
    }

    private fun parseLegacyObject(root: JSONObject): ParsedBackup {
        val map = mutableMapOf<String, String>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = root.optString(k)
        }

        val accounts = mutableListOf<SavedAccount>()
        val accountsRaw = root.optString("wzu_accounts")
        if (accountsRaw.isNotBlank()) {
            try {
                val arr = JSONArray(accountsRaw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id").ifBlank {
                        o.optString("username").lowercase()
                    }
                    val username = o.optString("username").ifBlank { id }
                    val display = o.optString("display").ifBlank { o.optString("displayName") }
                    val credKey = "wzu_acc_${id}_credentials"
                    val credB64 = root.optString(credKey)
                    var password = ""
                    if (credB64.isNotBlank()) {
                        try {
                            val json = String(Base64.decode(credB64, Base64.DEFAULT), StandardCharsets.UTF_8)
                            val c = JSONObject(json)
                            password = c.optString("p")
                            val u = c.optString("u")
                            accounts += SavedAccount(
                                id = id,
                                username = u.ifBlank { username },
                                password = password,
                                displayName = display,
                            )
                            continue
                        } catch (_: Exception) {
                        }
                    }
                    accounts += SavedAccount(
                        id = id,
                        username = username,
                        password = "",
                        displayName = display,
                    )
                }
            } catch (_: Exception) {
            }
        }

        // 没有 wzu_accounts 时，扫 credentials 键
        if (accounts.isEmpty()) {
            val credRegex = Regex("""^wzu_acc_(.+)_credentials$""")
            map.forEach { (k, v) ->
                val m = credRegex.matchEntire(k) ?: return@forEach
                val id = m.groupValues[1]
                try {
                    val json = String(Base64.decode(v, Base64.DEFAULT), StandardCharsets.UTF_8)
                    val c = JSONObject(json)
                    accounts += SavedAccount(
                        id = id,
                        username = c.optString("u").ifBlank { id },
                        password = c.optString("p"),
                        displayName = c.optString("u").ifBlank { id },
                    )
                } catch (_: Exception) {
                }
            }
        }

        // 去重
        val dedup = accounts.distinctBy { it.id }
        val active = root.optString("wzu_active_account_id").ifBlank {
            dedup.firstOrNull()?.id.orEmpty()
        }
        require(dedup.isNotEmpty()) { "备份中没有账号数据" }
        return ParsedBackup(dedup, active, map)
    }
}
