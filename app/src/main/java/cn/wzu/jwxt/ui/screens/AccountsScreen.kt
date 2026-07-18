package cn.wzu.jwxt.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import cn.wzu.jwxt.data.SavedAccount
import cn.wzu.jwxt.data.WebDavConfig
import cn.wzu.jwxt.ui.components.SoftCard

/**
 * 账号列表 + 隐藏的 WebDAV 备份区。
 * 入口：标题「学号」连点 3 下（2.5 秒内），无波纹。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    accounts: List<SavedAccount>,
    activeId: String,
    loading: Boolean,
    error: String?,
    backupHint: String? = null,
    webDav: WebDavConfig = WebDavConfig(),
    onBack: () -> Unit,
    onSwitch: (SavedAccount) -> Unit,
    onDelete: (SavedAccount) -> Unit,
    onAdd: () -> Unit,
    onSaveWebDav: (WebDavConfig) -> Unit = {},
    onBackup: () -> Unit = {},
    onRestore: () -> Unit = {},
) {
    var showBackup by remember { mutableStateOf(false) }
    var titleTaps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val titleInteraction = remember { MutableInteractionSource() }

    var url by remember(webDav.url) { mutableStateOf(webDav.url) }
    var user by remember(webDav.user) { mutableStateOf(webDav.user) }
    var pass by remember(webDav.pass) { mutableStateOf(webDav.pass) }
    var enc by remember(webDav.encryptPassphrase) { mutableStateOf(webDav.encryptPassphrase) }

    fun onTitleTap() {
        val now = System.currentTimeMillis()
        // 放宽到 2.5s，避免连点太快/太慢都计不上
        titleTaps = if (now - lastTap > 2500L) 1 else titleTaps + 1
        lastTap = now
        if (titleTaps >= 3) {
            titleTaps = 0
            showBackup = !showBackup
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                // 用 clickable + 大 padding，避免 TextButton 在 TopAppBar 里点不到
                Box(
                    modifier = Modifier
                        .clickable(
                            interactionSource = titleInteraction,
                            indication = null,
                            onClick = { onTitleTap() },
                        )
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    Text(
                        "学号",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack, enabled = !loading) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
            },
        )

        if (loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (!error.isNullOrBlank()) {
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
        if (!backupHint.isNullOrBlank()) {
            Text(
                backupHint,
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            accounts.forEach { acc ->
                val active = acc.id == activeId
                SoftCard(
                    onClick = if (!active && !loading && acc.password.isNotBlank()) {
                        { onSwitch(acc) }
                    } else {
                        null
                    },
                ) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                acc.displayName.ifBlank { acc.username },
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                acc.username,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (active) {
                                Text(
                                    "当前",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (!active) {
                            TextButton(
                                onClick = { onDelete(acc) },
                                enabled = !loading,
                            ) {
                                Text("移除", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            TextButton(
                onClick = onAdd,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "使用其他学号",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (showBackup) {
                Spacer(Modifier.height(16.dp))
                SoftCard {
                    Column(Modifier.padding(14.dp)) {
                        Text("数据", fontWeight = FontWeight.SemiBold)
                        Text(
                            "兼容成绩助手：上传/下载 wzu_scores_sync.json",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
                        )
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("WebDAV 地址") },
                            placeholder = { Text("https://dav.jianguoyun.com/dav/目录/") },
                            shape = RoundedCornerShape(12.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = user,
                            onValueChange = { user = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("账号") },
                            shape = RoundedCornerShape(12.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = pass,
                            onValueChange = { pass = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("应用密码") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            shape = RoundedCornerShape(12.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = enc,
                            onValueChange = { enc = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("可选：额外加密口令") },
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(12.dp),
                        )
                        Text(
                            "留空则只写成绩助手明文格式；填写则额外上传加密文件",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                onSaveWebDav(
                                    WebDavConfig(
                                        url = url,
                                        user = user,
                                        pass = pass,
                                        encryptPassphrase = enc,
                                    ),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !loading,
                        ) {
                            Text("保存配置")
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onSaveWebDav(
                                        WebDavConfig(url, user, pass, enc),
                                    )
                                    onBackup()
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !loading,
                            ) {
                                Text("备份")
                            }
                            OutlinedButton(
                                onClick = {
                                    onSaveWebDav(
                                        WebDavConfig(url, user, pass, enc),
                                    )
                                    onRestore()
                                },
                                modifier = Modifier.weight(1f),
                                enabled = !loading,
                            ) {
                                Text("恢复")
                            }
                        }
                    }
                }
            }
        }
    }
}
