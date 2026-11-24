# Android SDK Demo 更新日志

> 由 `scripts/bump-version.cjs` 从 `version.json` 生成，请勿手工编辑。版本号唯一真相源：`version.json`。

当前版本：**1.3.1 (11)** · 发布日期：2026-11-24 · 对应 SDK：**0.2.9**

## 1.3.1 (11) — 2026-11-24

- 自动重连失败后继续退避
- EN: Keep backoff after failed auto-reconnect

- 自动重连时若蓝牙暂未恢复或戒指未就绪（open/connect 失败），继续退避重试而非只试一次即放弃
  - EN: Auto-reconnect now keeps backing off when Bluetooth is temporarily off or connect fails

## 1.3.0 (10) — 2026-11-24

- 蓝牙连接稳定性专项修复
- EN: Bluetooth connection stability fixes

- SDK 升级到 0.2.9：呼吸率 0x5C 纳入长测量超时（修复测完必断连）；命令超时/脏包从物理断连改为会话软复位（保持 GATT 连接，可立即重试）
- SDK 扫描增加设备名前缀/ServiceData 兜底，缓解戒指广播不稳定导致的漏扫
- Demo 新增非主动断连自动重连（1s/2s/4s 退避，最多3次），主动断开/重建不触发
- 扫描零结果弹窗新增「直连上次设备」按钮，绕过不稳定的广播
  - EN: SDK 0.2.9: respiration 0x5C added to long timeout list
  - EN: timeout/dirty frames soft-reset instead of physical disconnect
  - EN: Scan fallback by device name/service data
  - EN: Demo auto-reconnect on passive disconnect with backoff
  - EN: Direct-connect-last-device button in scan no-result dialog

## 1.2.3 (9) — 2026-11-24

- 修复顶部导航被挖孔/灵动岛遮挡
- EN: Fix header occlusion by cutout/dynamic island

- 页眉安全区适配：主动 edge-to-edge + 状态栏/挖孔顶部 inset 叠加到首页与二级页页眉，深色渐变延伸到状态栏后、交互控件全部落在安全区
- 左右/底部 inset（横屏角切、手势条）叠加到根容器 padding
- 主题 windowLayoutInDisplayCutoutMode=shortEdges，兼容挖孔/刘海/灵动岛药丸与 Android 8~16
  - EN: Safe-area insets for both headers, gradient extends behind status bar
  - EN: Root padding for landscape cutouts and gesture bar
  - EN: shortEdges cutout mode, consistent across Android 8-16

## 1.2.2 (8) — 2026-11-24

- 修复真机测试反馈问题
- EN: Fix issues from real-device test

- 实时流 AA8501 超时断连后自动重连并提示改用 OSA 路径（已知固件行为）
- 测量失败弹窗显示错误码与语义（如 247=戒指被平放），不再只显示笼统失败
- 30 秒扫描零结果时弹出排查指引（充电盒/未佩戴/广播弱 + 诊断与直连建议）
  - EN: Auto-reconnect after realtime AA8501 timeout with OSA guidance
  - EN: Show error code and decoded meaning in measure failure dialog
  - EN: Scan no-result hint dialog with troubleshooting and direct-connect guidance

## 1.2.1 (7) — 2026-11-24

- 修复测量结束后误断连
- EN: Fix unwanted disconnect after measurement

- 单次测量 request 完成后不再自动补发 stopMeasurement：固件对结束后的 0x70 常不回 ACK，补发等满超时会触发 COMMAND_TIMEOUT 并被 SDK 物理断开 GATT
- 停止命令保留给两条中止路径（测量中关闭弹窗/停止当前测量），均走断开重连后补发，不影响连接恢复
  - EN: No auto stopMeasurement after request completion to avoid COMMAND_TIMEOUT disconnect
  - EN: Stop command reserved for abort paths which reconnect first

## 1.2.0 (6) — 2026-11-24

- 适配 SDK 0.2.7 新能力
- EN: Adapt to SDK 0.2.7 capabilities

- SDK 依赖升级到 v19-ring-sdk-0.2.7.aar
- 新增「连接优先级 setConnectionPriority」按钮：三档选择 HIGH/BALANCED/LOW_POWER
- 新增「DIS版本直读 getDeviceInfoStrings」按钮：直读 GATT 0x180A 版本字符串并写入版本弹窗
- 版本信息弹窗新增 DIS 段落与「读取DIS版本」按钮，断连时同步复位
  - EN: Upgraded SDK AAR to v19-ring-sdk-0.2.7
  - EN: Added connection priority button with HIGH/BALANCED/LOW_POWER chooser
  - EN: Added GATT DIS version strings reader writing into version dialog
  - EN: Version dialog gains DIS section, read button and reset handling

## 1.1.3 (5) — 2026-11-24

- 日志终端语义着色优化
- EN: Terminal log semantic coloring

- 日志窗口按命令类型分类着色（→命令青/←回包蓝/✓成功绿/✗错误红/○提示黄/[包]紫/[状态]亮白/[诊断]洋红）
- 行首符号与标签加粗提示色,HEX帧琥珀色高亮,MAC地址蓝色高亮
- 新增顶部颜色图例,支持长按选择复制
  - EN: Classified log coloring by command type (TX cyan, RX blue, success green, error red, notice yellow, packet violet, state bright, diag magenta)
  - EN: bold line prefixes, amber HEX frames and blue MAC highlights
  - EN: color legend header and text selection

## 1.1.2 (4) — 2026-11-24

- 首页页眉与入口整理
- EN: Dashboard header and entry cleanup

- 首页顶部新增与二级页同款页眉（标题+语言/日志图标+动态光影）
- 移除首页底部的中英文切换与日志文字按钮
- 悬浮日志终端按钮暂时隐藏
  - EN: Added module-style header with language/log icons and animated glow to dashboard
  - EN: removed bottom language/log text buttons
  - EN: floating log button temporarily hidden

## 1.1.1 (3) — 2026-11-24

- 页眉图标与动态光影优化
- EN: Header icon buttons and animated glow

- 右上角语言/日志按钮改为规范简洁图标，修复低对比度与不规则样式
- 页眉保持深蓝青绿配色不变，加入循环科技光影动画并按需启停
  - EN: Replaced header language/log controls with clean icons and fixed low-contrast irregular rendering
  - EN: added looping tech glow animation with unchanged deep-blue/teal palette

## 1.1.0 (2) — 2026-11-24

- 新增版本管理模块与自动递增机制
- EN: Version management module and automatic version bumping

- 首页新增「09 版本管理」模块，二级页集中展示 Demo / SDK / 戒指固件版本与版本历史。
- 根目录 version.json 成为版本号唯一真相源，构建时自动读取 versionName / versionCode。
- 新增 scripts/bump-version.cjs：按 patch/minor/major 递增版本，同步生成运行时版本目录与 docs/DEMO_CHANGELOG.md。
- 新增版本历史弹窗与刷新戒指固件按钮，补齐中英文文案和帮助文档。
  - EN: Added module 09 Version Management with current Demo/SDK/ring firmware versions and release history.
  - EN: Root version.json is now the single source of truth; Gradle reads versionName/versionCode from it.
  - EN: Added scripts/bump-version.cjs for patch/minor/major bumps, runtime asset sync and docs/DEMO_CHANGELOG.md generation.
  - EN: Added a version history dialog, a refresh-ring-firmware button, i18n labels and help entries.

## 1.0.0 (1) — 2026-11-24

- 首个可安装测试版
- EN: First installable test build

- 完成 BLE 扫描/连接、测量、历史、实时流与 OSA 持续监测等 SDK 能力验证。
- 科技/医疗风格模块导航、单次数据详情、动态图表、悬浮日志与中英文切换。
  - EN: Covered BLE scan/connect, measurement, history, realtime stream and OSA monitoring verification.
  - EN: Tech/medical module navigation, spot data details, live charts, floating log terminal and bilingual UI.
