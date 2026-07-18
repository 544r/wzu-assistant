package cn.wzu.jwxt.data

/** 由成绩列表推导的学业概览（与 GpaSummary 同一套口径） */
data class AcademicOverview(
    val weightedGpa: Double,
    val totalCredits: Double,
    val courseCount: Int,
    val passedCredits: Double,
    val failedCount: Int,
    val byNature: List<Pair<String, Double>>,
    val byTerm: List<TermCredit>,
) {
    data class TermCredit(
        val label: String,
        val credits: Double,
        val gpa: Double,
        val count: Int,
    )

    companion object {
        fun from(grades: List<GradeItem>): AcademicOverview {
            val gpa = GpaSummary.from(grades)
            var passed = 0.0
            var failed = 0
            val natureMap = linkedMapOf<String, Double>()
            val termMap = linkedMapOf<String, MutableList<GradeItem>>()
            val gradeMap = mapOf(
                "优" to 95.0, "优秀" to 95.0,
                "良" to 85.0, "良好" to 85.0,
                "中" to 75.0, "中等" to 75.0,
                "及格" to 65.0, "合格" to 65.0, "通过" to 65.0,
                "不及格" to 50.0, "不合格" to 50.0, "不通过" to 50.0,
            )
            val skipScores = setOf("缓考", "缺考", "作弊", "取消资格", "免修")

            for (g in grades) {
                if (g.retaken) continue
                val scoreText = g.score.trim()
                if (scoreText in skipScores) continue
                val xf = g.credit.toDoubleOrNull() ?: 0.0
                var cj = scoreText.toDoubleOrNull()
                if (cj == null) cj = gradeMap[scoreText]
                var jd = g.gpaPoint.toDoubleOrNull()
                if (jd == null || (jd == 0.0 && cj != null && cj >= 60)) {
                    if (cj != null && cj >= 60) jd = (cj - 50.0) / 10.0
                }
                if (xf > 0 && jd != null) {
                    val nature = g.courseNature.ifBlank { "其他" }
                    natureMap[nature] = (natureMap[nature] ?: 0.0) + xf
                }
                val pass = when {
                    cj != null -> cj >= 60
                    scoreText in listOf("及格", "中等", "良好", "优秀", "通过", "合格") -> true
                    scoreText in listOf("不及格", "不通过", "不合格") -> false
                    jd != null -> jd > 0
                    else -> true
                }
                if (pass) passed += xf else if (xf > 0) failed++
                termMap.getOrPut(g.termLabel.ifBlank { "其他" }) { mutableListOf() }.add(g)
            }

            val byTerm = termMap.map { (label, list) ->
                val s = GpaSummary.from(list)
                TermCredit(label, s.totalCredits, s.weightedGpa, s.courseCount)
            }.sortedByDescending { it.label }

            return AcademicOverview(
                weightedGpa = gpa.weightedGpa,
                totalCredits = gpa.totalCredits,
                courseCount = gpa.courseCount,
                passedCredits = passed,
                failedCount = failed,
                byNature = natureMap.entries.map { it.key to it.value }.sortedByDescending { it.second },
                byTerm = byTerm,
            )
        }
    }
}
