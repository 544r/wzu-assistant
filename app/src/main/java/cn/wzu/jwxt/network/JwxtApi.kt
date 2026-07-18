package cn.wzu.jwxt.network

import cn.wzu.jwxt.data.CertificateInfo
import cn.wzu.jwxt.data.CoursePickItem
import cn.wzu.jwxt.data.EvalItem
import cn.wzu.jwxt.data.ExamItem
import cn.wzu.jwxt.data.GradeItem
import cn.wzu.jwxt.data.KeyValueRow
import cn.wzu.jwxt.data.PlanItem
import cn.wzu.jwxt.data.RetakeCourseItem
import cn.wzu.jwxt.data.ScheduleCourse
import cn.wzu.jwxt.data.StudentProfile
import cn.wzu.jwxt.data.TermOption
import cn.wzu.jwxt.data.TranscriptSummary
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * 温州大学正方教务 (jwglxt) HTTP 客户端。
 * 认证：统一身份认证账密登录，或手动 Cookie（JSESSIONID + javajw）。
 */
class JwxtApi {
    private val cookieJar = MemoryCookieJar()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val sso = SsoLoginClient(client)

    @Volatile var jsessionId: String = ""
        private set
    @Volatile var javajw: String = ""
        private set

    fun setCookies(jsessionId: String, javajw: String) {
        this.jsessionId = jsessionId.trim()
        this.javajw = javajw.trim()
        cookieJar.clear()
        if (this.jsessionId.isNotBlank()) {
            cookieJar.putManual("jwxt.wzu.edu.cn", "JSESSIONID", this.jsessionId, "/jwglxt")
            cookieJar.putManual("jwxt.wzu.edu.cn", "JSESSIONID", this.jsessionId, "/")
        }
        if (this.javajw.isNotBlank()) {
            cookieJar.putManual("jwxt.wzu.edu.cn", "javajw", this.javajw, "/")
        }
    }

    fun hasSession(): Boolean = jsessionId.isNotBlank()

    fun cookieHeader(): String = buildString {
        if (jsessionId.isNotBlank()) append("JSESSIONID=").append(jsessionId)
        if (javajw.isNotBlank()) {
            if (isNotEmpty()) append("; ")
            append("javajw=").append(javajw)
        }
    }

    fun clearSession() {
        jsessionId = ""
        javajw = ""
        cookieJar.clear()
    }

    /**
     * 学号密码登录（source.wzu.edu.cn AES-ECB）。
     * 成功后写入 CookieJar 与 jsession/javajw 字段。
     */
    fun loginWithPassword(username: String, password: String): SsoLoginClient.Result {
        cookieJar.clear()
        val result = sso.login(username, password)
        if (result.success) {
            jsessionId = result.jsessionId
            javajw = result.javajw
            // 确保 jar 与字段一致
            setCookies(jsessionId, javajw)
        }
        return result
    }

    fun isSessionAlive(): Boolean {
        if (!hasSession()) return false
        return try {
            fetchProfile()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun postForm(
        path: String,
        form: Map<String, String> = emptyMap(),
        gnmkdm: String? = null,
    ): String {
        require(hasSession()) { "请先登录" }
        val bodyBuilder = FormBody.Builder()
        form.forEach { (k, v) -> bodyBuilder.add(k, v) }
        val url = if (path.startsWith("http")) path else BASE + path
        val reqBuilder = Request.Builder()
            .url(url)
            .post(bodyBuilder.build())
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json, text/javascript, */*; q=0.01")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", "$BASE/jwglxt/xtgl/index_initMenu.html")
            .header("Origin", BASE)
            .header("Cookie", cookieHeader())
        if (!gnmkdm.isNullOrBlank()) reqBuilder.header("gnmkdm", gnmkdm)

        client.newCall(reqBuilder.build()).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw ApiException("HTTP ${resp.code}: ${body.take(200)}")
            if (looksLikeLoginPage(body)) throw SessionExpiredException("会话已失效，请重新登录")
            return body
        }
    }

    private fun looksLikeLoginPage(body: String): Boolean {
        if (body.isBlank()) return true
        val lower = body.lowercase()
        return lower.contains("login_slogin") ||
            lower.contains("zfiotlogin") ||
            lower.contains("source.wzu.edu.cn/login") ||
            (body.trimStart().startsWith("<") && lower.contains("登录") && lower.contains("password"))
    }

    private fun pageQuery(extra: Map<String, String> = emptyMap()): Map<String, String> {
        val base = mutableMapOf(
            "_search" to "false",
            "nd" to System.currentTimeMillis().toString(),
            "queryModel.showCount" to "500",
            "queryModel.currentPage" to "1",
            "queryModel.sortName" to "",
            "queryModel.sortOrder" to "asc",
            "time" to "0",
        )
        base.putAll(extra)
        return base
    }

    private fun itemsOf(raw: String): JSONArray {
        val t = raw.trim()
        if (t == "null" || t.isEmpty()) return JSONArray()
        if (t.startsWith("[")) return JSONArray(t)
        if (!t.startsWith("{")) return JSONArray()
        val root = JSONObject(t)
        return root.optJSONArray("items") ?: JSONArray()
    }

    fun fetchProfile(): StudentProfile {
        val raw = postForm(
            path = "/jwglxt/xsxxxggl/xsxxwh_cxCkDgxsxx.html?gnmkdm=N100801",
            gnmkdm = "N100801",
        )
        val o = JSONObject(raw)
        return StudentProfile(
            studentId = o.optString("xh"),
            name = o.optString("xm"),
            college = o.optString("jg_id").ifBlank { o.optString("zsjg_id") },
            major = o.optString("zyh_id"),
            className = o.optString("bh_id"),
            grade = o.optString("njdm_id"),
            status = o.optString("xjztdm"),
            gender = o.optString("xbm"),
            education = o.optString("pyccdm"),
            yearLength = o.optString("xz"),
            currentYear = o.optString("xnm"),
            currentTerm = o.optString("xqm"),
            yearName = o.optString("xnmc"),
            termName = o.optString("xqmc"),
            enrollDate = o.optString("rxrq"),
            raw = o,
        )
    }

    fun fetchSchedule(xnm: String, xqm: String): List<ScheduleCourse> {
        // 对齐 android-app：先预访问课表页，再查个人课表
        try {
            postForm(
                path = "/jwglxt/kbcx/xskbcx_cxXskbcxIndex.html?gnmkdm=N2151&layout=default",
                form = emptyMap(),
                gnmkdm = "N2151",
            )
        } catch (_: Exception) {
            // 预访问失败不阻断
        }

        val raw = try {
            postForm(
                path = "/jwglxt/kbcx/xskbcx_cxXsgrkb.html?gnmkdm=N2151",
                form = mapOf(
                    "xnm" to xnm,
                    "xqm" to xqm,
                    "_search" to "false",
                    "nd" to System.currentTimeMillis().toString(),
                    "queryModel.showCount" to "500",
                    "queryModel.currentPage" to "1",
                    "queryModel.sortOrder" to "asc",
                    "time" to "0",
                ),
                gnmkdm = "N2151",
            )
        } catch (_: Exception) {
            // 回退旧接口
            postForm(
                path = "/jwglxt/kbcx/xskbcx_cxXsKb.html?gnmkdm=N2151",
                form = mapOf("xnm" to xnm, "xqm" to xqm, "kzlx" to "ck"),
                gnmkdm = "N2151",
            )
        }
        return parseSchedulePayload(raw)
    }

    private fun parseSchedulePayload(raw: String): List<ScheduleCourse> {
        val root = JSONObject(raw)
        val courses = mutableListOf<ScheduleCourse>()
        val list = root.optJSONArray("kbList") ?: JSONArray()
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            courses += ScheduleCourse(
                courseName = o.optString("kcmc"),
                courseCode = o.optString("kch"),
                teacher = o.optString("xm").ifBlank { o.optString("jsxm") },
                place = o.optString("cdmc"),
                campus = o.optString("xqmc"),
                weekday = o.optString("xqj").toIntOrNull() ?: 0,
                weekdayName = o.optString("xqjmc"),
                periods = o.optString("jcs").ifBlank { o.optString("jc") },
                weeks = o.optString("zcd"),
                credit = o.optString("xf"),
                category = o.optString("kclb"),
                className = o.optString("jxbzc"),
                building = o.optString("lh"),
            )
        }
        val sjk = root.optJSONArray("sjkList") ?: JSONArray()
        for (i in 0 until sjk.length()) {
            val o = sjk.getJSONObject(i)
            courses += ScheduleCourse(
                courseName = o.optString("kcmc") + "（实践）",
                courseCode = "",
                teacher = o.optString("jsxm"),
                place = o.optString("xqmc"),
                campus = o.optString("xqmc"),
                weekday = 0,
                weekdayName = "实践",
                periods = "",
                weeks = o.optString("qsjsz"),
                credit = o.optString("xf"),
                category = o.optString("kclb"),
                className = o.optString("jxbzh"),
                building = "",
                isPractice = true,
            )
        }
        return courses
    }

    fun fetchGrades(xnm: String = "", xqm: String = ""): List<GradeItem> {
        // 预访问成绩页（对齐 android-app）
        try {
            postForm(
                path = "/jwglxt/cjcx/cjcx_cxDgXscj.html?gnmkdm=N305005&layout=default",
                form = emptyMap(),
                gnmkdm = "N305005",
            )
        } catch (_: Exception) {
        }
        val raw = postForm(
            path = "/jwglxt/cjcx/cjcx_cxDgXscj.html?doType=query&gnmkdm=N305005",
            form = pageQuery(mapOf("xnm" to xnm, "xqm" to xqm)),
            gnmkdm = "N305005",
        )
        val items = itemsOf(raw)
        val out = mutableListOf<GradeItem>()
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            out += GradeItem(
                courseName = o.optString("kcmc"),
                courseCode = o.optString("kch"),
                score = o.optString("cj"),
                score100 = o.optString("bfzcj"),
                gpaPoint = o.optString("jd"),
                credit = o.optString("xf"),
                year = o.optString("xnm"),
                yearName = o.optString("xnmmc"),
                term = o.optString("xqm"),
                termName = o.optString("xqmmc"),
                courseNature = o.optString("kcxzmc"),
                examType = o.optString("ksxz"),
                teacher = o.optString("jsxm"),
                retaken = o.optString("cjsfzf") == "是",
            )
        }
        return out
    }

    fun fetchExams(xnm: String, xqm: String): List<ExamItem> {
        val raw = postForm(
            path = "/jwglxt/kwgl/kscx_cxXsksxxIndex.html?doType=query&gnmkdm=N358105",
            form = pageQuery(mapOf("xnm" to xnm, "xqm" to xqm)),
            gnmkdm = "N358105",
        )
        val items = itemsOf(raw)
        val out = mutableListOf<ExamItem>()
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            out += ExamItem(
                courseName = o.optString("kcmc"),
                courseCode = o.optString("kch"),
                examName = o.optString("ksmc"),
                time = o.optString("kssj"),
                place = o.optString("cdmc"),
                campus = o.optString("cdxqmc"),
                seat = o.optString("zwh"),
                credit = o.optString("xf"),
                year = o.optString("xnm"),
                term = o.optString("xqm"),
            )
        }
        return out
    }

    fun fetchCourseList(xnm: String, xqm: String): List<CoursePickItem> {
        val raw = postForm(
            path = "/jwglxt/xkcx/xkmdcx_cxXkmdcxIndex.html?doType=query&gnmkdm=N255010",
            form = pageQuery(mapOf("xnm" to xnm, "xqm" to xqm)),
            gnmkdm = "N255010",
        )
        return parseCoursePicks(itemsOf(raw))
    }

    fun fetchCourseConfirm(xnm: String, xqm: String): List<CoursePickItem> {
        val raw = postForm(
            path = "/jwglxt/kbcx/xskbqr_cxXskbqrIndex.html?doType=query&gnmkdm=N2158",
            form = pageQuery(mapOf("xnm" to xnm, "xqm" to xqm)),
            gnmkdm = "N2158",
        )
        return parseCoursePicks(itemsOf(raw))
    }

    private fun parseCoursePicks(items: JSONArray): List<CoursePickItem> {
        val out = mutableListOf<CoursePickItem>()
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            val teacher = o.optString("jsmc").ifBlank {
                o.optString("jsxx").substringAfter("/", "").substringBefore("/").ifBlank {
                    o.optString("jsxx")
                }
            }
            out += CoursePickItem(
                courseName = o.optString("kcmc"),
                courseCode = o.optString("kch"),
                teacher = teacher,
                className = o.optString("jxbmc").ifBlank { o.optString("bjmc") },
                credit = o.optString("xf"),
                nature = o.optString("kcxz").ifBlank { o.optString("kclb") },
                place = o.optString("cdmc").ifBlank { o.optString("jxdd") },
                time = o.optString("sksj").ifBlank { o.optString("jc") },
                campus = o.optString("xqmc").ifBlank { o.optString("cdxqmc") },
                selectedTime = o.optString("xksj").ifBlank { o.optString("inxksj") },
                paid = o.optString("jfzt").ifBlank { o.optString("sfjf") },
                retake = o.optString("cxbj"),
            )
        }
        return out
    }

    fun fetchRetakeCourses(): List<RetakeCourseItem> {
        val raw = postForm(
            path = "/jwglxt/cxkccx/cxkccx_cxCxkccxIndex.html?doType=query&gnmkdm=N255720",
            form = pageQuery(mapOf("xnm" to "", "xqm" to "", "queryModel.showCount" to "100")),
            gnmkdm = "N255720",
        )
        val items = itemsOf(raw)
        val out = mutableListOf<RetakeCourseItem>()
        val n = minOf(items.length(), 100)
        for (i in 0 until n) {
            val o = items.getJSONObject(i)
            out += RetakeCourseItem(
                courseName = o.optString("kcmc"),
                courseCode = o.optString("kch"),
                credit = o.optString("xf"),
                category = o.optString("kclbmc"),
                college = o.optString("kkbmmc"),
                yearName = o.optString("cxxnmc"),
                termName = o.optString("cxxqmc"),
                status = o.optString("cxzt"),
            )
        }
        return out
    }

    fun fetchEvaluations(): List<EvalItem> {
        val raw = postForm(
            path = "/jwglxt/xspjgl/xspj_cxXspjIndex.html?doType=query&gnmkdm=N401605",
            form = pageQuery(),
            gnmkdm = "N401605",
        )
        val items = itemsOf(raw)
        val out = mutableListOf<EvalItem>()
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            out += EvalItem(
                courseName = o.optString("kcmc"),
                teacher = o.optString("jzgmc"),
                score = o.optString("bfzpf"),
                status = o.optString("pjzt").ifBlank { o.optString("tjzt") },
                className = o.optString("jxbmc"),
                college = o.optString("jgmc"),
            )
        }
        return out
    }

    fun fetchCertificate(): CertificateInfo? {
        val raw = postForm(
            path = "/jwglxt/xszsdy/xszsdy_cxXszsdyIndex.html?doType=query&gnmkdm=N109835",
            form = pageQuery(),
            gnmkdm = "N109835",
        )
        val items = itemsOf(raw)
        if (items.length() == 0) return null
        val o = items.getJSONObject(0)
        return CertificateInfo(
            studentId = o.optString("xh").ifBlank { o.optString("xh_id") },
            name = o.optString("xm"),
            college = o.optString("jgmc"),
            major = o.optString("zymc"),
            className = o.optString("bj"),
            degree = o.optString("ccmc"),
            cet4 = o.optString("cet4cj"),
            cet6 = o.optString("cet6cj"),
            graduated = o.optString("sfby").ifBlank { o.optString("sfbys") },
        )
    }

    fun fetchTranscriptSummary(): TranscriptSummary? {
        val raw = postForm(
            path = "/jwglxt/bysxxcx/xscjzbdy_cxXscjzbdyIndex.html?doType=query&gnmkdm=N558020",
            form = pageQuery(),
            gnmkdm = "N558020",
        )
        val items = itemsOf(raw)
        if (items.length() == 0) return null
        val o = items.getJSONObject(0)
        val payRaw = o.optString("jfzt")
        val payLabel = when (payRaw) {
            "0" -> "未缴/未知"
            "1" -> "已缴"
            else -> payRaw.ifBlank { "—" }
        }
        return TranscriptSummary(
            studentId = o.optString("xh").ifBlank { o.optString("xh_id") },
            name = o.optString("xm"),
            // 接口里学院名是 xy / zsxy，jg_id 只是代码
            college = firstOf(o, "xy", "zsxy", "zsxymc", "jgmc", "jg_id"),
            major = firstOf(o, "zymc", "zyh_id"),
            className = firstOf(o, "xzb", "bh", "bh_id"),
            grade = firstOf(o, "bynjmc", "dqszj", "njdm_id"),
            payStatus = payLabel,
            status = firstOf(o, "xjztmc", "xjzt", "xjztdm"),
            education = firstOf(o, "pyccmc", "pyccdm"),
            campus = firstOf(o, "xqmc", "xqh_id"),
            gender = o.optString("xb"),
            yearLength = o.optString("xz"),
        )
    }

    fun fetchTeachingPlans(): List<PlanItem> {
        val raw = postForm(
            path = "/jwglxt/jxzxjhgl/jxzxjhck_cxJxzxjhckIndex.html?doType=query&gnmkdm=N153540",
            form = pageQuery(mapOf("xnm" to "2025", "xqm" to "12", "queryModel.showCount" to "80")),
            gnmkdm = "N153540",
        )
        val items = itemsOf(raw)
        val out = mutableListOf<PlanItem>()
        val n = minOf(items.length(), 80)
        for (i in 0 until n) {
            val o = items.getJSONObject(i)
            out += PlanItem(
                major = o.optString("zymc").ifBlank { o.optString("zyh_id") },
                grade = o.optString("njmc").ifBlank { o.optString("njdm") },
                college = o.optString("jgmc").ifBlank { o.optString("jg_id") },
                type = o.optString("dlbs"),
                classCount = o.optString("bjgs"),
                id = o.optString("jxzxjhxx_id"),
            )
        }
        return out
    }

    fun fetchGenericRows(path: String, gnmkdm: String, form: Map<String, String> = emptyMap()): List<KeyValueRow> {
        val raw = postForm(path = path, form = pageQuery(form), gnmkdm = gnmkdm)
        val items = itemsOf(raw)
        val out = mutableListOf<KeyValueRow>()
        for (i in 0 until items.length()) {
            val o = items.getJSONObject(i)
            val title = firstOf(o, "kcmc", "xmmc", "mc", "title", "jxbmc", "xm")
            val subtitle = firstOf(o, "jsxm", "jsmc", "jzgmc", "jgmc", "zymc", "bjmc")
            val meta = firstOf(o, "xf", "xksj", "kssj", "zcd", "cj", "bfzpf", "xqmmc")
            out += KeyValueRow(title.ifBlank { "记录 ${i + 1}" }, subtitle, meta)
        }
        return out
    }

    private fun firstOf(o: JSONObject, vararg keys: String): String {
        for (k in keys) {
            val v = o.optString(k)
            if (v.isNotBlank()) return v
        }
        return ""
    }

    companion object {
        const val BASE = "https://jwxt.wzu.edu.cn"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        /**
         * 按北京时间推当前学年学期（对齐 android-app）：
         * 9–1 月 = 第1学期 xqm=3；2–8 月 = 第2学期 xqm=12
         */
        fun currentTermByDate(): TermOption {
            val cal = java.util.Calendar.getInstance(
                java.util.TimeZone.getTimeZone("Asia/Shanghai"),
            )
            val year = cal.get(java.util.Calendar.YEAR)
            val month = cal.get(java.util.Calendar.MONTH) + 1
            val xqm = if (month >= 9 || month <= 1) "3" else "12"
            val xnm = if (month >= 9) year else year - 1
            val termNo = if (xqm == "3") 1 else 2
            return TermOption(
                xnm = xnm.toString(),
                xqm = xqm,
                label = "$xnm-${xnm + 1} 第${termNo}学期",
            )
        }

        /** 往后 1 年 + 往前 4 年，最新在前 */
        fun buildTermOptions(): List<TermOption> {
            val cur = currentTermByDate()
            val base = cur.xnm.toIntOrNull() ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            val list = mutableListOf<TermOption>()
            for (y in (base + 1) downTo (base - 4)) {
                list += TermOption(y.toString(), "12", "$y-${y + 1} 第2学期")
                list += TermOption(y.toString(), "3", "$y-${y + 1} 第1学期")
            }
            return list
        }

        val DEFAULT_TERMS: List<TermOption> = buildTermOptions()
    }
}

class ApiException(message: String) : Exception(message)
class SessionExpiredException(message: String) : Exception(message)
