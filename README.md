# 深度社区 Android 客户端 (DeepCommunity App)

原生 Android 客户端，面向 [深度极客社区 (deepcommunity.top)](https://deepcommunity.top/)。基于 Kotlin + Jetpack Compose 打造，专注于手机端重新设计的极致体验。

---

## Android 2.3.28

- 小说阅读工具、章节切换与阅读位置优化。
- 粉丝关注列表分页及错误重试修复。
- 主题切换与统一控件反馈优化。

## 下载

打开 [GitHub Releases](https://github.com/Hyperion-WB/Deepcommunity-APP/releases/latest)，从 **Assets** 下载正式 APK `DeepCommunity.apk`。支持 Android 8.0 及以上，不需要去 Actions 解压。

如果 Android 提示旧包与新版签名不一致，先保留需要的本地内容，再卸载旧调试版或旧包，安装正式版。以后请一直使用 Releases 的正式 APK。

### 应用内检查更新

从包含这项功能的正式版开始，在偏好里点 **检查更新**，也会在打开 APP 时定期检查。发现新版后，只有在你点 **下载更新** 时才会从 GitHub 下载安装包。APP 校验文件与正式签名后，由 Android 提示是否安装，不能静默更新。

尚未带这个入口的版本需要先从上面的 Releases 手动安装一个正式新版，之后即可在 APP 内更新。调试版、预览版或系统禁止来源安装时，可以使用公开发布页。

## 2.0 的界面

- 底栏和分段控件可以按下放大、横拖切换，镜片随手指移动，松手落到选中项。
- 页面采用短距离滑动与淡入，不改变长列表的滚动；系统减少动态效果时相应减动。
- 浅色使用无色透明玻璃，深色保留高光边缘。支持实时折射的设备仅在底栏等小范围使用材质，不对滚动列表整屏模糊。
- 书架、设置和通知等常用原生界面采用统一的切换反馈；同类通知可以展开看明细。

## 🔐 认证与持久化策略（登录一次，永久保持）

- **账号来源**：Android 支持登录、注册、邮箱验证码和找回密码。需要网站人机验证时，请按界面提示继续操作。
- **双重加密持久化**：
  - `access_token` 存入 Android Keystore 加密的 `EncryptedSharedPreferences`（AES-256-GCM）。
  - HttpOnly 刷新凭证由自定义 `PersistentCookieJar` 实现离线存储与跨会话常驻。
- **401 无感续签 (TokenAuthenticator)**：
  - 遇到访问令牌过期时，OkHttp 自动拦截并在后台同步调用 `POST /api/auth/refresh` 刷新令牌并重放失败请求，用户完全无感知，无需重复登录。

---

## 🏗️ 项目架构

```
app/src/main/java/top/deepcommunity/app/
├── DeepCommunityApp.kt               # Application 入口 (Hilt 初始化)
├── MainActivity.kt                   # 单 Activity，EdgeToEdge 沉浸全屏
├── core/
│   ├── common/                       # 常量、通用工具 (Constants, Resource)
│   ├── designsystem/
│   │   ├── theme/                    # Color, Theme, Type, Motion 弹簧物理规范
│   │   └── component/                # GlassBox, GlassNavigationBar, DeepButton
│   └── network/                      # TokenManager, PersistentCookieJar, AuthInterceptor, TokenAuthenticator
├── data/
│   ├── api/                          # Retrofit 接口定义 (AuthApi, PostApi, ChatApi, UserApi)
│   ├── model/                        # Kotlinx Serialization 数据模型 (DTO)
│   └── repository/                   # 仓库层 (AuthRepository, PostRepository)
└── ui/
    ├── navigation/                   # Screen 路由与 AppNavHost
    ├── auth/                         # 登录页面与 ViewModel (极简卡片 + 校验)
    ├── home/                         # 首页瀑布信息流与乐观点赞 (HomeScreen, PostCard)
    ├── discover/                     # 发现页
    ├── notification/                 # 消息提醒页
    ├── profile/                      # 个人主页与退出登录 (ProfileScreen)
    └── main/                         # 承载浮岛导航的主容器 (MainScreen)
```

---

## 🚀 编译与调试环境

- **开发工具**：Android Studio Koala / Ladybug 或更高版本
- **JDK 版本**：Java 21
- **Gradle 版本**：8.9 (AGP 8.5.2)
- **最低支持**：Android 8.0 (API 26)
- **目标版本**：Android 15 (API 35)

### Android 2.1 · 阅读与界面

- 书架从作品目录进入原生阅读模式，可以调整字号、行距和纸色；保留阅读位置，也可打开原帖参与讨论。阅读外观和段落续读位置保存在本机对应账号。
- 首页可切换列表或紧凑双列。同一条内容仍是同一张卡，切换不重新请求；会话、发现、通知等主要列表使用轻量动效。
- 悬浮导航、分段、按钮、搜索和输入区域共用玻璃光学规则。支持的 Android 设备使用平台折射能力，旧设备和省电模式使用轻量材质，不对滚动列表逐行加模糊。
- 正式发布由 GitHub Actions 构建和校验签名；在 Releases 下载 `DeepCommunity.apk`，无需解压。

### Android 2.1.1 · 等高首页与真实折射

- 双列卡片共享媒体、正文和操作区尺寸，适配系统字号。按压反馈不改变点击区域；从首页进入帖子使用共享卡片边界的放大转场。
- 聊天回复、通知组、阅读专注模式和菜园切换各自使用轻量过渡，不在滚动列表里逐卡计算背景模糊。
- [Kyant0 AndroidLiquidGlass / Backdrop 1.0.1](https://github.com/Kyant0/AndroidLiquidGlass/tree/1.0.1) 用于浮动表面的真实折射。实时采样限于有背景来源、支持该效果的设备，文字和手势不参与光学处理。许可证随 APK 保留。
