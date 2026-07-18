package cn.wzu.jwxt.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.wzu.jwxt.data.AcademicOverview
import cn.wzu.jwxt.data.Feature
import cn.wzu.jwxt.data.FeatureCatalog
import cn.wzu.jwxt.data.GpaSummary
import cn.wzu.jwxt.data.StudentProfile
import cn.wzu.jwxt.ui.components.AvatarCircle
import cn.wzu.jwxt.ui.components.ErrorBanner
import cn.wzu.jwxt.ui.components.GradientHero
import cn.wzu.jwxt.ui.components.LoadingBar
import cn.wzu.jwxt.ui.components.RefreshAction
import cn.wzu.jwxt.ui.components.ScreenHeader
import cn.wzu.jwxt.ui.components.SoftCard

/** 头像连点间隔（超时重新计数） */
private const val AVATAR_TAP_WINDOW_MS = 1200L
private const val AVATAR_TAPS_TO_OPEN = 3

@Composable
fun ProfileScreen(
    profile: StudentProfile?,
    academic: AcademicOverview?,
    gpa: GpaSummary?,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccounts: () -> Unit,
    onLogout: () -> Unit,
    onOpenFeature: (Feature) -> Unit,
) {
    // 头像连点 3 下才进账号页（隐晦，无提示）
    var avatarTaps by remember { mutableIntStateOf(0) }
    var lastAvatarTapAt by remember { mutableLongStateOf(0L) }
    val avatarInteraction = remember { MutableInteractionSource() }

    fun onAvatarTap() {
        val now = System.currentTimeMillis()
        avatarTaps = if (now - lastAvatarTapAt > AVATAR_TAP_WINDOW_MS) 1 else avatarTaps + 1
        lastAvatarTapAt = now
        if (avatarTaps >= AVATAR_TAPS_TO_OPEN) {
            avatarTaps = 0
            onOpenAccounts()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenHeader(
            title = "我的",
            subtitle = profile?.let { "${it.college} · ${it.className}" },
            actions = {
                RefreshAction(onRefresh)
            },
        )
        LoadingBar(loading)
        ErrorBanner(error, onRetry = onRefresh)

        Column(Modifier.padding(horizontal = 16.dp)) {
            if (profile != null) {
                GradientHero {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarCircle(
                            text = profile.name,
                            modifier = Modifier.clickable(
                                interactionSource = avatarInteraction,
                                indication = null, // 无波纹，更不显眼
                                role = Role.Button,
                                onClick = { onAvatarTap() },
                            ),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(profile.name, color = Color.White, style = MaterialTheme.typography.headlineSmall)
                            Text(profile.studentId, color = Color.White.copy(alpha = 0.9f))
                            if (profile.displayTerm.isNotBlank()) {
                                Text(
                                    profile.displayTerm,
                                    color = Color.White.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            val a = academic
            if (a != null || gpa != null) {
                Spacer(Modifier.height(12.dp))
                SoftCard {
                    Column(Modifier.padding(16.dp)) {
                        Text("学业速览", fontWeight = FontWeight.SemiBold)
                        Text(
                            "根据成绩估算",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Mini("GPA", "%.2f".format(a?.weightedGpa ?: gpa?.weightedGpa ?: 0.0))
                            Mini("学分", "%.0f".format(a?.totalCredits ?: gpa?.totalCredits ?: 0.0))
                            Mini("课程", "${a?.courseCount ?: gpa?.courseCount ?: 0}")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "常用服务",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            FeatureCatalog.mobileShortcuts.forEach { f ->
                SoftCard(
                    modifier = Modifier.padding(bottom = 8.dp),
                    onClick = { onOpenFeature(f) },
                ) {
                    Row(
                        Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(f.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(f.title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            SoftCard(onClick = onOpenSettings) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Settings, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text("设置", modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
                Text("退出登录")
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun Mini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
