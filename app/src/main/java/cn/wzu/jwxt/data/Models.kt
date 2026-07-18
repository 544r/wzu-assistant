package cn.wzu.jwxt.data

import org.json.JSONObject

data class StudentProfile(
    val studentId: String,
    val name: String,
    val college: String,
    val major: String,
    val className: String,
    val grade: String,
    val status: String,
    val gender: String,
    val education: String,
    val yearLength: String,
    val currentYear: String,
    val currentTerm: String,
    val yearName: String,
    val termName: String,
    val enrollDate: String,
    val raw: JSONObject? = null,
) {
    val displayTerm: String
        get() = buildString {
            if (yearName.isNotBlank()) append(yearName)
            if (termName.isNotBlank()) {
                if (isNotEmpty()) append(" ")
                append("第").append(termName).append("学期")
            }
        }
}

data class ScheduleCourse(
    val courseName: String,
    val courseCode: String,
    val teacher: String,
    val place: String,
    val campus: String,
    val weekday: Int,
    val weekdayName: String,
    val periods: String,
    val weeks: String,
    val credit: String,
    val category: String,
    val className: String,
    val building: String,
    val isPractice: Boolean = false,
) {
    val periodStart: Int
        get() = periods.substringBefore("-").toIntOrNull()
            ?: periods.substringBefore(",").toIntOrNull()
            ?: 0

    val periodEnd: Int
        get() {
            val part = periods.substringAfter("-", periods)
            return part.substringBefore(",").toIntOrNull() ?: periodStart
        }
}

data class GradeItem(
    val courseName: String,
    val courseCode: String,
    val score: String,
    val score100: String,
    val gpaPoint: String,
    val credit: String,
    val year: String,
    val yearName: String,
    val term: String,
    val termName: String,
    val courseNature: String,
    val examType: String,
    val teacher: String,
    val retaken: Boolean,
) {
    val termLabel: String
        get() {
            val y = yearName.ifBlank {
                val yi = year.toIntOrNull()
                if (yi != null) "$yi-${yi + 1}" else year
            }
            val t = when {
                term == "3" || termName == "1" -> "第1学期"
                term == "12" || termName == "2" -> "第2学期"
                term == "16" || termName == "3" -> "第3学期"
                termName.isNotBlank() && !termName.all { it.isDigit() } -> termName
                termName.isNotBlank() -> "第${termName}学期"
                term.isNotBlank() -> "学期$term"
                else -> ""
            }
            return listOf(y, t).filter { it.isNotBlank() }.joinToString(" ")
        }

    /** 排序键：学年降序、学期降序 */
    val termSortKey: String
        get() = "%s-%02d".format(year.ifBlank { "0000" }, termCodeOrder())

    private fun termCodeOrder(): Int = when (term.trim()) {
        "3" -> 1
        "12" -> 2
        "16" -> 3
        else -> termName.toIntOrNull() ?: 0
    }
}

data class ExamItem(
    val courseName: String,
    val courseCode: String,
    val examName: String,
    val time: String,
    val place: String,
    val campus: String,
    val seat: String,
    val credit: String,
    val year: String,
    val term: String,
)

data class TermOption(
    val xnm: String,
    val xqm: String,
    val label: String,
)

data class GpaSummary(
    val totalCredits: Double,
    val weightedGpa: Double,
    val courseCount: Int,
) {
    companion object {
        private val gradeMap = mapOf(
            "优" to 95.0, "优秀" to 95.0,
            "良" to 85.0, "良好" to 85.0,
            "中" to 75.0, "中等" to 75.0,
            "及格" to 65.0, "合格" to 65.0, "通过" to 65.0,
            "不及格" to 50.0, "不合格" to 50.0, "不通过" to 50.0,
        )
        private val skipScores = setOf("缓考", "缺考", "作弊", "取消资格", "免修")

        /**
         * 对齐 android-app spider.calculateGPA：
         * - 等级制映射
         * - 绩点为 0 但分数≥60 时用 (分-50)/10
         * - 缓考/缺考等跳过
         */
        fun from(grades: List<GradeItem>): GpaSummary {
            var credits = 0.0
            var points = 0.0
            var count = 0
            for (g in grades) {
                if (g.retaken) continue
                val scoreText = g.score.trim()
                if (scoreText in skipScores) continue
                val xf = g.credit.toDoubleOrNull() ?: continue
                if (xf <= 0) continue

                var cj = scoreText.toDoubleOrNull()
                if (cj == null) {
                    cj = gradeMap[scoreText]
                }
                var jd = g.gpaPoint.toDoubleOrNull()
                if (jd == null || (jd == 0.0 && cj != null && cj >= 60)) {
                    if (cj != null && cj >= 60) {
                        jd = (cj - 50.0) / 10.0
                    } else if (jd == null) {
                        continue
                    }
                }
                credits += xf
                points += xf * jd
                count++
            }
            val gpa = if (credits > 0) points / credits else 0.0
            return GpaSummary(credits, gpa, count)
        }
    }
}

/** 选课名单 / 选课确认 */
data class CoursePickItem(
    val courseName: String,
    val courseCode: String,
    val teacher: String,
    val className: String,
    val credit: String,
    val nature: String,
    val place: String,
    val time: String,
    val campus: String,
    val selectedTime: String,
    val paid: String,
    val retake: String,
)

/** 重修课程目录项 */
data class RetakeCourseItem(
    val courseName: String,
    val courseCode: String,
    val credit: String,
    val category: String,
    val college: String,
    val yearName: String,
    val termName: String,
    val status: String,
)

/** 评教记录 */
data class EvalItem(
    val courseName: String,
    val teacher: String,
    val score: String,
    val status: String,
    val className: String,
    val college: String,
)

/** 证书/等级考 */
data class CertificateInfo(
    val studentId: String,
    val name: String,
    val college: String,
    val major: String,
    val className: String,
    val degree: String,
    val cet4: String,
    val cet6: String,
    val graduated: String,
    val extras: Map<String, String> = emptyMap(),
)

/** 成绩总表学籍头信息（成绩明细用已拉取的成绩列表拼） */
data class TranscriptSummary(
    val studentId: String,
    val name: String,
    val college: String,
    val major: String,
    val className: String,
    val grade: String,
    val payStatus: String,
    val status: String = "",
    val education: String = "",
    val campus: String = "",
    val gender: String = "",
    val yearLength: String = "",
    val extras: Map<String, String> = emptyMap(),
)

/** 教学执行计划条目 */
data class PlanItem(
    val major: String,
    val grade: String,
    val college: String,
    val type: String,
    val classCount: String,
    val id: String,
)

/** 通用键值行（列表展示） */
data class KeyValueRow(
    val title: String,
    val subtitle: String,
    val meta: String = "",
)
