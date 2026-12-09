import { readFile, readdir } from 'node:fs/promises'
import { dirname, join, posix } from 'node:path'
import { fileURLToPath } from 'node:url'
import { inflateRawSync } from 'node:zlib'

const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..')
const API = 'https://api.crowdin.com/api/v2'
const MAX_LISTED = 40
const POLL_MS = 3000
const POLL_LIMIT = 200

const projectId = process.env.CROWDIN_PROJECT_ID
const bearer = process.env.CROWDIN_PERSONAL_TOKEN
if (!projectId || !bearer) {
  console.error('BLOCKED: set CROWDIN_PROJECT_ID and CROWDIN_PERSONAL_TOKEN in the environment.')
  process.exit(2)
}

const api = async (method, path, body) => {
  const response = await fetch(`${API}${path}`, {
    method,
    headers: { Authorization: `Bearer ${bearer}`, 'Content-Type': 'application/json' },
    body: body ? JSON.stringify(body) : undefined,
  })
  if (!response.ok) throw new Error(`${method} ${path} -> HTTP ${response.status}`)
  return (await response.json()).data
}

const parseConfig = text => {
  const lines = text.replaceAll('\r', '').split('\n')
  const entries = []
  let current = null
  let inMapping = false
  for (const line of lines) {
    const source = line.match(/^ {2}- source:\s*(\S+)/)
    if (source) {
      current = { source: source[1], translation: '', mapping: {} }
      entries.push(current)
      inMapping = false
      continue
    }
    if (!current) continue
    const translation = line.match(/^ {4}translation:\s*(\S+)/)
    if (translation) current.translation = translation[1]
    if (/^ {6}android_code:\s*$/.test(line)) {
      inMapping = true
      continue
    }
    const pair = line.match(/^ {8}([A-Za-z-]+):\s*(\S+)\s*$/)
    if (inMapping && pair) current.mapping[pair[1]] = pair[2]
    else if (inMapping && !/^ {8}/.test(line)) inMapping = false
  }
  return entries
}

const readEntries = xml => {
  const values = new Map()
  const strings = /<string\s+name="([^"]+)"([^>]*)>([\s\S]*?)<\/string>/g
  for (const match of xml.matchAll(strings)) {
    if (!match[2].includes('translatable="false"')) values.set(match[1], match[3])
  }
  const plurals = /<plurals\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/plurals>/g
  for (const block of xml.matchAll(plurals)) {
    for (const item of block[2].matchAll(/<item\s+quantity="([^"]+)"[^>]*>([\s\S]*?)<\/item>/g)) {
      values.set(`${block[1]}#${item[1]}`, item[2])
    }
  }
  return values
}

const readZip = buffer => {
  let end = buffer.length - 22
  while (end >= 0 && buffer.readUInt32LE(end) !== 0x06054b50) end--
  if (end < 0) throw new Error('export is not a zip archive')
  const count = buffer.readUInt16LE(end + 10)
  let offset = buffer.readUInt32LE(end + 16)
  const files = new Map()
  for (let index = 0; index < count; index++) {
    const method = buffer.readUInt16LE(offset + 10)
    const size = buffer.readUInt32LE(offset + 20)
    const nameLength = buffer.readUInt16LE(offset + 28)
    const extraLength = buffer.readUInt16LE(offset + 30)
    const commentLength = buffer.readUInt16LE(offset + 32)
    const local = buffer.readUInt32LE(offset + 42)
    const name = buffer.toString('utf8', offset + 46, offset + 46 + nameLength)
    offset += 46 + nameLength + extraLength + commentLength
    if (name.endsWith('/')) continue
    const dataStart = local + 30 + buffer.readUInt16LE(local + 26) + buffer.readUInt16LE(local + 28)
    const raw = buffer.subarray(dataStart, dataStart + size)
    files.set(name, method === 0 ? raw : inflateRawSync(raw))
  }
  return files
}

const exists = async path => {
  try {
    return await readFile(path, 'utf8')
  } catch (error) {
    if (error.code !== 'ENOENT') throw error
    return null
  }
}

const sourceFiles = async source => {
  const relative = source.replace(/^\//, '')
  if (!relative.includes('*')) return [relative]
  const folder = posix.dirname(relative)
  const names = (await readdir(join(ROOT, folder))).filter(name => name.endsWith('.xml')).sort()
  return names.map(name => `${folder}/${name}`)
}

const build = async () => {
  const branches = await api('GET', `/projects/${projectId}/branches?limit=500`)
  const main = branches.map(item => item.data).find(item => item.name === 'main')
  const started = await api('POST', `/projects/${projectId}/translations/builds`, {
    ...(main ? { branchId: main.id } : {}),
    skipUntranslatedStrings: false,
    skipUntranslatedFiles: false,
    exportApprovedOnly: false,
  })
  let status = started
  for (let attempt = 0; status.status !== 'finished'; attempt++) {
    if (status.status === 'failed' || attempt > POLL_LIMIT) throw new Error(`Crowdin build ${status.status}`)
    await new Promise(resolve => setTimeout(resolve, POLL_MS))
    status = await api('GET', `/projects/${projectId}/translations/builds/${started.id}`)
  }
  const link = await api('GET', `/projects/${projectId}/translations/builds/${started.id}/download`)
  const archive = await fetch(link.url)
  if (!archive.ok) throw new Error(`export download -> HTTP ${archive.status}`)
  return readZip(Buffer.from(await archive.arrayBuffer()))
}

const config = parseConfig(await readFile(join(ROOT, 'crowdin.yml'), 'utf8'))
const project = await api('GET', `/projects/${projectId}`)
const languages = project.targetLanguages
const exported = await build()

const regressions = []
let compared = 0
let missingFiles = 0
for (const entry of config) {
  for (const sourcePath of await sourceFiles(entry.source)) {
    const english = readEntries(await readFile(join(ROOT, sourcePath), 'utf8'))
    const valuesDir = posix.dirname(sourcePath)
    const parent = posix.dirname(valuesDir)
    const fileName = posix.basename(sourcePath)
    for (const language of languages) {
      const repoCode = entry.mapping[language.id]
      if (!repoCode) continue
      const repoPath = entry.translation
        .replace(/^\//, '')
        .replace('%android_code%', repoCode)
        .replace('%original_file_name%', fileName)
      const repoXml = await exists(join(ROOT, repoPath))
      if (repoXml === null) continue
      const exportBytes = exported.get(`${parent}/values-${language.androidCode}/${fileName}`)
      if (!exportBytes) {
        missingFiles++
        regressions.push(`${language.id} ${repoPath}: file missing from the Crowdin export`)
        continue
      }
      const exportValues = readEntries(exportBytes.toString('utf8'))
      for (const [key, repoValue] of readEntries(repoXml)) {
        const sourceValue = english.get(key)
        if (sourceValue !== undefined && repoValue === sourceValue) continue
        compared++
        const exportValue = exportValues.get(key)
        if (exportValue === undefined) regressions.push(`${language.id} ${repoPath}: ${key} dropped by the export`)
        else if (sourceValue !== undefined && exportValue === sourceValue) regressions.push(`${language.id} ${repoPath}: ${key} would become English`)
      }
    }
  }
}

console.log(`translations checked: ${compared}, files missing from export: ${missingFiles}`)
if (regressions.length > 0) {
  console.error(`FAIL: ${regressions.length} repository translations would be replaced or lost by the next Crowdin sync.`)
  for (const line of regressions.slice(0, MAX_LISTED)) console.error(`  ${line}`)
  if (regressions.length > MAX_LISTED) console.error(`  ... ${regressions.length - MAX_LISTED} more`)
  console.error('Import these translations into Crowdin before the integration syncs.')
  process.exit(1)
}
console.log('PASS: the Crowdin export keeps every translation present in the repository.')
