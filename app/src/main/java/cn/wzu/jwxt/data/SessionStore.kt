package cn.wzu.jwxt.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.accountDataStore by preferencesDataStore(name = "jwxt_accounts_v2")

/** 已保存的本地账号（学号密码） */
data class SavedAccount(
    val id: String, // 学号 lower
    val username: String,
    val password: String = "",
    val displayName: String = "",
)

/** 当前会话快照 */
data class StoredSession(
    val jsessionId: String = "",
    val javajw: String = "",
    val username: String = "",
    val password: String = "",
    val rememberPassword: Boolean = true,
    val displayName: String = "",
    val accounts: List<SavedAccount> = emptyList(),
    val activeAccountId: String = "",
)

/**
 * 多账号存储（对齐 android-app）：
 * - 账号列表
 * - 当前激活账号
 * - 每账号独立凭据 + 当前会话 cookie
 */
class SessionStore(private val context: Context) {
    private val keyAccounts = stringPreferencesKey("accounts_json")
    private val keyActive = stringPreferencesKey("active_id")
    private val keyJsession = stringPreferencesKey("jsession_id")
    private val keyJavajw = stringPreferencesKey("javajw")

    // 旧版单账号字段（迁移用）
    private val legacyUser = stringPreferencesKey("username")
    private val legacyPass = stringPreferencesKey("password")
    private val legacyRemember = stringPreferencesKey("remember_password")

    val session: Flow<StoredSession> = context.accountDataStore.data.map { prefs ->
        migrateIfNeeded(prefs)
        val accounts = parseAccounts(prefs[keyAccounts])
        val activeId = prefs[keyActive].orEmpty().ifBlank {
            accounts.firstOrNull()?.id.orEmpty()
        }
        val active = accounts.firstOrNull { it.id == activeId } ?: accounts.firstOrNull()
        StoredSession(
            jsessionId = prefs[keyJsession].orEmpty(),
            javajw = prefs[keyJavajw].orEmpty(),
            username = active?.username.orEmpty(),
            password = active?.password.orEmpty(),
            rememberPassword = active?.password?.isNotBlank() == true,
            displayName = active?.displayName.orEmpty(),
            accounts = accounts,
            activeAccountId = active?.id.orEmpty(),
        )
    }

    val cookies: Flow<Pair<String, String>> = session.map { it.jsessionId to it.javajw }

    suspend fun snapshot(): StoredSession = session.first()

    suspend fun saveCookies(jsessionId: String, javajw: String) {
        context.accountDataStore.edit { prefs ->
            prefs[keyJsession] = jsessionId.trim()
            prefs[keyJavajw] = javajw.trim()
        }
    }

    /**
     * 登录成功后保存：
     * - upsert 账号（含密码）
     * - 设为当前账号
     * - 写 cookie
     */
    suspend fun save(
        jsessionId: String,
        javajw: String,
        username: String = "",
        password: String = "",
        rememberPassword: Boolean = true,
        displayName: String = "",
    ) {
        context.accountDataStore.edit { prefs ->
            prefs[keyJsession] = jsessionId.trim()
            prefs[keyJavajw] = javajw.trim()
            if (username.isBlank()) return@edit

            val id = username.trim().lowercase()
            val list = parseAccounts(prefs[keyAccounts]).toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            val existing = if (idx >= 0) list[idx] else null
            val pwd = when {
                rememberPassword && password.isNotBlank() -> password
                rememberPassword -> existing?.password.orEmpty()
                else -> ""
            }
            val name = displayName.ifBlank { existing?.displayName.orEmpty() }
            val acc = SavedAccount(id, username.trim(), pwd, name)
            if (idx >= 0) list[idx] = acc else list.add(acc)
            prefs[keyAccounts] = encodeAccounts(list)
            prefs[keyActive] = id
        }
    }

    suspend fun updateDisplayName(username: String, displayName: String) {
        if (username.isBlank() || displayName.isBlank()) return
        context.accountDataStore.edit { prefs ->
            val id = username.trim().lowercase()
            val list = parseAccounts(prefs[keyAccounts]).toMutableList()
            val idx = list.indexOfFirst { it.id == id }
            if (idx >= 0) {
                list[idx] = list[idx].copy(displayName = displayName)
                prefs[keyAccounts] = encodeAccounts(list)
            }
        }
    }

    /**
     * 切换当前账号标记。
     * [clearSession] 默认 true：清空 cookie（真正切换登录时用）。
     * 取消「添加账号」恢复时传 false，避免把暂存的 cookie 冲掉。
     */
    suspend fun setActiveAccount(id: String, clearSession: Boolean = true) {
        context.accountDataStore.edit { prefs ->
            prefs[keyActive] = id
            if (clearSession) {
                prefs[keyJsession] = ""
                prefs[keyJavajw] = ""
            }
        }
    }

    suspend fun deleteAccount(id: String) {
        context.accountDataStore.edit { prefs ->
            val list = parseAccounts(prefs[keyAccounts]).filter { it.id != id }
            prefs[keyAccounts] = encodeAccounts(list)
            val active = prefs[keyActive]
            if (active == id) {
                prefs[keyActive] = list.firstOrNull()?.id.orEmpty()
                prefs[keyJsession] = ""
                prefs[keyJavajw] = ""
            }
        }
    }

    /** 退出当前登录：清 cookie；若勾选过记住密码则保留账号列表 */
    suspend fun clear() {
        context.accountDataStore.edit { prefs ->
            prefs[keyJsession] = ""
            prefs[keyJavajw] = ""
        }
    }

    suspend fun clearAll() {
        context.accountDataStore.edit { it.clear() }
    }

    /**
     * 从备份导入账号列表（合并：同 id 覆盖密码/显示名）。
     */
    suspend fun importAccounts(accounts: List<SavedAccount>, activeId: String = "") {
        if (accounts.isEmpty()) return
        context.accountDataStore.edit { prefs ->
            val existing = parseAccounts(prefs[keyAccounts]).associateBy { it.id }.toMutableMap()
            accounts.forEach { a ->
                val id = a.id.ifBlank { a.username.lowercase() }
                val old = existing[id]
                existing[id] = SavedAccount(
                    id = id,
                    username = a.username.ifBlank { old?.username.orEmpty() },
                    password = a.password.ifBlank { old?.password.orEmpty() },
                    displayName = a.displayName.ifBlank { old?.displayName.orEmpty() },
                )
            }
            val list = existing.values.toList()
            prefs[keyAccounts] = encodeAccounts(list)
            val want = activeId.ifBlank { prefs[keyActive].orEmpty() }
            prefs[keyActive] = when {
                want.isNotBlank() && list.any { it.id == want } -> want
                list.isNotEmpty() -> list.first().id
                else -> ""
            }
        }
    }

    private fun parseAccounts(raw: String?): List<SavedAccount> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedAccount(
                            id = o.optString("id"),
                            username = o.optString("username"),
                            password = o.optString("password"),
                            displayName = o.optString("displayName"),
                        ),
                    )
                }
            }.filter { it.id.isNotBlank() && it.username.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeAccounts(list: List<SavedAccount>): String {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("username", a.username)
                    .put("password", a.password)
                    .put("displayName", a.displayName),
            )
        }
        return arr.toString()
    }

    private fun migrateIfNeeded(prefs: androidx.datastore.preferences.core.Preferences) {
        // map 只读；真正迁移在 save 时通过 first 写入——这里仅兼容读取
        // 旧版单账号：若 accounts 空且有 legacy user，在 first 编辑里迁移
    }

    /** 一次性迁移旧版 DataStore 单账号 */
    suspend fun migrateLegacyIfNeeded() {
        context.accountDataStore.edit { prefs ->
            if (!prefs[keyAccounts].isNullOrBlank()) return@edit
            val u = prefs[legacyUser].orEmpty()
            val p = prefs[legacyPass].orEmpty()
            if (u.isBlank()) return@edit
            val id = u.trim().lowercase()
            prefs[keyAccounts] = encodeAccounts(
                listOf(SavedAccount(id, u.trim(), p, "")),
            )
            prefs[keyActive] = id
        }
    }
}
