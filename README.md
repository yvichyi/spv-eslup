# VPS Pulse · Matte Sculpt Monitor

Matte Sculpt 风格的轻量级 Linux VPS 实时监控看板与 Android 客户端（含 2×2 泥塑红旋钮桌面小组件与 4×2 全能监控卡小组件）。

## 目录结构

- `web/` — 零依赖静态前端（v7 宽屏桌面工作台 + 6 套纯矢量/Canvas/SVG 设计皮肤：曜石、早报、声呐、黑胶、像素、潮汐，含交互式诊断气泡、实时搜索、键盘 `1–6` 直达与休眠节能渲染）
- `backend/` — 基于 `/proc` 的标准库监控后端参考实现（`vpsmon_server.py`）
- `android/` — Android 原生 WebView 壳 + 双桌面小组件工程 v1.4.0（Gradle 8.6 + SDK 34，状态栏随皮肤动态变色、离线快照与路由提示、6 套桌面组件皮肤同步切换、ICMP 回程延迟显示）
- `.github/workflows/build-apk.yml` — GitHub Actions 自动构建与发布 APK

## 云端自动编译 APK

每次推送到 `main` 分支或在 Actions 中手动触发 **Build Android APK**，GitHub Actions 会自动编译 `app-release.apk` 并作为构建产物上传；打上 `v*` 标签（如 `git tag v1.2.0 && git push --tags`）时自动创建 Release。

如需使用固定正式签名证书，可在仓库 **Settings → Secrets and variables → Actions** 中配置：
- `KEYSTORE_BASE64`（`.jks` 文件的 Base64 编码）
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`
