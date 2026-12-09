import { execFileSync } from 'node:child_process'
import { mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs'
import { join, resolve } from 'node:path'

const API = 'https://api.crowdin.com/api/v2'
const PACKAGE = 'com.luc4n3x.levyra'
const LAUNCHER = `${PACKAGE}/${PACKAGE}.diagnostics.LevyraLauncherActivity`
const MAX_CANDIDATES = 3
const MAX_TAGS_PER_STRING = 3

const [command, ...rest] = process.argv.slice(2)
const options = { dir: '.crowdin/screenshots', serial: process.env.ANDROID_SERIAL ?? '', depth: 3, force: false }
for (let i = 0; i < rest.length; i++) {
  if (rest[i] === '--dir') options.dir = rest[++i]
  else if (rest[i] === '--serial') options.serial = rest[++i]
  else if (rest[i] === '--depth') options.depth = Number(rest[++i])
  else if (rest[i] === '--force') options.force = true
  else if (rest[i] === '--dry-run') options.dryRun = true
}

const sleep = ms => new Promise(resolveSleep => setTimeout(resolveSleep, ms))

const projectId = process.env.CROWDIN_PROJECT_ID
const bearer = process.env.CROWDIN_PERSONAL_TOKEN

const api = async (method, path, body, headers = {}) => {
  for (let attempt = 0; attempt < 6; attempt++) {
    const raw = Buffer.isBuffer(body)
    const response = await fetch(`${API}${path}`, {
      method,
      headers: { Authorization: `Bearer ${bearer}`, ...(raw ? {} : { 'Content-Type': 'application/json' }), ...headers },
      body: body === undefined ? undefined : raw ? body : JSON.stringify(body),
    })
    if (response.status === 429 || response.status >= 500) {
      await sleep(1500 * (attempt + 1))
      continue
    }
    if (!response.ok) throw new Error(`${method} ${path} -> HTTP ${response.status}: ${(await response.text()).slice(0, 300)}`)
    const text = await response.text()
    return text ? JSON.parse(text) : {}
  }
  throw new Error(`${method} ${path} -> retries exhausted`)
}

const listAll = async path => {
  const items = []
  for (let offset = 0; ; offset += 500) {
    const separator = path.includes('?') ? '&' : '?'
    const page = (await api('GET', `${path}${separator}limit=500&offset=${offset}`)).data ?? []
    items.push(...page.map(entry => entry.data))
    if (page.length < 500) return items
  }
}

const normalize = text =>
  text
    .replace(/<[^>]+>/g, '')
    .replace(/\\n/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .toLowerCase()

const PLACEHOLDER = /%(?:\d+\$)?[sd]|\{[A-Za-z_]+\}/g
const escapeRegex = text => text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')

const buildMatcher = strings => {
  const exact = new Map()
  const patterns = []
  for (const entry of strings) {
    if (typeof entry.text !== 'string') continue
    const text = normalize(entry.text.replaceAll('%%', '%'))
    if (text.length < 2) continue
    if (PLACEHOLDER.test(entry.text)) {
      PLACEHOLDER.lastIndex = 0
      const literal = text.replace(PLACEHOLDER, '').replace(/\s+/g, ' ').trim()
      if (literal.length < 6) continue
      const source = normalize(entry.text)
        .split(PLACEHOLDER)
        .map(escapeRegex)
        .join('.+?')
      patterns.push({ entry, regex: new RegExp(`^${source}$`, 'i') })
    } else {
      PLACEHOLDER.lastIndex = 0
      if (!exact.has(text)) exact.set(text, [])
      exact.get(text).push(entry)
    }
  }
  return text => {
    const key = normalize(text)
    if (key.length < 2 || /^[\d\s.,:%\-+/·]+$/.test(key)) return []
    const found = [...(exact.get(key) ?? [])]
    if (!found.length) for (const item of patterns) if (item.regex.test(key)) found.push(item.entry)
    return found
  }
}

const tokens = text => new Set(text.toLowerCase().split(/[^a-z0-9]+/).filter(token => token && token !== 'core' && token !== 'settings'))

const pickCandidates = (candidates, screenName) => {
  if (candidates.length <= 1) return candidates
  const wanted = tokens(screenName)
  const scored = candidates.map(entry => ({
    entry,
    score: [...tokens(entry.identifier)].filter(token => wanted.has(token)).length,
  }))
  const best = Math.max(...scored.map(item => item.score))
  const top = scored.filter(item => item.score === best).map(item => item.entry)
  if (best === 0 && top.length > MAX_CANDIDATES) return []
  return top.slice(0, MAX_CANDIDATES)
}

const pngSize = buffer => ({ width: buffer.readUInt32BE(16), height: buffer.readUInt32BE(20) })

const buildTags = (name, nodes, size, match) => {
  const tags = []
  const perString = new Map()
  const seen = new Set()
  for (const node of nodes) {
    const label = node.text || node.desc
    if (!label) continue
    const x = Math.max(0, node.x)
    const y = Math.max(0, node.y)
    const width = Math.min(size.width, node.x + (node.width ?? node.w)) - x
    const height = Math.min(size.height, node.y + (node.height ?? node.h)) - y
    if (width < 8 || height < 8) continue
    for (const entry of pickCandidates(match(label), name)) {
      const identity = `${entry.id}:${x}:${y}`
      const count = perString.get(entry.id) ?? 0
      if (seen.has(identity) || count >= MAX_TAGS_PER_STRING) continue
      seen.add(identity)
      perString.set(entry.id, count + 1)
      tags.push({ stringId: entry.id, position: { x, y, width, height } })
    }
  }
  return tags
}

const uploadScreenshots = async () => {
  if (!projectId || !bearer) {
    console.error('BLOCKED: set CROWDIN_PROJECT_ID and CROWDIN_PERSONAL_TOKEN in the environment.')
    process.exit(2)
  }
  const dir = resolve(options.dir)
  const names = readdirSync(dir).filter(file => file.endsWith('.png')).sort()
  if (!names.length) throw new Error(`No PNG files in ${dir}`)
  const strings = await listAll(`/projects/${projectId}/strings`)
  const match = buildMatcher(strings)
  const existing = new Map((await listAll(`/projects/${projectId}/screenshots`)).map(shot => [shot.name, shot]))
  const covered = new Set()
  let created = 0
  let updated = 0
  let skipped = 0
  for (const file of names) {
    const base = file.slice(0, -4)
    let nodes
    try {
      nodes = JSON.parse(readFileSync(join(dir, `${base}.json`), 'utf8'))
    } catch {
      console.log(`SKIP ${file}: no ${base}.json`)
      skipped++
      continue
    }
    const image = readFileSync(join(dir, file))
    const tags = buildTags(base, nodes, pngSize(image), match)
    const known = existing.get(file)
    const knownTags = known ? (await listAll(`/projects/${projectId}/screenshots/${known.id}/tags`)).length : 0
    if (known && tags.length < knownTags && !options.force) {
      console.log(`KEEP ${file}: ${tags.length} new tags < ${knownTags} existing (use --force to replace)`)
      skipped++
      continue
    }
    console.log(`${options.dryRun ? 'PLAN' : known ? 'UPDATE' : 'CREATE'} ${file}: ${tags.length} tags`)
    for (const tag of tags) covered.add(tag.stringId)
    if (options.dryRun) continue
    const storage = (await api('POST', '/storages', image, { 'Crowdin-API-FileName': file, 'Content-Type': 'image/png' })).data
    let shotId
    if (known) {
      await api('PUT', `/projects/${projectId}/screenshots/${known.id}`, { storageId: storage.id, name: file })
      shotId = known.id
      updated++
    } else {
      shotId = (await api('POST', `/projects/${projectId}/screenshots`, { storageId: storage.id, name: file })).data.id
      created++
    }
    await api('PUT', `/projects/${projectId}/screenshots/${shotId}/tags`, tags)
  }
  console.log(`screenshots: ${created} created, ${updated} updated, ${skipped} skipped; ${covered.size} distinct strings tagged by this run`)
}

const adb = (...args) =>
  execFileSync('adb', [...(options.serial ? ['-s', options.serial] : []), ...args], {
    maxBuffer: 64 * 1024 * 1024,
    env: { ...process.env, MSYS_NO_PATHCONV: '1' },
  })

const text = (...args) => adb(...args).toString('utf8')

const parseNodes = xml => {
  const nodes = []
  for (const match of xml.matchAll(/<node\b([^>]*?)\/?>/g)) {
    const attributes = Object.fromEntries([...match[1].matchAll(/([\w-]+)="([^"]*)"/g)].map(pair => [pair[1], pair[2]]))
    const bounds = /\[(\d+),(\d+)\]\[(\d+),(\d+)\]/.exec(attributes.bounds ?? '')
    if (!bounds) continue
    const [x1, y1, x2, y2] = bounds.slice(1).map(Number)
    const decode = value =>
      (value ?? '')
        .replaceAll('&quot;', '"')
        .replaceAll('&apos;', "'")
        .replaceAll('&lt;', '<')
        .replaceAll('&gt;', '>')
        .replace(/&#(\d+);/g, (_, code) => String.fromCodePoint(Number(code)))
        .replaceAll('&amp;', '&')
    nodes.push({
      text: decode(attributes.text),
      desc: decode(attributes['content-desc']),
      clickable: attributes.clickable === 'true',
      checkable: attributes.checkable === 'true',
      x: x1,
      y: y1,
      w: x2 - x1,
      h: y2 - y1,
    })
  }
  return nodes
}

const dump = () => {
  for (let attempt = 0; attempt < 4; attempt++) {
    try {
      adb('shell', 'rm', '-f', '/sdcard/crowdin-ui.xml')
      adb('shell', 'uiautomator', 'dump', '/sdcard/crowdin-ui.xml')
      const nodes = parseNodes(text('shell', 'cat', '/sdcard/crowdin-ui.xml'))
      if (nodes.length) return nodes
    } catch {
      adb('shell', 'am', 'force-stop', 'dev.mobile.maestro')
      adb('shell', 'am', 'force-stop', 'dev.mobile.maestro.test')
    }
  }
  throw new Error('uiautomator dump failed')
}

const label = node => node.text || node.desc
const tap = async (x, y, wait = 800) => {
  adb('shell', 'input', 'tap', String(x), String(y))
  await sleep(wait)
}
const swipe = async (x1, y1, x2, y2, ms) => {
  adb('shell', 'input', 'swipe', String(Math.round(x1)), String(Math.round(y1)), String(Math.round(x2)), String(Math.round(y2)), String(ms))
  await sleep(700)
}
const back = async () => {
  adb('shell', 'input', 'keyevent', '4')
  await sleep(800)
}
const displaySize = () => {
  const sizes = [...text('shell', 'wm', 'size').matchAll(/(\d+)x(\d+)/g)]
  if (!sizes.length) throw new Error('Could not read the display size')
  const [, width, height] = sizes[sizes.length - 1]
  return { width: Number(width), height: Number(height) }
}
const scrollTop = async () => {
  const { width, height } = displaySize()
  for (let i = 0; i < 2; i++) await swipe(width / 2, height * 0.29, width / 2, height * 0.96, 120)
}
const scrollDown = () => {
  const { width, height } = displaySize()
  return swipe(width / 2, height * 0.79, width / 2, height * 0.375, 500)
}
const inApp = () => /mCurrentFocus=Window\{\S+ \S+ com\.luc4n3x\.levyra\//.test(text('shell', 'dumpsys', 'window'))
const keyboardShown = () => text('shell', 'dumpsys', 'input_method').includes('mInputShown=true')

const BLOCKED_ROWS = new RegExp(
  [
    'sign ?in\\b', 'sign ?out', 'log ?out', 'log in', 'delete', 'reset', 'wipe', 'uninstall', '\\bclear\\b', 'restore', 'report',
    'share', 'install', 'update', 'github', 'donat', 'sponsor', 'telegram', 'discord', '\\brate\\b', '\\bstar\\b', 'permission',
    'notification', 'battery', 'scan', 'recogni', 'crash', '\\btest\\b', 'rescan', 'import', 'export', 'check for', 'play now',
    'search settings', '^close$', '^cancel$', '^apply$', '^save$', '^done$', 'your name', 'create theme', 'hex code', 'back ?up now',
    '^levyra$', 'google', 'youtube music', 'spotify', 'apple', 'last\\.fm', 'listenbrainz', 'qobuz', 'tidal', 'deezer', 'connect',
  ].join('|'),
  'i',
)

const rowsOf = nodes => {
  const rows = []
  for (const node of nodes) {
    if (!node.clickable || node.checkable || node.w < 380 || node.h < 90 || node.h > 420 || node.y < 330) continue
    const inside = nodes.filter(
      other => other !== node && other.x >= node.x && other.y >= node.y && other.x + other.w <= node.x + node.w + 2 && other.y + other.h <= node.y + node.h + 2,
    )
    if (inside.some(other => other.checkable)) continue
    const labels = inside.filter(other => other.text).sort((a, b) => a.y - b.y || a.x - b.x)
    if (labels.length) rows.push({ label: labels[0].text, node })
  }
  return rows
}

const signature = nodes =>
  [...new Set(nodes.filter(node => label(node) && node.y > 130 && !/^\d{1,2}:\d{2}$/.test(node.text)).map(label))].sort().slice(0, 80).join('|')

const slug = path => `settings-${path.map(part => part.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '')).join('-')}`.replace(/-$/, '')

const record = (outDir, name, nodes) => {
  const png = execFileSync('adb', [...(options.serial ? ['-s', options.serial] : []), 'exec-out', 'screencap', '-p'], {
    maxBuffer: 64 * 1024 * 1024,
    env: { ...process.env, MSYS_NO_PATHCONV: '1' },
  })
  writeFileSync(join(outDir, `${name}.png`), png)
  writeFileSync(join(outDir, `${name}.json`), JSON.stringify(nodes.filter(label).map(node => ({ text: label(node), x: node.x, y: node.y, w: node.w, h: node.h }))))
  console.log(`CAPTURED ${name}`)
}

const capturePages = async (outDir, name, maxPages = 6) => {
  await scrollTop()
  const pages = []
  let last = ''
  for (let page = 0; page < maxPages; page++) {
    const nodes = dump()
    const current = signature(nodes)
    if (current === last) break
    last = current
    record(outDir, page ? `${name}-p${page + 1}` : name, nodes)
    pages.push({ page, nodes })
    await scrollDown()
  }
  return pages
}

const openSettings = async () => {
  adb('shell', 'am', 'force-stop', PACKAGE)
  adb('shell', 'am', 'start', '-n', LAUNCHER)
  await sleep(6000)
  for (let attempt = 0; attempt < 6; attempt++) {
    const nodes = dump()
    const labels = new Set(nodes.map(label))
    if (labels.has('Search settings') && labels.has('Look and feel')) return
    if (labels.has('Search settings')) {
      await back()
      continue
    }
    const gear = nodes.find(node => node.desc === 'Settings' && node.y < 400)
    if (gear) {
      await tap(gear.x + gear.w / 2, gear.y + gear.h / 2, 2200)
      continue
    }
    const logo = nodes.find(node => node.desc === 'Levyra' && node.y < 400)
    if (logo) {
      await tap(logo.x + logo.w / 2, logo.y + logo.h / 2, 1200)
      continue
    }
    const home = nodes.find(node => label(node) === 'Home' && node.y > 2000)
    if (home && attempt % 2 === 0) {
      await tap(home.x + home.w / 2, home.y + home.h / 2, 1500)
      continue
    }
    await back()
  }
  throw new Error('Could not open Settings in the app')
}

const resync = async parentSignature => {
  for (let attempt = 0; attempt < 4; attempt++) {
    await scrollTop()
    if (keyboardShown()) await back()
    if (inApp() && signature(dump()) === parentSignature) return true
    await back()
  }
  return false
}

const collectRows = pages => {
  const found = []
  for (const { page, nodes } of pages) {
    for (const row of rowsOf(nodes)) if (!found.some(entry => entry.label === row.label)) found.push({ page, label: row.label })
  }
  return found
}

const openRow = async (page, rowLabel, parentSignature) => {
  if (!(await resync(parentSignature))) return 'lost'
  for (let i = 0; i < page; i++) await scrollDown()
  const nodes = dump()
  const target = rowsOf(nodes).find(row => row.label === rowLabel)
  if (!target) return 'skip'
  const before = signature(nodes)
  await tap(target.node.x + target.node.w / 2, target.node.y + target.node.h / 2)
  if (keyboardShown() || !inApp()) {
    await back()
    return 'skip'
  }
  return signature(dump()) === before ? 'skip' : 'opened'
}

const crawl = async (outDir, path, depth, visited) => {
  const pages = await capturePages(outDir, path.length ? slug(path) : 'settings-hub')
  if (!pages.length || depth >= options.depth) return true
  const parentSignature = signature(pages[0].nodes)
  for (const { page, label: rowLabel } of collectRows(pages)) {
    const key = `${path.join('>')}>${rowLabel}`
    if (BLOCKED_ROWS.test(rowLabel) || visited.has(key)) continue
    visited.add(key)
    const outcome = await openRow(page, rowLabel, parentSignature)
    if (outcome === 'lost') return false
    if (outcome === 'opened' && !(await crawl(outDir, [...path, rowLabel], depth + 1, visited))) return false
  }
  await resync(parentSignature)
  return true
}

const capture = async () => {
  const outDir = resolve(options.dir)
  mkdirSync(outDir, { recursive: true })
  await openSettings()
  if (!(await crawl(outDir, [], 0, new Set()))) console.log('WARN the crawl lost its place and stopped early')
}

if (command === 'capture') await capture()
else if (command === 'upload') await uploadScreenshots()
else {
  console.error('Usage: node scripts/crowdin-screenshots.mjs <capture|upload> [--dir <folder>] [--serial <id>] [--depth <n>] [--dry-run] [--force]')
  process.exit(2)
}
