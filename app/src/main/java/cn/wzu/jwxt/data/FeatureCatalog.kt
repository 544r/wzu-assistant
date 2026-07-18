package cn.wzu.jwxt.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.ChangeCircle
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 学生端全部菜单（来自 index_initMenu clickMenu）。
 * native = App 内原生页；web = WebView 打开官网（注入 Cookie）。
 */
enum class FeatureKind { NATIVE, WEB }

data class Feature(
    val id: String,
    val gnmkdm: String,
    val title: String,
    val category: String,
    val kind: FeatureKind,
    val icon: ImageVector,
    /** 相对 /jwglxt 的路径，用于 WebView */
    val path: String,
    /** 原生路由名（kind=NATIVE 时） */
    val nativeRoute: String? = null,
)

object FeatureCatalog {
    val all: List<Feature> = listOf(
        // —— 查询（原生）——
        Feature("profile", "N100801", "查询个人信息", "个人信息", FeatureKind.NATIVE, Icons.Filled.Person,
            "/xsxxxggl/xsgrxxwh_cxXsgrxx.html", "profile"),
        Feature("schedule", "N2151", "个人课表查询", "课表考试", FeatureKind.NATIVE, Icons.Filled.CalendarMonth,
            "/kbcx/xskbcx_cxXskbcxIndex.html", "schedule"),
        Feature("grades", "N305005", "学生成绩查询", "成绩学业", FeatureKind.NATIVE, Icons.Filled.Grade,
            "/cjcx/cjcx_cxDgXscj.html", "grades"),
        Feature("exams", "N358105", "考试信息查询", "课表考试", FeatureKind.NATIVE, Icons.Filled.Quiz,
            "/kwgl/kscx_cxXsksxxIndex.html", "exams"),
        Feature("xkmd", "N255010", "选课名单查询", "选课", FeatureKind.NATIVE, Icons.Filled.ListAlt,
            "/xkcx/xkmdcx_cxXkmdcxIndex.html", "xkmd"),
        Feature("xskbqr", "N2158", "学生选课情况确认", "选课", FeatureKind.NATIVE, Icons.Filled.FactCheck,
            "/kbcx/xskbqr_cxXskbqrIndex.html?doType=details", "xskbqr"),
        Feature("cxkc", "N255720", "重修课程查询", "成绩学业", FeatureKind.NATIVE, Icons.Filled.Replay,
            "/cxkccx/cxkccx_cxCxkccxIndex.html", "cxkc"),
        Feature("xspj", "N401605", "学生评价", "评价反馈", FeatureKind.NATIVE, Icons.Filled.RateReview,
            "/xspjgl/xspj_cxXspjIndex.html?doType=details", "xspj"),
        Feature("zsdy", "N109835", "学生证书/等级考", "打印证明", FeatureKind.NATIVE, Icons.Filled.CardMembership,
            "/xszsdy/xszsdy_cxXszsdyIndex.html", "zsdy"),
        Feature("cjzb", "N558020", "学生成绩总表", "打印证明", FeatureKind.NATIVE, Icons.Filled.Print,
            "/bysxxcx/xscjzbdy_cxXscjzbdyIndex.html", "cjzb"),
        Feature("jxzxjh", "N153540", "教学执行计划查看", "培养方案", FeatureKind.NATIVE, Icons.Filled.MenuBook,
            "/jxzxjhgl/jxzxjhck_cxJxzxjhckIndex.html", "jxzxjh"),

        // —— 复杂页面 / 业务办理（WebView）——
        Feature("profile_edit", "N100808", "学生个人信息维护", "个人信息", FeatureKind.WEB, Icons.Filled.EditNote,
            "/xsxxxggl/xsgrxxwh_cxXsGrxxxgIndex.html"),
        Feature("bjkb", "N214505", "班级课表查询", "课表考试", FeatureKind.WEB, Icons.Filled.Class,
            "/kbdy/bjkbdy_cxBjkbdyIndex.html"),
        Feature("pyfa", "N1532", "个人培养方案", "培养方案", FeatureKind.WEB, Icons.Filled.School,
            "/xspyfagl/xspyfaxxwh_cxXsPyfaxxwhIndex.html"),
        Feature("xsxy", "N105515", "学生学业情况查询", "成绩学业", FeatureKind.WEB, Icons.Filled.AccountBalance,
            "/xsxy/xsxyqk_cxXsxyqkIndex.html"),
        Feature("xyyj", "N305516", "学业预警处理查询", "成绩学业", FeatureKind.WEB, Icons.Filled.Warning,
            "/xyyjjk/xyyjclcx_cxXyyjclcxxsIndex.html"),
        Feature("jxrl", "N155015", "教学日历查看", "培养方案", FeatureKind.WEB, Icons.Filled.Event,
            "/jsjxrl/jsjxrl_cxJsjxrlCkIndex.html"),
        Feature("zzxk", "N253512", "自主选课", "选课", FeatureKind.WEB, Icons.Filled.HowToReg,
            "/xsxk/zzxkyzb_cxZzxkYzbIndex.html"),
        Feature("kcyx", "N253525", "课程预选", "选课", FeatureKind.WEB, Icons.Filled.HowToReg,
            "/kcyx/kcyx_cxYxkcIndex.html?doType=details"),
        Feature("pay", "N0185", "学生缴费", "缴费", FeatureKind.WEB, Icons.Filled.Payment,
            "/paycenter/paycenter_cxGrjfIndex.html"),
        Feature("bysh", "N105508", "毕业审核结果核查", "成绩学业", FeatureKind.WEB, Icons.Filled.FactCheck,
            "/bygl/bysh_cxByshjgHcIndex.html"),
        Feature("xjyd", "N102020", "学籍异动申请", "申请办理", FeatureKind.WEB, Icons.Filled.ChangeCircle,
            "/xjyd/xjydsq_cxXjydsq.html?doType=details"),
        Feature("xszzy", "N106204", "学生转专业申请", "申请办理", FeatureKind.WEB, Icons.Filled.SwapHoriz,
            "/xszzy/xszzysqgl_cxXszzysqIndex.html?doType=details"),
        Feature("fxbm", "N1053", "辅修报名", "申请办理", FeatureKind.WEB, Icons.Filled.Assignment,
            "/fxgl/fxbm_cxXsfxbmIndex.html"),
        Feature("cxbm", "N1056", "重修报名", "申请办理", FeatureKind.WEB, Icons.Filled.Replay,
            "/cxbm/cxbm_cxXscxbmIndex.html"),
        Feature("xfrd", "N306603", "学分认定申请", "申请办理", FeatureKind.WEB, Icons.Filled.CreditCard,
            "/xfrdgl/xfrdsq_cxXfrdsqIndex.html"),
        Feature("cjxfrd", "N306010", "成绩学分认定申请", "申请办理", FeatureKind.WEB, Icons.Filled.CreditCard,
            "/cjxfrdgl/cjxfrdsq_cxCjxfrdsq.html?doType=details"),
        Feature("kcth", "N151530", "校内课程替代申请", "申请办理", FeatureKind.WEB, Icons.Filled.SwapHoriz,
            "/kcthgl/xskcthsq_cxXskcthIndex.html?sqlx=xnkc"),
        Feature("kcth_jd", "N151535", "课程学分节点替代", "申请办理", FeatureKind.WEB, Icons.Filled.SwapHoriz,
            "/kcthgl/xskcthsq_cxXskcthIndex.html?sqlx=xnkcxfjd"),
        Feature("jls", "N103520", "学生申请交流项目", "申请办理", FeatureKind.WEB, Icons.Filled.Science,
            "/jlsgl/xssqjlsxm_cxXssqJlsxm.html"),
        Feature("jls_cx", "N103535", "交流项目撤销申请", "申请办理", FeatureKind.WEB, Icons.Filled.Science,
            "/jlsgl/xssqcxjlsxm_cxXssqcxjlsxm.html"),
        Feature("jxrw", "N2511", "教学项目报名", "申请办理", FeatureKind.WEB, Icons.Filled.Assignment,
            "/jxrwbmgl/jxrwxmbm_cxJxrwxmbmIndex.html"),
        Feature("wjdc", "N402505", "问卷调查", "评价反馈", FeatureKind.WEB, Icons.Filled.Description,
            "/wjdcgl/wjdc_cxWjdcIndex.html"),
        Feature("jxxxfk", "N410510", "教学信息反馈", "评价反馈", FeatureKind.WEB, Icons.Filled.Feedback,
            "/jxxxygl/jxxxfk_cxJxxxfkIndex.html"),
    )

    fun byId(id: String): Feature? = all.find { it.id == id }

    fun webUrl(feature: Feature): String {
        val p = feature.path
        val sep = if (p.contains("?")) "&" else "?"
        return "https://jwxt.wzu.edu.cn/jwglxt$p${sep}gnmkdm=${feature.gnmkdm}&layout=default"
    }

    /** 手机端「我的」常用服务（精简；不含底部 Tab 已有的课表/成绩/考试） */
    val mobileShortcuts: List<Feature>
        get() = listOfNotNull(
            byId("xkmd"),   // 选课名单
            byId("xspj"),   // 评教
            byId("xsxy"),   // 学业情况
            byId("pyfa"),   // 培养方案
            byId("pay"),    // 缴费
            byId("zzxk"),   // 自主选课
            byId("zsdy"),   // 证书/等级考
            byId("cjzb"),   // 成绩总表
        )

    val categories: List<String> = all.map { it.category }.distinct()
}
