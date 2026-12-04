// 开发帮助文档同步脚本
// ---------------------------------------------------------------------------
// 真相源：
//   1) docs/help_entries.json              人工维护的功能说明（保留，不覆盖）
//   2) ../MATEYOU-SDK/.../RingProtocol.kt  SDK 命令字节（自动生成区块）
//   3) ../MATEYOU-SDK/.../RingSdk.kt       SDK 门面方法签名
//   4) app/src/main/java/.../RingManager.kt / BleDiagnostic.kt  Demo 封装方法
// 产物：
//   app/src/main/assets/help/ring_help.json  App 运行时读取
//   docs/SDK开发帮助文档.md                    人类可读的开发帮助文档
// 用法：
//   node scripts/sync-help-docs.cjs           生成/更新
//   node scripts/sync-help-docs.cjs --check   只校验是否过期（CI/测试用，过期返回 1）
//
// SDK 调整命令或方法后重新运行本脚本即可同步命令字节、方法签名和版本号；
// 人工说明（intro/notes/tips 等）不会丢失。
// ---------------------------------------------------------------------------
const fs = require('fs')
const path = require('path')

const demoRoot = path.resolve(__dirname, '..')
const sdkRoot = path.resolve(demoRoot, '../MATEYOU-SDK')
const catalogPath = path.join(demoRoot, 'docs/help_entries.json')
const runtimePath = path.join(demoRoot, 'app/src/main/assets/help/ring_help.json')
const markdownPath = path.join(demoRoot, 'docs/SDK开发帮助文档.md')
const checkOnly = process.argv.includes('--check')

function read(file) {
  if (!fs.existsSync(file)) throw new Error('文件不存在：' + file)
  return fs.readFileSync(file, 'utf8')
}

function hex(value) {
  if (/^0x[\da-f]+$/i.test(value)) return value.toUpperCase().replace(/^0X/, '0x')
  if (/^\d+$/.test(value)) return '0x' + Number(value).toString(16).toUpperCase()
  return null
}

function byteText(value) {
  const h = hex(value)
  return h ? String.fromCharCode(parseInt(h.slice(2), 16)) : ''
}

// ---------- 解析 SDK 命令表 ----------
function parseCommands(kotlin) {
  const commands = {}
  const configCommand = (kotlin.match(/temperatureCommand:\s*Int\s*=\s*(0x[\da-f]+|\d+)/i) || [])[1] || '0x51'
  const fmt = (cmd, seq) => {
    const h = hex(cmd)
    if (!h) return ''
    const s = /^(0x[\da-f]+|\d+)$/i.test(String(seq).trim())
      ? Number(hex(String(seq).trim()).slice(2)).toString(16).toUpperCase().padStart(2, '0')
      : `<${String(seq).trim()}>`
    return `AA ${h.slice(2).toUpperCase().padStart(2, '0')} ${s}`
  }
  const generated = (kotlin.match(/\/\/ BEGIN GENERATED COMMANDS([\s\S]*?)\/\/ END GENERATED COMMANDS/) || [])[1] || ''
  const generatedNames = new Set()
  for (const m of generated.matchAll(/fun (\w+)\(\)\s*=\s*frame\((0x[\da-f]+),\s*(\d+)\)/gi)) {
    commands[m[1]] = { bytes: fmt(m[2], m[3]), source: m[1] }
    generatedNames.add(m[1])
  }
  // 手写方法（含参数）：从方法起始处向后找最近的 frame( 调用
  for (const m of kotlin.matchAll(/\bfun (\w+)\(/g)) {
    const name = m[1]
    if (commands[name] || generatedNames.has(name)) continue
    // 只在本方法范围内查找 frame(...)，避免越过方法末尾误取下一个方法的命令码
    const after = kotlin.slice(m.index)
    const nextFun = after.slice(1).search(/\n\s*(?:private\s+)?fun\s+/)
    const tail = nextFun >= 0 ? after.slice(0, nextFun + 1) : after.slice(0, 500)
    const frame = tail.match(/frame\((0x[\da-f]+|\d+|config\.\w+)\s*(?:,\s*([^,)\n]+))?/i)
    if (!frame) continue
    const cmdToken = frame[1] === 'config.temperatureCommand' ? configCommand : frame[1]
    const bytes = fmt(cmdToken, frame[2] || '0')
    if (bytes) commands[name] = { bytes, source: name }
  }
  // 私有工具函数不是对戒命令，排除
  delete commands.le32
  return commands
}

// ---------- 解析方法签名与内部命令组合 ----------
function parseFacade(source, commands, className) {
  const result = {}
  for (const m of source.matchAll(/\bfun (\w+)\(/g)) {
    const name = m[1]
    // 括号配对，支持 done: (String) -> Unit 这类嵌套签名
    let depth = 0
    let close = -1
    for (let i = m.index + m[0].length - 1; i < source.length; i++) {
      if (source[i] === '(') depth++
      if (source[i] === ')') { depth--; if (depth === 0) { close = i; break } }
    }
    if (close < 0) continue
    const params = source.slice(m.index + m[0].length - 1, close + 1)
    const tail = source.slice(close + 1)
    const ret = (tail.match(/^\s*:\s*([^{\n=]+)/) || [])[1]
    const signature = `fun ${name}${params}${ret ? ': ' + ret.trim() : ''}`
    const open = tail.indexOf('{')
    let body = ''
    if (open >= 0 && open < 300) {
      let d = 0
      for (let i = open; i < tail.length; i++) {
        if (tail[i] === '{') d++
        if (tail[i] === '}') { d--; if (d === 0) { body = tail.slice(open, i + 1); break } }
      }
    }
    const used = [...new Set([...body.matchAll(/commands\.(\w+)\s*\(/g)].map(x => x[1]))]
      .filter(n => commands[n])
      .map(n => commands[n].bytes)
    result[name] = { className, signature, composedCommands: used }
  }
  return result
}

// ---------- 解析 SDK 版本 ----------
function parseVersion() {
  const pkg = JSON.parse(read(path.join(sdkRoot, 'package.json')))
  return pkg.version
}

// ---------- 解析人工目录 ----------
const catalog = JSON.parse(read(catalogPath))
const protocol = read(path.join(sdkRoot, 'native/android/src/main/kotlin/com/v19/ring/RingProtocol.kt'))
const sdkSource = read(path.join(sdkRoot, 'native/android/src/main/kotlin/com/v19/ring/RingSdk.kt'))
const managerSource = read(path.join(demoRoot, 'app/src/main/java/com/longvon/android_sdk_demo/RingManager.kt'))
const diagSource = read(path.join(demoRoot, 'app/src/main/java/com/longvon/android_sdk_demo/BleDiagnostic.kt'))
const commands = parseCommands(protocol)
const facadesByClass = {
  RingSdk: parseFacade(sdkSource, commands, 'RingSdk'),
  RingManager: parseFacade(managerSource, commands, 'RingManager'),
  BleDiagnostic: parseFacade(diagSource, commands, 'BleDiagnostic')
}
// 同名方法优先取 SDK 门面，其次 Demo 封装
const facades = Object.assign({}, facadesByClass.BleDiagnostic, facadesByClass.RingManager, facadesByClass.RingSdk)
const version = parseVersion()

// 本版本不暴露的 SDK 命令：既不生成帮助词条，也不出现在“未纳入帮助目录”清单。
// 血糖采集在本版本不考虑，SDK 命令能力保留但 Demo UI/文档全部隐藏。
const HIDDEN_COMMANDS = new Set([
  'startBloodGlucose', 'getBloodGlucoseCount', 'getBloodGlucoseSample',
  'getRespiration', 'getHrv', 'getTouch',
  // startRealtime/stopRealtime 单条命令在当前固件不可用，Demo 通过 startOsaRealtime/stopOsaRealtime
  // 的组合命令暴露（见「开启实时流」「停止实时流」帮助词条），不再单列原始命令。
  'startRealtime', 'stopRealtime',
  // OSA 监测页已移除底层模式按钮；SDK 能力保留，但不作为 Demo 帮助词条暴露。
  'enterOsahs', 'exitOsahs'
])

const entries = {}
const referencedCommands = new Set()
for (const item of catalog.entries) {
  const method = item.sdkMethod || ''
  const parts = method.split(/[ .+]+/).filter(Boolean)
  // 词条里常写成 `RingSdk.foo()`；解析门面方法名时去掉末尾括号，否则会误判为未解析。
  const tail = (parts[parts.length - 1] || '').replace(/\(\)$/, '')
  const preferred = facadesByClass[parts[0]] && facadesByClass[parts[0]][tail]
  const facade = preferred || facades[tail]
  const command = commands[tail]
  let resolvedCommand = command ? command.bytes : ''
  if (command) referencedCommands.add(tail)
  if (method.startsWith('external:')) {
    resolvedCommand = ''
  }
  // composedFrom：显式指定从哪个 SDK 内部方法体提取组合命令（如手动关闭委托给 stopOsaRealtimeWithReason）
  let composed = facade ? facade.composedCommands : []
  if (Array.isArray(item.composedFrom) && item.composedFrom.length) {
    composed = []
    for (const ref of item.composedFrom) {
      const [cls, name] = ref.split('.')
      const target = (facadesByClass[cls] || {})[name] || facades[name]
      if (target) composed.push(...target.composedCommands)
    }
    composed = [...new Set(composed)]
  }
  entries[item.id] = {
    section: item.section,
    title: item.title,
    intro: item.intro,
    params: item.params || '',
    response: item.response || '',
    notes: item.notes || [],
    tips: item.tips || [],
    sdkMethod: method,
    sdkSignature: facade ? `${facade.className}.${facade.signature.replace(/^fun\s+/, '')}` : (command ? `RingCommands.${tail}()` : ''),
    command: resolvedCommand,
    composedCommands: composed,
    resolved: Boolean(facade || command || method.startsWith('external:'))
  }
}

const undocumented = Object.keys(commands).filter(name => !referencedCommands.has(name) && !HIDDEN_COMMANDS.has(name)).sort()
const runtime = {
  schemaVersion: 1,
  sdkVersion: version,
  generatedBy: 'scripts/sync-help-docs.cjs',
  sources: [
    'MATEYOU-SDK/native/android/src/main/kotlin/com/v19/ring/RingProtocol.kt',
    'MATEYOU-SDK/native/android/src/main/kotlin/com/v19/ring/RingSdk.kt',
    'app/src/main/java/com/longvon/android_sdk_demo/RingManager.kt',
    'docs/help_entries.json'
  ],
  undocumentedSdkCommands: undocumented,
  entries
}

function markdown() {
  const lines = [
    '# MATEYOU SDK 开发帮助文档',
    '',
    `> 由 \`scripts/sync-help-docs.cjs\` 自动生成，SDK 版本 **${version}**。请勿手工编辑本文件；修改 \`docs/help_entries.json\` 后重新运行同步脚本。`,
    '',
    'App 内每个操作按钮旁的「?」图标读取的是 `app/src/main/assets/help/ring_help.json`，内容由本脚本同步生成，与本文一致。',
    ''
  ]
  const sections = []
  for (const e of Object.values(entries)) {
    if (!sections.includes(e.section)) sections.push(e.section)
  }
  for (const section of sections) {
    lines.push(`## ${section}`, '')
    for (const e of Object.values(entries).filter(x => x.section === section)) {
      lines.push(`### ${e.title}`, '')
      lines.push(`- **按钮**：${Object.keys(entries).find(k => entries[k] === e)}`)
      lines.push(`- **SDK 调用**：\`${e.sdkSignature || e.sdkMethod}\``)
      if (e.command) lines.push(`- **命令**：\`${e.command}\``)
      if (e.composedCommands.length) lines.push(`- **组合命令**：${e.composedCommands.map(c => `\`${c}\``).join(' → ')}`)
      lines.push(`- **功能**：${e.intro}`)
      if (e.params) lines.push(`- **参数**：${e.params}`)
      if (e.response) lines.push(`- **返回/回包**：${e.response}`)
      for (const n of e.notes) lines.push(`- **注意**：${n}`)
      for (const t of e.tips) lines.push(`- **建议**：${t}`)
      lines.push('')
    }
  }
  if (undocumented.length) {
    lines.push('## SDK 中尚未加入帮助目录的命令', '')
    lines.push('> SDK 新增命令后会自动出现在这里，请按需在 `docs/help_entries.json` 补充说明并重新同步。', '')
    for (const name of undocumented) lines.push(`- \`${name}\` → \`${commands[name].bytes}\``)
    lines.push('')
  }
  return lines.join('\n')
}

if (checkOnly) {
  let current = null
  try { current = JSON.parse(read(runtimePath)) } catch (_) { current = null }
  if (!current || JSON.stringify(current) !== JSON.stringify(runtime)) {
    console.error('帮助文档已过期：请运行 node scripts/sync-help-docs.cjs 重新生成。')
    process.exit(1)
  }
  console.log(`帮助文档校验通过：${Object.keys(entries).length} 个按钮，SDK ${version}。`)
  process.exit(0)
}

fs.mkdirSync(path.dirname(runtimePath), { recursive: true })
fs.writeFileSync(runtimePath, JSON.stringify(runtime, null, 2) + '\n', 'utf8')
fs.writeFileSync(markdownPath, markdown(), 'utf8')
console.log(`已同步 ${Object.keys(entries).length} 个按钮帮助（SDK ${version}）。`)
if (undocumented.length) console.warn(`另有 ${undocumented.length} 个 SDK 命令未纳入帮助目录：${undocumented.join(', ')}`)
