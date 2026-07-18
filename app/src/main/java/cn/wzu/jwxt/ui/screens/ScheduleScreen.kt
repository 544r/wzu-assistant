package cn.wzu.jwxt.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.wzu.jwxt.data.NextClassInfo
import cn.wzu.jwxt.data.ScheduleBlock
import cn.wzu.jwxt.data.ScheduleCourse
import cn.wzu.jwxt.data.ScheduleUtils
import cn.wzu.jwxt.data.TermOption
import cn.wzu.jwxt.ui.components.EmptyState
import cn.wzu.jwxt.ui.components.ErrorBanner
import cn.wzu.jwxt.ui.components.LoadingBar
import cn.wzu.jwxt.ui.components.RefreshAction
import cn.wzu.jwxt.ui.components.ScreenHeader
import cn.wzu.jwxt.ui.components.SoftCard
import cn.wzu.jwxt.ui.theme.SchedulePalette

private val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
private val periodCount = 12

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    courses: List<ScheduleCourse>,
    terms: List<TermOption>,
    selected: TermOption,
    selectedWeek: Int?,
    loading: Boolean,
    error: String?,
    onTermSelected: (TermOption) -> Unit,
    onWeekSelected: (Int?) -> Unit,
    onRefresh: () -> Unit,
) {
    val today = remember { ScheduleUtils.todayWeekday() }
    val weeks = remember(courses) { ScheduleUtils.allWeeks(courses) }
    val filtered = remember(courses, selectedWeek) {
        ScheduleUtils.filterByWeek(courses, selectedWeek)
    }
    val blocks = remember(filtered) { ScheduleUtils.toBlocks(filtered) }
    val practice = filtered.filter { it.isPractice }
    val next = remember(courses, selectedWeek) { ScheduleUtils.nextClass(courses, selectedWeek) }
    var detail by remember { mutableStateOf<ScheduleBlock?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var termExpanded by remember { mutableStateOf(false) }

    val leftW = 26.dp
    val cellH = 46.dp
    val headerH = 26.dp

    fun shiftWeek(delta: Int) {
        if (weeks.isEmpty()) return
        val cur = selectedWeek ?: weeks.first()
        val idx = weeks.indexOf(cur).let { if (it < 0) 0 else it } + delta
        if (idx in weeks.indices) onWeekSelected(weeks[idx])
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        ScreenHeader(
            title = "课表",
            subtitle = selected.label,
            actions = { RefreshAction(onRefresh) },
        )
        LoadingBar(loading)
        ErrorBanner(error, onRetry = onRefresh)

        // 下一节卡片
        if (next != null) {
            SoftCard(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        next.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        next.course.courseName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        listOfNotNull(
                            "第${next.periodStart}-${next.periodEnd}节",
                            next.course.place.takeIf { it.isNotBlank() },
                            next.course.teacher.takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        // 学期
        ExposedDropdownMenuBox(
            expanded = termExpanded,
            onExpandedChange = { termExpanded = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            OutlinedTextField(
                value = selected.label,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text("学期") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(termExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            androidx.compose.material3.DropdownMenu(
                expanded = termExpanded,
                onDismissRequest = { termExpanded = false },
            ) {
                terms.forEach { term ->
                    DropdownMenuItem(
                        text = { Text(term.label) },
                        onClick = {
                            termExpanded = false
                            onTermSelected(term)
                        },
                    )
                }
            }
        }

        // 周切换：左右箭头 + 左右滑
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { shiftWeek(-1) }, enabled = weeks.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一周")
            }
            TextButton(
                onClick = { /* stay */ },
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    when (selectedWeek) {
                        null -> "全部周（点两侧切周）"
                        else -> "第 ${selectedWeek} 周"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            TextButton(onClick = { onWeekSelected(null) }) {
                Text("全部", style = MaterialTheme.typography.labelLarge)
            }
            IconButton(onClick = { shiftWeek(1) }, enabled = weeks.isNotEmpty()) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一周")
            }
        }

        if (blocks.isEmpty() && practice.isEmpty() && !loading) {
            EmptyState(
                title = if (selectedWeek != null) "本周暂无课程" else "暂无课程",
                description = "换一周或换学期看看",
                actionLabel = "刷新",
                onAction = onRefresh,
            )
        } else {
            var dragAcc by remember { mutableFloatStateOf(0f) }
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .pointerInput(weeks, selectedWeek) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                when {
                                    dragAcc > 80 -> shiftWeek(-1)
                                    dragAcc < -80 -> shiftWeek(1)
                                }
                                dragAcc = 0f
                            },
                            onHorizontalDrag = { _, dx -> dragAcc += dx },
                        )
                    },
            ) {
                val totalW = maxWidth
                val cellW = (totalW - leftW) / 7
                val vScroll = rememberScrollState()

                Column(Modifier.verticalScroll(vScroll)) {
                    Row {
                        Box(Modifier.width(leftW).height(headerH))
                        weekdayLabels.forEachIndexed { idx, d ->
                            val day = idx + 1
                            val isToday = day == today
                            Text(
                                d,
                                modifier = Modifier
                                    .width(cellW)
                                    .height(headerH)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isToday) MaterialTheme.colorScheme.primaryContainer
                                        else Color.Transparent,
                                    )
                                    .padding(vertical = 4.dp),
                                textAlign = TextAlign.Center,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Box {
                        Column {
                            for (period in 1..periodCount) {
                                Row {
                                    Text(
                                        "$period",
                                        modifier = Modifier
                                            .width(leftW)
                                            .height(cellH)
                                            .padding(top = 2.dp),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    for (day in 1..7) {
                                        val isToday = day == today
                                        Box(
                                            modifier = Modifier
                                                .width(cellW)
                                                .height(cellH)
                                                .padding(1.dp)
                                                .border(
                                                    0.5.dp,
                                                    if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                                    RoundedCornerShape(5.dp),
                                                )
                                                .background(
                                                    if (isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.04f)
                                                    else Color.Transparent,
                                                    RoundedCornerShape(5.dp),
                                                ),
                                        )
                                    }
                                }
                            }
                        }

                        blocks.forEach { block ->
                            val color = SchedulePalette[
                                kotlin.math.abs(block.course.courseName.hashCode()) % SchedulePalette.size
                            ]
                            val x = leftW + cellW * (block.day - 1)
                            val y = cellH * (block.start - 1)
                            val h = cellH * block.rowSpan
                            Box(
                                modifier = Modifier
                                    .offset(x = x, y = y)
                                    .width(cellW)
                                    .height(h)
                                    .padding(1.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(color)
                                    .clickable { detail = block }
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                            ) {
                                Column {
                                    Text(
                                        block.course.courseName,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = if (block.rowSpan >= 2) 3 else 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 11.sp,
                                        color = Color(0xFF1A1C1E),
                                    )
                                    if (block.rowSpan >= 2 && block.course.place.isNotBlank()) {
                                        Text(
                                            block.course.place,
                                            fontSize = 9.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            color = Color(0xFF42474E),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (practice.isNotEmpty()) {
                Text(
                    "实践课",
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
                practice.forEach { c ->
                    Text(
                        "· ${c.courseName}  ${c.teacher}  ${c.weeks}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 1.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    detail?.let { block ->
        ModalBottomSheet(
            onDismissRequest = { detail = null },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            val c = block.course
            Column(Modifier.padding(horizontal = 22.dp, vertical = 8.dp)) {
                Text(c.courseName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                DetailLine("时间", "周${weekdayLabels.getOrElse(block.day - 1) { "?" }} 第${block.start}-${block.end}节")
                DetailLine("周次", c.weeks.ifBlank { "—" })
                DetailLine(
                    "地点",
                    listOf(c.place, c.building, c.campus).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "—" },
                )
                DetailLine("教师", c.teacher.ifBlank { "—" })
                DetailLine("学分", c.credit.ifBlank { "—" })
                DetailLine("类别", c.category.ifBlank { "—" })
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun DetailLine(k: String, v: String) {
    Row(Modifier.padding(vertical = 6.dp)) {
        Text(
            k,
            modifier = Modifier.width(56.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
