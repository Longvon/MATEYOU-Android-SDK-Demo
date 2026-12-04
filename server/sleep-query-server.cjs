// Demo-only sleep query proxy.
//
// The Android app must NOT hold channel accessKey/accessSecret. Start this proxy on the
// development machine, then forward the phone port with:
//   adb reverse tcp:8787 tcp:8787
// and set the demo gateway field to http://127.0.0.1:8787
//
// Channel credentials are loaded by MATEYOU-SDK/examples/server/channel.cjs from
// config/ring-channel.local.json or RING_CHANNEL_CONFIG. No credentials are stored here.

const http = require('node:http')
const path = require('node:path')

const examplePath = process.env.V19_CHANNEL_EXAMPLE ||
  path.join(__dirname, '../../MATEYOU-SDK/examples/server/channel.cjs')
const { loadLongfen } = require(examplePath)
const backend = loadLongfen()

const host = process.env.HOST || '127.0.0.1'
const port = Number(process.env.PORT || 8787)

function send(res, status, payload) {
  const body = JSON.stringify(payload)
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(body),
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type',
    'Access-Control-Allow-Methods': 'POST, OPTIONS'
  })
  res.end(body)
}

function readBody(req) {
  return new Promise((resolve, reject) => {
    let raw = ''
    req.on('data', chunk => {
      raw += chunk
      if (raw.length > 1024 * 1024) reject(new Error('REQUEST_TOO_LARGE'))
    })
    req.on('end', () => {
      try { resolve(raw ? JSON.parse(raw) : {}) } catch (_) { reject(new Error('INVALID_JSON')) }
    })
    req.on('error', reject)
  })
}

async function handleQuery(req, res) {
  const body = await readBody(req)
  const phonenumber = typeof body.phonenumber === 'string' ? body.phonenumber.trim() : ''
  const devTime = typeof body.devTime === 'string' ? body.devTime.trim() : ''
  if (!phonenumber) throw new Error('PHONENUMBER_REQUIRED')
  if (!/^\d{13}$/.test(devTime)) throw new Error('INVALID_DEV_TIME')

  await backend.loginChannel()
  const records = []
  let lastVersion = '0'
  let mayHaveMore = true
  let pages = 0
  while (mayHaveMore) {
    if (++pages > 200) throw new Error('QUERY_PAGE_LIMIT')
    const result = await backend.query('sleep', { phonenumber, devTime, lastVersion })
    records.push(...result.records)
    mayHaveMore = result.mayHaveMore
    if (mayHaveMore) {
      if (result.nextVersion === lastVersion) throw new Error('CURSOR_DID_NOT_ADVANCE')
      lastVersion = result.nextVersion
    }
  }
  send(res, 200, { code: 200, msg: 'ok', count: records.length, records })
}

const server = http.createServer(async (req, res) => {
  if (req.method === 'OPTIONS') return send(res, 204, {})
  if (req.method !== 'POST' || req.url !== '/api/sleep/query') {
    return send(res, 404, { code: 404, msg: 'NOT_FOUND' })
  }
  try {
    await handleQuery(req, res)
  } catch (e) {
    send(res, 500, { code: 500, msg: e && e.message ? e.message : String(e) })
  }
})

server.listen(port, host, () => {
  console.log(`sleep-query-server listening on http://${host}:${port}`)
  console.log('POST /api/sleep/query  body: { phonenumber, devTime }')
})
