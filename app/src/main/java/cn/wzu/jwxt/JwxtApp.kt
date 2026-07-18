package cn.wzu.jwxt

import android.app.Application
import cn.wzu.jwxt.data.SessionStore
import cn.wzu.jwxt.data.WebDavConfigStore
import cn.wzu.jwxt.network.JwxtApi
import cn.wzu.jwxt.network.WebDavClient

class JwxtApp : Application() {
    lateinit var api: JwxtApi
        private set
    lateinit var sessionStore: SessionStore
        private set
    lateinit var webDavConfigStore: WebDavConfigStore
        private set
    lateinit var webDavClient: WebDavClient
        private set

    override fun onCreate() {
        super.onCreate()
        api = JwxtApi()
        sessionStore = SessionStore(this)
        webDavConfigStore = WebDavConfigStore(this)
        webDavClient = WebDavClient()
    }
}
