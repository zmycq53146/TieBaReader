# 贴吧阅读器

<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="96" alt="贴吧阅读器 图标">
</p>

<p align="center">
  轻量、只读的第三方贴吧客户端（学习与协议研究用途）<br>
  Kotlin · Jetpack Compose · Material 3
</p>

<p align="center">
  <a href="#快速入手">快速入手</a>
  ·
  <a href="#主要功能">主要功能</a>
  ·
  <a href="#应用截图">应用截图</a>
  ·
  <a href="#技术栈">技术栈</a>
  ·
  <a href="#构建与运行">构建与运行</a>
  ·
  <a href="#项目结构">项目结构</a>
  ·
  <a href="#隐私与安全">隐私与安全</a>
  ·
  <a href="#用途与免责声明">用途与免责声明</a>
  ·
  <a href="#许可证">许可证</a>
</p>

贴吧阅读器是一个非官方、开源的贴吧客户端，仅用于学习 Android 应用开发、Jetpack Compose 界面实践，以及客户端与公开接口/协议交互方式的研究。应用默认以只读方式浏览，不进行后台自动操作；登录、点赞、收藏、关注、签到和发帖等能力均由用户按需开启。

> 本项目与百度官方无关，也未获得百度授权或认可。使用非官方接口存在账号风控风险，请自行评估。

> 本项目仅用于个人学习与技术研究，不提供 APK/AAB 等编译产物分发，请勿用于商业用途或任何违反法律法规及平台条款的行为。

## 快速入手

不登录也能看首页、搜索和公开帖子。登录、点赞、关注、签到和发帖都按需使用。

### 1. 准备环境

- JDK 17，并设置 `JAVA_HOME`
- Android SDK Platform 36 与 Build Tools 36.0.0。通过 `ANDROID_HOME` 指定 SDK，或在项目根目录的 `local.properties` 中写入 `sdk.dir`
- 一台 Android 8.0（API 26）及以上的手机或模拟器。真机安装前打开开发者选项和 USB 调试

### 2. 构建并安装

用 Android Studio 打开项目根目录，选中设备后直接运行。

也可以在项目根目录执行：

```bash
# macOS / Linux
./gradlew installDebug

# Windows
gradlew.bat installDebug
```

首次构建会下载 Gradle 8.13 与依赖，需要可访问的网络。安装完成后，桌面上的应用名是「贴吧阅读器」。

Windows 上还可以运行根目录的 `package_debug.bat`：它会先把版本号加一，再把 Debug APK 复制到项目根目录。环境变量、产物路径和脚本的完整行为见下方「构建与运行」。

### 3. 打开应用

1. 底部有「首页」「关注」「消息」「我的」。首页右上角可以搜索帖子、吧和用户。
2. 点进一篇帖子即可阅读。楼层可以长按，分享长图从帖子或楼层菜单进入。
3. 需要关注、收藏、签到或查看消息时，打开「我的」，点「登录贴吧账号」，在页面里用百度通行证登录。应用只在本机加密保存 BDUSS 和 STOKEN，不保存密码。已登录后可以再添加账号，并从「我的」切换。
4. 「我的」右上角进入设置。「账号互动」默认开启，关闭后点赞、收藏、关注和签到入口会隐藏。「发帖与回复」在「实验功能」里，默认关闭；先登录，再手动打开后才会出现发布入口。

## 主要功能

- **首页信息流**：推荐内容、图片 / GIF 预览、帖子快捷入口。
- **关注**：最近访问、收藏的吧、已关注的吧，支持一键刷新；按屏幕宽度自适应的吧图标网格。
- **吧页面**：最新回复 / 最新发帖 / 精华切换，支持关注、签到与直接发帖。
- **帖子详情**：正序 / 倒序、只看楼主、楼中楼、点赞与分享；楼层长按菜单、按压反馈，折叠楼层可轻触回复。
- **分享长图**：把帖子或楼层生成图片再分享。可以选择楼层区间，附上标题和 1 楼，并显示帖子的最大楼层。
- **回复面板**：底部编辑面板，支持引用楼层内容、插入贴吧表情与发送进度提示。
- **搜索**：按帖子、吧、用户搜索。
- **消息**：查看回复我的、@我的消息。
- **用户主页**：查看用户资料、发帖与关注的吧。
- **我的**：浏览历史、我的收藏、内容屏蔽、设置。
- **本地资料库**：Room 保存浏览历史与收藏，DataStore 保存偏好设置。
- **隐私优先**：BDUSS / STOKEN / TBS 使用 Android Keystore AES-GCM 加密后保存，不保存密码。
- **体验设置**：主题、动画级别、触觉反馈、GIF 播放策略、图片质量、省流量模式、发帖图片吧名水印、本地缓存清理。
- **界面动效**：标签页切换过渡、底部栏 / 侧边栏展开收起、选中图标缩放，随动画级别设置自动降级。
- **深度链接**：支持打开 `https://tieba.baidu.com/p/...` 帖子链接。
- **内容发布（实验）**：默认关闭，需阅读风险提示后手动开启；支持标题 / 正文、表情插入与多图上传（自动压缩后上传至贴吧图床），关闭时发布入口隐藏，网络层也会拒绝相关请求。该能力仅用于协议交互研究，请勿用于批量发布或任何违规用途。

## 应用截图

> 截图内容来自公开贴吧页面，仅用于功能演示；截图中的账号昵称、头像等个人信息均已打码。

| 首页 | 吧页面 | 帖子详情 |
| :---: | :---: | :---: |
| ![首页](docs/screenshots/01-home.jpg) | ![吧页面](docs/screenshots/02-forum.jpg) | ![帖子详情](docs/screenshots/03-thread.jpg) |

| 我的 | 设置 |
| :---: | :---: |
| ![我的](docs/screenshots/04-me.jpg) | ![设置](docs/screenshots/05-settings.jpg) |

### 分享长图

在帖子或楼层菜单中把内容生成图片。可以选择楼层范围，勾选是否附上标题和 1 楼，界面上会标出这篇帖子的最大楼层。

| 分享长图 |
| :---: |
| ![分享长图](docs/screenshots/07-share.jpg) |

### 折叠屏适配

展开状态下采用列表 / 详情双栏布局，左侧保留返回与搜索导航栏，信息流与帖子内容分栏显示，充分利用大屏空间。

| 折叠屏展开 |
| :---: |
| ![折叠屏适配](docs/screenshots/06-foldable.jpg) |

## 技术栈

| 模块 | 使用的技术 |
| --- | --- |
| UI | Jetpack Compose、Material 3、Navigation Compose |
| 状态管理 | ViewModel、Kotlin Coroutines / StateFlow |
| 网络 | OkHttp、Protobuf（贴吧接口协议） |
| 图片 | Coil 3（GIF 支持） |
| 本地存储 | Room、DataStore Preferences |
| 安全 | Android Keystore（AES-GCM） |
| 构建 | Gradle Kotlin DSL、KSP、JDK 17 |

## 构建与运行

### 环境要求

- JDK 17，并设置 `JAVA_HOME`
- Android SDK Platform 36 与 Build Tools 36.0.0。通过 `ANDROID_HOME` 指定 SDK，或在项目根目录的 `local.properties` 中写入 `sdk.dir`
- Android 8.0（API 26）及以上设备
- 首次构建会下载 Gradle 8.13 与依赖，需要可访问的网络

本仓库只提供 Debug 包。签名使用 Android Gradle 插件自带的调试证书，产物仅供本机安装、调试与学习。仓库内没有 Release 变体、签名配置或正式打包脚本。请勿分发编译产物，也不要提交 keystore 或签名配置。

### 只构建，不改版本号

在项目根目录执行：

```bash
# macOS / Linux
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`。该命令不会修改 `app/build.gradle.kts` 里的 `versionCode` / `versionName`。

已连接设备时，可以用下面的命令直接安装：

```bash
# macOS / Linux
./gradlew installDebug

# Windows
gradlew.bat installDebug
```

### Windows 本地打包脚本

项目根目录的 `package_debug.bat` 会依次完成三步：

1. 调用 `bump_version.ps1`，把 `app/build.gradle.kts` 中的 `versionCode` 加 1，并把 `versionName` 的修订号加 1（例如 `0.3.1` → `0.3.2`）。版本号需要保持 `x.y.z` 这种三段数字。
2. 执行 `gradlew.bat assembleDebug`。
3. 把 APK 复制到项目根目录，命名为 `TiebaReader-debug-<versionName>.apk`，并删除根目录里同名前缀的旧包。

构建失败时，脚本会把 `app/build.gradle.kts` 恢复到执行前的内容。构建成功后，升高后的版本号会留在该文件里；若要保留这次版本，再自行提交。

根目录生成的 `*.apk` 已写入 `.gitignore`，不要提交，也不要对外分发。

## 项目结构

```text
app/                         Android 客户端
  src/main/java/com/tiebareader/app/
    core/                    网络、数据、模型、设计系统
    feature/                 首页、吧、帖子、搜索、消息、我的、设置
    navigation/              页面路由与导航
protocol/                    由 proto/ 生成的 Kotlin / Java 协议模块
proto/                       贴吧接口 Protobuf 定义
docs/screenshots/            README 功能截图
design/                      图标等设计资源
package_debug.bat            Windows 本地 Debug 打包（升版本并复制 APK）
bump_version.ps1             递增 versionCode 与 versionName 修订号
```

## 隐私与安全

- 应用默认只读，不进行后台自动点赞、关注、签到或发帖。
- 所有互动都需要用户主动点击；关闭“账号互动”后，相关按钮隐藏且网络层拒绝请求。
- 登录凭证使用 Android Keystore 生成的密钥进行 AES-GCM 加密存储，应用不保存账号密码。
- 清除应用数据会同时清除本地账号凭证、浏览历史和收藏。

## 用途与免责声明

本项目仅用于个人学习 Android 应用开发、界面实现，以及客户端与公开接口/协议交互方式的研究，不构成对任何服务的替代、再分发或官方支持。

- **禁止商业用途**：包括但不限于二次分发、售卖、代运营、批量抓取、自动化批量操作，以及任何违反法律法规或平台条款的行为。
- **禁止分发编译产物**：本项目不提供、不鼓励分发 APK/AAB 等可安装产物；如需研究，请自行在本地构建。
- **禁止绕过限制**：请勿使用本项目绕过平台的风控、权限、付费或其他技术措施。
- **无官方关联**：本项目与百度公司无隶属、授权或认可关系；“百度”“贴吧”等名称与标识归其权利人所有，贴吧内容与接口行为受百度相关条款约束。
- **与同类项目的关系**：本项目与 HuanCheng65/TiebaLite、zzc10086/TiebaLite 等项目无隶属关系；协议定义与参考来源见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
- **风险自担**：使用者应自行遵守所在地法律法规及平台规则，因使用、修改或分发本项目产生的一切后果由使用者自行承担，作者不承担任何责任。
- **权利通知**：如权利人认为本项目侵犯其合法权益，请与作者联系；作者将在核实后立即停止维护并删除相关内容。

## 许可证

本项目基于 [GPL-3.0](LICENSE) 许可证开源。

第三方协议定义与参考项目说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
