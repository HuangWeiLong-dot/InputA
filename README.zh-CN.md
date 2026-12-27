<div align="center">

# InputA

[English](README.md) | [简体中文](README.zh-CN.md)

![Platform](https://img.shields.io/badge/platform-Android%20%7C%20Web-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-Miuix%200.9.4-FF6900?logo=jetpackcompose&logoColor=white)
![Hilt](https://img.shields.io/badge/DI-Hilt-2C4F7C)
![OkHttp](https://img.shields.io/badge/HTTP-OkHttp-3E4348)
![kotlinx.serialization](https://img.shields.io/badge/JSON-kotlinx.serialization-7F52FF)
![MVVM](https://img.shields.io/badge/architecture-MVVM-6E4AFF)
![Gradle](https://img.shields.io/badge/Gradle-9.6-02303A?logo=gradle&logoColor=white)
![JDK](https://img.shields.io/badge/JDK-17-007396?logo=openjdk&logoColor=white)
![SDK](https://img.shields.io/badge/compile%2Ftarget%20SDK-37-3DDC84)
![minSdk](https://img.shields.io/badge/minSdk-26-3DDC84)
![version](https://img.shields.io/badge/version-0.6.2-blue)
![License](https://img.shields.io/badge/license-MIT-3DA639)

一个非官方、本地优先的 [LingQ](https://www.lingq.com/) 阅读器。Android 提供完整功能；React Web 首版聚焦核心学习闭环：登录、首页、发现、课程/合集预览、阅读、本地词库与闪卡复习。

</div>

> 这是一个直连 LingQ 内部接口的个人自用客户端，与 LingQ 官方无关，接口随时可能变化。在线课程需要 LingQ 账号，Android 也支持游客阅读。

## 功能

- **登录**：支持 LingQ 用户名/邮箱 + 密码、粘贴 API Token 或选择上次登录的账号。可在登录页点击「忘记账号」清除记录。
- **Android 游客模式**：免登录导入文本或文件，搜索本机课程。游客的课程、词库和笔记与登录模式分开保存。
- **首页**：本地词汇统计、上次阅读与音频播放、继续学习、LingQ 迷你故事和按等级浏览的引导课程。
- **Android 导航**：点击头像查看个人资料，点击首页标题下的语言切换学习语言，使用系统返回手势回到上一页。向下浏览发现页或词库时，搜索和筛选区一起收起，反向滑动时重新展开。首页和发现页支持下拉刷新。
- **发现**：书架浏览、搜索、等级筛选、来源筛选（LingQ、Netflix、TED 等），内容来自 LingQ 资料库。点击「查看全部」进入分组页面，全部课程页会在滚动到底部时继续加载。
- **课程预览与合集页**：封面、简介、总词数、音频时长、课程列表、收藏、加入播放列表、进入复习。
- **阅读器**：Page / Sentence / Scroll 三种模式；点击任意单词查看词典释义、发音、修改词状态、请求 AI 讲解；按真实排版高度分页；可调字号、行高、词距和段距；课程音频支持拖动与自动朗读。
  单词弹窗默认显示一条 LingQ 释义，翻译区标明来源。支持笔记、选择翻译语言和跨语言关联词义。读完课程后，可在阅读器中标为完成或撤销。
- **词库与复习**：本机词表，支持搜索和全部 / Inputa / 已知 / 已忽略筛选、修改状态、按需查释义，以及自评式闪卡复习。
- **统计**：已知词、学习中词、已读词、每日目标进度、今日学习词数，全部由本机记录计算。
- **播放列表**：保存在设备上的音频队列与内置播放器。
- **AI 工具**：单词精讲与导师对话，使用你自己配置的 OpenAI 兼容接口。
- **Android 导入**：通过 LingQ 的导入接口，从文章 URL 或粘贴文本创建课程，导入前可先用 MiMo TTS 朗读试听。
- **每日提醒**：在自定义时间发送本地通知。
- **中英文界面切换**；AI 讲解可选英文、中文、日文或韩文。

## 技术栈

| 层级 | 选型 |
| --- | --- |
| 语言 | Kotlin 2.4.20 |
| UI | Jetpack Compose + [Miuix](https://github.com/compose-miuix-ui/miuix) 0.9.4（HyperOS 风格），LingQ 深色令牌在 `core/design` |
| 架构 | 单 Activity、MVVM、StateFlow |
| 依赖注入 | Hilt |
| 网络 | OkHttp、手写 LingQ API 客户端 |
| JSON | kotlinx.serialization |
| 本地存储 | SharedPreferences + EncryptedSharedPreferences |
| 音频 | MediaPlayer + OkHttp 下载缓存，系统 TextToSpeech 兜底 |
| 构建 | Gradle 9.6、AGP 9.4、JDK 17、compile/target SDK 37、min SDK 26 |

项目刻意没有引入 Room、Navigation-Compose 或 Coil，而是保留了自己的一套轻量存储与图片加载实现。

## 数据与隐私

- **没有业务后端或数据库**。Android 直接访问 `https://www.lingq.com/`；由于 LingQ 未开放浏览器 CORS，Web 使用最小同源转发代理。
- Android 的 LingQ Token 保存在 `EncryptedSharedPreferences`。退出后保留最近一次登录的加密 Token，点击「忘记账号」可清除。Web 只在内存中保留 Token，刷新后需重新登录。两端都不会记录 Token。
- 词状态、收藏、播放列表、上次阅读、阅读设置和 AI 讲解缓存都只存在本机。
- 密码仅用于换取 Token，不会被保存。
- AI 请求只会发往**你自己**配置的 OpenAI 兼容接口。
- 导入页的朗读试听会使用**你自己的** MiMo API Key，把粘贴的文本发往小米 MiMo 语音合成（`api.xiaomimimo.com`）。只在你点击生成时发送；Key 加密保存，退出登录时清除。
- 翻译会把点选的单词、长按的句子、词库卡片或翻开的复习卡发往有道词典（`dict.youdao.com`）或 Bing（`cn.bing.com`）。该功能默认开启，可在「设置 → 词弹窗」里关闭，关闭后文本只留在本机。

词状态有意只保存在本地、不回写 LingQ，因此这里显示的词库和统计可能与你 LingQ 账号里的数据不同。

## 构建与运行

环境要求：JDK 17、带 API 37 的 Android SDK，以及 Android 8.0（API 26）或更高版本的设备/模拟器。

```bash
cd android
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

Windows 下可使用 `gradlew.bat`，或在 Git Bash 中使用 `./gradlew`。

Release 构建会读取 `android/keystore.properties`（已被 gitignore）：

```properties
storeFile=/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

```bash
cd android
./gradlew :app:assembleRelease
```

### Web

粘贴正文、HTTPS 网页和 TXT、Markdown、HTML 文件仅导入到本浏览器。在课程页管理播放列表与离线本地课程。需要 Node.js 24。完整的 Web 开发、部署与测试说明见 [web/README.md](web/README.md)。

```bash
cd web
npm ci
npm run dev
```

```bash
cd web
npm run typecheck
npm run lint
npm test
npm run test:server
npm run test:e2e
npm run build
npm start
```

## 项目结构

```text
android/
  app/src/main/kotlin/com/inputa/next/
    MainActivity.kt        # 单 Activity，手写页面导航
    core/data/             # LingQ API 客户端、数据模型、会话与本地存储
    core/design/           # NextTheme + Miuix 封装、LingQ 令牌、图标、本地化、图片加载
    core/media/            # 音频下载/播放与发音
    core/notify/           # 每日阅读提醒
    feature/               # auth、home、explore、lesson、course、reader、vocabulary、
                           # review、stats、playlist、imports、chat、settings、languages
  app/src/main/res/        # manifest、启动图标、主题
web/
  src/                     # React 功能、接口解析、领域逻辑与本地存储
  server/                  # 白名单 LingQ 代理与 Node 静态服务
  e2e/                     # Playwright 学习闭环测试
```

## 已知限制

- LingQ 内部接口没有公开文档，字段和额度可能变化并导致功能失效。
- Android 暂无自动化测试；CI 会为 pull request 和推送至 `main` 的提交构建 debug APK。Web 已在 CI 中运行解析/领域测试、代理白名单测试、浏览器测试与生产构建。
- Web 首版不包含 AI、提醒以及 Android/Web 同步。
- 界面只提供深色主题。页面统一走共享 Miuix 组件层（`Scaffold`、`Card`、`BasicComponent`、overlays）；不要再新增手绘行或对话框。
- AI 功能需要自行填写 OpenAI 兼容的 Base URL、API Key 和模型名。

## 贡献

提交、审阅、开发与发布规范由 review 把关。贡献者要求见 [CONTRIBUTING.md](CONTRIBUTING.md)，分支/worktree、PR 后续处理与架构规范以 [AGENTS.md](AGENTS.md) 为准。

- 提交信息与 PR 标题遵循 [Conventional Commits](https://www.conventionalcommits.org/zh-hans/)：`type(scope): 摘要`，摘要使用小写祈使句，不加句号。
- 常用 type：`feat`、`fix`、`refactor`、`docs`、`test`、`perf`、`build`、`ci`、`chore`。
- 分支名使用 `type/短横线摘要`，例如 `feat/sentence-translation`、`ci/android-debug-build`；不要放版本号、用户名或 issue 编号。从最新的 `origin/main` 创建分支，保持开发周期短，合并后默认保留本地分支。
- 每次代码或文档修改都必须使用与分支配套的 worktree，命名为 `<repository>-worktree-<type>-<short-kebab-summary>`。开发与提交都在 worktree 中进行；主 checkout 仅用于同步、集成审阅和管理操作。合并后默认保留本地 worktree，只有明确要求时才清理。详见 [Local development worktrees](AGENTS.md#local-development-worktrees)。
- scope 写代码区段（`android`、`web`、`data`、`reader`、`explore`、`review`、`vocabulary`、`settings`、`design`），不要写版本号；发版用 `chore(release): bump to X.Y.Z (versionCode N)`。
- 一个提交只做一件事，不要把功能、修复、文档和构建环境调整混在一起。
- 完成规定的变更流程：同步、建分支、创建 worktree、验证、提交、推送、创建 PR、等待 CI、squash 合并，并删除远程分支。除非明确要求清理，否则保留本地 worktree 和分支。禁止直接向 `main` 提交。详见 [Mandatory change workflow](AGENTS.md#mandatory-change-workflow)。
- 仓库使用 squash 合并，PR 标题会成为 `main` 上的提交标题，因此必须符合同样的格式。
- 创建 PR 后，填写英文模板，并设置语义标签、`vX.Y.Z` 发布 milestone 和 `Languages Learning` 项目字段；范围发生变化后要重新核对。详见 [PR follow-up checklist](AGENTS.md#pr-follow-up-checklist)。
- 并行代理必须使用各自独立的分支与 worktree，并分配不重叠的文件；每个代理只验证和记录自己的结果。
- `0.x` 阶段遵循 SemVer：新增功能或行为变更走 minor，只有纯修复才走 patch；`versionName` 与 `versionCode` 一起递增，并同步更新 README 里的版本徽章。
- Tag / Release 使用 `vX.Y.Z`（Release 标题为 `InputA X.Y.Z`）；milestone 使用同样的 `vX.Y.Z`，发版后关闭。

## 许可证

MIT，详见 [LICENSE](LICENSE)。
