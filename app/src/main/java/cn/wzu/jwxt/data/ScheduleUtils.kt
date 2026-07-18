package cn.wzu.jwxt.data

/**
 * 课表展示用：把同一门课的连续节次合并成一个块。
 */
data class ScheduleBlock(
    val course: ScheduleCourse,
    val day: Int, // 1-7
    val start: Int,
    val end: Int,
) {
    val rowSpan: Int get() = (end - start + 1).coerceAtLeast(1)
}

/** 今日/下一节摘要 */
data class NextClassInfo(
    val course: ScheduleCourse,
    val periodStart: Int,
    val periodEnd: Int,
    val label: String, // 进行中 / 下一节 / 今日已结束
)

object ScheduleUtils {
    fun parseWeeks(zcd: String): Set<Int> {
        if (zcd.isBlank()) return emptySet()
        val set = mutableSetOf<Int>()
        val cleaned = zcd.replace("周", "").replace(" ", "")
        for (part in cleaned.split(",", "，", ";")) {
            val p = part.trim()
            if (p.isEmpty()) continue
            if ("-" in p) {
                val a = p.substringBefore("-").toIntOrNull() ?: continue
                val b = p.substringAfter("-").toIntOrNull() ?: continue
                for (w in a..b) set += w
            } else {
                p.toIntOrNull()?.let { set += it }
            }
        }
        return set
    }

    fun allWeeks(courses: List<ScheduleCourse>): List<Int> {
        val s = sortedSetOf<Int>()
        courses.filter { !it.isPractice }.forEach { s.addAll(parseWeeks(it.weeks)) }
        return if (s.isEmpty()) (1..16).toList() else s.toList()
    }

    fun filterByWeek(courses: List<ScheduleCourse>, week: Int?): List<ScheduleCourse> {
        if (week == null) return courses
        return courses.filter { c ->
            if (c.isPractice) true
            else {
                val w = parseWeeks(c.weeks)
                w.isEmpty() || week in w
            }
        }
    }

    fun toBlocks(courses: List<ScheduleCourse>): List<ScheduleBlock> {
        val grid = courses.filter { !it.isPractice && it.weekday in 1..7 }
        val groups = grid.groupBy {
            listOf(it.weekday, it.courseName, it.place, it.teacher, it.weeks, it.courseCode)
        }
        val blocks = mutableListOf<ScheduleBlock>()
        for ((_, list) in groups) {
            val ranges = list.map { it.periodStart to it.periodEnd }
                .filter { it.first > 0 }
                .sortedBy { it.first }
            if (ranges.isEmpty()) continue
            var s = ranges.first().first
            var e = ranges.first().second
            val sample = list.first()
            fun flush() {
                blocks += ScheduleBlock(sample, sample.weekday, s, e)
            }
            for (i in 1 until ranges.size) {
                val (a, b) = ranges[i]
                if (a <= e + 1) {
                    e = maxOf(e, b)
                } else {
                    flush()
                    s = a
                    e = b
                }
            }
            flush()
        }
        return blocks
    }

    fun todayWeekday(): Int {
        val cal = java.util.Calendar.getInstance()
        return when (cal.get(java.util.Calendar.DAY_OF_WEEK)) {
            java.util.Calendar.MONDAY -> 1
            java.util.Calendar.TUESDAY -> 2
            java.util.Calendar.WEDNESDAY -> 3
            java.util.Calendar.THURSDAY -> 4
            java.util.Calendar.FRIDAY -> 5
            java.util.Calendar.SATURDAY -> 6
            java.util.Calendar.SUNDAY -> 7
            else -> 0
        }
    }

    /** 默认展示周：优先「全部周」，避免瞎猜教学周 */
    fun defaultWeek(courses: List<ScheduleCourse>): Int? {
        // null = 全部周。真实「当前教学周」需要校历/开学日，接口未提供时不猜。
        return null
    }

    fun periodStartMinutes(period: Int): Int = when (period) {
        1 -> 8 * 60
        2 -> 8 * 60 + 55
        3 -> 10 * 60 + 10
        4 -> 11 * 60 + 5
        5 -> 14 * 60
        6 -> 14 * 60 + 55
        7 -> 16 * 60 + 10
        8 -> 17 * 60 + 5
        9 -> 19 * 60
        10 -> 19 * 60 + 55
        11 -> 20 * 60 + 50
        12 -> 21 * 60 + 45
        else -> 8 * 60
    }

    fun periodEndMinutes(period: Int): Int = periodStartMinutes(period) + 45

    fun nowMinutes(): Int {
        val cal = java.util.Calendar.getInstance()
        return cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
    }

    fun nextClass(courses: List<ScheduleCourse>, week: Int?): NextClassInfo? {
        val day = todayWeekday()
        if (day == 0) return null
        val todayCourses = filterByWeek(courses, week)
            .filter { !it.isPractice && it.weekday == day && it.periodStart > 0 }
            .sortedBy { it.periodStart }
        if (todayCourses.isEmpty()) return null

        val now = nowMinutes()
        for (c in todayCourses) {
            val s = periodStartMinutes(c.periodStart)
            val e = periodEndMinutes(c.periodEnd)
            if (now in s until e) {
                return NextClassInfo(c, c.periodStart, c.periodEnd, "进行中")
            }
        }
        for (c in todayCourses) {
            val s = periodStartMinutes(c.periodStart)
            if (s > now) {
                return NextClassInfo(c, c.periodStart, c.periodEnd, "下一节")
            }
        }
        val last = todayCourses.last()
        return NextClassInfo(last, last.periodStart, last.periodEnd, "今日已结束")
    }
}
