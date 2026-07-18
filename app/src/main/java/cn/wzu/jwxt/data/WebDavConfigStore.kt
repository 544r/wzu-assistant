package cn.wzu.jwxt.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.webDavStore by preferencesDataStore(name = "jwxt_webdav")

data class WebDavConfig(
    val url: String = "",
    val user: String = "",
    val pass: String = "",
    /** 可选：备份口令，空则导出明文兼容成绩助手 */
    val encryptPassphrase: String = "",
) {
    val isConfigured: Boolean
        get() = url.isNotBlank() && user.isNotBlank() && pass.isNotBlank()
}

class WebDavConfigStore(private val context: Context) {
    private val keyUrl = stringPreferencesKey("url")
    private val keyUser = stringPreferencesKey("user")
    private val keyPass = stringPreferencesKey("pass")
    private val keyEnc = stringPreferencesKey("enc_pass")

    val config: Flow<WebDavConfig> = context.webDavStore.data.map { p ->
        WebDavConfig(
            url = p[keyUrl].orEmpty(),
            user = p[keyUser].orEmpty(),
            pass = p[keyPass].orEmpty(),
            encryptPassphrase = p[keyEnc].orEmpty(),
        )
    }

    suspend fun snapshot(): WebDavConfig = config.first()

    suspend fun save(c: WebDavConfig) {
        context.webDavStore.edit { prefs ->
            prefs[keyUrl] = c.url.trim()
            prefs[keyUser] = c.user.trim()
            prefs[keyPass] = c.pass
            prefs[keyEnc] = c.encryptPassphrase
        }
    }
}
