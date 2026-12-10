# Demo 文档中心

> **版本基线**：Demo 1.13.64（SDK 0.5.2）；最新真机验证见 [真机调试-Q6固件回退-0.5.2](../../MATEYOU-SDK/docs/真机调试-Q6固件回退-0.5.2-2026-12-10.md) 与 [真机调试-Q2校验收紧-0.5.1](../../MATEYOU-SDK/docs/真机调试-Q2校验收紧-0.5.1-2026-12-10.md)（跨仓库链接）。对外双语文档见 [`docs-external/`](../docs-external/README.md)。更早的 0.4.8 稳定性修复版说明见 [10-代码审查报告](../../MATEYOU-SDK/docs/10-代码审查报告-2026-12-04.md)（跨仓库链接）。
> 历史真机报告（1.13.58 / 1.13.60 / 0.4.9-1.13.61）已移入 [`docs/archive/`](archive/README.md)，仅作溯源。
> **Demo 定位**：Kotlin 原生 Android App，用于验证 SDK 功能，**不是正式产品 App**。App 名 `MATEYOU-T`。
> 回到 SDK 侧八维文档：[MATEYOU-SDK/docs/00-文档中心.md](../../MATEYOU-SDK/docs/00-文档中心.md)（跨仓库链接，仅在两个项目同级目录时有效）

> **🌐 对外文档入口**：面向渠道集成方的精简双语文档在 [`../docs-external/`](../docs-external/README.md)（[中文](../docs-external/zh-CN/README.md) / [English](../docs-external/en/README.md)）。本目录 `docs/` 是内部维护文档，**不对外分发**。

## 1. 入口文档

| 文档 | 用途 |
| --- | --- |
| [13-零基础对接指南](../../MATEYOU-SDK/docs/13-零基础对接指南.md) | **零基础首选**：术语、环境准备、跑通 Demo、原生 Android/Node 后台逐步集成、错误排查（跨仓库链接） |
| [README.md](../README.md) | 功能概览、目录结构、运行步骤、01–14 模块导航、双认证配置、帮助文档维护流程 |
| [DEMO_CHANGELOG.md](DEMO_CHANGELOG.md) | 自动生成的版本变更记录；由 `version.json` 驱动，勿手改 |
| [SDK开发帮助文档.md](SDK开发帮助文档.md) | 按按钮列出 SDK 调用/参数/回包/注意事项，与 App 内「?」一致 |
| [新版SDK差异与Demo文档导览.md](新版SDK差异与Demo文档导览.md) | 新 SDK 与老原生 SDK 的区别、文档导航与阅读顺序 |
| [真机测试报告-0.5.0-1.13.62.md](真机测试报告-0.5.0-1.13.62.md) | 真机测试（1.13.62 / SDK 0.5.0）：红光/红外光真机验证基线 |
| [真机调试-Q6固件回退-0.5.2](../../MATEYOU-SDK/docs/真机调试-Q6固件回退-0.5.2-2026-12-10.md) | **最新真机调试**（1.13.64 / SDK 0.5.2）：固件全0自动回退 DIS（跨仓库链接） |
| [真机调试-Q2校验收紧-0.5.1](../../MATEYOU-SDK/docs/真机调试-Q2校验收紧-0.5.1-2026-12-10.md) | 真机调试（1.13.63 / SDK 0.5.1）：RRI 单值校验收紧（跨仓库链接） |
| [真机测试报告-0.4.9-1.13.61.md](archive/真机测试报告-0.4.9-1.13.61.md) | 历史真机测试（1.13.61 / SDK 0.4.9），已归档 |
| [真机全量测试报告-1.13.60.md](archive/真机全量测试报告-1.13.60.md) | 历史全量测试（1.13.60 / SDK 0.4.8），已归档 |
| [真机全量测试报告-1.13.58.md](archive/真机全量测试报告-1.13.58.md) | 历史全量测试（1.13.58 / SDK 0.4.7 基线），已归档 |
| [12-质检问题优化闭环报告](../../MATEYOU-SDK/docs/12-质检问题优化闭环报告-2026-12-04.md) | 质检 6 项问题逐项优化结果、0.4.8 交付包重打、凭证移除、真机复验清单（跨仓库链接） |
| [11-全面质检报告](../../MATEYOU-SDK/docs/11-全面质检报告-2026-12-04.md) | 六维度质检（代码/构建/产物/文档/配置/安全），0.4.8 修复闭环验证与风险清单（跨仓库链接） |
| [09-代码自检报告](../../MATEYOU-SDK/docs/09-代码自检报告.md) | 跨仓库代码自检：16/16 门禁、已修问题、未决风险与文档同步清单（跨仓库链接） |
| [正式版发布验证报告.md](正式版发布验证报告.md) | 发布口径的完整验证报告（历史基线） |

## 2. 按主题查找

| 我想… | 看哪份 |
| --- | --- |
| 查某个按钮的功能、SDK 签名、命令字节 | [SDK开发帮助文档.md](SDK开发帮助文档.md)；App 内按钮右侧「?」 |
| 改按钮说明 | 改 `docs/help_entries.json`（人工维护源）→ 跑 `node scripts/sync-help-docs.cjs` → 用 `--check` 校验 |
| 理解首次连接配对引导与系统已连接识别 | [首次连接友好化说明.md](首次连接友好化说明.md) |
| 理解 OSA 页按钮按戒指真实模式启停 | [OSA按钮态改造说明.md](OSA按钮态改造说明.md) |
| 了解 SDK 与 Demo 的整体链路（历史基线 0.3.12） | [archive/SDK-Demo对接总览-v1.10.14.md](archive/SDK-Demo对接总览-v1.10.14.md) |
| 了解功能规划由来 | [App功能清单-三大类规划.md](App功能清单-三大类规划.md) |
| 排查某能力何时引入 | `docs/archive/` 下各版本对接总览与 `DEMO_CHANGELOG.md` |
| 找渠道技术团队接入说明 | [MATEYOU-SDK-渠道技术团队接入说明.md](MATEYOU-SDK-渠道技术团队接入说明.md) |

## 3. SDK 侧配套文档（按维度）

| 维度 | 文档 |
| --- | --- |
| 内容介绍 | `MATEYOU-SDK/docs/01-内容介绍.md` |
| 功能清单与描述 | `MATEYOU-SDK/docs/02-功能清单与描述.md` |
| 协议与对接方式列表 | `MATEYOU-SDK/docs/03-协议与功能对接方式列表.md` |
| 样例 | `MATEYOU-SDK/docs/04-调用样例.md` |
| 蓝牙端详细说明 | `MATEYOU-SDK/docs/05-详细说明-蓝牙端.md` |
| 服务器端详细说明 | `MATEYOU-SDK/docs/06-详细说明-服务器端.md` |
| 授权方式与调用举例 | `MATEYOU-SDK/docs/07-授权方式与调用举例.md` |
| 多端接入方式 | `MATEYOU-SDK/docs/08-多端接入方式.md` |
| Android AAR 集成 | `MATEYOU-SDK/docs/Android-AAR对接文档.md` |
| 渠道 Key 配置 | `MATEYOU-SDK/docs/渠道Key配置与调用说明.md` |
| 验证与发布 | `MATEYOU-SDK/docs/四端验证矩阵.md`、`VALIDATION.md`、`真机联调执行清单.md` |

> 上述路径相对于 `D:\works\v19\MATEYOU-SDK\docs\`。两个项目同级存放时可直接跳转。

## 4. 产物与验证状态

| 项 | 值 |
| --- | --- |
| 最新 APK | `app/build/outputs/apk/debug/app-debug.apk`（1.13.64 / versionCode 124，2026-12-10 构建） |
| 依赖 AAR | `app/libs/v19-ring-sdk-0.5.2.aar` |
| AAR SHA256 | `f8600e36dc6c7a525c4ccea0e9c21beb0390fff7029c7c6f1cce334d0767f5d4`（0.5.2，固件地址契约对齐后重编） |
| 真机证据 | Q6/Q2 真机调试报告（见上方文档中心链接）；历史 1.13.60 证据见 [真机全量测试报告-1.13.60](archive/真机全量测试报告-1.13.60.md) |
| 静态验证 | SDK 96 项、mock-app-flow 20/20、版本/帮助校验 PASS；`verify-gate` **16/16**；AAR/APK 已重编，详见 [10-代码审查报告](../../MATEYOU-SDK/docs/10-代码审查报告-2026-12-04.md) |

## 5. 维护约定

1. **版本号唯一真相源**：Demo 是 `version.json`，SDK 是 `package.json` + 插件 `package.json` + `build.gradle.kts` + `oh-package.json5`。用 `node scripts/bump-version.cjs --type patch --message "..."` 递增并同步产物。
2. **帮助文档是生成物**：不要手改 `docs/SDK开发帮助文档.md` 或 `assets/help/ring_help.json`；改 `help_entries.json` 后跑同步脚本。
3. **SDK 改动后**：跑 `npm run verify`（SDK 仓库）与 `node scripts/sync-help-docs.cjs --check`（Demo 仓库），确认签名与命令字节同步。
4. **历史文档归档**：旧版对接总览放 `docs/archive/`，`docs/archive/README.md` 说明归档规则；相对链接修正后再提交。
