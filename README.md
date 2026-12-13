# 深度社区 Android 客户端 (DeepCommunity App)

原生 Android 客户端，面向 [深度极客社区 (deepcommunity.top)](https://deepcommunity.top/)。基于 Kotlin + Jetpack Compose 打造，专注于手机端重新设计的极致体验。

---

## 下载

[直接下载正式 APK](https://github.com/Hyperion-WB/Deepcommunity-APP/releases/latest/download/DeepCommunity.apk) · [GitHub 发布页](https://github.com/Hyperion-WB/Deepcommunity-APP/releases/latest)。支持 Android 8.0 及以上，无需登录 GitHub 或解压。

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

- **账号来源**：客户端严格遵守开放 API 契约，仅保留**登录功能**（账号创建、邮箱验证由网页端完成）。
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
