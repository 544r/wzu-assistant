package cn.wzu.jwxt.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.wzu.jwxt.data.GpaSummary
import cn.wzu.jwxt.data.GradeItem
import cn.wzu.jwxt.data.TermOption
import cn.wzu.jwxt.ui.components.EmptyState
import cn.wzu.jwxt.ui.components.ErrorBanner
import cn.wzu.jwxt.ui.components.LoadingBar
import cn.wzu.jwxt.ui.components.ScreenHeader
import cn.wzu.jwxt.ui.components.SoftCard

/**
 * 成绩页对齐 android-app「成绩助手」习惯：
 * - 学期下拉筛选（全部 / 某学期）
 * - 顶部 GPA · 课程数 · 学分 三卡（随筛选变化）
 * - 扁平列表，分数按档位上色
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradesScreen(
    grades: List<GradeItem>,
    terms: List<TermOption>,
    /** null = 全部学期 */
    gradeFilter: TermOption?,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onFilterTerm: (TermOption?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    val visible = remember(grades, gradeFilter) {
        if (gradeFilter == null) grades
        else grades.filter {
            it.year == gradeFilter.xnm && it.term == gradeFilter.xqm
        }
    }
    val stats = remember(visible) { GpaSummary.from(visible) }

    // 筛选项：全部 + 有成绩的学期（从数据推）+ 标准学期列表
    val filterOptions = remember(grades, terms) {
        val fromData = grades
            .map { it.year to it.term }
            .filter { it.first.isNotBlank() && it.second.isNotBlank() }
            .distinct()
        val fromTerms = terms.map { it.xnm to it.xqm }
        val keys = (fromData + fromTerms).distinct()
        listOf(null to "全部学期") + keys.map { (xnm, xqm) ->
            val t = terms.firstOrNull { it.xnm == xnm && it.xqm == xqm }
            val label = t?.label ?: run {
                val y = xnm.toIntOrNull()
                val termNo = when (xqm) {
                    "3" -> "第1学期"
                    "12" -> "第2学期"
                    "16" -> "第3学期"
                    else -> "学期$xqm"
                }
                if (y != null) "$y-${y + 1} $termNo" else "$xnm $termNo"
            }
            TermOption(xnm, xqm, label) to label
        }.sortedByDescending { (t, _) -> "${t.xnm}-${t.xqm.padStart(2, '0')}" }
    }

    val filterLabel = when {
        gradeFilter == null -> "全部学期"
        else -> filterOptions.firstOrNull { it.first?.xnm == gradeFilter.xnm && it.first?.xqm == gradeFilter.xqm }?.second
            ?: gradeFilter.label
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(
            title = "成绩",
            subtitle = if (visible.isNotEmpty()) "${visible.size} 门课" else null,
            actions = {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                }
            },
        )
        LoadingBar(loading)
        ErrorBanner(error, onRetry = onRefresh)

        // 学期下拉
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            OutlinedTextField(
                value = filterLabel,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text("学期") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            androidx.compose.material3.DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                filterOptions.forEach { (term, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            expanded = false
                            onFilterTerm(term)
                        },
                    )
                }
            }
        }

        if (visible.isEmpty() && !loading) {
            EmptyState(
                title = "暂无成绩",
                description = if (gradeFilter == null) "还没有成绩数据" else "该学期暂无成绩",
                actionLabel = "刷新",
                onAction = onRefresh,
            )
            return
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            // GPA 三卡（对齐成绩助手）
            item {
                SoftCard(modifier = Modifier.padding(bottom = 12.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        StatCol(
                            value = "%.3f".format(stats.weightedGpa),
                            label = "平均绩点 GPA",
                            emphasize = true,
                        )
                        StatCol(
                            value = stats.courseCount.toString(),
                            label = "课程数",
                        )
                        StatCol(
                            value = "%.1f".format(stats.totalCredits),
                            label = "总学分",
                        )
                    }
                }
            }

            item {
                SoftCard {
                    Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                        Text(
                            "成绩列表",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                        visible.forEachIndexed { index, g ->
                            GradeRow(g)
                            if (index != visible.lastIndex) {
                                Spacer(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .padding(horizontal = 12.dp)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StatCol(value: String, label: String, emphasize: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = if (emphasize) MaterialTheme.typography.headlineSmall
            else MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (emphasize) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun GradeRow(g: GradeItem) {
    val scoreColor = scoreColor(g.score)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                g.courseName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    g.credit.takeIf { it.isNotBlank() }?.let { "$it 学分" },
                    g.courseNature.takeIf { it.isNotBlank() },
                    g.gpaPoint.takeIf { it.isNotBlank() }?.let { "绩点 $it" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            g.score.ifBlank { "--" },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = scoreColor,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
private fun scoreColor(score: String): Color {
    val n = score.trim().toDoubleOrNull()
    val scheme = MaterialTheme.colorScheme
    return when {
        n == null -> {
            when (score.trim()) {
                "优", "优秀" -> Color(0xFF16A34A)
                "良", "良好" -> scheme.primary
                "中", "中等", "及格", "合格", "通过" -> Color(0xFFD97706)
                "不及格", "不合格", "不通过" -> scheme.error
                else -> scheme.onSurface
            }
        }
        n >= 90 -> Color(0xFF16A34A)
        n >= 80 -> scheme.primary
        n >= 60 -> Color(0xFFD97706)
        n > 0 -> scheme.error
        else -> scheme.onSurface
    }
}
