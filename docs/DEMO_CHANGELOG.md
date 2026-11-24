# Android SDK Demo 更新日志

> 由 `scripts/bump-version.cjs` 从 `version.json` 生成，请勿手工编辑。版本号唯一真相源：`version.json`。

当前版本：**1.5.0 (19)** · 发布日期：2026-11-25 · 对应 SDK：**0.2.9**

## 1.5.0 (19) — 2026-11-25

- 新增睡眠监测模块（依据 V08 文档调用 SDK）
- EN: Add sleep monitoring module per V08 docs

- 新增睡眠监测二级页：睡眠历史条数(AA 62 00 sleep 字段)、睡眠原始体动+心率历史(AA 61 35)、睡眠检测开关读取(AA 66 00 第5位)与开/关(保留其余6位写回并复核)
- 结果弹窗增强 history 分包载荷展示
- 明确设备端原始历史与云端睡眠分期/报告的能力边界
- 补充中英文标签、6个按钮帮助条目与说明弹窗
- 分组编号顺延调整
  - EN: New sleep monitoring page: sleep history count (AA 62 00 sleep field), raw motion+HR history (AA 61 35), detection switch read (AA 66 00 bit5) and on/off (preserve other 6 bits, verify after write)
  - EN: history packet payload display in result dialog
  - EN: clarify device raw history vs cloud sleep staging/report boundary
  - EN: add bilingual labels, 6 help entries and guide dialog
  - EN: renumber sections

## 1.4.6 (18) — 2026-11-25

- 首页模块导航隐藏 04/05 并重新连续编号
- EN: Hide modules 04/05 on dashboard and renumber remaining cards

- 首页模块导航隐藏原 04 活动与历史、05 测量模式两张卡片
- 其余 6 张卡片按原顺序重新连续编号 02~07（数据流 04、设备动作 05、诊断工具 06、版本管理 07）
- 仅隐藏导航入口，二级页功能与模块索引映射保持不变
  - EN: Hide original module 04 (Activity & History) and 05 (Modes) cards on dashboard
  - EN: Remaining 6 cards renumbered consecutively 02-07 in original order
  - EN: Only dashboard entries hidden
  - EN: secondary pages and module index mapping unchanged

## 1.4.5 (17) — 2026-11-24

- 适配 V08 固件版本号（getFirmwareVersion / AA 64 00）
- EN: Adapt V08 firmware version via getFirmwareVersion (AA 64 00)

- 戒指固件数据源改用 SDK getFirmwareVersion()（私有命令 AA 64 00），替换旧的手工解析
- 按 V08 协议 2.14 第291行：应答 #19~#22 为 4 段固件版本号，取前 3 段各补零两位显示为 01.08.05，全 0 按无数据处理
- 帮助文档与运行时元数据同步更新为 getFirmwareVersion 来源说明
- SDK 解析位置经协议核对无误，无需改动 SDK/AAR
  - EN: Switch ring firmware source to SDK getFirmwareVersion() (private command AA 64 00), replacing manual parsing
  - EN: Per V08 protocol 2.14 line 291: response bytes #19-#22 are 4-segment firmware version
  - EN: display first 3 segments zero-padded as 01.08.05, all-zero means no data
  - EN: Help docs and runtime metadata updated to getFirmwareVersion source
  - EN: SDK parsing verified correct against protocol, no SDK/AAR change needed

## 1.4.4 (16) — 2026-11-24

- 扫描无广播时自动直连上次设备
- EN: Auto direct-connect last device when scan finds no advertisement

- 扫描 30 秒无结果且存在历史 MAC 且当前未连接时，自动直连上次设备（静默恢复），仅直连失败才弹排查指引；避免戒指不广播固件顽疾导致扫不到就没辙
- 修复扫描结束状态被回退覆盖：状态文案复位改在连接决策之前执行
- 新增中英文提示文案
- 扫描帮助条目与 README 同步自动直连说明
  - EN: When 30s scan finds nothing with a known MAC and not connected, silently direct-connect the last device
  - EN: only show troubleshooting if direct-connect also fails
  - EN: Fix scan-end status being overwritten by idle reset: move status reset before connection decision
  - EN: Add bilingual toast messages
  - EN: Sync scan help entry and README

## 1.4.3 (15) — 2026-11-24

- 走查优化：按钮低对比 tinted 风格与细节修整
- EN: UI review fixes: low-contrast tinted buttons and detail polish

- 会话控制与命令按钮改为 iOS tinted 风格（淡彩背景+语义文字），浅色/深色双主题低对比更克制
- 帮助弹窗分节标题改动态主文字色、代码块改柔和语义色、标题换行不再孤立
- 分组标题 MODULE NAVIGATION/DATA PANEL 改为中文模块导航/数据面板并修正英文对应
- 日志终端 macOS 三色圆点降低饱和度
- 保留图例饱和色点便于状态辨识
  - EN: Session/command buttons switched to iOS tinted style with soft tinted backgrounds and semantic text in both themes
  - EN: Help dialog section titles use dynamic label color, code blocks use soft semantic colors, title no longer wraps awkwardly
  - EN: Group titles localized (Modules/Data Panel), fixing missing Chinese
  - EN: Log terminal macOS dots desaturated
  - EN: Legend keeps saturated dots for state clarity

## 1.4.2 (14) — 2026-11-24

- 页面整体重构为 iOS HIG 磨砂玻璃风格
- EN: Rebuild UI in iOS HIG frosted glass style

- 以 iOS 原生 Material 为基准重构首页、二级页与弹窗：底层弥散色采样后做真实高斯近似模糊，叠加半透明磨砂填充；采用连续大圆角、系统动态文字色、低对比中性色，移除实线描边、浓重渐变和立体高光
- 按钮改为 iOS 语义色胶囊样式并支持浅色/深色双模式
- 图表与日志配色改为系统动态语义色
  - EN: Rebuild dashboard, module pages and dialogs with iOS-style material: sample ambient backdrop and apply real Gaussian-approx blur under translucent fill
  - EN: Use continuous large corners, dynamic text colors, low-contrast neutrals
  - EN: remove heavy strokes, gradients and emboss
  - EN: Buttons use iOS semantic capsule styles with light/dark modes
  - EN: Chart and log colors follow dynamic semantic resources

## 1.4.1 (13) — 2026-11-24

- 修复冷启动后直连上次设备按钮不显示
- EN: Fix connect-last-device button missing after cold start

- 扫描零结果弹窗的「直连上次设备」按钮原先只读本次会话的 lastConnectTarget，冷启动后为空导致按钮不显示；改为回退到持久化的 rememberedMac，重启后仍可一键直连最近戒指
  - EN: Scan no-result dialog now falls back to persisted rememberedMac when lastConnectTarget is null after cold start

## 1.4.0 (12) — 2026-11-24

- 会话控制首页化与扫描智能连接
- EN: Home session control and smart scan connect

- 会话控制（权限/扫描/断开/连接优先级+设备列表）从二级页移到首页常驻，首页模块导航改为8个卡片
- 二级页支持右→左滑动返回首页，首页禁用滑动防止误退
- 扫描结束智能连接：仅1台自动连、多台优先连最近用过的、全新设备列表手选；手动点设备先断开旧设备再连接新设备，历史MAC持久化
- SDK 0.2.9 与 Demo 对接文档整理为带版本号的总览文档
  - EN: Session control moved to home dashboard
  - EN: module nav reduced to 8 cards
  - EN: Swipe right-to-left to return on subpages, disabled on home
  - EN: Smart scan connect: auto-connect single device, prefer last-used among multiple, manual pick for all-new
  - EN: tap device switches after disconnecting old, MAC persisted
  - EN: Versioned SDK/Demo integration overview doc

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
