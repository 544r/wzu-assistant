package cn.wzu.jwxt.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.wzu.jwxt.data.StudentProfile
import cn.wzu.jwxt.network.JwxtApi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    profile: StudentProfile?,
    featureCount: Int = 0,
    onLogout: () -> Unit,
    onRefreshAll: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize()) {
        if (onBack != null) {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        } else {
            Text(
                "设置",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(16.dp),
            )
        }

        Column(Modifier.padding(16.dp)) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("服务地址", style = MaterialTheme.typography.labelLarge)
                    Text(JwxtApi.BASE, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Text("登录方式", style = MaterialTheme.typography.labelLarge)
                    Text("学号 + 密码（学校统一身份认证）", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Text("常用服务", style = MaterialTheme.typography.labelLarge)
                    Text("我的页 $featureCount 项快捷入口", style = MaterialTheme.typography.bodyMedium)
                    if (profile != null) {
                        Spacer(Modifier.height(12.dp))
                        Text("当前用户", style = MaterialTheme.typography.labelLarge)
                        Text("${profile.name}（${profile.studentId}）", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onRefreshAll, modifier = Modifier.fillMaxWidth()) {
                Text("刷新课表/成绩/考试")
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
                Text("退出登录")
            }

            Spacer(Modifier.height(24.dp))
            Text(
                "密码仅保存在本机（可选记住）。选课/缴费等复杂功能在内置网页中打开。非学校官方应用。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
