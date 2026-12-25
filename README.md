# 防跳护盾 (SkipShield)

原生 Android 极简无障碍防护应用（Kotlin + Jetpack Compose，minSdk 26，targetSdk 34）。  
纯本地离线运行，零广告、无网络权限，采用日系胶片浅色质感单页界面。

## 核心功能

1. **开屏广告自动秒跳过**
   - 监听 `TYPE_WINDOW_STATE_CHANGED` 与 `TYPE_WINDOW_CONTENT_CHANGED`。
   - 匹配 `text` 或 `contentDescription` 包含「跳过」「跳过广告」「关闭广告」且总长度不超过 8 字的控件。
   - 优先调用 `performAction(ACTION_CLICK)`；若控件不可点击或返回失败，自动取 `boundsInScreen` 中心点并通过 `dispatchGesture` 模拟真实点击。

2. **恶意跳转与摇一摇跳应用拦截**
   - 内置白名单（系统桌面 Launcher、系统设置、微信 `com.tencent.mm`、支付宝 `com.eg.android.AlipayGphone`、系统界面与本应用自身）。
   - 内置常见强拉黑名单（淘宝 `com.taobao.taobao`、拼多多 `com.xunmeng.pinduoduo`、京东 `com.jingdong.app.mall`、抖音 `com.ss.android.ugc.aweme`）。
   - 从非白名单应用瞬间切至黑名单应用时，立即执行 `GLOBAL_ACTION_BACK` 退回原应用，并弹出 Toast「已拦截广告自动跳转」。
   - 自动识别「即将打开 / 即将跳转第三方应用」确认弹窗，并点击「取消」「拒绝」或「不允许」。

3. **极简单页设置与保活**
   - 顶部实时显示无障碍服务状态，一键跳转系统无障碍设置。
   - 独立开关控制「开屏广告自动跳过」与「防应用恶意跳转」，并显示今日累计拦截次数（含分项统计，零点自动归零）。
   - 底部提供一键跳转「忽略电池优化」按钮，减少系统杀后台概率。

## 本地编译与签名

工程根目录已包含标准测试签名证书 `release.jks`（用于开发测试与 CI 自动打包）：
- Alias: `fangtiao_release`
- Store / Key Password: `fangtiao123`（建议正式公开发布时替换为自有密钥，并通过 GitHub Secrets 传入 `KEYSTORE_PATH` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`）

```bash
./gradlew assembleRelease
```

输出路径：`app/build/outputs/apk/release/app-release.apk`

## GitHub Actions 自动打包

每次推送到 `main` / `master` 分支或推送 `v*` 标签时，`.github/workflows/build-apk.yml` 会自动：
1. 在 `ubuntu-latest` + JDK 17 环境运行 `./gradlew assembleRelease`
2. 使用 `apksigner` 校验 APK 签名
3. 上传至 **Actions Artifacts** (`FangTiaoShield-release-apk`)
4. 自动发布到 **GitHub Releases**，方便手机浏览器直接点击下载安装
