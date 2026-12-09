# OSA 监测页按钮态改造说明

日期：2026-12-04
涉及：MATEYOU-Android-SDK-Demo（Demo 1.13.55）· MATEYOU-SDK（Unreleased，SDK-API-2026-024）
真机：华为 ALN-AL00（Android 12）· 戒指固件 01.08.05

## 一、需求

进入 OSA 监测页、戒指已连接时，先向戒指发指令查询 OSA 功能是否开启，再决定"开启OSA持续监测(10h)"与"停止OSA持续监测"哪个按钮能用。

## 二、结论：SDK 补能力，App 做决策

原犹豫点是"是否在 SDK 中加验证逻辑"。拆开看是两件事：

| 事情 | 归属 | 理由 |
|---|---|---|
| 向戒指查询当前 OSA 模式、解析 mode 语义 | **SDK** | 协议解析是 SDK 职责；mode=1=开启 OSAHS 的语义应收敛在 SDK 一处 |
| 决定哪个按钮可用 | **App / Demo** | 渠道 App 各自按钮规则不同，SDK 不得知道按钮存在 |

因此**不在 SDK 里加"按钮验证逻辑"**，只补一个只读查询能力；按钮决策留在 Demo。

## 三、关键障碍与修复

真机固件 01.08.05 上 `AA EC 00` 应答为 **4 字节** `AA EC 01 00`，而协议文档 §2.30 示例为 3 字节。旧 SDK 协议层按 3 字节校验，抛 `INVALID_PACKET_LENGTH`，该命令在此固件上实际不可用（Demo 帮助文档原有记录）。

修复：0xEC 帧长放宽为 3/4 字节都接受，mode 仍取第 3 字节（0=未开启、1=开启 OSAHS）；第 4 字节语义未定义，保留原始帧并加 warning，不臆测含义。

## 四、SDK 新增 API

```kotlin
// Android AAR
ringSdk.queryOsaMode { on, error ->
    // on==true/false 成功；(null, 错误文本) 表示拒绝/超时/无字段
}
```

```ts
// uni-app x / UTS（js_sdk、Harmony 同步）
const on: boolean = await sdk.queryOsaMode()  // 拒绝/无字段时抛错
```

- 纯只读：不发进入/退出 OSA 命令，不改 SDK 会话状态。
- 与 `isOsaRealtimeActive` 的区别：后者只反映本 SDK 会话（源码注释明确"设备可能被其它主机改写模式"），前者返回设备真实模式。
- 查询失败一律抛错/返回错误文本，**不返回 `false` 冒充"已关闭"**，避免错误放开"开启"按钮。

## 五、Demo 改造

- `RingManager`：新增 `queryOsaMode()` 包装与 `osaSessionActive` 属性。
- `MainActivity.openModule()`：进入 OSA 页且已连接时调用查询。
  - 查询成功 → 以设备真实态设按钮（设备已开：开启禁用、停止可点；未开：相反）。
  - 查询失败 → 降级到 SDK 会话态，并如实记录日志，不把"查不到"当成"已关闭"。
- 按钮状态机：OSA"开启"按钮在设备已开时由 `STREAMING`（仍可点）改为 `DISABLED`，防止重复开启。

## 六、真机验证

| 场景 | 日志/现象 | 按钮态 |
|---|---|---|
| 首次进入（设备未开 OSA） | `设备 OSA 模式: 未开启` + `4-byte currentMode frame` warning（4 字节帧解析成功） | 开启可点、停止禁用 |
| 开启后重新进入（设备已开 OSA） | 查询返回设备真实态 | 开启禁用、停止可点 |

两条路径均符合预期；4 字节帧兼容在真机上确认生效。

## 七、验证汇总

- MATEYOU-SDK：`tests/run.cjs` 95 项全过（新增 0xEC 3/4 字节 + mode 判据 + 拒绝帧抛错用例），`verify:gate` 16/16，契约门禁通过。
- AAR `assembleRelease`、Demo `compileDebugKotlin` / `assembleDebug` BUILD SUCCESSFUL。
- 帮助文档 81 条同步校验通过。

## 八、待办

- 本次改动归入 Unreleased，与 SDK-API-2026-021（getUserToken 加密码）一起发版，未单独升版本号。SDK-API-2026-021 的字段口径已于 2026-12-09 由服务方书面确认（两字段必填、password 由 SDK 内置）。
- iOS / Harmony 的 `queryOsaMode()` 由 UTS 转译覆盖（js_sdk、Harmony ArkTS 已生成）；iOS 原生 Swift 门面如需同能力需另行补（本机无 Xcode，未编译验证）。
