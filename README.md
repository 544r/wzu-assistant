# 温大教务助手

温州大学正方教务系统（[jwxt.wzu.edu.cn](https://jwxt.wzu.edu.cn)）的 **非官方** Android 学生端客户端。

用原生界面查看课表、成绩、考试与学业概况，其余教务功能通过内置网页完成——少开浏览器、少点几下。

> **声明**：本项目与温州大学及正方软件无关，仅供个人学习与授权自用。请遵守学校网络与信息系统使用规定；账号与 Cookie 仅保存在本机。

---

## 功能

### 底部导航

| Tab | 说明 |
|-----|------|
| **成绩** | 成绩列表、学期筛选；本地汇总 GPA 与学分构成 |
| **课表** | 周视图；节次合并、周次筛选、今日列高亮 |
| **考试** | 考试安排（时间 / 地点 / 座位） |
| **我的** | 个人信息、学业概览、常用服务入口、设置 |

### 原生页面

- 个人信息
- 个人课表
- 学生成绩查询
- 考试信息
- 选课名单
- 学生评价（列表）
- 证书 / 等级考摘要
- 成绩总表（概要）
- 教学执行计划（查看）

### 内置网页

复杂业务（自主选课、缴费、培养方案、转专业申请等）在 App 内 WebView 打开官方页面，并自动注入当前登录会话。学生端菜单约 **34** 项：部分原生实现，其余走内置网页。

---

## 登录

1. 打开 App，输入 **学号** 与 **统一身份认证密码**
2. 客户端对接 `source.wzu.edu.cn` 登录流程，成功后进入教务并保存本机会话
3. 可选择「记住密码」，仅存于本机 DataStore，便于会话过期后自动重登

会话使用教务站点 Cookie（如 `JSESSIONID`）。失效时会提示重新登录。

---

## 截图

（可选：将截图放入 `docs/screenshots/` 后在此引用）

---

## 环境要求

| 项 | 版本 |
|----|------|
| JDK | 17 |
| Android SDK | compile / target **34** |
| 最低系统 | **Android 8.0**（API 26） |
| 构建 | Android Gradle Plugin 8.5.x、Kotlin 1.9.x |

---

## 下载

- **CI 产物**：每次推送到 `main` 会通过 GitHub Actions 自动构建 APK，在仓库 [Actions](https://github.com/544r/wzu-assistant/actions) 页面打开最新成功的 workflow，下载 **Artifacts → `wzu-assistant-apk`**。
- **Release**：给提交打 `v*` 标签（例如 `v1.0.0`）并推送后，会自动创建 [Release](https://github.com/544r/wzu-assistant/releases) 并附带 APK。

也可在 Actions 页点击 **Run workflow** 手动触发构建。

## 构建

```bash
# Windows / macOS / Linux，先配置好 JDK 与 Android SDK
export JAVA_HOME="/path/to/jdk-17"
export ANDROID_HOME="/path/to/Android/Sdk"

./gradlew assembleDebug
# 或
./gradlew assembleRelease
```

本地输出路径：

```text
app/build/outputs/apk/debug/app-debug.apk
app/build/outputs/apk/release/app-release-unsigned.apk
```

Android Studio：用 **Open** 打开本仓库根目录，等待 Gradle 同步后运行 `app` 模块即可。

### 持续集成

工作流文件：`.github/workflows/android.yml`

| 触发 | 行为 |
|------|------|
| `push` / `pull_request` → `main` | 构建 Debug + Release APK，上传 Artifact |
| `workflow_dispatch` | 手动构建 |
| 标签 `v*` | 构建并发布到 GitHub Releases |

运行环境：Ubuntu + Temurin JDK 17 + Gradle 8.7。
---

## 技术概览

- **UI**：Jetpack Compose + Material 3 + Navigation
- **网络**：OkHttp（教务 JSON 接口 + SSO）
- **本地**：DataStore Preferences（会话与登录选项）
- **认证**：统一身份认证（密码按学校前端同款方式加密后提交）→ 教务 Cookie

架构为单模块 `:app`，入口 `MainActivity` + 全局 `AppViewModel`。

仓库中的 `api-schema.json` 为接口字段备忘，**不是**运行时配置文件。

---

## 项目结构

```text
.
├── app/src/main/java/cn/wzu/jwxt/
│   ├── data/          # 模型、功能目录、本地存储、学业统计
│   ├── network/       # SSO、教务 API、Cookie
│   └── ui/            # 导航、ViewModel、各页面
├── api-schema.json    # 接口字段参考
└── README.md
```

---

## 隐私与安全

- 不采集、不上报使用数据；无第三方统计 SDK
- 登录态与可选记住的密码仅存本机
- 业务请求面向学校教务与统一身份认证相关域名
- 请勿在公共场合展示或分享已登录设备与截图中的个人信息

---

## 免责声明

1. 非官方应用，接口与页面结构可能随学校系统升级而失效。
2. 作者不对使用本软件导致的账号、数据或学业相关问题承担责任。
3. 禁止将本软件用于未授权访问、批量爬取或其他违反校规 / 法律的行为。
4. 分发或二次开发时请自行评估合规风险，并保留本说明。

---

## License

本仓库默认按个人学习用途开源。若需明确许可证，可后续补充 `LICENSE` 文件（例如 MIT）。

---

## 致谢

- 温州大学教务系统（正方）
- 学校统一身份认证
- Android / Jetpack 开源社区
