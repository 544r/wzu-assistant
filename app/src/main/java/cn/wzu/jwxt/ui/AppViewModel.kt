package cn.wzu.jwxt.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cn.wzu.jwxt.data.AcademicOverview
import cn.wzu.jwxt.data.CertificateInfo
import cn.wzu.jwxt.data.CoursePickItem
import cn.wzu.jwxt.data.EvalItem
import cn.wzu.jwxt.data.ExamItem
import cn.wzu.jwxt.data.GpaSummary
import cn.wzu.jwxt.data.GradeItem
import cn.wzu.jwxt.data.PlanItem
import cn.wzu.jwxt.data.RetakeCourseItem
import cn.wzu.jwxt.data.ScheduleCourse
import cn.wzu.jwxt.data.SessionStore
import cn.wzu.jwxt.data.SavedAccount
import cn.wzu.jwxt.data.StudentProfile
import cn.wzu.jwxt.data.TermOption
import cn.wzu.jwxt.data.TranscriptSummary
import cn.wzu.jwxt.data.WebDavConfig
import cn.wzu.jwxt.data.WebDavConfigStore
import cn.wzu.jwxt.data.WzuBackupCodec
import cn.wzu.jwxt.network.JwxtApi
import cn.wzu.jwxt.network.SessionExpiredException
import cn.wzu.jwxt.network.WebDavClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppUiState(
    val loggedIn: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val sessionHint: String? = null,
    val profile: StudentProfile? = null,
    val schedule: List<ScheduleCourse> = emptyList(),
    val grades: List<GradeItem> = emptyList(),
    val exams: List<ExamItem> = emptyList(),
    val gpa: GpaSummary? = null,
    val academic: AcademicOverview? = null,
    val courseList: List<CoursePickItem> = emptyList(),
    val courseConfirm: List<CoursePickItem> = emptyList(),
    val retakes: List<RetakeCourseItem> = emptyList(),
    val evaluations: List<EvalItem> = emptyList(),
    val certificate: CertificateInfo? = null,
    val transcript: TranscriptSummary? = null,
    val plans: List<PlanItem> = emptyList(),
    val terms: List<TermOption> = JwxtApi.buildTermOptions(),
    val selectedTerm: TermOption = JwxtApi.currentTermByDate(),
    val selectedWeek: Int? = null,
    /** 成绩筛选：默认当前学期（对齐成绩助手） */
    val gradeFilterTerm: TermOption? = JwxtApi.currentTermByDate(),
    val accounts: List<SavedAccount> = emptyList(),
    val activeAccountId: String = "",
    /** true = 添加账号，登录页空表单 */
    val addingAccount: Boolean = false,
    val webDav: WebDavConfig = WebDavConfig(),
    /** 备份/恢复提示（非错误） */
    val backupHint: String? = null,
)

class AppViewModel(
    private val api: JwxtApi,
    private val sessionStore: SessionStore,
    private val webDavConfigStore: WebDavConfigStore,
    private val webDavClient: WebDavClient,
) : ViewModel() {

    private val _ui = MutableStateFlow(AppUiState())
    val ui: StateFlow<AppUiState> = _ui.asStateFlow()

    /** 「使用其他学号」时暂存，方便取消回到原会话 */
    private var stashUi: AppUiState? = null
    private var stashJsession: String = ""
    private var stashJavajw: String = ""
    private var stashActiveId: String = ""

    /** 学号 + 密码（统一身份认证 AES 登录） */
    fun loginWithPassword(username: String, password: String, remember: Boolean) {
        if (username.isBlank() || password.isBlank()) {
            _ui.update { it.copy(error = "请输入学号和密码") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null, sessionHint = null) }
            try {
                val result = withContext(Dispatchers.IO) {
                    api.loginWithPassword(username, password)
                }
                if (!result.success) {
                    _ui.update {
                        it.copy(loading = false, loggedIn = false, error = result.message)
                    }
                    return@launch
                }
                val profile = withContext(Dispatchers.IO) { api.fetchProfile() }
                sessionStore.save(
                    jsessionId = result.jsessionId,
                    javajw = result.javajw,
                    username = username,
                    password = password,
                    rememberPassword = remember,
                    displayName = profile.name,
                )
                // 添加账号成功，丢掉暂存
                stashUi = null
                stashJsession = ""
                stashJavajw = ""
                stashActiveId = ""
                val snap = sessionStore.snapshot()
                val term = pickTerm(profile)
                _ui.update {
                    it.copy(
                        loggedIn = true,
                        loading = false,
                        profile = profile,
                        selectedTerm = term,
                        gradeFilterTerm = term,
                        error = null,
                        sessionHint = null,
                        accounts = snap.accounts,
                        activeAccountId = snap.activeAccountId,
                        addingAccount = false,
                    )
                }
                refreshCore()
            } catch (e: Exception) {
                _ui.update {
                    it.copy(loading = false, loggedIn = false, error = e.message ?: "登录失败")
                }
            }
        }
    }

    fun loginWithCookies(jsessionId: String, javajw: String) {
        if (jsessionId.isBlank()) {
            _ui.update { it.copy(error = "JSESSIONID 不能为空") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null, sessionHint = null) }
            try {
                api.setCookies(jsessionId, javajw)
                val profile = withContext(Dispatchers.IO) { api.fetchProfile() }
                sessionStore.saveCookies(jsessionId, javajw)
                val term = pickTerm(profile)
                _ui.update {
                    it.copy(
                        loggedIn = true,
                        loading = false,
                        profile = profile,
                        selectedTerm = term,
                        gradeFilterTerm = term,
                        error = null,
                        sessionHint = null,
                    )
                }
                refreshCore()
            } catch (e: Exception) {
                _ui.update {
                    it.copy(loading = false, loggedIn = false, error = e.message ?: "登录失败")
                }
            }
        }
    }

    /** 仅检测，不进入（登录页用） */
    fun checkSession(jsessionId: String, javajw: String) {
        if (jsessionId.isBlank()) {
            _ui.update { it.copy(error = "JSESSIONID 不能为空") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null, sessionHint = null) }
            try {
                api.setCookies(jsessionId, javajw)
                val profile = withContext(Dispatchers.IO) { api.fetchProfile() }
                _ui.update {
                    it.copy(
                        loading = false,
                        error = null,
                        sessionHint = "有效 ✓ ${profile.name} ${profile.studentId}",
                    )
                }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(loading = false, error = "无效或已过期：${e.message}")
                }
            }
        }
    }

    fun checkCurrentSession() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            try {
                val profile = withContext(Dispatchers.IO) { api.fetchProfile() }
                _ui.update {
                    it.copy(
                        loading = false,
                        profile = profile,
                        sessionHint = "登录有效 ✓ ${profile.name}",
                        error = null,
                    )
                }
            } catch (e: SessionExpiredException) {
                sessionStore.clear()
                _ui.update {
                    it.copy(loading = false, loggedIn = false, error = e.message)
                }
            } catch (e: Exception) {
                _ui.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun onSessionRestored() {
        viewModelScope.launch {
            sessionStore.migrateLegacyIfNeeded()
            _ui.update { it.copy(loading = true, error = null) }
            // 1) 已有 cookie：直接验证
            if (api.hasSession()) {
                try {
                    val profile = withContext(Dispatchers.IO) { api.fetchProfile() }
                    val term = pickTerm(profile)
                    _ui.update {
                        it.copy(
                            loggedIn = true,
                            loading = false,
                            profile = profile,
                            selectedTerm = term,
                            gradeFilterTerm = term,
                        )
                    }
                    refreshCore()
                    return@launch
                } catch (_: Exception) {
                    // fall through to password re-login
                }
            }
            // 2) cookie 无效/没有：记住密码则自动重登
            val stored = sessionStore.session.first()
            if (stored.rememberPassword && stored.username.isNotBlank() && stored.password.isNotBlank()) {
                val result = withContext(Dispatchers.IO) {
                    api.loginWithPassword(stored.username, stored.password)
                }
                if (result.success) {
                    sessionStore.save(
                        jsessionId = result.jsessionId,
                        javajw = result.javajw,
                        username = stored.username,
                        password = stored.password,
                        rememberPassword = true,
                    )
                    try {
                        val profile = withContext(Dispatchers.IO) { api.fetchProfile() }
                        val term = pickTerm(profile)
                        _ui.update {
                            it.copy(
                                loggedIn = true,
                                loading = false,
                                profile = profile,
                                selectedTerm = term,
                                gradeFilterTerm = term,
                                error = null,
                                accounts = sessionStore.snapshot().accounts,
                                activeAccountId = sessionStore.snapshot().activeAccountId,
                            )
                        }
                        refreshCore()
                        return@launch
                    } catch (e: Exception) {
                        _ui.update {
                            it.copy(loading = false, loggedIn = false, error = e.message ?: "自动登录后验证失败")
                        }
                        return@launch
                    }
                }
                _ui.update {
                    it.copy(
                        loading = false,
                        loggedIn = false,
                        error = result.message.ifBlank { "会话已失效，请重新登录" },
                    )
                }
                return@launch
            }
            // 3) 需要用户手动登录
            api.clearSession()
            _ui.update {
                it.copy(loading = false, loggedIn = false, error = null)
            }
        }
    }

    fun markSessionMaybeExpired() {
        _ui.update { it.copy(error = "网页需要重新登录，请返回后重新登录") }
    }

    private fun pickTerm(profile: StudentProfile): TermOption {
        // 优先资料里的当前学期，否则按日期推
        val match = _ui.value.terms.firstOrNull {
            it.xnm == profile.currentYear && it.xqm == profile.currentTerm
        }
        if (match != null) return match
        if (profile.currentYear.isNotBlank() && profile.currentTerm.isNotBlank()) {
            return TermOption(
                xnm = profile.currentYear,
                xqm = profile.currentTerm,
                label = profile.displayTerm.ifBlank {
                    "${profile.currentYear} 学期${profile.currentTerm}"
                },
            )
        }
        return JwxtApi.currentTermByDate()
    }

    fun selectTerm(term: TermOption) {
        _ui.update { it.copy(selectedTerm = term) }
    }

    fun selectWeek(week: Int?) {
        _ui.update { it.copy(selectedWeek = week) }
    }

    fun selectGradeFilter(term: TermOption?) {
        _ui.update { it.copy(gradeFilterTerm = term) }
    }

    fun selectTermAndReloadSchedule(term: TermOption) {
        // 换学期时重置周次，避免旧周筛选导致「空课表」假死
        _ui.update { it.copy(selectedTerm = term, selectedWeek = null) }
        refreshSchedule()
    }

    fun selectTermAndReloadExams(term: TermOption) {
        _ui.update { it.copy(selectedTerm = term) }
        refreshExams()
    }

    fun selectTermAndReloadCourseList(term: TermOption) {
        _ui.update { it.copy(selectedTerm = term) }
        refreshCourseList()
    }

    fun selectTermAndReloadCourseConfirm(term: TermOption) {
        _ui.update { it.copy(selectedTerm = term) }
        refreshCourseConfirm()
    }

    fun refreshCore() {
        // 并行刷新时不要互相清 error 太猛：各自 runIo 仍会抢 loading，
        // 但 refreshCore 只负责发起，不先全局 loading
        refreshSchedule()
        refreshGrades()
        refreshExams()
    }

    fun refreshAll() {
        refreshCore()
        refreshCourseList()
        refreshCourseConfirm()
        refreshRetakes()
        refreshEvaluations()
        refreshCertificate()
        refreshTranscript()
        refreshPlans()
        refreshProfile()
    }

    fun refreshProfile() = runIo("profile") {
        val profile = api.fetchProfile()
        _ui.update { it.copy(profile = profile) }
    }

    fun refreshSchedule() = runIo("schedule") {
        val term = _ui.value.selectedTerm
        val list = api.fetchSchedule(term.xnm, term.xqm)
        val week = _ui.value.selectedWeek ?: cn.wzu.jwxt.data.ScheduleUtils.defaultWeek(list)
        _ui.update { it.copy(schedule = list, selectedWeek = week) }
    }

    fun refreshGrades(silent: Boolean = false) = runIo("grades", silent = silent) {
        val list = api.fetchGrades()
        _ui.update {
            it.copy(
                grades = list,
                gpa = GpaSummary.from(list),
                academic = AcademicOverview.from(list),
            )
        }
    }

    fun refreshExams() = runIo("exams") {
        val t = _ui.value.selectedTerm
        val list = api.fetchExams(t.xnm, t.xqm)
        _ui.update { it.copy(exams = list) }
    }

    fun refreshCourseList(silent: Boolean = false) = runIo("xkmd", silent = silent) {
        val t = _ui.value.selectedTerm
        val list = api.fetchCourseList(t.xnm, t.xqm)
        _ui.update { it.copy(courseList = list) }
    }

    fun refreshCourseConfirm() = runIo("xskbqr") {
        val t = _ui.value.selectedTerm
        val list = api.fetchCourseConfirm(t.xnm, t.xqm)
        _ui.update { it.copy(courseConfirm = list) }
    }

    fun refreshRetakes() = runIo("cxkc") {
        val list = api.fetchRetakeCourses()
        _ui.update { it.copy(retakes = list) }
    }

    fun refreshEvaluations(silent: Boolean = false) = runIo("xspj", silent = silent) {
        val list = api.fetchEvaluations()
        _ui.update { it.copy(evaluations = list) }
    }

    fun refreshCertificate(silent: Boolean = false) = runIo("zsdy", silent = silent) {
        val info = api.fetchCertificate()
        _ui.update { it.copy(certificate = info) }
    }

    fun refreshTranscript(silent: Boolean = false) = runIo("cjzb", silent = silent) {
        val info = api.fetchTranscriptSummary()
        _ui.update { it.copy(transcript = info) }
    }

    fun refreshPlans(silent: Boolean = false) = runIo("jxzxjh", silent = silent) {
        val list = api.fetchTeachingPlans()
        _ui.update { it.copy(plans = list) }
    }


    /**
     * 切换账号：清会话 → 用该号密码重登 → 留在已登录状态并刷新。
     * 失败时仍保持已登录（当前号），只提示错误，不整页踢回登录。
     */
    fun switchAccount(account: SavedAccount) {
        if (account.id == _ui.value.activeAccountId && _ui.value.loggedIn) return
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            val previousId = _ui.value.activeAccountId
            try {
                if (account.password.isBlank()) {
                    // 无密码：退出到登录页并预填学号
                    sessionStore.setActiveAccount(account.id)
                    api.clearSession()
                    val snap = sessionStore.snapshot()
                    _ui.value = AppUiState(
                        loggedIn = false,
                        loading = false,
                        accounts = snap.accounts,
                        activeAccountId = account.id,
                        addingAccount = false,
                        error = "请输入该账号密码",
                    )
                    return@launch
                }
                sessionStore.setActiveAccount(account.id)
                api.clearSession()
                val result = withContext(Dispatchers.IO) {
                    api.loginWithPassword(account.username, account.password)
                }
                if (!result.success) {
                    // cookie 已清：尝试回到原账号；原账号也登不上则回登录页
                    val prev = sessionStore.snapshot().accounts
                        .firstOrNull { it.id == previousId && it.password.isNotBlank() }
                    if (prev != null && _ui.value.loggedIn) {
                        val back = withContext(Dispatchers.IO) {
                            api.loginWithPassword(prev.username, prev.password)
                        }
                        if (back.success) {
                            val prof = withContext(Dispatchers.IO) { api.fetchProfile() }
                            sessionStore.save(
                                jsessionId = back.jsessionId,
                                javajw = back.javajw,
                                username = prev.username,
                                password = prev.password,
                                rememberPassword = true,
                                displayName = prof.name,
                            )
                            val snap = sessionStore.snapshot()
                            _ui.update {
                                it.copy(
                                    loading = false,
                                    loggedIn = true,
                                    profile = prof,
                                    error = "切换失败：${result.message}（已回到原账号）",
                                    accounts = snap.accounts,
                                    activeAccountId = snap.activeAccountId,
                                )
                            }
                            return@launch
                        }
                    }
                    val snap = sessionStore.snapshot()
                    _ui.value = AppUiState(
                        loggedIn = false,
                        loading = false,
                        error = "切换失败：${result.message}",
                        accounts = snap.accounts,
                        activeAccountId = previousId.ifBlank { snap.activeAccountId },
                        addingAccount = false,
                    )
                    return@launch
                }
                val profile = withContext(Dispatchers.IO) { api.fetchProfile() }
                sessionStore.save(
                    jsessionId = result.jsessionId,
                    javajw = result.javajw,
                    username = account.username,
                    password = account.password,
                    rememberPassword = true,
                    displayName = profile.name,
                )
                val snap = sessionStore.snapshot()
                val term = pickTerm(profile)
                _ui.value = AppUiState(
                    loggedIn = true,
                    loading = false,
                    profile = profile,
                    selectedTerm = term,
                    gradeFilterTerm = term,
                    accounts = snap.accounts,
                    activeAccountId = snap.activeAccountId,
                    addingAccount = false,
                )
                refreshCore()
            } catch (e: Exception) {
                _ui.update {
                    it.copy(loading = false, error = e.message ?: "切换失败")
                }
            }
        }
    }

    fun deleteAccount(account: SavedAccount) {
        viewModelScope.launch {
            val wasActive = _ui.value.activeAccountId == account.id
            sessionStore.deleteAccount(account.id)
            val snap = sessionStore.snapshot()
            if (wasActive) {
                // 删的是当前号：退出登录，列表还在（与成绩助手类似，不偷偷切别人）
                api.clearSession()
                _ui.value = AppUiState(
                    loggedIn = false,
                    accounts = snap.accounts,
                    activeAccountId = snap.activeAccountId,
                    addingAccount = false,
                )
            } else {
                _ui.update {
                    it.copy(accounts = snap.accounts, activeAccountId = snap.activeAccountId)
                }
            }
        }
    }

    /**
     * 使用其他学号：暂存当前会话，进空白登录页。
     * 可 [cancelAddAccount] 原样回去，不会丢当前号。
     */
    fun addAccount() {
        viewModelScope.launch {
            stashUi = _ui.value.copy(loading = false, error = null)
            stashJsession = api.jsessionId
            stashJavajw = api.javajw
            stashActiveId = _ui.value.activeAccountId
            // 只清内存会话，不改账号列表；cookie 先清掉避免串号
            api.clearSession()
            sessionStore.clear()
            val snap = sessionStore.snapshot()
            _ui.value = AppUiState(
                loggedIn = false,
                accounts = snap.accounts,
                activeAccountId = "",
                addingAccount = true,
                error = null,
            )
        }
    }

    /** 取消添加账号，恢复暂存的登录态 */
    fun cancelAddAccount() {
        viewModelScope.launch {
            val prev = stashUi
            if (prev != null && stashJsession.isNotBlank()) {
                api.setCookies(stashJsession, stashJavajw)
                sessionStore.saveCookies(stashJsession, stashJavajw)
                if (stashActiveId.isNotBlank()) {
                    sessionStore.setActiveAccount(stashActiveId, clearSession = false)
                }
                sessionStore.saveCookies(stashJsession, stashJavajw)
                val snap = sessionStore.snapshot()
                _ui.value = prev.copy(
                    loggedIn = true,
                    loading = false,
                    error = null,
                    addingAccount = false,
                    accounts = snap.accounts,
                    activeAccountId = snap.activeAccountId.ifBlank { stashActiveId },
                )
            } else {
                // 没有可恢复会话：回普通登录（可预填上次号）
                val snap = sessionStore.snapshot()
                _ui.value = AppUiState(
                    loggedIn = false,
                    accounts = snap.accounts,
                    activeAccountId = snap.activeAccountId,
                    addingAccount = false,
                )
            }
            stashUi = null
            stashJsession = ""
            stashJavajw = ""
            stashActiveId = ""
        }
    }

    fun refreshAccountList() {
        viewModelScope.launch {
            val snap = sessionStore.snapshot()
            val dav = webDavConfigStore.snapshot()
            _ui.update {
                it.copy(
                    accounts = snap.accounts,
                    activeAccountId = snap.activeAccountId,
                    webDav = dav,
                    backupHint = null,
                )
            }
        }
    }

    fun saveWebDavConfig(config: WebDavConfig) {
        viewModelScope.launch {
            webDavConfigStore.save(config)
            _ui.update { it.copy(webDav = config, backupHint = "已保存配置") }
        }
    }

    /**
     * 备份到 WebDAV。
     * - 始终上传成绩助手兼容明文：wzu_scores_sync.json（+ 时间戳历史）
     * - 若填写了加密口令，再上传 wzu_jwxt_sync.enc.json
     */
    fun backupToWebDav() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null, backupHint = null) }
            try {
                val snap = sessionStore.snapshot()
                val dav = webDavConfigStore.snapshot()
                if (!dav.isConfigured) {
                    _ui.update { it.copy(loading = false, error = "请先填写 WebDAV 地址和账号") }
                    return@launch
                }
                if (snap.accounts.isEmpty()) {
                    _ui.update { it.copy(loading = false, error = "没有可备份的账号") }
                    return@launch
                }
                val plain = WzuBackupCodec.exportLegacyPlain(snap.accounts, snap.activeAccountId)
                val ts = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.CHINA)
                    .format(java.util.Date())
                val history = "wzu_scores_sync_$ts.json"

                val r1 = withContext(Dispatchers.IO) {
                    webDavClient.put(dav, WebDavClient.LEGACY_LATEST, plain)
                }
                if (!r1.success) {
                    _ui.update { it.copy(loading = false, error = "备份失败：${r1.message}") }
                    return@launch
                }
                withContext(Dispatchers.IO) {
                    webDavClient.put(dav, history, plain)
                }

                var extra = ""
                if (dav.encryptPassphrase.isNotBlank()) {
                    val enc = WzuBackupCodec.wrapEncrypted(plain, dav.encryptPassphrase)
                    val rEnc = withContext(Dispatchers.IO) {
                        webDavClient.put(dav, WebDavClient.ENCRYPTED_LATEST, enc)
                    }
                    extra = if (rEnc.success) "；并已上传加密副本" else "；加密副本失败：${rEnc.message}"
                }

                _ui.update {
                    it.copy(
                        loading = false,
                        backupHint = "备份成功（兼容成绩助手：${WebDavClient.LEGACY_LATEST}）$extra",
                        error = null,
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(loading = false, error = e.message ?: "备份失败") }
            }
        }
    }

    /**
     * 从 WebDAV 恢复。
     * 优先尝试加密文件（有口令时），否则下载成绩助手明文 wzu_scores_sync.json。
     */
    fun restoreFromWebDav() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null, backupHint = null) }
            try {
                val dav = webDavConfigStore.snapshot()
                if (!dav.isConfigured) {
                    _ui.update { it.copy(loading = false, error = "请先填写 WebDAV 地址和账号") }
                    return@launch
                }

                var raw = ""
                var fromEnc = false
                if (dav.encryptPassphrase.isNotBlank()) {
                    val encRes = withContext(Dispatchers.IO) {
                        webDavClient.get(dav, WebDavClient.ENCRYPTED_LATEST)
                    }
                    if (encRes.success && encRes.body.isNotBlank()) {
                        raw = encRes.body
                        fromEnc = true
                    }
                }
                if (raw.isBlank()) {
                    val plainRes = withContext(Dispatchers.IO) {
                        webDavClient.get(dav, WebDavClient.LEGACY_LATEST)
                    }
                    if (!plainRes.success) {
                        _ui.update {
                            it.copy(loading = false, error = "恢复失败：${plainRes.message}")
                        }
                        return@launch
                    }
                    raw = plainRes.body
                }

                val parsed = WzuBackupCodec.parse(
                    raw,
                    passphrase = if (fromEnc) dav.encryptPassphrase else "",
                )
                sessionStore.importAccounts(parsed.accounts, parsed.activeId)
                val snap = sessionStore.snapshot()
                _ui.update {
                    it.copy(
                        loading = false,
                        accounts = snap.accounts,
                        activeAccountId = snap.activeAccountId,
                        backupHint = "已导入 ${parsed.accounts.size} 个账号（${if (fromEnc) "加密备份" else "成绩助手格式"}）。请切换/登录对应学号。",
                        error = null,
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(loading = false, error = e.message ?: "恢复失败") }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            sessionStore.clear()
            api.clearSession()
            val snap = sessionStore.snapshot()
            _ui.value = AppUiState(
                loggedIn = false,
                accounts = snap.accounts,
                activeAccountId = snap.activeAccountId,
                addingAccount = false,
            )
        }
    }

    /** 会话失效时若记住了密码，可一键重登 */
    fun reLoginIfPossible(username: String, password: String) {
        if (username.isNotBlank() && password.isNotBlank()) {
            loginWithPassword(username, password, remember = true)
        }
    }

    /**
     * @param silent true 时不拉全局 loading（从「我的」点进子页时避免当前页抖一下）
     */
    private fun runIo(tag: String, silent: Boolean = false, block: suspend () -> Unit) {
        viewModelScope.launch {
            if (!silent) {
                _ui.update { it.copy(loading = true, error = null) }
            } else {
                _ui.update { it.copy(error = null) }
            }
            try {
                withContext(Dispatchers.IO) { block() }
                if (!silent) {
                    _ui.update { it.copy(loading = false) }
                }
            } catch (e: SessionExpiredException) {
                val stored = try {
                    sessionStore.session.first()
                } catch (_: Exception) {
                    null
                }
                if (stored != null &&
                    stored.rememberPassword &&
                    stored.username.isNotBlank() &&
                    stored.password.isNotBlank()
                ) {
                    try {
                        val result = withContext(Dispatchers.IO) {
                            api.loginWithPassword(stored.username, stored.password)
                        }
                        if (result.success) {
                            sessionStore.save(
                                jsessionId = result.jsessionId,
                                javajw = result.javajw,
                                username = stored.username,
                                password = stored.password,
                                rememberPassword = true,
                            )
                            withContext(Dispatchers.IO) { block() }
                            _ui.update { it.copy(loading = false, error = null) }
                            return@launch
                        }
                    } catch (_: Exception) {
                    }
                }
                handleError(e, tag)
            } catch (e: Exception) {
                handleError(e, tag)
            }
        }
    }

    private fun handleError(e: Exception, tag: String = "") {
        if (e is SessionExpiredException) {
            viewModelScope.launch {
                // 保留记住的账号密码，只清会话
                sessionStore.saveCookies("", "")
                api.clearSession()
            }
            _ui.update {
                it.copy(loading = false, loggedIn = false, error = e.message ?: "请重新登录")
            }
        } else {
            _ui.update {
                it.copy(
                    loading = false,
                    error = listOfNotNull(tag.takeIf { t -> t.isNotBlank() }, e.message)
                        .joinToString(": "),
                )
            }
        }
    }

    companion object {
        fun factory(
            api: JwxtApi,
            store: SessionStore,
            webDavConfigStore: WebDavConfigStore,
            webDavClient: WebDavClient,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AppViewModel(api, store, webDavConfigStore, webDavClient) as T
                }
            }
    }
}
