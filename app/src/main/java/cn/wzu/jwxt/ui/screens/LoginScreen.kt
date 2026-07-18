package cn.wzu.jwxt.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import cn.wzu.jwxt.data.SavedAccount
import cn.wzu.jwxt.ui.components.SoftCard

/**
 * 登录页不展示账号列表（避免旁人一眼看出多账号）。
 * 有保存密码时静默预填；「添加」场景 blankForm 空表单。
 */
@Composable
fun LoginScreen(
    loading: Boolean,
    error: String?,
    initialUsername: String = "",
    initialPassword: String = "",
    initialRemember: Boolean = true,
    blankForm: Boolean = false,
    savedAccounts: List<SavedAccount> = emptyList(),
    onPasswordLogin: (username: String, password: String, remember: Boolean) -> Unit,
    onQuickLogin: (SavedAccount) -> Unit = {},
    /** 添加账号时的「取消」，回到原登录态 */
    onCancelAdd: (() -> Unit)? = null,
) {
    var username by remember { mutableStateOf(if (blankForm) "" else initialUsername) }
    var password by remember { mutableStateOf(if (blankForm) "" else initialPassword) }
    var remember by remember { mutableStateOf(if (blankForm) true else initialRemember) }
    var showPassword by remember { mutableStateOf(false) }

    LaunchedEffect(blankForm, initialUsername, initialPassword) {
        if (blankForm) {
            username = ""
            password = ""
            remember = true
        } else {
            if (initialUsername.isNotBlank()) username = initialUsername
            if (initialPassword.isNotBlank()) password = initialPassword
        }
    }

    // 系统返回键 = 取消添加
    BackHandler(enabled = blankForm && onCancelAdd != null && !loading) {
        onCancelAdd?.invoke()
    }

    val bg = Brush.verticalGradient(
        listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background,
        ),
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                            ),
                        ),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.School, null, tint = Color.White, modifier = Modifier.size(40.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text("温大教务", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                if (blankForm) "使用其他学号登录" else "课表 · 成绩 · 考试",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
            )
            if (blankForm && onCancelAdd != null) {
                TextButton(
                    onClick = onCancelAdd,
                    enabled = !loading,
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    Text("取消，回到原来的账号")
                }
            } else {
                Spacer(Modifier.height(16.dp))
            }

            SoftCard {
                Column(Modifier.padding(18.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("学号") },
                        leadingIcon = { Icon(Icons.Filled.Person, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors(),
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("密码") },
                        leadingIcon = { Icon(Icons.Filled.Lock, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        visualTransformation = if (showPassword) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showPassword = !showPassword }) {
                                Text(if (showPassword) "隐藏" else "显示")
                            }
                        },
                        colors = fieldColors(),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Checkbox(checked = remember, onCheckedChange = { remember = it })
                        Text("记住密码", style = MaterialTheme.typography.bodySmall)
                    }

                    if (!error.isNullOrBlank()) {
                        Text(
                            error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { onPasswordLogin(username, password, remember) },
                        enabled = !loading && username.isNotBlank() && password.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(0.dp),
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.size(10.dp))
                            Text("登录中…")
                        } else {
                            Text("登录", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }

            // 不列出多账号；仅当预填了学号且库里有别的号时，给一行很淡的「换一个」
            val others = savedAccounts.filter {
                !blankForm && it.username != username && it.password.isNotBlank()
            }
            if (others.size == 1) {
                Spacer(Modifier.height(12.dp))
                TextButton(
                    onClick = { onQuickLogin(others.first()) },
                    enabled = !loading,
                ) {
                    Text(
                        "使用已保存的登录信息",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "密码仅保存在本机。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
)
