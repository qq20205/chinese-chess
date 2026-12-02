# 中国象棋（单机）

零第三方依赖的 Android 中国象棋，纯 Kotlin + 自绘棋盘，人机对战。

## 功能

- 完整中国象棋规则：马蹩腿、象塞眼不过河、炮翻山、士将限九宫、兵卒过河横走、将帅照面判负（走法合法性会拦掉）
- 内置 alpha-beta 搜索 AI（迭代加深 + 时间上限）
- 三档难度：简单 2 层 / 普通 3 层 / 困难 4 层
- 新局、悔棋（回退双方一步）、提示（AI 给出建议落点）
- 选中高亮、可走点提示、最后一步标记
- 深色 UI，适配 Android 15 edge-to-edge

## 构建

GitHub Actions 自动构建（`.github/workflows/android.yml`）。

```bash
gradle :app:assembleDebug
```

## 签名

固定签名 `keystore/chess.jks`，debug 与 release 共用。
