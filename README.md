# 贴吧阅读器

<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="96" alt="贴吧阅读器 图标">
</p>

<p align="center">
  轻量、只读的第三方贴吧客户端（学习与协议研究用途）<br>
  Kotlin · Jetpack Compose · Material 3
</p>

贴吧阅读器是一个非官方、开源的贴吧客户端，仅用于学习 Android 应用开发、Jetpack Compose 界面实践，以及客户端与公开接口/协议交互方式的研究。应用默认以只读方式浏览，不进行后台自动操作；登录、点赞、收藏、关注、签到和发帖等能力均由用户按需开启。

> 本项目与百度官方无关，也未获得百度授权或认可。使用非官方接口存在账号风控风险，请自行评估。

> 本项目仅用于个人学习与技术研究，不提供 APK/AAB 等编译产物分发，请勿用于商业用途或任何违反法律法规及平台条款的行为。

## 主要功能

- **首页信息流**：推荐内容、图片 / GIF 预览、帖子快捷入口。
- **关注**：最近访问、收藏的吧、已关注的吧，支持一键刷新；按屏幕宽度自适应的吧图标网格。
- **吧页面**：最新回复 / 最新发帖 / 精华切换，支持关注、签到与直接发帖。
- **帖子详情**：正序 / 倒序、只看楼主、楼中楼、点赞与分享；楼层长按菜单、按压反馈，折叠楼层可轻触回复。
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

- JDK 17
- Android SDK Platform 36 与 Build Tools 36.0.0
- Android 8.0（API 26）及以上设备

### 构建 Debug APK

```bash
# macOS / Linux
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`。

也可以运行项目根目录的 `package_debug.bat`，在本地生成 debug APK，仅用于调试与学习。

本项目不提供 Release 打包脚本或签名配置。请勿分发编译产物，也不要提交 keystore 或签名配置。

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
