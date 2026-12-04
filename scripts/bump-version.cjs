// Android SDK Demo 版本管理脚本
// ---------------------------------------------------------------------------
// 真相源：version.json（versionName / versionCode / history）
// 产物：
//   app/src/main/assets/version/version-history.json   版本管理页面运行时读取
//   docs/DEMO_CHANGELOG.md                              人类可读更新日志
//
// 用法：
//   node scripts/bump-version.cjs --type patch --message "修复;优化" --message-en "Fix;Improve"
//   node scripts/bump-version.cjs --type minor --summary "新增能力" --summary-en "New capability"
//   node scripts/bump-version.cjs --sync-only    # 只按 version.json 重新生成产物，不递增
//   node scripts/bump-version.cjs --check        # 校验产物是否与 version.json 一致
//
// 约定：每次 SDK / Demo 内容更新都必须先递增版本，再提交代码与构建包。
// ---------------------------------------------------------------------------
const fs = require('fs')
const path = require('path')

const demoRoot = path.resolve(__dirname, '..')
const versionPath = path.join(demoRoot, 'version.json')
const runtimePath = path.join(demoRoot, 'app/src/main/assets/version/version-history.json')
const changelogPath = path.join(demoRoot, 'docs/DEMO_CHANGELOG.md')
const sdkPackagePath = path.resolve(demoRoot, '../MATEYOU-SDK/package.json')

const args = process.argv.slice(2)
const hasFlag = (name) => args.includes(`--${name}`)

function argValue(name) {
  for (let i = 0; i < args.length; i++) {
    const a = args[i]
    if (a === `--${name}`) {
      const next = args[i + 1]
      return next && !next.startsWith('--') ? next : ''
    }
    if (a.startsWith(`--${name}=`)) return a.slice(name.length + 3)
  }
  return ''
}

function readJson(file) {
  if (!fs.existsSync(file)) throw new Error('文件不存在：' + file)
  return JSON.parse(fs.readFileSync(file, 'utf8'))
}

function writeText(file, text) {
  fs.mkdirSync(path.dirname(file), { recursive: true })
  fs.writeFileSync(file, text, 'utf8')
}

function today() {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

function parseVersion(value) {
  const m = String(value).match(/^(\d+)\.(\d+)(?:\.(\d+))?$/)
  if (!m) throw new Error(`版本号格式不合法：${value}（应为 x.y.z）`)
  return [Number(m[1]), Number(m[2]), Number(m[3] || 0)]
}

function bumpVersion(value, type) {
  const [major, minor, patch] = parseVersion(value)
  if (type === 'major') return `${major + 1}.0.0`
  if (type === 'minor') return `${major}.${minor + 1}.0`
  if (type === 'patch') return `${major}.${minor}.${patch + 1}`
  throw new Error(`未知的递增类型：${type}（可用 major/minor/patch）`)
}

function splitList(value) {
  if (!value) return []
  return value.split(/[|;\n]/).map((s) => s.trim()).filter(Boolean)
}

function currentSdkVersion(config) {
  try {
    return readJson(sdkPackagePath).version || ''
  } catch (_) {
    return (config.history[0] && config.history[0].sdkVersion) || '0.2.6'
  }
}

/** 生成运行时 JSON。不写入时间戳，保证 --check 可确定性比较。 */
function runtimeJson(config) {
  return {
    schemaVersion: 1,
    generatedBy: 'scripts/bump-version.cjs',
    currentVersion: config.versionName,
    currentCode: config.versionCode,
    releasedAt: config.releasedAt,
    sdkVersion: currentSdkVersion(config),
    history: config.history
  }
}

function changelogMarkdown(config) {
  const sdk = currentSdkVersion(config)
  const lines = [
    '# Android SDK Demo 更新日志',
    '',
    `> 由 \`scripts/bump-version.cjs\` 从 \`version.json\` 生成，请勿手工编辑。版本号唯一真相源：\`version.json\`。`,
    '',
    `当前版本：**${config.versionName} (${config.versionCode})** · 发布日期：${config.releasedAt} · 对应 SDK：**${sdk}**`,
    ''
  ]
  for (const item of config.history) {
    lines.push(`## ${item.versionName} (${item.versionCode}) — ${item.date}`, '')
    lines.push(`- ${item.summary || ''}`)
    if (item.summaryEn) lines.push(`- EN: ${item.summaryEn}`)
    lines.push('')
    const changes = Array.isArray(item.changes) ? item.changes : []
    const changesEn = Array.isArray(item.changesEn) ? item.changesEn : []
    for (const c of changes) lines.push(`- ${c}`)
    for (const c of changesEn) lines.push(`  - EN: ${c}`)
    lines.push('')
  }
  return lines.join('\n')
}

function writeDerived(config) {
  writeText(runtimePath, JSON.stringify(runtimeJson(config), null, 2) + '\n')
  writeText(changelogPath, changelogMarkdown(config))
}

function checkDerived(config) {
  const expectedRuntime = JSON.stringify(runtimeJson(config), null, 2) + '\n'
  const actualRuntime = fs.existsSync(runtimePath) ? fs.readFileSync(runtimePath, 'utf8') : ''
  const expectedChangelog = changelogMarkdown(config)
  const actualChangelog = fs.existsSync(changelogPath) ? fs.readFileSync(changelogPath, 'utf8') : ''
  if (actualRuntime !== expectedRuntime) {
    console.error('版本产物已过期：请运行 node scripts/bump-version.cjs --sync-only 重新生成。')
    process.exit(1)
  }
  if (actualChangelog !== expectedChangelog) {
    console.error('更新日志已过期：请运行 node scripts/bump-version.cjs --sync-only 重新生成。')
    process.exit(1)
  }
  console.log(`版本校验通过：Demo ${config.versionName} (${config.versionCode})，SDK ${currentSdkVersion(config)}。`)
}

function bump(config) {
  const type = (argValue('type') || 'patch').toLowerCase()
  const nextName = bumpVersion(config.versionName, type)
  const nextCode = Math.max(Number(config.versionCode) + 1, 1)
  const date = argValue('date') || today()
  const changes = splitList(argValue('message'))
  const changesEn = splitList(argValue('message-en'))
  if (!changes.length) {
    console.warn('警告：未提供 --message，变更说明已写为占位文本，请在 version.json 中补全。')
  }
  const entry = {
    versionName: nextName,
    versionCode: nextCode,
    date,
    summary: argValue('summary') || `版本更新（${type}）`,
    summaryEn: argValue('summary-en') || '',
    changes: changes.length ? changes : ['待补充本次变更说明'],
    changesEn
  }
  const updated = Object.assign({}, config, {
    versionName: nextName,
    versionCode: nextCode,
    releasedAt: date,
    history: [entry].concat(config.history || [])
  })
  writeText(versionPath, JSON.stringify(updated, null, 2) + '\n')
  writeDerived(updated)
  console.log(`版本已递增：${config.versionName} (${config.versionCode}) → ${nextName} (${nextCode})`)
  console.log('已更新：version.json / assets/version/version-history.json / docs/DEMO_CHANGELOG.md')
}

function main() {
  if (hasFlag('help')) {
    console.log(fs.readFileSync(__filename, 'utf8').split('// ---------------------------------------------------------------------------')[0])
    return
  }
  const config = readJson(versionPath)
  if (hasFlag('check')) return checkDerived(config)
  if (hasFlag('sync-only')) {
    writeDerived(config)
    console.log(`已同步版本产物：Demo ${config.versionName} (${config.versionCode})。`)
    return
  }
  bump(config)
}

main()
