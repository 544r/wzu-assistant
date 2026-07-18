package cn.wzu.jwxt.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.wzu.jwxt.data.CertificateInfo
import cn.wzu.jwxt.data.CoursePickItem
import cn.wzu.jwxt.data.EvalItem
import cn.wzu.jwxt.data.GpaSummary
import cn.wzu.jwxt.data.GradeItem
import cn.wzu.jwxt.data.PlanItem
import cn.wzu.jwxt.data.RetakeCourseItem
import cn.wzu.jwxt.data.TermOption
import cn.wzu.jwxt.data.TranscriptSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleListScaffold(
    title: String,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    termBar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
            },
            actions = {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                }
            },
        )
        if (termBar != null) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { termBar() }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error != null) {
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermPicker(
    terms: List<TermOption>,
    selected: TermOption,
    onSelected: (TermOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("学期") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
        )
        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            terms.forEach { term ->
                DropdownMenuItem(
                    text = { Text(term.label) },
                    onClick = {
                        expanded = false
                        onSelected(term)
                    },
                )
            }
        }
    }
}

@Composable
fun CoursePickScreen(
    title: String,
    items: List<CoursePickItem>,
    terms: List<TermOption>,
    selected: TermOption,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onTerm: (TermOption) -> Unit,
) {
    SimpleListScaffold(title, loading, error, onBack, onRefresh, termBar = {
        TermPicker(terms, selected, onTerm)
    }) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (items.isEmpty() && !loading) {
                item { Text("暂无数据", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(items) { c ->
                Card(Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(1.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(c.courseName, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            listOfNotNull(
                                c.courseCode.takeIf { it.isNotBlank() },
                                c.credit.takeIf { it.isNotBlank() }?.let { "学分 $it" },
                                c.teacher.takeIf { it.isNotBlank() },
                                c.nature.takeIf { it.isNotBlank() },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val line2 = listOfNotNull(
                            c.time.takeIf { it.isNotBlank() },
                            c.place.takeIf { it.isNotBlank() },
                            c.campus.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (line2.isNotBlank()) {
                            Text(line2, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RetakeScreen(
    items: List<RetakeCourseItem>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    SimpleListScaffold("重修课程查询", loading, error, onBack, onRefresh) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(
                    "展示前 ${items.size} 条（全校重修目录）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(items) { c ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(c.courseName, fontWeight = FontWeight.SemiBold)
                        Text(
                            listOfNotNull(
                                c.courseCode,
                                c.credit.takeIf { it.isNotBlank() }?.let { "学分 $it" },
                                c.category,
                                c.college,
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EvalScreen(
    items: List<EvalItem>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    SimpleListScaffold("学生评价", loading, error, onBack, onRefresh) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (items.isEmpty() && !loading) item { Text("暂无评教记录") }
            items(items) { e ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.courseName, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (e.score.isNotBlank()) {
                                Text(e.score, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            listOfNotNull(e.teacher, e.college, e.status).filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CertificateScreen(
    info: CertificateInfo?,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    SimpleListScaffold("证书 / 等级考", loading, error, onBack, onRefresh) {
        Column(Modifier.padding(16.dp)) {
            if (info == null && !loading) {
                Text("暂无数据")
            } else if (info != null) {
                InfoPairs(
                    listOf(
                        "姓名" to info.name,
                        "学号" to info.studentId,
                        "学院" to info.college,
                        "专业" to info.major,
                        "班级" to info.className,
                        "层次" to info.degree,
                        "CET4" to info.cet4,
                        "CET6" to info.cet6,
                        "毕业标记" to info.graduated,
                    ),
                )
                Text(
                    "正式打印请在「网页功能」中打开学生证书打印。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}

@Composable
fun TranscriptScreen(
    info: TranscriptSummary?,
    grades: List<GradeItem>,
    gpa: GpaSummary?,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOpenOfficialPrint: () -> Unit = {},
) {
    val summary = gpa ?: GpaSummary.from(grades)
    val grouped = remember(grades) {
        grades.groupBy { it.termLabel.ifBlank { "其他" } }
            .toList()
            .sortedByDescending { (label, list) ->
                list.firstOrNull()?.termSortKey ?: label
            }
    }

    SimpleListScaffold("成绩总表", loading, error, onBack, onRefresh) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (info == null && grades.isEmpty() && !loading) {
                item { Text("暂无数据") }
            }

            if (info != null) {
                item {
                    InfoPairs(
                        listOf(
                            "姓名" to info.name,
                            "学号" to info.studentId,
                            "学院" to info.college,
                            "专业" to info.major,
                            "班级" to info.className,
                            "年级" to info.grade,
                            "学籍" to info.status,
                            "学历" to info.education,
                            "校区" to info.campus,
                            "学制" to info.yearLength,
                            "缴费" to info.payStatus,
                        ),
                    )
                }
            }

            if (grades.isNotEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "%.3f".format(summary.weightedGpa),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text("GPA", style = MaterialTheme.typography.labelSmall)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "%.1f".format(summary.totalCredits),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text("学分", style = MaterialTheme.typography.labelSmall)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    summary.courseCount.toString(),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text("课程", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                grouped.forEach { (term, list) ->
                    item {
                        Text(
                            term,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(list) { g ->
                        Card(Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(g.courseName, fontWeight = FontWeight.Medium)
                                    Text(
                                        listOfNotNull(
                                            g.credit.takeIf { it.isNotBlank() }?.let { "$it 学分" },
                                            g.courseNature.takeIf { it.isNotBlank() },
                                            g.gpaPoint.takeIf { it.isNotBlank() }?.let { "绩点 $it" },
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    g.score.ifBlank { "—" },
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            } else if (!loading) {
                item {
                    Text(
                        "暂无成绩明细，请下拉刷新或先打开「成绩」页加载。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = onOpenOfficialPrint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("打开官网成绩总表打印页")
                }
                Text(
                    "上表为 App 根据成绩数据汇总，可作查阅；盖章/正式打印以官网为准。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                )
            }
        }
    }
}

@Composable
fun PlanScreen(
    items: List<PlanItem>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    SimpleListScaffold("教学执行计划", loading, error, onBack, onRefresh) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("展示前 ${items.size} 条", style = MaterialTheme.typography.bodySmall)
            }
            items(items) { p ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            listOf(p.grade, p.major, p.type).filter { it.isNotBlank() }.joinToString(" · ")
                                .ifBlank { p.id },
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            listOfNotNull(
                                p.college.takeIf { it.isNotBlank() },
                                p.classCount.takeIf { it.isNotBlank() }?.let { "班级数 $it" },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPairs(rows: List<Pair<String, String>>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            rows.forEach { (k, v) ->
                if (v.isNotBlank()) {
                    Row(Modifier.padding(vertical = 6.dp)) {
                        Text(k, Modifier.weight(0.35f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, Modifier.weight(0.65f), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
