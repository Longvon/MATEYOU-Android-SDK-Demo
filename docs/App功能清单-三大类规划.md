# MATEYOU Demo App — 功能清单（三大类规划）

> 版本：Demo 1.11.0（57） / SDK 0.3.12
> 整理日期：2026-11-27
> 分类口径：① 基础测量功能 ② 渠道 SDK 获取数据功能 ③ 用户上传数据功能
> 真相源：`MainActivity.kt` 模块定义（14 个 ModuleDef）、`docs/help_entries.json`（83 条按钮说明）、`ChannelDataClient.kt`（九类数据枚举）

---

## 一、三类功能如何区分（先讲清楚边界）

这三类功能**数据来源和视角完全不同**，规划时要分清，避免混在一起：

| 类别 | 数据从哪来 | 谁在用 | 一句话定位 |
|---|---|---|---|
| **① 基础测量功能** | 手机 BLE 直连戒指，读实时/历史原始数据 | 开发者、SDK 联调 | 「对着戒指直接读」 |
| **② 渠道 SDK 获取数据功能** | 机构服务端，经渠道 Token 换取**算法清洗后的结果** | 机构 App（第三方） | 「机构后台拿结果」 |
| **③ 用户上传数据功能** | App 把戒指原始数据**上报**到云端 | 单用户业务闭环 | 「把数据传上去」 |

关键区别：① 和 ③ 是同一批**原始数据**（①读出来，③传上去）；② 是云端算好的**结果数据**（心率/血氧/睡眠等九类），两者不可混用。

---

## 二、总览（三大类 · 模块数 · 功能点数）

| 类别 | 涉及页面分组 | 功能点数 | 状态 |
|---|---|---|---|
| ① 基础测量功能 | 会话控制、设备信息与时间、实时测量、活动与历史、测量模式、数据流、OSA 监测、睡眠监测（设备侧）、设备动作、高级命令、诊断、版本管理 | 约 70 项 | 已实现，本机编译/GoldenTest 通过 |
| ② 渠道 SDK 获取数据功能 | 渠道数据获取（独立分组） | 4 个操作 + 九类数据 | 1.11.0 新增，编译通过；真实返回待真机+机构参数 |
| ③ 用户上传数据功能 | 云端设备管理、睡眠监测（云端部分） | 约 12 项 | 已实现；真实云端环境待验证 |

---

## 三、第一类：基础测量功能

> 全部通过 BLE 直连戒指工作。表内「命令/方法」为 SDK 公开 API 或设备命令字。

### 3.1 会话控制（7 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 申请权限 | Android 运行时权限 | 申请蓝牙/定位权限，Android 12+ 用 BLUETOOTH_SCAN/CONNECT |
| Open 蓝牙 | `RingSdk.open` | 打开本机蓝牙 |
| 扫描/连接戒指 | `RingSdk.scan` | 有历史 MAC 优先直连，失败再扫描 12s；软件过滤目标 ServiceUUID |
| 停止扫描 | `RingSdk.stopScan` | 停止扫描窗口 |
| 断开连接 | `RingSdk.disconnect` | 断开当前戒指 |
| 重建 SDK 实例 | `RingManager.dispose` | 释放并重建，用于异常恢复 |
| 连接优先级 | `RingSdk.setConnectionPriority` | HIGH / BALANCED / LOW_POWER 三档 |

### 3.2 设备信息与时间（9 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 版本信息（弹窗） | `RingSdk.getFirmwareVersion()` | 集中查看戒指/SDK/Demo 版本 |
| 电量 | `getBattery` | 读取电池电量，同步刷新顶部显示 |
| 版本 | `getVersion`（0x73） | 厂商软件版本，不等同 fwRevStr |
| 设备信息 | `getDeviceInfo` | 读取设备信息 |
| DIS 版本直读 | `getDeviceInfoStrings` | GATT DIS(0x180A) 版本字符串 |
| 设备时间 | `getDeviceTime` | 读取设备时间（原样） |
| 读取时间 | `getTime` | 读取标准时间 |
| 设置时间 | `setTime` | 设置戒指时间（当前时间戳 + 时区 8） |
| 历史条数 | `getHistoryCounts` | 读取各类历史条数 |

### 3.3 实时测量 · 单次（9 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 心率 | `getHeartRate` | 单次测量，弹窗显示进度与数值 |
| 血氧 | `getSpO2` | 同上 |
| 呼吸率 | `getRespiration` | 同上 |
| HRV | `getHrv` | 同上 |
| 加速度 | `getAcceleration` | 同上 |
| 触摸 | `getTouch` | 单次触摸检测 |
| 体温 | `getTemperature` | 同上 |
| 快检 | `quickCheck` | 快速检测 |
| 停止当前测量 | `stopMeasurement` | 中止测量 / 关闭结果页 |

### 3.4 活动与历史（首页隐藏，6 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 活动数据 | `getActivity` | 步数等活动数据 |
| 心率历史 | `getHistory(0x11)` | 心率历史 |
| 心率原始历史 RRI | `getRriHistory`（0x8A） | RRI 原始序列 |
| 血氧历史 | `getHistory(0x21)` | 血氧历史 |
| 体温历史 | `getHistory(0x36)` | 体温历史 |
| 清空模式历史 | `clearModeHistory` | 清空模式/OSA 历史 |

### 3.5 测量模式与场景（首页隐藏，4 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 读取测量模式 | `getMeasurementModes` | 读取 7 个模式开关 |
| 设置模式(全开) | `setMeasurementModes` | 一次性全开 |
| 进入运动 | `enterSport` | 运动场景 |
| 退出运动 | `exitSport` | 退出运动 |

### 3.6 数据流 · 持续回包（6 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 开启实时流 | `startRealtime` | 0x85 实时流，超时会自动恢复链路 |
| 读取实时快照 | `getRealtimeSnapshot` | 同步读取当前帧 |
| 停止实时流 | `stopRealtime` | 停止 0x85 |
| 开启绿光流 50Hz | `RingManager.startGreenLight` | 绿光原始流 |
| 停止绿光流 | `RingManager.stopGreenLight` | 停止绿光流 |
| 演示实时波形 | `WaveformChartView` | 本地演示，不调用 SDK，用于验证图表 |

### 3.7 OSA 持续监测（9 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 进入 OSA | `enterOsahs` | 底层模式命令 |
| 退出 OSA | `exitOsahs` | 底层模式命令 |
| 当前模式 | `getCurrentMode` | 查询当前模式 |
| 模式/OSA 历史 | `getModeHistory` | 历史读取 |
| 开启 OSA 持续监测(10h) | `startOsaRealtime` | 独立会话，进入 OSA + 开 0x85，10h 自动关 |
| 停止 OSA 持续监测 | `stopOsaRealtime` | 手动关闭 |
| 读取监测状态 | `isOsaRealtimeActive` / `osaRealtimeRemainingMs` | 同步读状态与剩余时长 |
| **OSA 逐秒回调** | `onOsaRealtimeData` | SDK 0.3.12 新增，约每秒一条样本 |
| OSA 功能说明 | — | 能力边界与 SDK 说明弹窗 |

### 3.8 睡眠监测 · 设备侧（5 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 睡眠历史条数 | `readSleepHistoryCount` | 读取条数 |
| 睡眠原始历史 | `readSleepRawHistory`（0x35） | 原始体动 + 心率 |
| 读取睡眠检测开关 | `readSleepMode` | 开关状态 |
| 开启睡眠检测 | `setSleepMode(true)` | 保留其他模式 |
| 关闭睡眠检测 | `setSleepMode(false)` | 保留其他模式 |

### 3.9 设备动作 · 危险（3 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 飞行模式 | `flightMode` | 谨慎操作 |
| 解除绑定 | `unbind` | 设备侧解绑 |
| 恢复出厂 | `factoryReset` | 清空设备 |

### 3.10 高级命令（8 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 删除心率历史 | `deleteHistory(0x01)` | — |
| 删除血氧历史 | `deleteHistory(0x02)` | — |
| 血糖:启动采集 | `startBloodGlucose` | — |
| 血糖:查询条数 | `getBloodGlucoseCount` | — |
| 血糖:取样本 | `getBloodGlucoseSample` | — |
| 停止 PPG | `stopPpg` | — |
| PPG 文件列表 | `getPpgFiles` | — |
| OTA 后运动数据继承 | `inheritActivity` | 迁移运动数据 |

### 3.11 诊断与版本（4 项）
| 功能 | SDK 方法 / 命令 | 说明 |
|---|---|---|
| 无过滤扫描 12s | `BleDiagnostic.start` | 排查「戒指扫不到」 |
| 版本详情（弹窗） | `getFirmwareVersion()` | — |
| 版本历史 | VersionCatalog | 版本沿革与递增规则 |
| 刷新戒指固件 | `getFirmwareVersion()` | 重新读取 |

---

## 四、第二类：渠道 SDK 获取数据功能

> **机构 App 视角**：机构后台用渠道凭证换取 Token，再查询云端算法清洗后的九类健康数据结果。
> 与第三类（原始数据上报）完全独立，凭证仅存 UI 输入框与内存 Token，不落盘、不写日志。

### 4.1 页面操作（4 项）
| 功能 | 说明 |
|---|---|
| ① 获取渠道 Token | 渠道账号/密码 RSA 加密（页面可填公钥），Header 带 accessKey/accessSecret |
| ② 查询所选数据 | 按选中的数据类型 + 时间区间查询，支持 `lastVersion` 游标增量续查 |
| 清空渠道 Token | 清除内存中的 Token 缓存 |
| 渠道数据获取说明 | 能力边界与使用弹窗 |

### 4.2 页面可输入的机构参数（9 项）
| 参数 | 说明 |
|---|---|
| 渠道 API 地址 | 默认 `https://api.longvon.com`，仅接受 HTTPS |
| accessKey / accessSecret | 渠道访问凭证 |
| 渠道后台账号 / 密码 | 换取 Token 用，RSA 加密 |
| RSA 公钥(Base64) | SPKI 格式，已预填内置渠道公钥 |
| 用户唯一标识 | 与用户 Token 的 username 明文一致 |
| 时间区间 | 列表类用起止时间戳；sleep/osa 按日期 |
| 时区 / 语言 | 默认 Asia/Shanghai / zh |
| 数据类型 | 下拉选择九类之一 |
| （游标）lastVersion | 满批时自动翻页，BigInteger 避免精度丢失 |

### 4.3 九类算法数据
| 序号 | 类型 | 查询路径 | 时间参数 |
|---|---|---|---|
| 1 | 心率 HEART_RATE | `hr-data` | 区间 |
| 2 | 体温 TEMPERATURE | `temp-data` | 区间 |
| 3 | 血氧 SPO2 | `spo2-data` | 区间 |
| 4 | 步数 STEPS | `step-data` | 区间 |
| 5 | 睡眠 SLEEP | `sleep-data` | 按日期 |
| 6 | 压力 STRESS | `stress-data` | 区间 |
| 7 | OSA | `osa-data` | 按日期 |
| 8 | 体动量 MOMENTUM | `momentum-one-minute-data` | 区间 |
| 9 | RRI | `rri-ten-minute-data` | 区间（24h 限制） |

---

## 五、第三类：用户上传数据功能

> **单用户业务闭环**：App 读取戒指原始数据后上报云端账号，含登录、绑定、上传、查询、解绑。
> 现状定位为「单用户测试逻辑」，全部保留不动。

### 5.1 云端账号与设备管理（6 项）
| 功能 | SDK 方法 / 接口 | 说明 |
|---|---|---|
| 账号密码登录 | `POST /api/auth/get-token` | 换取用户 Token（含 tenantCode/accessKey/accessSecret） |
| 退出登录 | `CloudSession.clearLogin()` | 清除本机 Token |
| 云端绑定戒指 | `RingCloud.bindDevice()` | 绑定设备到账号 |
| 云端解绑戒指 | `RingCloud.unbindDevice()` | 云端解绑 |
| 清除系统蓝牙配对 | `RingSdk.removePairing()` | 清系统配对记录 |
| OTA 固件地址查询 | `RingCloud.getFirmwareDownloadPath()` | 查询升级包地址 |

### 5.2 数据上传与查询（4 项）
| 功能 | SDK 方法 / 接口 | 说明 |
|---|---|---|
| 历史数据同步上传 | `RingHistoryUploader.sync()` | SDK 0.3.11 新增，批量上传历史 |
| 上传睡眠基础数据 | `RingCloud.upload(BASE, ...)` | 睡眠基础数据上报 |
| 查询睡眠报告 | `POST {gateway}/api/sleep/query` | 按日期查询报告 |
| 保存云端配置 | SharedPreferences | 保存 API 地址等配置 |

### 5.3 说明类（2 项）
| 功能 | 说明 |
|---|---|
| 云端设备管理说明 | 绑定/解绑/OTA/配对的能力边界 |
| 睡眠数据与报告说明 | 睡眠数据与报告说明弹窗 |

---

## 六、页面规划：已落实与遗留建议

**已落实（本次改造，Demo 1.12.0）**
- ✅ **首页导航按三大类分组**：模块导航现分为「① 基础测量功能 / ② 渠道 SDK 获取数据 / ③ 用户上传数据」三组，每组一个标题 + 组内模块卡片。实现位于 `ModuleDef.group`（MEASURE/CHANNEL/UPLOAD）与 `navGroups`、`buildDashboardCards()`。
- ✅ **连续编号**：导航卡片从 02 起全局连续编号，消除了原先「08」重复 4 次的问题（显示编号动态计算，不依赖模块定义的 `no` 字段）。
- ✅ **按钮与二级页面零改动**：本次仅重排首页卡片分组，所有按钮、二级页 section、帮助文档映射均保持不变。
- ✅ **真机验证通过**（Demo 1.12.1）：首页三组标题与连续编号显示正确；点击各分组卡片进入对应二级页面，无串页。
- 🔧 **顺带修复既有 bug**（1.12.1）：渠道模块自 1.11.0 加入时漏将 `sectionChannel` 纳入 `allSectionIds`，导致渠道输入框在所有二级页常驻显示；已修复并真机双向回归通过。

**遗留建议（未改动，供后续讨论）**
1. **首页隐藏项**：活动与历史、测量模式当前 `hiddenOnDashboard = true`，可保留隐藏，但建议在各自二级分组内有明确入口说明。
2. **渠道九类查询**：当前一次只查一类，可考虑增加「批量查询/一键全查」，但会放大请求量与出错面，建议确认业务是否真需要。
3. **上传类安全**：渠道凭证不落盘的策略建议延续到用户凭证（当前 Token 存内存 + 配置存本地），生产环境仍应放可信后台。

---

## 七、口径确认记录

- ✅ 三大类边界：**按本文口径定稿**——「用户上传数据」包含睡眠报告查询。
- ✅ 页面导航：**按三大类重排**——已改 `ModuleDef.group` 与首页卡片渲染结构。
- ⏸ 渠道九类「一键全查」增强：暂不做，当前清单按现状（单类查询）记录。

> 本次已按确认结果完成导航重排；功能清单一并更新。真机分组效果待设备在线后截图确认。
