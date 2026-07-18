package cn.wzu.jwxt.network

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.ConcurrentHashMap

/**
 * 简易内存 CookieJar：SSO 登录重定向链需要跨域存 Cookie。
 */
class MemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, ConcurrentHashMap<String, Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host
        val map = store.getOrPut(host) { ConcurrentHashMap() }
        for (c in cookies) {
            map[c.name] = c
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val host = url.host
        val now = System.currentTimeMillis()
        val out = mutableListOf<Cookie>()
        // host + 父域简单匹配
        for ((h, map) in store) {
            if (host == h || host.endsWith(".$h") || h.endsWith(".$host")) {
                val it = map.entries.iterator()
                while (it.hasNext()) {
                    val e = it.next()
                    val c = e.value
                    if (c.expiresAt < now) {
                        it.remove()
                        continue
                    }
                    if (c.matches(url)) out += c
                }
            }
        }
        return out
    }

    fun clear() {
        store.clear()
    }

    fun snapshot(host: String): List<Cookie> {
        return store[host]?.values?.toList().orEmpty()
    }

    fun putManual(host: String, name: String, value: String, path: String = "/") {
        val cookie = Cookie.Builder()
            .name(name)
            .value(value)
            .domain(host.removePrefix("."))
            .path(path)
            .build()
        store.getOrPut(host.removePrefix(".")) { ConcurrentHashMap() }[name] = cookie
    }
}
